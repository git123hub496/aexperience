package com.example.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import com.example.audio.AudioTrackItem
import com.example.audio.MusicState
import com.example.overlay.AexperienceNotificationListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Mirrors whatever music app is currently active on the phone (Spotify, YouTube Music, etc.)
 * through Android media sessions, and lets the notch control it.
 * Needs Notification Access to be granted to the app.
 */
class ExternalMediaMonitor(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent = ComponentName(context, AexperienceNotificationListener::class.java)

    private val _state = MutableStateFlow<MusicState?>(null)
    val state: StateFlow<MusicState?> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var started = false
    private var tickerJob: Job? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        pickSession(list.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = rebuild()
        override fun onPlaybackStateChanged(state: PlaybackState?) = rebuild()
        override fun onSessionDestroyed() {
            controller = null
            refresh()
        }
    }

    fun hasAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Safe to call any time (e.g. after the permission screen closes). */
    fun start() {
        if (!hasAccess()) {
            stop()
            return
        }
        if (!started) {
            started = runCatching {
                manager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            }.isSuccess
        }
        refresh()
    }

    fun stop() {
        if (started) {
            runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
            started = false
        }
        controller?.let { runCatching { it.unregisterCallback(controllerCallback) } }
        controller = null
        tickerJob?.cancel()
        _state.value = null
    }

    private fun refresh() {
        val sessions = runCatching { manager.getActiveSessions(listenerComponent) }.getOrDefault(emptyList())
        pickSession(sessions)
    }

    private fun pickSession(sessions: List<MediaController>) {
        val candidates = sessions.filter { it.packageName != context.packageName }
        val best = candidates.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: candidates.firstOrNull { it.metadata != null }
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.let { runCatching { it.unregisterCallback(controllerCallback) } }
            controller = best
            best?.let { runCatching { it.registerCallback(controllerCallback) } }
        }
        rebuild()
    }

    private fun rebuild() {
        val c = controller
        val meta = c?.metadata
        val pb = c?.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (c == null || (title.isNullOrBlank() && pb == null)) {
            tickerJob?.cancel()
            _state.value = null
            return
        }
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: appLabel(c.packageName)
        val duration = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val playing = pb?.state == PlaybackState.STATE_PLAYING || pb?.state == PlaybackState.STATE_BUFFERING

        _state.value = MusicState(
            tracks = listOf(
                AudioTrackItem(
                    id = c.packageName,
                    title = title?.takeIf { it.isNotBlank() } ?: appLabel(c.packageName),
                    artist = artist,
                    accentHex = 0xFFFFFFFF,
                ),
            ),
            currentIndex = 0,
            isPlaying = playing,
            positionMs = currentPosition(pb, duration),
            durationMs = duration,
            isPreparing = false,
            artwork = meta?.let {
                it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    ?: it.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            },
        )

        if (playing) startTicker() else tickerJob?.cancel()
    }

    private fun currentPosition(pb: PlaybackState?, duration: Long): Long {
        if (pb == null || pb.position < 0) return 0L
        var pos = pb.position
        if (pb.state == PlaybackState.STATE_PLAYING) {
            val elapsed = SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime
            pos += (elapsed * pb.playbackSpeed).toLong()
        }
        return if (duration > 0) pos.coerceIn(0L, duration) else pos.coerceAtLeast(0L)
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                delay(500L)
                val c = controller ?: break
                val current = _state.value ?: break
                if (!current.isPlaying) break
                _state.value = current.copy(positionMs = currentPosition(c.playbackState, current.durationMs))
            }
        }
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault("Music")

    // ---- controls ----

    fun togglePlayPause() {
        val c = controller ?: return
        if (_state.value?.isPlaying == true) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() { controller?.transportControls?.skipToNext() }

    fun previous() { controller?.transportControls?.skipToPrevious() }

    fun seekToFraction(fraction: Float) {
        val c = controller ?: return
        val duration = _state.value?.durationMs ?: return
        if (duration <= 0L) return
        c.transportControls.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
    }
}
