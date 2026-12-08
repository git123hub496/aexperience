package com.example.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BatterySnapshot(
    val levelPercent: Int = 85,
    val isCharging: Boolean = false,
)

data class VolumeSnapshot(
    val currentStep: Int = 8,
    val maxStep: Int = 15,
) {
    val fraction: Float
        get() = if (maxStep > 0) (currentStep.toFloat() / maxStep.toFloat()).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)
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
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _volume = MutableStateFlow(readVolumeSnapshot(AudioManager.STREAM_MUSIC))
    val volume: StateFlow<VolumeSnapshot> = _volume.asStateFlow()

    private val _volumeEvents = MutableSharedFlow<SystemVolumeChangeEvent>(extraBufferCapacity = 16)
    val volumeEvents: SharedFlow<SystemVolumeChangeEvent> = _volumeEvents.asSharedFlow()

    private val _powerWakeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val powerWakeEvents: SharedFlow<Unit> = _powerWakeEvents.asSharedFlow()

    private val _battery = MutableStateFlow(BatterySnapshot())
    val battery: StateFlow<BatterySnapshot> = _battery.asStateFlow()

    private var registered = false

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_VOLUME_CHANGED -> {
                    val streamType = intent.getIntExtra(
                        EXTRA_VOLUME_STREAM_TYPE,
                        AudioManager.STREAM_MUSIC,
                    )
                    val watchedStream = streamType == AudioManager.STREAM_MUSIC ||
                        streamType == AudioManager.STREAM_RING ||
                        streamType == AudioManager.STREAM_NOTIFICATION ||
                        streamType == AudioManager.STREAM_VOICE_CALL ||
                        streamType == AudioManager.STREAM_ALARM
                    if (!watchedStream) return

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
                    val snapshot = VolumeSnapshot(currentStep = current, maxStep = max)
                    _volume.value = snapshot
                    _volumeEvents.tryEmit(SystemVolumeChangeEvent(snapshot = snapshot, isUp = isUp))
                }
                Intent.ACTION_SCREEN_ON -> {
                    _powerWakeEvents.tryEmit(Unit)
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 85
                    _battery.update { it.copy(levelPercent = pct.coerceIn(0, 100), isCharging = charging) }
                }
            }
        }
    }

    init {
        ensureNotificationChannel()
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_VOLUME_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            systemReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        _volume.value = readVolumeSnapshot(AudioManager.STREAM_MUSIC)
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(systemReceiver) }
        registered = false
    }

    fun adjustMediaVolume(deltaSteps: Int): VolumeSnapshot {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (current + deltaSteps).coerceIn(0, max)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
        val snapshot = VolumeSnapshot(currentStep = target, maxStep = max)
        _volume.value = snapshot
        return snapshot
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

    private fun readVolumeSnapshot(streamType: Int): VolumeSnapshot {
        val current = runCatching { audioManager.getStreamVolume(streamType) }.getOrDefault(8)
        val max = runCatching { audioManager.getStreamMaxVolume(streamType) }.getOrDefault(15)
            .coerceAtLeast(1)
        return VolumeSnapshot(currentStep = current, maxStep = max)
    }
}
