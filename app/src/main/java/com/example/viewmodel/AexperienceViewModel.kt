package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.example.audio.MusicState
import com.example.data.AexperienceConfig
import com.example.overlay.AexperienceController
import com.example.system.BatterySnapshot
import com.example.system.PrivacyIndicatorsState
import com.example.system.VolumeSnapshot
import com.example.system.VolumeStreamKind
import com.example.weather.WeatherState
import kotlinx.coroutines.flow.StateFlow

enum class BezelVolumeButton {
    UP,
    DOWN,
    POWER,
}

enum class LocatorTargetButton {
    VOLUME,
    POWER,
}

enum class NotchNotificationKind {
    MESSAGE,
    CALL,
    SYSTEM,
}

enum class ClockActivityType {
    TIMER,
    STOPWATCH,
    ALARM,
}

enum class GeminiPhase {
    IDLE,
    LISTENING,
    RESPONDING,
}

enum class HardwareBannerKind {
    CHARGING,
    BLUETOOTH,
}

enum class LiveSystemActivityKind {
    DOWNLOAD,
    SCREEN_RECORD,
    HOTSPOT,
}

enum class NavigationTurnDirection {
    STRAIGHT,
    LEFT,
    RIGHT,
    SLIGHT_LEFT,
    SLIGHT_RIGHT,
    SHARP_LEFT,
    SHARP_RIGHT,
    UTURN,
    ROUNDABOUT,
    MERGE,
    ARRIVE,
}

data class FlashlightState(
    val isOn: Boolean = false,
    val cameraId: String? = null,
)

data class NavigationNotchState(
    val key: String,
    val appName: String,
    val distanceText: String,
    val instruction: String,
    val etaText: String = "",
    val direction: NavigationTurnDirection = NavigationTurnDirection.STRAIGHT,
    val actions: List<ClockActionLabel> = emptyList(),
    val canOpen: Boolean = false,
)

data class HardwareBannerAlert(
    val id: Long = 0L,
    val kind: HardwareBannerKind = HardwareBannerKind.CHARGING,
    val title: String = "",
    val subtitle: String = "",
    val batteryPercent: Int? = null,
    val visible: Boolean = false,
)

