package com.example.system

import android.content.Context
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PrivacyIndicatorsState(
    val locationActive: Boolean = false,
    val cameraActive: Boolean = false,
    val micActive: Boolean = false,
) {
    val anyActive: Boolean
        get() = locationActive || cameraActive || micActive

    val activeCount: Int
        get() = (if (locationActive) 1 else 0) +
            (if (cameraActive) 1 else 0) +
            (if (micActive) 1 else 0)
}

class PrivacyTelemetryMonitor(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(PrivacyIndicatorsState())
    val state: StateFlow<PrivacyIndicatorsState> = _state.asStateFlow()

    private val unavailableCameraIds = mutableSetOf<String>()
    private var externalLocationActive = false
    private var appLocationActive = false
    private var appLocationClearJob: Job? = null
    private var started = false

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            unavailableCameraIds.add(cameraId)
            _state.update { it.copy(cameraActive = unavailableCameraIds.isNotEmpty()) }
        }

        override fun onCameraAvailable(cameraId: String) {
            unavailableCameraIds.remove(cameraId)
            _state.update { it.copy(cameraActive = unavailableCameraIds.isNotEmpty()) }
        }
    }

    private val micCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            _state.update { it.copy(micActive = !configs.isNullOrEmpty()) }
        }
    }

    fun start() {
        if (started) return
        started = true
        runCatching {
            cameraManager?.registerAvailabilityCallback(cameraCallback, mainHandler)
        }
        runCatching {
            audioManager?.registerAudioRecordingCallback(micCallback, mainHandler)
            val currentMic = audioManager?.activeRecordingConfigurations?.isNotEmpty() == true
            _state.update { it.copy(micActive = currentMic) }
        }
    }

    fun stop() {
        if (!started) return
        started = false
        appLocationClearJob?.cancel()
        runCatching { cameraManager?.unregisterAvailabilityCallback(cameraCallback) }
        runCatching { audioManager?.unregisterAudioRecordingCallback(micCallback) }
        unavailableCameraIds.clear()
    }

    fun setExternalLocationActive(active: Boolean) {
        externalLocationActive = active
        syncLocationState()
    }

    fun pulseAppLocationUsage(durationMs: Long = 2600L) {
        appLocationClearJob?.cancel()
        appLocationActive = true
        syncLocationState()
        appLocationClearJob = scope.launch {
            delay(durationMs)
            appLocationActive = false
            syncLocationState()
        }
    }

    private fun syncLocationState() {
        _state.update { it.copy(locationActive = externalLocationActive || appLocationActive) }
    }
}
