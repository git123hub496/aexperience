package com.example.system

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.viewmodel.FlashlightState
import com.example.viewmodel.HardwareBannerAlert
import com.example.viewmodel.HardwareBannerKind
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class VolumeStreamKind(
    val streamType: Int,
    val label: String,
    val shortLabel: String,
) {
    MEDIA(AudioManager.STREAM_MUSIC, "Media", "Media"),
    RING(AudioManager.STREAM_RING, "Ring", "Ring"),
    NOTIFICATION(AudioManager.STREAM_NOTIFICATION, "Notification", "Notif"),
    ALARM(AudioManager.STREAM_ALARM, "Alarm", "Alarm"),
    CALL(AudioManager.STREAM_VOICE_CALL, "Call", "Call");

    companion object {
        fun fromStreamType(streamType: Int): VolumeStreamKind? =
            entries.firstOrNull { it.streamType == streamType }
    }
}

data class StreamVolumeLevel(
    val kind: VolumeStreamKind,
    val currentStep: Int,
    val maxStep: Int,
) {
    val fraction: Float
        get() = if (maxStep > 0) (currentStep.toFloat() / maxStep.toFloat()).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)
}

data class BatterySnapshot(
    val levelPercent: Int = 85,
    val isCharging: Boolean = false,
)

data class ScheduledAlarmInfo(
    val triggerTimeMs: Long,
    val formattedTime: String,
    val showIntent: PendingIntent?,
)

data class VolumeSnapshot(
    val activeStream: VolumeStreamKind = VolumeStreamKind.MEDIA,
    val levels: Map<VolumeStreamKind, StreamVolumeLevel> = emptyMap(),
    val currentStep: Int = 8,
    val maxStep: Int = 15,
) {
    val fraction: Float
        get() = if (maxStep > 0) (currentStep.toFloat() / maxStep.toFloat()).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)

    fun levelFor(kind: VolumeStreamKind): StreamVolumeLevel {
        return levels[kind] ?: StreamVolumeLevel(kind = kind, currentStep = 0, maxStep = 15)
    }
}

data class SystemVolumeChangeEvent(
    val snapshot: VolumeSnapshot,
    val isUp: Boolean,
)