data class LiveSystemActivityItem(
    val key: String,
    val kind: LiveSystemActivityKind,
    val title: String,
    val subtitle: String,
    val progressFraction: Float? = null,
    val isIndeterminate: Boolean = false,
    val chronoAnchorEpochMs: Long = 0L,
    val actions: List<ClockActionLabel> = emptyList(),
    val canOpen: Boolean = false,
) {
    fun formatElapsed(nowEpochMs: Long): String? {
        if (chronoAnchorEpochMs <= 0L) return null
        val totalSeconds = ((nowEpochMs - chronoAnchorEpochMs) / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val mins = (totalSeconds % 3600L) / 60L
        val secs = totalSeconds % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }
}

data class GeminiNotchState(
    val phase: GeminiPhase = GeminiPhase.IDLE,
    val statusLabel: String = "",
) {
    val isActive: Boolean
        get() = phase != GeminiPhase.IDLE
}

data class ClockActionLabel(
    val index: Int,
    val title: String,
)

data class ClockEntry(
    val key: String,
    val type: ClockActivityType,
    val label: String,
    val isRunning: Boolean,
    val anchorEpochMs: Long,
    val fallbackText: String,
    val actions: List<ClockActionLabel> = emptyList(),
    val canOpen: Boolean = false,
)

data class ClockActivityState(
    val entries: List<ClockEntry> = emptyList(),
    val nowEpochMs: Long = System.currentTimeMillis(),
) {
    val primary: ClockEntry?
        get() = entries.firstOrNull { it.type != ClockActivityType.ALARM && it.isRunning }
            ?: entries.firstOrNull { it.type != ClockActivityType.ALARM }
            ?: entries.firstOrNull { it.actions.isNotEmpty() }
            ?: entries.firstOrNull()

    val isActive: Boolean
        get() = entries.isNotEmpty()

    fun formatEntry(entry: ClockEntry): String {
        if (entry.isRunning && entry.anchorEpochMs > 0L) {
            return when (entry.type) {
                ClockActivityType.TIMER -> {
                    val totalSeconds = ((entry.anchorEpochMs - nowEpochMs) / 1000L).coerceAtLeast(0L)
                    formatDurationSeconds(totalSeconds)
                }
                ClockActivityType.STOPWATCH -> {
                    val totalSeconds = ((nowEpochMs - entry.anchorEpochMs) / 1000L).coerceAtLeast(0L)
                    formatDurationSeconds(totalSeconds)
                }
                ClockActivityType.ALARM -> {
                    val remainingMs = entry.anchorEpochMs - nowEpochMs
                    if (remainingMs in 1L..3_600_000L) {
                        formatDurationSeconds(remainingMs / 1000L)
                    } else {
                        entry.fallbackText.ifBlank { "Alarm" }
                    }
                }
            }
        }
        return entry.fallbackText.ifBlank {
            when (entry.type) {
                ClockActivityType.ALARM -> "Alarm"
                ClockActivityType.TIMER, ClockActivityType.STOPWATCH -> "00:00"
            }
        }
    }

    private fun formatDurationSeconds(totalSeconds: Long): String {
        val hours = totalSeconds / 3600L
        val mins = (totalSeconds % 3600L) / 60L
        val secs = totalSeconds % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }
}

data class NotchNotificationItem(
    val id: Int,
    val sender: String,
    val body: String,
    val timeLabel: String,
    val kind: NotchNotificationKind,
    val systemKey: String? = null,
    val appName: String = "",
    val postTimeMs: Long = 0L,
    val actions: List<ClockActionLabel> = emptyList(),
    val canOpen: Boolean = false,
    val callChronoAnchorEpochMs: Long = 0L,
    val canReply: Boolean = false,
    val replyLabel: String = "Reply",
) {
    fun formatCallDuration(nowEpochMs: Long): String? {
        if (kind != NotchNotificationKind.CALL || callChronoAnchorEpochMs <= 0L) return null
        val totalSeconds = ((nowEpochMs - callChronoAnchorEpochMs) / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val mins = (totalSeconds % 3600L) / 60L
        val secs = totalSeconds % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }
}

data class VolumeStretchEvent(
    val button: BezelVolumeButton = BezelVolumeButton.UP,
    val isPressed: Boolean = false,
    val pulseSeq: Long = 0L,
    val visible: Boolean = false,
)

data class AexperienceUiState(
    val config: AexperienceConfig = AexperienceConfig(),
    val music: MusicState = MusicState(),
    val volume: VolumeSnapshot = VolumeSnapshot(),
    val battery: BatterySnapshot = BatterySnapshot(),
    val flashlight: FlashlightState = FlashlightState(),
    val clock: ClockActivityState = ClockActivityState(),
    val navigation: NavigationNotchState? = null,
    val privacy: PrivacyIndicatorsState = PrivacyIndicatorsState(),
    val weather: WeatherState = WeatherState(),
    val gemini: GeminiNotchState = GeminiNotchState(),
    val notifications: List<NotchNotificationItem> = emptyList(),
    val liveActivities: List<LiveSystemActivityItem> = emptyList(),
    val hardwareBanner: HardwareBannerAlert = HardwareBannerAlert(),
    val selectedNotificationIndex: Int = 0,
    val replyingNotificationId: Int? = null,
    val isNotchExpanded: Boolean = false,
    val isVolumeMixerOpen: Boolean = false,
    val volumeStretch: VolumeStretchEvent = VolumeStretchEvent(),
    val hasNotificationPermission: Boolean = false,
    val showAlignmentSheet: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val isOverlayActive: Boolean = false,
    val isLocatingVolumeButton: Boolean = false,
    val locatorTarget: LocatorTargetButton = LocatorTargetButton.VOLUME,
    val hasMediaAccess: Boolean = false,
    val hasKeyAccess: Boolean = false,
) {
    val activeCall: NotchNotificationItem?
        get() = notifications.firstOrNull { it.kind == NotchNotificationKind.CALL }

    val activeNotificationIndex: Int
        get() = if (notifications.isEmpty()) 0 else selectedNotificationIndex.coerceIn(0, notifications.lastIndex)

    val activeNotification: NotchNotificationItem?
        get() = notifications.getOrNull(activeNotificationIndex)

    val activeLiveSystemActivity: LiveSystemActivityItem?
        get() = liveActivities.firstOrNull()

    val isLowBattery: Boolean
        get() = !battery.isCharging && battery.levelPercent in 1..20

    val hasLiveActivity: Boolean
        get() = music.isPlaying ||
            clock.isActive ||
            navigation != null ||
            flashlight.isOn ||
            activeNotification != null ||
            volumeStretch.visible ||
            privacy.anyActive ||
            gemini.isActive ||
            hardwareBanner.visible ||
            activeLiveSystemActivity != null ||
            isLowBattery
}

class AexperienceViewModel(application: Application) : AndroidViewModel(application) {

    private val controller = AexperienceController.getInstance(application)
    val uiState: StateFlow<AexperienceUiState> = controller.uiState

    fun onHardwareVolumeKeyDown(isVolumeUp: Boolean) = controller.onHardwareVolumeKeyDown(isVolumeUp)
    fun onHardwareVolumeKeyUp(isVolumeUp: Boolean) = controller.onHardwareVolumeKeyUp(isVolumeUp)
    fun onBezelTriggerPress(button: BezelVolumeButton) = controller.onBezelTriggerPress(button)
    fun onBezelTriggerRelease() = controller.onBezelTriggerRelease()
    fun selectVolumeStream(kind: VolumeStreamKind) = controller.selectVolumeStream(kind)
    fun setStreamVolumeFraction(kind: VolumeStreamKind, fraction: Float) =
        controller.setStreamVolumeFraction(kind, fraction)
    fun toggleNotchExpanded() = controller.toggleNotchExpanded()
    fun collapseNotch() = controller.collapseNotch()
    fun togglePlayPause() = controller.togglePlayPause()
    fun nextTrack() = controller.nextTrack()
    fun previousTrack() = controller.previousTrack()
    fun seekAudio(fraction: Float) = controller.seekAudio(fraction)
    fun loadExternalAudio(uri: Uri) = controller.loadExternalAudio(uri)
    fun refreshWeather() = controller.refreshWeather()
    fun turnOffFlashlight() = controller.turnOffFlashlight()
    fun openNavigation() = controller.openNavigation()
    fun hideNavigation() = controller.hideNavigation()
    fun triggerNavigationAction(actionIndex: Int) = controller.triggerNavigationAction(actionIndex)
    fun triggerClockAction(entryKey: String, actionIndex: Int) = controller.triggerClockAction(entryKey, actionIndex)
    fun openClockEntry(entryKey: String) = controller.openClockEntry(entryKey)
    fun hideClockEntry(entryKey: String) = controller.hideClockEntry(entryKey)
    fun hideCompactNotchItem() = controller.hideCompactNotchItem()
    fun cycleNotification(delta: Int) = controller.cycleNotification(delta)
    fun startReply(id: Int) = controller.startReply(id)
    fun cancelReply() = controller.cancelReply()
    fun sendNotificationReply(id: Int, text: String) = controller.sendNotificationReply(id, text)
    fun hideLiveActivity(key: String) = controller.hideLiveActivity(key)
    fun openLiveActivity(key: String) = controller.openLiveActivity(key)
    fun triggerLiveActivityAction(key: String, actionIndex: Int) =
        controller.triggerLiveActivityAction(key, actionIndex)
    fun dismissHardwareBanner() = controller.dismissHardwareBanner()
    fun openNotification(id: Int) = controller.openNotification(id)
    fun triggerNotificationAction(id: Int, actionIndex: Int) = controller.triggerNotificationAction(id, actionIndex)
    fun sendLiveNotification(kind: NotchNotificationKind) = controller.sendLiveNotification(kind)
    fun dismissNotification(id: Int) = controller.dismissNotification(id)
    fun clearAllNotifications() = controller.clearAllNotifications()
    fun refreshPermissions() = controller.refreshPermissions()
    fun toggleAlignmentSheet(show: Boolean) = controller.toggleAlignmentSheet(show)
    fun setLocatingVolumeButton(locating: Boolean, target: LocatorTargetButton = LocatorTargetButton.VOLUME) =
        controller.setLocatingVolumeButton(locating, target)
    fun setLocatorTarget(target: LocatorTargetButton) = controller.setLocatorTarget(target)
    fun snapVolumeButtonToTouch(rightSide: Boolean, verticalFraction: Float) =
        controller.snapVolumeButtonToTouch(rightSide, verticalFraction)
    fun autoDetectDeviceButtons() = controller.autoDetectDeviceButtons()
    fun triggerPowerPulse() = controller.triggerPowerPulse()
    fun finishLocatingVolumeButton() = controller.finishLocatingVolumeButton()
    fun updateNotchOffsetX(value: Float) = controller.updateNotchOffsetX(value)
    fun updateNotchOffsetY(value: Float) = controller.updateNotchOffsetY(value)
    fun updateNotchExtraWidth(value: Float) = controller.updateNotchExtraWidth(value)
    fun updateVolumeBezelSide(rightSide: Boolean) = controller.updateVolumeBezelSide(rightSide)
    fun updateVolumeBezelVerticalFraction(fraction: Float) = controller.updateVolumeBezelVerticalFraction(fraction)
    fun updateBezelStretchIntensity(intensity: Float) = controller.updateBezelStretchIntensity(intensity)
    fun resetAlignmentDefaults() = controller.resetAlignmentDefaults()
    fun setWeatherPinned(pinned: Boolean) = controller.setWeatherPinned(pinned)
    fun setBlurNotch(blur: Boolean) = controller.setBlurNotch(blur)
    fun setHideNotchOnInnerScreen(hide: Boolean) = controller.setHideNotchOnInnerScreen(hide)
    val isFoldableDevice: Boolean get() = controller.isFoldableDevice
}
