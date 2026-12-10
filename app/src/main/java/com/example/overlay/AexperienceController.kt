package com.example.overlay

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.provider.Settings
import com.example.audio.AexperienceAudioEngine
import com.example.audio.MusicState
import com.example.data.AexperiencePreferencesRepository
import com.example.media.ExternalMediaMonitor
import com.example.system.GeminiMonitor
import com.example.system.PrivacyIndicatorsState
import com.example.system.PrivacyTelemetryMonitor
import com.example.system.SystemTelemetryMonitor
import com.example.system.VolumeSnapshot
import com.example.system.VolumeStreamKind
import com.example.viewmodel.AexperienceUiState
import com.example.viewmodel.BezelVolumeButton
import com.example.viewmodel.ClockActivityState
import com.example.viewmodel.ClockActivityType
import com.example.viewmodel.ClockEntry
import com.example.viewmodel.FlashlightState
import com.example.viewmodel.GeminiNotchState
import com.example.viewmodel.GeminiPhase
import com.example.viewmodel.HardwareBannerAlert
import com.example.viewmodel.LiveSystemActivityItem
import com.example.viewmodel.LocatorTargetButton
import com.example.viewmodel.NavigationNotchState
import com.example.viewmodel.NotchNotificationItem
import com.example.viewmodel.NotchNotificationKind
import com.example.viewmodel.VolumeStretchEvent
import com.example.weather.WeatherRepository
import com.example.weather.WeatherState
import android.media.AudioManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    private val privacyMonitor = PrivacyTelemetryMonitor(appContext, scope)
    private val geminiMonitor = GeminiMonitor(appContext, scope)
    private val weatherRepo = WeatherRepository(appContext, scope) {
        privacyMonitor.pulseAppLocationUsage()
    }

    private val _appInForeground = MutableStateFlow(false)
    val appInForeground: StateFlow<Boolean> = _appInForeground

    private val _hasMediaAccess = MutableStateFlow(externalMedia.hasAccess())
    private val _hasKeyAccess = MutableStateFlow(isKeyServiceEnabled())

    private val musicFlow = combine(audioEngine.musicState, externalMedia.state) { internal, external ->
        when {
            external != null && (external.isPlaying || internal.currentTrack == null || !internal.isPlaying) -> external
            internal.currentTrack != null -> internal
            else -> MusicState()
        }
    }

    private val _systemNotifications = MutableStateFlow<List<NotchNotificationItem>>(emptyList())
    private val _localNotifications = MutableStateFlow<List<NotchNotificationItem>>(emptyList())
    private val _hiddenNotificationSignatures = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val notificationsFlow = combine(
        _systemNotifications,
        _localNotifications,
        _hiddenNotificationSignatures,
    ) { systemList, localList, hiddenSigs ->
        val visibleSystem = systemList.filter { item ->
            val key = item.systemKey ?: return@filter true
            val hiddenAt = hiddenSigs[key] ?: return@filter true
            item.postTimeMs > hiddenAt
        }
        (visibleSystem + localList).sortedByDescending { it.postTimeMs }
    }

    private val _liveActivities = MutableStateFlow<List<LiveSystemActivityItem>>(emptyList())
    private val _hiddenLiveActivityKeys = MutableStateFlow<Set<String>>(emptySet())
    private val liveActivitiesFlow = combine(
        _liveActivities,
        _hiddenLiveActivityKeys,
    ) { list, hidden ->
        list.filterNot { it.key in hidden }
    }

    private val _hardwareBanner = MutableStateFlow(HardwareBannerAlert())
    private val _selectedNotificationIndex = MutableStateFlow(0)
    private val _replyingNotificationId = MutableStateFlow<Int?>(null)
    private val _navigationState = MutableStateFlow<NavigationNotchState?>(null)
    private val _hiddenNavigationKey = MutableStateFlow<String?>(null)
    private val navigationFlow = combine(_navigationState, _hiddenNavigationKey) { nav, hiddenKey ->
        if (nav != null && nav.key == hiddenKey) null else nav
    }

    private val _notifClockEntries = MutableStateFlow<List<ClockEntry>>(emptyList())
    private val _hiddenClockKeys = MutableStateFlow<Set<String>>(emptySet())
    private val _hiddenSystemAlarmTriggerMs = MutableStateFlow<Long?>(null)
    private val _clockNowEpochMs = MutableStateFlow(System.currentTimeMillis())
    private val _isNotchExpanded = MutableStateFlow(false)
    private val _isVolumeMixerOpen = MutableStateFlow(false)
    private val _volumeStretch = MutableStateFlow(VolumeStretchEvent())
    private val _hasNotifPerm = MutableStateFlow(telemetry.hasNotificationPermission())
    private val _showAlignmentSheet = MutableStateFlow(false)
    private val _hasOverlayPerm = MutableStateFlow(Settings.canDrawOverlays(appContext))
    private val _isOverlayServiceActive = MutableStateFlow(false)
    private val _isLocatingVolumeButton = MutableStateFlow(false)
    private val _locatorTarget = MutableStateFlow(LocatorTargetButton.VOLUME)

    private var clockTickJob: Job? = null
    private var volumeHideJob: Job? = null
    private var volumeRepeatJob: Job? = null
    private var autoCollapseJob: Job? = null
    private var hardwareBannerHideJob: Job? = null
    private var activeHeldVolumeButton: BezelVolumeButton? = null
    private var nextNotificationId = 100
    private var lastInternalVolumeChangeMs = 0L
    private var hasInitializedSystemNotifications = false
    private var isAutoExpandedNotch = false
    private val seenNotificationPostTimes = mutableMapOf<String, Long>()

    val shouldSuppressSystemBar: Boolean
        get() = _isOverlayServiceActive.value || _appInForeground.value

    fun isSystemNotificationHidden(systemKey: String, postTimeMs: Long): Boolean {
        val hiddenAt = _hiddenNotificationSignatures.value[systemKey] ?: return false
        return postTimeMs <= hiddenAt
    }

    private val hiddenClockBundleFlow = combine(
        _hiddenClockKeys,
        _hiddenSystemAlarmTriggerMs,
    ) { hiddenKeys, hiddenAlarmMs ->
        hiddenKeys to hiddenAlarmMs
    }

    private val clockStateFlow = combine(
        _notifClockEntries,
        telemetry.nextAlarm,
        hiddenClockBundleFlow,
        _clockNowEpochMs,
    ) { notifEntries, nextAlarm, hiddenBundle, nowMs ->
        val (hiddenKeys, hiddenAlarmMs) = hiddenBundle
        val visibleNotifEntries = notifEntries.filterNot { it.key in hiddenKeys }
        val hasAlarmNotif = notifEntries.any { it.type == ClockActivityType.ALARM }
        val combinedEntries = if (!hasAlarmNotif && nextAlarm != null && nextAlarm.triggerTimeMs != hiddenAlarmMs) {
            visibleNotifEntries + ClockEntry(
                key = KEY_SYSTEM_NEXT_ALARM,
                type = ClockActivityType.ALARM,
                label = "Alarm",
                isRunning = true,
                anchorEpochMs = nextAlarm.triggerTimeMs,
                fallbackText = nextAlarm.formattedTime,
                actions = emptyList(),
                canOpen = nextAlarm.showIntent != null,
            )
        } else {
            visibleNotifEntries
        }
        ClockActivityState(
            entries = combinedEntries,
            nowEpochMs = nowMs,
        )
    }

    private val baseStateFlow = combine(
        prefsRepo.configFlow,
        musicFlow,
        telemetry.volume,
        telemetry.battery,
        clockStateFlow,
    ) { config, music, volume, battery, clock ->
        Triple(config, music, Triple(volume, battery, clock))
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
        notificationsFlow,
        _isNotchExpanded,
        _volumeStretch,
        overlayFlagsFlow,
        _locatorTarget,
    ) { notifications, expanded, volumeStretch, flags, locatorTarget ->
        listOf(notifications, expanded, volumeStretch, flags, locatorTarget)
    }

    private val ambientFlow = combine(
        _hasMediaAccess,
        _hasKeyAccess,
        privacyMonitor.state,
        weatherRepo.weather,
        geminiMonitor.state,
    ) { media, keys, privacy, weather, gemini ->
        AmbientBundle(media, keys, privacy, weather, gemini)
    }

    private data class AmbientBundle(
        val hasMediaAccess: Boolean,
        val hasKeyAccess: Boolean,
        val privacy: PrivacyIndicatorsState,
        val weather: WeatherState,
        val gemini: GeminiNotchState,
    )

    private data class ExtraFeaturesBundle(
        val volumeMixerOpen: Boolean,
        val liveActivities: List<LiveSystemActivityItem>,
        val hardwareBanner: HardwareBannerAlert,
        val selectedNotificationIndex: Int,
        val replyingNotificationId: Int?,
        val flashlight: com.example.viewmodel.FlashlightState,
        val navigation: NavigationNotchState?,
    )

    private val extraFeaturesCoreFlow = combine(
        _isVolumeMixerOpen,
        liveActivitiesFlow,
        _hardwareBanner,
        _selectedNotificationIndex,
        _replyingNotificationId,
    ) { mixerOpen, liveActs, hwBanner, selectedNotifIdx, replyingId ->
        listOf(mixerOpen, liveActs, hwBanner, selectedNotifIdx, replyingId)
    }

    private val extraFeaturesFlow = combine(
        extraFeaturesCoreFlow,
        telemetry.flashlight,
        navigationFlow,
    ) { core, flashlight, navigation ->
        @Suppress("UNCHECKED_CAST")
        ExtraFeaturesBundle(
            volumeMixerOpen = core[0] as Boolean,
            liveActivities = core[1] as List<LiveSystemActivityItem>,
            hardwareBanner = core[2] as HardwareBannerAlert,
            selectedNotificationIndex = core[3] as Int,
            replyingNotificationId = core[4] as Int?,
            flashlight = flashlight,
            navigation = navigation,
        )
    }

    val uiState: StateFlow<AexperienceUiState> = combine(
        baseStateFlow,
        dynamicStateFlow,
        ambientFlow,
        extraFeaturesFlow,
    ) { base, dynamic, ambient, extra ->
        val (config, music, systemTriple) = base
        val (volume, battery, clock) = systemTriple
        @Suppress("UNCHECKED_CAST")
        val flags = dynamic[3] as List<Boolean>
        @Suppress("UNCHECKED_CAST")
        val notifs = dynamic[0] as List<NotchNotificationItem>
        val activeReplyId = extra.replyingNotificationId?.takeIf { id -> notifs.any { it.id == id } }
        val clampedIndex = if (notifs.isEmpty()) 0 else extra.selectedNotificationIndex.coerceIn(0, notifs.lastIndex)

        AexperienceUiState(
            config = config,
            music = music,
            volume = volume,
            battery = battery,
            flashlight = extra.flashlight,
            clock = clock,
            navigation = extra.navigation,
            privacy = ambient.privacy,
            weather = ambient.weather,
            gemini = ambient.gemini,
            notifications = notifs,
            liveActivities = extra.liveActivities,
            hardwareBanner = extra.hardwareBanner,
            selectedNotificationIndex = clampedIndex,
            replyingNotificationId = activeReplyId,
            isNotchExpanded = dynamic[1] as Boolean,
            isVolumeMixerOpen = extra.volumeMixerOpen,
            volumeStretch = dynamic[2] as VolumeStretchEvent,
            hasNotificationPermission = flags[0],
            showAlignmentSheet = flags[1],
            hasOverlayPermission = flags[2],
            isOverlayActive = flags[3],
            isLocatingVolumeButton = flags[4],
            locatorTarget = dynamic[4] as LocatorTargetButton,
            hasMediaAccess = ambient.hasMediaAccess,
            hasKeyAccess = ambient.hasKeyAccess,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = AexperienceUiState(
            hasNotificationPermission = telemetry.hasNotificationPermission(),
            hasOverlayPermission = Settings.canDrawOverlays(appContext),
        ),
    )

    // Must be declared before init: init reads them.
    @Volatile
    private var weatherPinnedCached = true

    init {
        scope.launch {
            prefsRepo.configFlow.collect { cfg ->
                val wasPinned = weatherPinnedCached
                weatherPinnedCached = cfg.weatherPinned
                if (cfg.weatherPinned && !wasPinned) refreshWeatherIfPinned(force = false)
            }
        }
    }

    init {
        telemetry.start()
        externalMedia.start()
        privacyMonitor.start()
        geminiMonitor.start()
        refreshWeatherIfPinned()
        observeExternalVolumeChanges()
        observeCallEnd()
        observeHardwareBanners()
        observeMicForGemini()
        observeClockTicker()
    }

    private fun observeHardwareBanners() {
        scope.launch {
            telemetry.hardwareBannerEvents.collect { banner ->
                hardwareBannerHideJob?.cancel()
                _hardwareBanner.value = banner
                hardwareBannerHideJob = scope.launch {
                    delay(4200L)
                    _hardwareBanner.update { it.copy(visible = false) }
                }
            }
        }
    }

    fun dismissHardwareBanner() {
        hardwareBannerHideJob?.cancel()
        _hardwareBanner.update { it.copy(visible = false) }
    }

    private fun observeClockTicker() {
        scope.launch {
            combine(
                _notifClockEntries,
                telemetry.nextAlarm,
                notificationsFlow,
                liveActivitiesFlow,
            ) { notifEntries, nextAlarm, notifications, liveActs ->
                if (nextAlarm == null) {
                    _hiddenSystemAlarmTriggerMs.value = null
                }
                val now = System.currentTimeMillis()
                val hasRunningClock = notifEntries.any { it.isRunning && it.anchorEpochMs > 0L }
                val hasSoonAlarm = nextAlarm != null && (nextAlarm.triggerTimeMs - now) in 1L..3_900_000L
                val hasOngoingCall = notifications.any {
                    it.kind == NotchNotificationKind.CALL && it.callChronoAnchorEpochMs > 0L
                }
                val hasLiveChrono = liveActs.any { it.chronoAnchorEpochMs > 0L }
                hasRunningClock || hasSoonAlarm || hasOngoingCall || hasLiveChrono
            }.distinctUntilChanged().collect { shouldTick ->
                clockTickJob?.cancel()
                if (shouldTick) {
                    clockTickJob = scope.launch {
                        while (isActive) {
                            _clockNowEpochMs.value = System.currentTimeMillis()
                            delay(1000L)
                        }
                    }
                }
            }
        }
    }

    private fun observeMicForGemini() {
        scope.launch {
            privacyMonitor.state.map { it.micActive }.distinctUntilChanged().collect { mic ->
                geminiMonitor.updateMicActive(mic)
            }
        }
    }

    /**
     * While a call is showing in the notch, watch the phone's audio mode. The moment the call
     * actually ends (in-call audio goes back to normal) the call is removed from the notch and
     * the notch folds back to the small pill, so it gets out of the way of the top bar.
     */
    private fun observeCallEnd() {
        scope.launch {
            _systemNotifications
                .map { list -> list.any { it.kind == NotchNotificationKind.CALL } }
                .distinctUntilChanged()
                .collectLatest { hasCall ->
                    if (!hasCall) return@collectLatest
                    val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    var sawActiveCall = false
                    while (isActive) {
                        val mode = audio.mode
                        val inCall = mode == AudioManager.MODE_IN_CALL ||
                            mode == AudioManager.MODE_IN_COMMUNICATION
                        if (inCall) {
                            sawActiveCall = true
                        } else if (sawActiveCall) {
                            onCallEnded()
                            break
                        }
                        delay(400L)
                    }
                }
        }
    }

    private fun onCallEnded() {
        _systemNotifications.value
            .filter { it.kind == NotchNotificationKind.CALL }
            .forEach { dismissNotification(it.id) }
        if (_isNotchExpanded.value && isAutoExpandedNotch && _replyingNotificationId.value == null) {
            collapseNotch()
        }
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
    }

    fun updateGeminiWindow(visible: Boolean, hintPhase: GeminiPhase?) {
        geminiMonitor.updateAssistantWindow(visible = visible, hintPhase = hintPhase)
    }

    fun onHardwareVolumeKeyDown(isVolumeUp: Boolean) {
        val button = if (isVolumeUp) BezelVolumeButton.UP else BezelVolumeButton.DOWN
        startVolumeHoldRepeat(button)
    }

    fun onHardwareVolumeKeyUp(isVolumeUp: Boolean) {
        val button = if (isVolumeUp) BezelVolumeButton.UP else BezelVolumeButton.DOWN
        stopVolumeHoldRepeat(expectedButton = button)
    }

    fun onBezelTriggerPress(button: BezelVolumeButton) {
        if (button == BezelVolumeButton.POWER) return
        startVolumeHoldRepeat(button)
    }

    fun onBezelTriggerRelease() {
        stopVolumeHoldRepeat(expectedButton = null)
    }

    private fun startVolumeHoldRepeat(button: BezelVolumeButton) {
        if (activeHeldVolumeButton == button && volumeRepeatJob?.isActive == true) return
        volumeRepeatJob?.cancel()
        activeHeldVolumeButton = button

        val delta = if (button == BezelVolumeButton.UP) 1 else -1
        stepVolumeWithPulse(button, delta, pressed = true)

        volumeRepeatJob = scope.launch {
            delay(250L)
            while (isActive && activeHeldVolumeButton == button) {
                stepVolumeWithPulse(button, delta, pressed = true)
                delay(75L)
            }
        }
    }

    private fun stopVolumeHoldRepeat(expectedButton: BezelVolumeButton?) {
        if (expectedButton != null && activeHeldVolumeButton != null && activeHeldVolumeButton != expectedButton) {
            return
        }
        volumeRepeatJob?.cancel()
        volumeRepeatJob = null
        activeHeldVolumeButton = null
        _volumeStretch.update { current ->
            if (expectedButton == null || current.button == expectedButton) {
                current.copy(isPressed = false)
            } else {
                current
            }
        }
        scheduleVolumeHudDismiss()
    }

    fun selectVolumeStream(kind: VolumeStreamKind) {
        telemetry.setActiveStream(kind)
        if (_volumeStretch.value.visible && !_isVolumeMixerOpen.value) {
            scheduleVolumeHudDismiss()
        }
    }

    fun setStreamVolumeFraction(kind: VolumeStreamKind, fraction: Float) {
        lastInternalVolumeChangeMs = System.currentTimeMillis()
        telemetry.setStreamVolumeFraction(kind, fraction)
        if (_isNotchExpanded.value) {
            _isVolumeMixerOpen.value = true
            volumeHideJob?.cancel()
        } else {
            triggerVolumeBezelStretch(button = _volumeStretch.value.button, pressed = false)
        }
    }

    private fun stepVolumeWithPulse(button: BezelVolumeButton, delta: Int, pressed: Boolean) {
        lastInternalVolumeChangeMs = System.currentTimeMillis()
        telemetry.adjustActiveVolume(delta)
        triggerVolumeBezelStretch(button = button, pressed = pressed)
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
        if (!pressed && !_isVolumeMixerOpen.value) {
            scheduleVolumeHudDismiss()
        }
    }

    private fun scheduleVolumeHudDismiss() {
        volumeHideJob?.cancel()
        if (_isVolumeMixerOpen.value) return
        volumeHideJob = scope.launch {
            delay(2500L)
            if (!_isVolumeMixerOpen.value) {
                _volumeStretch.update { it.copy(visible = false, isPressed = false) }
            }
        }
    }

    fun updateSystemNotifications(items: List<NotchNotificationItem>) {
        val activeKeys = items.mapNotNull { it.systemKey }.toSet()
        _hiddenNotificationSignatures.update { current ->
            current.filterKeys { it in activeKeys }
        }

        val now = System.currentTimeMillis()
        var hasNewIncoming = false
        var hasNewCall = false

        if (!hasInitializedSystemNotifications) {
            hasInitializedSystemNotifications = true
            items.forEach { item ->
                val sigKey = item.systemKey ?: return@forEach
                seenNotificationPostTimes[sigKey] = item.postTimeMs
            }
        } else {
            val hidden = _hiddenNotificationSignatures.value
            items.forEach { item ->
                val sigKey = item.systemKey ?: return@forEach
                val prevTime = seenNotificationPostTimes[sigKey]
                val hiddenAt = hidden[sigKey]
                val isHidden = hiddenAt != null && item.postTimeMs <= hiddenAt
                val isFresh = item.postTimeMs <= 0L || (now - item.postTimeMs) <= 20_000L
                if (!isHidden && isFresh && (prevTime == null || item.postTimeMs > prevTime)) {
                    hasNewIncoming = true
                    if (item.kind == NotchNotificationKind.CALL) {
                        hasNewCall = true
                    }
                }
                seenNotificationPostTimes[sigKey] = maxOf(prevTime ?: 0L, item.postTimeMs)
            }
        }
        seenNotificationPostTimes.keys.retainAll(activeKeys)

        _systemNotifications.value = items
        if (hasNewIncoming) {
            _selectedNotificationIndex.value = 0
            autoExpandNotchForNotification(isCall = hasNewCall)
        }
    }

    private fun autoExpandNotchForNotification(isCall: Boolean) {
        if (_replyingNotificationId.value != null) return
        autoCollapseJob?.cancel()
        telemetry.refreshNextAlarm()
        _clockNowEpochMs.value = System.currentTimeMillis()
        val wasManuallyExpanded = _isNotchExpanded.value && !isAutoExpandedNotch
        if (!_isNotchExpanded.value) {
            isAutoExpandedNotch = true
            _isNotchExpanded.value = true
            refreshWeatherIfPinned(force = false)
        }
        if (!wasManuallyExpanded && !isCall) {
            autoCollapseJob = scope.launch {
                delay(6500L)
                if (isAutoExpandedNotch && _isNotchExpanded.value && _replyingNotificationId.value == null) {
                    collapseNotch()
                }
            }
        }
    }

    fun updateClockEntries(entries: List<ClockEntry>) {
        val activeKeys = entries.map { it.key }.toSet()
        _hiddenClockKeys.update { current -> current.intersect(activeKeys) }
        _clockNowEpochMs.value = System.currentTimeMillis()
        _notifClockEntries.value = entries
    }

    fun updateLiveActivities(items: List<LiveSystemActivityItem>) {
        val activeKeys = items.map { it.key }.toSet()
        _hiddenLiveActivityKeys.update { current -> current.intersect(activeKeys) }
        _clockNowEpochMs.value = System.currentTimeMillis()
        _liveActivities.value = items
    }

    fun updateNavigationState(nav: NavigationNotchState?) {
        if (nav == null || _hiddenNavigationKey.value != nav.key) {
            _hiddenNavigationKey.value = null
        }
        _navigationState.value = nav
    }

    fun turnOffFlashlight() {
        telemetry.turnOffFlashlight()
    }

    fun hideNavigation() {
        _hiddenNavigationKey.value = _navigationState.value?.key
    }

    fun openNavigation() {
        val key = _navigationState.value?.key ?: return
        collapseNotch()
        AexperienceNotificationListener.openNavigation(key)
    }

    fun triggerNavigationAction(actionIndex: Int) {
        val key = _navigationState.value?.key ?: return
        AexperienceNotificationListener.triggerNavigationAction(key, actionIndex)
    }

    fun hideLiveActivity(key: String) {
        _hiddenLiveActivityKeys.update { it + key }
    }

    fun openLiveActivity(key: String) {
        collapseNotch()
        AexperienceNotificationListener.openLiveActivity(key)
    }

    fun triggerLiveActivityAction(key: String, actionIndex: Int) {
        AexperienceNotificationListener.triggerLiveActivityAction(key, actionIndex)
    }

    fun hideClockEntry(entryKey: String) {
        if (entryKey == KEY_SYSTEM_NEXT_ALARM) {
            _hiddenSystemAlarmTriggerMs.value = telemetry.nextAlarm.value?.triggerTimeMs
        } else {
            _hiddenClockKeys.update { it + entryKey }
        }
    }

    fun cycleNotification(delta: Int) {
        val list = uiState.value.notifications
        if (list.size <= 1) return
        val current = _selectedNotificationIndex.value.coerceIn(0, list.lastIndex)
        val next = ((current + delta) % list.size + list.size) % list.size
        _selectedNotificationIndex.value = next
    }

    fun hideCompactNotchItem() {
        val current = uiState.value
        if (current.gemini.isActive || current.volumeStretch.visible) return
        val activeCall = current.activeCall
        val primaryClock = current.clock.primary
        val activeNav = current.navigation
        val activeLive = current.activeLiveSystemActivity
        val activeNotif = current.activeNotification
        when {
            current.hardwareBanner.visible -> dismissHardwareBanner()
            activeCall != null -> dismissNotification(activeCall.id)
            primaryClock != null -> hideClockEntry(primaryClock.key)
            activeNav != null -> hideNavigation()
            activeLive != null -> hideLiveActivity(activeLive.key)
            activeNotif != null -> dismissNotification(activeNotif.id)
        }
    }

    fun startReply(id: Int) {
        autoCollapseJob?.cancel()
        isAutoExpandedNotch = false
        _replyingNotificationId.value = id
    }

    fun cancelReply() {
        _replyingNotificationId.value = null
    }

    fun sendNotificationReply(id: Int, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val item = uiState.value.notifications.firstOrNull { it.id == id }
        val key = item?.systemKey
        if (key != null) {
            AexperienceNotificationListener.sendInlineReply(key, trimmed)
        } else if (item != null) {
            _localNotifications.update { list ->
                list.map {
                    if (it.id == id) {
                        it.copy(body = "You: $trimmed", canReply = false)
                    } else {
                        it
                    }
                }
            }
        }
        _replyingNotificationId.value = null
    }

    fun openNotification(id: Int) {
        val item = uiState.value.notifications.firstOrNull { it.id == id } ?: return
        val key = item.systemKey ?: return
        collapseNotch()
        AexperienceNotificationListener.openNotification(key)
    }

    fun triggerNotificationAction(id: Int, actionIndex: Int) {
        val item = uiState.value.notifications.firstOrNull { it.id == id } ?: return
        val key = item.systemKey ?: return
        AexperienceNotificationListener.triggerNotificationAction(key, actionIndex)
    }

    fun triggerClockAction(entryKey: String, actionIndex: Int) {
        AexperienceNotificationListener.triggerClockAction(entryKey, actionIndex)
    }

    fun openClockEntry(entryKey: String) {
        collapseNotch()
        if (entryKey == KEY_SYSTEM_NEXT_ALARM) {
            runCatching { telemetry.nextAlarm.value?.showIntent?.send() }
        } else {
            AexperienceNotificationListener.openClockEntry(entryKey)
        }
    }

    fun updateExternalLocationNotificationActive(active: Boolean) {
        privacyMonitor.setExternalLocationActive(active)
    }

    /** Weather is only fetched while it is pinned to the notch. */
    private fun refreshWeatherIfPinned(force: Boolean = false) {
        if (!weatherPinnedCached) return
        weatherRepo.refreshIfNeeded(force)
    }

    fun setWeatherPinned(pinned: Boolean) {
        weatherPinnedCached = pinned
        scope.launch { prefsRepo.updateWeatherPinned(pinned) }
        if (pinned) refreshWeatherIfPinned(force = false)
    }

    fun setBlurNotch(blur: Boolean) {
        scope.launch { prefsRepo.updateBlurNotch(blur) }
    }

    fun setHideNotchOnInnerScreen(hide: Boolean) {
        scope.launch { prefsRepo.updateHideNotchOnInnerScreen(hide) }
    }

    /** True on phones that fold (hinge sensor, or "fold" in the model name). */
    val isFoldableDevice: Boolean by lazy {
        appContext.packageManager.hasSystemFeature("android.hardware.sensor.hinge_angle") ||
            android.os.Build.MODEL.contains("fold", ignoreCase = true)
    }

    /** The big inside screen of a foldable: shortest side is tablet-sized. */
    fun isInnerFoldableScreen(screenWidthPx: Int, screenHeightPx: Int, density: Float): Boolean {
        if (!isFoldableDevice) return false
        val minDp = minOf(screenWidthPx, screenHeightPx) / density.coerceAtLeast(1f)
        return minDp >= 600f
    }

    fun refreshWeather() {
        refreshWeatherIfPinned(force = true)
    }

    fun toggleNotchExpanded() {
        autoCollapseJob?.cancel()
        isAutoExpandedNotch = false
        telemetry.refreshNextAlarm()
        _clockNowEpochMs.value = System.currentTimeMillis()
        val nextExpanded = !_isNotchExpanded.value
        if (nextExpanded) {
            val keepVolumeMixer = _volumeStretch.value.visible
            _isVolumeMixerOpen.value = keepVolumeMixer
            if (keepVolumeMixer) {
                volumeHideJob?.cancel()
            }
            _isNotchExpanded.value = true
            refreshWeatherIfPinned(force = false)
        } else {
            collapseNotch()
        }
    }

    fun collapseNotch() {
        autoCollapseJob?.cancel()
        isAutoExpandedNotch = false
        _replyingNotificationId.value = null
        _isNotchExpanded.value = false
        _isVolumeMixerOpen.value = false
        _volumeStretch.update { it.copy(visible = false, isPressed = false) }
    }

    private fun controllingExternal(): Boolean {
        val external = externalMedia.state.value ?: return false
        return external.isPlaying || audioEngine.musicState.value.currentTrack == null || !audioEngine.musicState.value.isPlaying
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

    fun sendLiveNotification(kind: NotchNotificationKind) {
        val id = nextNotificationId++
        val now = System.currentTimeMillis()
        val item = when (kind) {
            NotchNotificationKind.MESSAGE -> NotchNotificationItem(
                id = id,
                sender = "Alex Mercer",
                body = "Meet at the glass atrium in 10 minutes?",
                timeLabel = "Now",
                kind = NotchNotificationKind.MESSAGE,
                appName = "Aexperience",
                postTimeMs = now,
                canReply = true,
                replyLabel = "Reply",
            )
            NotchNotificationKind.CALL -> NotchNotificationItem(
                id = id,
                sender = "Maya Lin",
                body = "Incoming Voice Call",
                timeLabel = "Live",
                kind = NotchNotificationKind.CALL,
                appName = "Aexperience",
                postTimeMs = now,
            )
            NotchNotificationKind.SYSTEM -> NotchNotificationItem(
                id = id,
                sender = "Battery & Output",
                body = "Battery at ${telemetry.battery.value.levelPercent}%, Media at ${telemetry.volume.value.percent}%",
                timeLabel = "Now",
                kind = NotchNotificationKind.SYSTEM,
                appName = "Aexperience",
                postTimeMs = now,
            )
        }
        _selectedNotificationIndex.value = 0
        _localNotifications.update { listOf(item) + it.take(4) }
        autoExpandNotchForNotification(isCall = (kind == NotchNotificationKind.CALL))
        if (!shouldSuppressSystemBar) {
            telemetry.postSystemNotification(id, item.sender, item.body)
        }
    }

    fun dismissNotification(id: Int) {
        if (_replyingNotificationId.value == id) {
            _replyingNotificationId.value = null
        }
        val sysItem = _systemNotifications.value.firstOrNull { it.id == id }
        val sysKey = sysItem?.systemKey
        if (sysKey != null) {
            _hiddenNotificationSignatures.update { it + (sysKey to sysItem.postTimeMs) }
            AexperienceNotificationListener.dismissSystemNotification(sysKey)
        }
        _systemNotifications.update { list -> list.filterNot { it.id == id } }
        _localNotifications.update { list -> list.filterNot { it.id == id } }
    }

    fun clearAllNotifications() {
        _replyingNotificationId.value = null
        _selectedNotificationIndex.value = 0
        val newHidden = _systemNotifications.value.mapNotNull { item ->
            item.systemKey?.let { key ->
                AexperienceNotificationListener.dismissSystemNotification(key)
                key to item.postTimeMs
            }
        }.toMap()
        if (newHidden.isNotEmpty()) {
            _hiddenNotificationSignatures.update { it + newHidden }
        }
        _systemNotifications.value = emptyList()
        _localNotifications.value = emptyList()
    }

    fun refreshPermissions() {
        telemetry.refreshNextAlarm()
        _hasNotifPerm.value = telemetry.hasNotificationPermission()
        _hasOverlayPerm.value = Settings.canDrawOverlays(appContext)
        _hasMediaAccess.value = externalMedia.hasAccess()
        _hasKeyAccess.value = isKeyServiceEnabled()
        externalMedia.start()
        refreshWeatherIfPinned(force = false)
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

    fun triggerPowerPulse() = Unit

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
        private const val KEY_SYSTEM_NEXT_ALARM = "system_next_alarm"

        @Volatile
        private var instance: AexperienceController? = null

        fun getInstance(context: Context): AexperienceController {
            return instance ?: synchronized(this) {
                instance ?: AexperienceController(context.applicationContext).also { instance = it }
            }
        }
    }
}