class SystemTelemetryMonitor(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "aexperience_live_alerts"
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"
        private const val EXTRA_VOLUME_PREV_VOLUME_VALUE = "android.media.EXTRA_VOLUME_PREV_VOLUME_VALUE"
        private const val ACTION_BT_BATTERY_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BT_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var selectedStream: VolumeStreamKind = VolumeStreamKind.MEDIA

    private val _volume = MutableStateFlow(buildVolumeSnapshot(selectedStream))
    val volume: StateFlow<VolumeSnapshot> = _volume.asStateFlow()

    private val _volumeEvents = MutableSharedFlow<SystemVolumeChangeEvent>(extraBufferCapacity = 16)
    val volumeEvents: SharedFlow<SystemVolumeChangeEvent> = _volumeEvents.asSharedFlow()

    private val _hardwareBannerEvents = MutableSharedFlow<HardwareBannerAlert>(extraBufferCapacity = 16)
    val hardwareBannerEvents: SharedFlow<HardwareBannerAlert> = _hardwareBannerEvents.asSharedFlow()

    private val _powerWakeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val powerWakeEvents: SharedFlow<Unit> = _powerWakeEvents.asSharedFlow()

    private val _battery = MutableStateFlow(BatterySnapshot())
    val battery: StateFlow<BatterySnapshot> = _battery.asStateFlow()

    private val _flashlight = MutableStateFlow(FlashlightState())
    val flashlight: StateFlow<FlashlightState> = _flashlight.asStateFlow()

    private val _nextAlarm = MutableStateFlow<ScheduledAlarmInfo?>(readNextAlarm())
    val nextAlarm: StateFlow<ScheduledAlarmInfo?> = _nextAlarm.asStateFlow()

    private var registered = false
    private var hasSeededBattery = false
    private var lastChargingState = false
    private var startedAtMs = 0L
    private var bannerSeq = 1L
    private var lastBtBatteryPercent: Int? = null
    private var lastConnectedBtName: String? = null
    private var lastConnectedBtId: Int? = null
    private val activeTorchCameraIds = mutableSetOf<String>()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (enabled) {
                activeTorchCameraIds.add(cameraId)
            } else {
                activeTorchCameraIds.remove(cameraId)
            }
            _flashlight.value = FlashlightState(
                isOn = activeTorchCameraIds.isNotEmpty(),
                cameraId = activeTorchCameraIds.firstOrNull(),
            )
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (activeTorchCameraIds.remove(cameraId)) {
                _flashlight.value = FlashlightState(
                    isOn = activeTorchCameraIds.isNotEmpty(),
                    cameraId = activeTorchCameraIds.firstOrNull(),
                )
            }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val now = System.currentTimeMillis()
            if (now - startedAtMs < 1200L) return
            val btDevice = addedDevices?.firstOrNull { isBluetoothAudioOutput(it) } ?: return
            if (lastConnectedBtId == btDevice.id) return
            lastConnectedBtId = btDevice.id
            val name = btDevice.productName?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio"
            lastConnectedBtName = name
            val batPct = lastBtBatteryPercent
            _hardwareBannerEvents.tryEmit(
                HardwareBannerAlert(
                    id = bannerSeq++,
                    kind = HardwareBannerKind.BLUETOOTH,
                    title = name,
                    subtitle = if (batPct != null) "$batPct%" else "Connected",
                    batteryPercent = batPct,
                    visible = true,
                ),
            )
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            if (removedDevices?.any { it.id == lastConnectedBtId } == true) {
                lastConnectedBtId = null
                lastConnectedBtName = null
                lastBtBatteryPercent = null
            }
        }
    }

    private fun isBluetoothAudioOutput(device: AudioDeviceInfo): Boolean {
        if (!device.isSink) return false
        return when (device.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_HEARING_AID -> true
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            else -> false
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_VOLUME_CHANGED -> {
                    val streamType = intent.getIntExtra(
                        EXTRA_VOLUME_STREAM_TYPE,
                        AudioManager.STREAM_MUSIC,
                    )
                    val kind = VolumeStreamKind.fromStreamType(streamType) ?: return
                    val max = runCatching { audioManager.getStreamMaxVolume(streamType) }
                        .getOrDefault(15)
                        .coerceAtLeast(1)
                    val current = intent.getIntExtra(
                        EXTRA_VOLUME_STREAM_VALUE,
                        runCatching { audioManager.getStreamVolume(streamType) }.getOrDefault(8),
                    ).coerceIn(0, max)
                    val prev = intent.getIntExtra(EXTRA_VOLUME_PREV_VOLUME_VALUE, current)
                    val isUp = when {
                        current > prev -> true
                        current < prev -> false
                        else -> current >= (max / 2)
                    }
                    selectedStream = kind
                    val snapshot = buildVolumeSnapshot(kind)
                    _volume.value = snapshot
                    _volumeEvents.tryEmit(SystemVolumeChangeEvent(snapshot = snapshot, isUp = isUp))
                }
                AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                -> {
                    _nextAlarm.value = readNextAlarm()
                }
                Intent.ACTION_SCREEN_ON -> {
                    _nextAlarm.value = readNextAlarm()
                    _powerWakeEvents.tryEmit(Unit)
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    val bat = _battery.value
                    _battery.update { it.copy(isCharging = true) }
                    if (!lastChargingState) {
                        lastChargingState = true
                        emitChargingBanner(bat.levelPercent)
                    }
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    updateBatteryFromIntent(intent)
                }
                ACTION_BT_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(EXTRA_BT_BATTERY_LEVEL, -1)
                    if (level in 0..100) {
                        val wasNull = lastBtBatteryPercent == null
                        lastBtBatteryPercent = level
                        val activeName = lastConnectedBtName
                        if (activeName != null && (wasNull || System.currentTimeMillis() - startedAtMs > 1500L)) {
                            _hardwareBannerEvents.tryEmit(
                                HardwareBannerAlert(
                                    id = bannerSeq++,
                                    kind = HardwareBannerKind.BLUETOOTH,
                                    title = activeName,
                                    subtitle = "$level%",
                                    batteryPercent = level,
                                    visible = true,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun updateBatteryFromIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val charging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else _battery.value.levelPercent
        _battery.value = BatterySnapshot(levelPercent = pct, isCharging = charging)

        if (!hasSeededBattery) {
            hasSeededBattery = true
            lastChargingState = charging
        } else {
            if (!lastChargingState && charging) {
                emitChargingBanner(pct)
            }
            lastChargingState = charging
        }
    }

    private fun emitChargingBanner(batteryPercent: Int) {
        _hardwareBannerEvents.tryEmit(
            HardwareBannerAlert(
                id = bannerSeq++,
                kind = HardwareBannerKind.CHARGING,
                title = "Charging",
                subtitle = "$batteryPercent%",
                batteryPercent = batteryPercent,
                visible = true,
            ),
        )
    }

    init {
        ensureNotificationChannel()
    }

    fun start() {
        if (registered) return
        startedAtMs = System.currentTimeMillis()
        val stickyBattery = runCatching {
            ContextCompat.registerReceiver(
                context,
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
        }.getOrNull()
        if (stickyBattery != null) {
            updateBatteryFromIntent(stickyBattery)
        }

        val filter = IntentFilter().apply {
            addAction(ACTION_VOLUME_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(ACTION_BT_BATTERY_CHANGED)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            systemReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        runCatching {
            audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        }
        runCatching {
            cameraManager?.registerTorchCallback(torchCallback, mainHandler)
        }
        _nextAlarm.value = readNextAlarm()
        _volume.value = buildVolumeSnapshot(selectedStream)
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(systemReceiver) }
        runCatching { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback) }
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        activeTorchCameraIds.clear()
        _flashlight.value = FlashlightState()
        registered = false
    }

    fun turnOffFlashlight() {
        val cm = cameraManager ?: return
        val targets = if (activeTorchCameraIds.isNotEmpty()) {
            activeTorchCameraIds.toList()
        } else {
            runCatching {
                cm.cameraIdList.filter { id ->
                    runCatching {
                        cm.getCameraCharacteristics(id)
                            .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    }.getOrDefault(false)
                }
            }.getOrDefault(emptyList())
        }
        targets.forEach { id ->
            runCatching { cm.setTorchMode(id, false) }
        }
        activeTorchCameraIds.clear()
        _flashlight.value = FlashlightState(isOn = false, cameraId = null)
    }

    fun refreshNextAlarm() {
        _nextAlarm.value = readNextAlarm()
    }

    fun setActiveStream(kind: VolumeStreamKind): VolumeSnapshot {
        selectedStream = kind
        val snapshot = buildVolumeSnapshot(kind)
        _volume.value = snapshot
        return snapshot
    }

    fun adjustActiveVolume(deltaSteps: Int): VolumeSnapshot {
        return adjustStreamVolume(selectedStream, deltaSteps)
    }

    fun adjustStreamVolume(kind: VolumeStreamKind, deltaSteps: Int): VolumeSnapshot {
        selectedStream = kind
        val current = runCatching { audioManager.getStreamVolume(kind.streamType) }.getOrDefault(8)
        val max = runCatching { audioManager.getStreamMaxVolume(kind.streamType) }
            .getOrDefault(15)
            .coerceAtLeast(1)
        val target = (current + deltaSteps).coerceIn(0, max)
        applyStreamVolumeSafe(kind, target, max)
        val snapshot = buildVolumeSnapshot(kind)
        _volume.value = snapshot
        return snapshot
    }

    fun setStreamVolumeFraction(kind: VolumeStreamKind, fraction: Float): VolumeSnapshot {
        selectedStream = kind
        val max = runCatching { audioManager.getStreamMaxVolume(kind.streamType) }
            .getOrDefault(15)
            .coerceAtLeast(1)
        val target = (max * fraction.coerceIn(0f, 1f)).roundToInt().coerceIn(0, max)
        applyStreamVolumeSafe(kind, target, max)
        val snapshot = buildVolumeSnapshot(kind)
        _volume.value = snapshot
        return snapshot
    }

    private fun applyStreamVolumeSafe(kind: VolumeStreamKind, target: Int, max: Int) {
        try {
            audioManager.setStreamVolume(kind.streamType, target.coerceIn(0, max), 0)
        } catch (_: SecurityException) {
            if (target == 0 && max >= 1) {
                runCatching { audioManager.setStreamVolume(kind.streamType, 1, 0) }
            }
        } catch (_: Exception) {
            // Ignore unsupported stream writes on restricted hardware
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postSystemNotification(id: Int, title: String, message: String) {
        if (!hasNotificationPermission()) return
        ensureNotificationChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aexperience Notch Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Live alerts displayed in the Aexperience Dynamic Notch"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun readNextAlarm(): ScheduledAlarmInfo? {
        val info = runCatching { alarmManager?.nextAlarmClock }.getOrNull() ?: return null
        val triggerMs = info.triggerTime
        if (triggerMs <= 0L) return null
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        val formatted = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(triggerMs))
        return ScheduledAlarmInfo(
            triggerTimeMs = triggerMs,
            formattedTime = formatted,
            showIntent = info.showIntent,
        )
    }

    private fun buildVolumeSnapshot(activeKind: VolumeStreamKind): VolumeSnapshot {
        val map = VolumeStreamKind.entries.associateWith { kind ->
            val max = runCatching { audioManager.getStreamMaxVolume(kind.streamType) }
                .getOrDefault(15)
                .coerceAtLeast(1)
            val current = runCatching { audioManager.getStreamVolume(kind.streamType) }
                .getOrDefault(0)
                .coerceIn(0, max)
            StreamVolumeLevel(kind = kind, currentStep = current, maxStep = max)
        }
        val activeLevel = map[activeKind] ?: StreamVolumeLevel(activeKind, 8, 15)
        return VolumeSnapshot(
            activeStream = activeKind,
            levels = map,
            currentStep = activeLevel.currentStep,
            maxStep = activeLevel.maxStep,
        )
    }
}
