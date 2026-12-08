package com.example.overlay

import android.content.Context
import android.content.ComponentName
import android.net.Uri
import android.provider.Settings
import com.example.audio.AexperienceAudioEngine
import com.example.audio.MusicState
import com.example.data.AexperienceConfig
import com.example.data.AexperiencePreferencesRepository
import com.example.media.ExternalMediaMonitor
import com.example.system.BatterySnapshot
import com.example.system.SystemTelemetryMonitor
import com.example.system.VolumeSnapshot
import com.example.viewmodel.AexperienceUiState
import com.example.viewmodel.BezelVolumeButton
import com.example.viewmodel.LiveTimerState
import com.example.viewmodel.LocatorTargetButton
import com.example.viewmodel.NotchNotificationItem
import com.example.viewmodel.NotchNotificationKind
import com.example.viewmodel.VolumeStretchEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AexperienceController private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefsRepo = AexperiencePreferencesRepository(appContext)
    private val audioEngine = AexperienceAudioEngine(appContext, scope)
    private val telemetry = SystemTelemetryMonitor(appContext)
    private val externalMedia = ExternalMediaMonitor(appContext, scope)

    private val _appInForeground = MutableStateFlow(false)
    val appInForeground: StateFlow<Boolean> = _appInForeground

    private val _hasMediaAccess = MutableStateFlow(externalMedia.hasAccess())
    private val _hasKeyAccess = MutableStateFlow(isKeyServiceEnabled())

    // Music from other apps wins whenever it exists, unless the built-in player is the one making sound.
    private val musicFlow = combine(audioEngine.musicState, externalMedia.state) { internal, external ->
        if (external != null && (external.isPlaying || !internal.isPlaying)) external else internal
    }

    private val _notifications = MutableStateFlow<List<NotchNotificationItem>>(emptyList())
    private val _timer = MutableStateFlow(LiveTimerState())
    private val _isNotchExpanded = MutableStateFlow(false)
    private val _volumeStretch = MutableStateFlow(VolumeStretchEvent())
    private val _hasNotifPerm = MutableStateFlow(telemetry.hasNotificationPermission())
    private val _showAlignmentSheet = MutableStateFlow(false)
    private val _hasOverlayPerm = MutableStateFlow(Settings.canDrawOverlays(appContext))
    private val _isOverlayServiceActive = MutableStateFlow(false)
    private val _isLocatingVolumeButton = MutableStateFlow(false)
    private val _locatorTarget = MutableStateFlow(LocatorTargetButton.VOLUME)

    private var timerJob: Job? = null
    private var volumeHideJob: Job? = null
    private var nextNotificationId = 100
    private var lastInternalVolumeChangeMs = 0L

    private val baseStateFlow = combine(
        prefsRepo.configFlow,
        musicFlow,
        telemetry.volume,
        telemetry.battery,
        _timer,
    ) { config, music, volume, battery, timer ->
        Triple(config, music, Triple(volume, battery, timer))
    }

    private val overlayFlagsFlow = combine(
        _hasNotifPerm,
        _showAlignmentSheet,
        _hasOverlayPerm,
        _isOverlayServiceActive,
        _isLocatingVolumeButton,
    ) { hasNotif, showSheet, hasOverlay, overlayActive, locating ->
        listOf(hasNotif, showSheet, hasOverlay, overlayActive, locating)
    }

    private val dynamicStateFlow = combine(
        _notifications,
        _isNotchExpanded,
        _volumeStretch,
        overlayFlagsFlow,
        _locatorTarget,
    ) { notifications, expanded, volumeStretch, flags, locatorTarget ->
        listOf(notifications, expanded, volumeStretch, flags, locatorTarget)
    }

    private val accessFlow = combine(_hasMediaAccess, _hasKeyAccess) { media, keys -> media to keys }

    val uiState: StateFlow<AexperienceUiState> = combine(
        baseStateFlow,
        dynamicStateFlow,
        accessFlow,
    ) { base, dynamic, access ->
        val (config, music, systemTriple) = base
        val (volume, battery, timer) = systemTriple
        @Suppress("UNCHECKED_CAST")
        val flags = dynamic[3] as List<Boolean>
        @Suppress("UNCHECKED_CAST")
        AexperienceUiState(
            config = config,
            music = music,
            volume = volume,
            battery = battery,
            timer = timer,
            notifications = dynamic[0] as List<NotchNotificationItem>,
            isNotchExpanded = dynamic[1] as Boolean,
            volumeStretch = dynamic[2] as VolumeStretchEvent,
            hasNotificationPermission = flags[0],
            showAlignmentSheet = flags[1],
            hasOverlayPermission = flags[2],
            isOverlayActive = flags[3],
            isLocatingVolumeButton = flags[4],
            locatorTarget = dynamic[4] as LocatorTargetButton,
            hasMediaAccess = access.first,
            hasKeyAccess = access.second,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = AexperienceUiState(
            hasNotificationPermission = telemetry.hasNotificationPermission(),
            hasOverlayPermission = Settings.canDrawOverlays(appContext),
        ),
    )

    init {
        telemetry.start()
        externalMedia.start()
        seedInitialNotification()
        observeExternalVolumeChanges()
    }

    private fun observeExternalVolumeChanges() {
        scope.launch {
            telemetry.volumeEvents.collect { event ->
                val elapsedSinceInternal = System.currentTimeMillis() - lastInternalVolumeChangeMs
                if (elapsedSinceInternal > 180L && !_volumeStretch.value.isPressed) {
                    triggerVolumeBezelStretch(
                        button = if (event.isUp) BezelVolumeButton.UP else BezelVolumeButton.DOWN,
                        pressed = false,
                    )
                }
            }
        }
        scope.launch {
            telemetry.powerWakeEvents.collect {
                triggerVolumeBezelStretch(
                    button = BezelVolumeButton.POWER,
                    pressed = false,
                )
            }
        }
    }

    private fun seedInitialNotification() {
        _notifications.value = listOf(
            NotchNotificationItem(
                id = nextNotificationId++,
                sender = "Aexperience Notch",
                body = "Camera notch ready. Enable Display Over Other Apps to float it anywhere.",
                timeLabel = "Now",
                kind = NotchNotificationKind.SYSTEM,
            ),
        )
    }

    fun onHardwareVolumeKeyDown(isVolumeUp: Boolean) {
        val delta = if (isVolumeUp) 1 else -1
        lastInternalVolumeChangeMs = System.currentTimeMillis()
        telemetry.adjustMediaVolume(delta)
        triggerVolumeBezelStretch(
            button = if (isVolumeUp) BezelVolumeButton.UP else BezelVolumeButton.DOWN,
            pressed = true,
        )
    }

    fun onHardwareVolumeKeyUp(isVolumeUp: Boolean) {
        val button = if (isVolumeUp) BezelVolumeButton.UP else BezelVolumeButton.DOWN
        _volumeStretch.update { current ->
            if (current.button == button) current.copy(isPressed = false) else current
        }
        scheduleVolumeHudDismiss()
    }

    fun onBezelTriggerPress(button: BezelVolumeButton) {
        val delta = if (button == BezelVolumeButton.UP) 1 else -1
        lastInternalVolumeChangeMs = System.currentTimeMillis()
        telemetry.adjustMediaVolume(delta)
        triggerVolumeBezelStretch(button = button, pressed = true)
    }

    fun onBezelTriggerRelease() {
        _volumeStretch.update { it.copy(isPressed = false) }
        scheduleVolumeHudDismiss()
    }

    private fun triggerVolumeBezelStretch(button: BezelVolumeButton, pressed: Boolean) {
        volumeHideJob?.cancel()
        _volumeStretch.update { current ->
            current.copy(
                button = button,
                isPressed = pressed,
                pulseSeq = current.pulseSeq + 1L,
                visible = true,
            )
        }
        if (!pressed) {
            scheduleVolumeHudDismiss()
        }
    }

    private fun scheduleVolumeHudDismiss() {
        volumeHideJob?.cancel()
        volumeHideJob = scope.launch {
            delay(2100L)
            _volumeStretch.update { it.copy(visible = false, isPressed = false) }
        }
    }

    fun toggleNotchExpanded() {
        _isNotchExpanded.update { !it }
    }

    fun collapseNotch() {
        _isNotchExpanded.value = false
    }

    private fun controllingExternal(): Boolean {
        val external = externalMedia.state.value ?: return false
        return external.isPlaying || !audioEngine.musicState.value.isPlaying
    }

    fun togglePlayPause() {
        if (controllingExternal()) externalMedia.togglePlayPause() else audioEngine.togglePlayPause()
    }

    fun nextTrack() {
        if (controllingExternal()) externalMedia.next() else audioEngine.nextTrack()
    }

    fun previousTrack() {
        if (controllingExternal()) externalMedia.previous() else audioEngine.previousTrack()
    }

    fun seekAudio(fraction: Float) {
        if (controllingExternal()) externalMedia.seekToFraction(fraction) else audioEngine.seekToFraction(fraction)
    }

    fun setAppInForeground(inForeground: Boolean) {
        _appInForeground.value = inForeground
    }

    private fun isKeyServiceEnabled(): Boolean {
        if (AexperienceAccessibilityService.isConnected) return true
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val component = ComponentName(appContext, AexperienceAccessibilityService::class.java)
        return enabled.contains(component.flattenToString()) || enabled.contains(component.flattenToShortString())
    }

    fun loadExternalAudio(uri: Uri) {
        audioEngine.loadExternalAudio(uri)
    }

    fun toggleTimer() {
        val currentlyRunning = _timer.value.isRunning
        if (currentlyRunning) {
            timerJob?.cancel()
            timerJob = null
            _timer.update { it.copy(isRunning = false) }
        } else {
            _timer.update { it.copy(isRunning = true) }
            timerJob?.cancel()
            timerJob = scope.launch {
                while (isActive) {
                    delay(1000L)
                    _timer.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        timerJob = null
        _timer.value = LiveTimerState(isRunning = false, elapsedSeconds = 0)
    }

    fun sendLiveNotification(kind: NotchNotificationKind) {
        val id = nextNotificationId++
        val item = when (kind) {
            NotchNotificationKind.MESSAGE -> NotchNotificationItem(
                id = id,
                sender = "Alex Mercer",
                body = "Meet at the glass atrium in 10 minutes?",
                timeLabel = "Just now",
                kind = NotchNotificationKind.MESSAGE,
            )
            NotchNotificationKind.CALL -> NotchNotificationItem(
                id = id,
                sender = "Maya Lin",
                body = "Incoming Voice Call",
                timeLabel = "Live",
                kind = NotchNotificationKind.CALL,
            )
            NotchNotificationKind.SYSTEM -> NotchNotificationItem(
                id = id,
                sender = "Battery & Output",
                body = "Battery at ${telemetry.battery.value.levelPercent}%, Media at ${telemetry.volume.value.percent}%",
                timeLabel = "Now",
                kind = NotchNotificationKind.SYSTEM,
            )
        }
        _notifications.update { listOf(item) + it.take(4) }
        telemetry.postSystemNotification(id, item.sender, item.body)
    }

    fun dismissNotification(id: Int) {
        _notifications.update { list -> list.filterNot { it.id == id } }
    }

    fun clearAllNotifications() {
        _notifications.value = emptyList()
    }

    fun refreshPermissions() {
        _hasNotifPerm.value = telemetry.hasNotificationPermission()
        _hasOverlayPerm.value = Settings.canDrawOverlays(appContext)
        _hasMediaAccess.value = externalMedia.hasAccess()
        _hasKeyAccess.value = isKeyServiceEnabled()
        externalMedia.start()
    }

    fun setOverlayServiceActive(active: Boolean) {
        _isOverlayServiceActive.value = active
    }

    fun toggleAlignmentSheet(show: Boolean) {
        _showAlignmentSheet.value = show
    }

    fun setLocatingVolumeButton(locating: Boolean, target: LocatorTargetButton = LocatorTargetButton.VOLUME) {
        _locatorTarget.value = target
        _isLocatingVolumeButton.value = locating
        if (locating) {
            triggerVolumeBezelStretch(
                button = if (target == LocatorTargetButton.POWER) BezelVolumeButton.POWER else BezelVolumeButton.UP,
                pressed = false,
            )
        }
    }

    fun setLocatorTarget(target: LocatorTargetButton) {
        _locatorTarget.value = target
        triggerVolumeBezelStretch(
            button = if (target == LocatorTargetButton.POWER) BezelVolumeButton.POWER else BezelVolumeButton.UP,
            pressed = false,
        )
    }

    fun snapVolumeButtonToTouch(rightSide: Boolean, verticalFraction: Float) {
        if (_locatorTarget.value == LocatorTargetButton.POWER) {
            scope.launch {
                prefsRepo.updatePowerBezelSide(rightSide)
                prefsRepo.updatePowerBezelVerticalFraction(verticalFraction)
            }
            triggerVolumeBezelStretch(button = BezelVolumeButton.POWER, pressed = true)
        } else {
            updateVolumeBezelSide(rightSide)
            updateVolumeBezelVerticalFraction(verticalFraction)
            triggerVolumeBezelStretch(button = BezelVolumeButton.UP, pressed = true)
        }
    }

    fun autoDetectDeviceButtons() {
        scope.launch {
            prefsRepo.applyDetectedDeviceProfile()
            triggerVolumeBezelStretch(button = BezelVolumeButton.UP, pressed = false)
        }
    }

    fun triggerPowerPulse() {
        triggerVolumeBezelStretch(button = BezelVolumeButton.POWER, pressed = false)
    }

    fun finishLocatingVolumeButton() {
        _isLocatingVolumeButton.value = false
        onBezelTriggerRelease()
    }

    fun updateNotchOffsetX(value: Float) {
        scope.launch { prefsRepo.updateNotchOffsetX(value) }
    }

    fun updateNotchOffsetY(value: Float) {
        scope.launch { prefsRepo.updateNotchOffsetY(value) }
    }

    fun updateNotchExtraWidth(value: Float) {
        scope.launch { prefsRepo.updateNotchExtraWidth(value) }
    }

    fun updateVolumeBezelSide(rightSide: Boolean) {
        scope.launch { prefsRepo.updateVolumeBezelSide(rightSide) }
    }

    fun updateVolumeBezelVerticalFraction(fraction: Float) {
        scope.launch { prefsRepo.updateVolumeBezelVerticalFraction(fraction) }
    }

    fun updateBezelStretchIntensity(intensity: Float) {
        scope.launch { prefsRepo.updateBezelStretchIntensity(intensity) }
    }

    fun resetAlignmentDefaults() {
        scope.launch { prefsRepo.resetDefaults() }
    }

    companion object {
        @Volatile
        private var instance: AexperienceController? = null

        fun getInstance(context: Context): AexperienceController {
            return instance ?: synchronized(this) {
                instance ?: AexperienceController(context.applicationContext).also { instance = it }
            }
        }
    }
}
