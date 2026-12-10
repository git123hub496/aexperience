package com.example.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.viewmodel.GeminiNotchState
import com.example.viewmodel.GeminiPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Tracks whether Android's built-in Google Gemini / Assistant overlay is currently
 * active, listening, or responding so the notch can pulse around the camera without
 * embedding a separate built-in assistant.
 */
class GeminiMonitor(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(GeminiNotchState())
    val state: StateFlow<GeminiNotchState> = _state.asStateFlow()

    private var windowVisible = false
    private var windowHintPhase: GeminiPhase? = null
    private var micActive = false
    private var assistantAudioPlaying = false
    private var staleClearJob: Job? = null
    private var started = false

    private val playbackCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                val active = configs.orEmpty().any { cfg ->
                    cfg.audioAttributes.usage == AudioAttributes.USAGE_ASSISTANT
                }
                assistantAudioPlaying = active
                recompute()
            }
        }
    } else {
        null
    }

    fun start() {
        if (started) return
        started = true
        val callback = playbackCallback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && callback != null) {
            runCatching {
                audioManager?.registerAudioPlaybackCallback(callback, mainHandler)
            }
        }
    }

    fun stop() {
        if (!started) return
        started = false
        staleClearJob?.cancel()
        val callback = playbackCallback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && callback != null) {
            runCatching {
                audioManager?.unregisterAudioPlaybackCallback(callback)
            }
        }
    }

    fun updateMicActive(active: Boolean) {
        micActive = active
        recompute()
    }

    fun updateAssistantWindow(visible: Boolean, hintPhase: GeminiPhase? = null) {
        windowVisible = visible
        windowHintPhase = if (visible) hintPhase else null
        staleClearJob?.cancel()
        if (visible && hintPhase != null) {
            staleClearJob = scope.launch {
                delay(10_000L)
                if (!micActive && !assistantAudioPlaying) {
                    windowHintPhase = null
                    recompute()
                }
            }
        }
        recompute()
    }

    private fun recompute() {
        val next = when {
            assistantAudioPlaying -> GeminiNotchState(GeminiPhase.RESPONDING, "Gemini")
            micActive && windowVisible -> GeminiNotchState(GeminiPhase.LISTENING, "Listening")
            windowVisible && windowHintPhase == GeminiPhase.LISTENING ->
                GeminiNotchState(GeminiPhase.LISTENING, "Listening")
            windowVisible && windowHintPhase == GeminiPhase.RESPONDING ->
                GeminiNotchState(GeminiPhase.RESPONDING, "Gemini")
            else -> GeminiNotchState(GeminiPhase.IDLE, "")
        }
        if (_state.value != next) {
            _state.value = next
        }
    }
}
