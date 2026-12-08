package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.example.audio.MusicState
import com.example.data.AexperienceConfig
import com.example.overlay.AexperienceController
import com.example.system.BatterySnapshot
import com.example.system.VolumeSnapshot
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

data class NotchNotificationItem(
    val id: Int,
    val sender: String,
    val body: String,
    val timeLabel: String,
    val kind: NotchNotificationKind,
)

data class LiveTimerState(
    val isRunning: Boolean = false,
    val elapsedSeconds: Int = 0,
) {
    val formatted: String
        get() {
            val mins = elapsedSeconds / 60
            val secs = elapsedSeconds % 60
            return "%02d:%02d".format(mins, secs)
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
    val timer: LiveTimerState = LiveTimerState(),
    val notifications: List<NotchNotificationItem> = emptyList(),
    val isNotchExpanded: Boolean = false,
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
    val activeNotification: NotchNotificationItem?
        get() = notifications.firstOrNull()

    val hasLiveActivity: Boolean
        get() = music.isPlaying || timer.isRunning || activeNotification != null || volumeStretch.visible
}

class AexperienceViewModel(application: Application) : AndroidViewModel(application) {

    private val controller = AexperienceController.getInstance(application)
    val uiState: StateFlow<AexperienceUiState> = controller.uiState

    fun onHardwareVolumeKeyDown(isVolumeUp: Boolean) = controller.onHardwareVolumeKeyDown(isVolumeUp)
    fun onHardwareVolumeKeyUp(isVolumeUp: Boolean) = controller.onHardwareVolumeKeyUp(isVolumeUp)
    fun onBezelTriggerPress(button: BezelVolumeButton) = controller.onBezelTriggerPress(button)
    fun onBezelTriggerRelease() = controller.onBezelTriggerRelease()
    fun toggleNotchExpanded() = controller.toggleNotchExpanded()
    fun collapseNotch() = controller.collapseNotch()
    fun togglePlayPause() = controller.togglePlayPause()
    fun nextTrack() = controller.nextTrack()
    fun previousTrack() = controller.previousTrack()
    fun seekAudio(fraction: Float) = controller.seekAudio(fraction)
    fun loadExternalAudio(uri: Uri) = controller.loadExternalAudio(uri)
    fun toggleTimer() = controller.toggleTimer()
    fun resetTimer() = controller.resetTimer()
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
}
