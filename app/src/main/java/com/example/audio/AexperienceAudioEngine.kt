package com.example.audio

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AudioTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val accentHex: Long,
    val uri: Uri? = null,
)

data class MusicState(
    val tracks: List<AudioTrackItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPreparing: Boolean = false,
    val artwork: Bitmap? = null,
) {
    val currentTrack: AudioTrackItem?
        get() = tracks.getOrNull(currentIndex)

    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

class AexperienceAudioEngine(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val _musicState = MutableStateFlow(MusicState())
    val musicState: StateFlow<MusicState> = _musicState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    fun togglePlayPause() {
        val state = _musicState.value
        if (state.tracks.isEmpty()) return
        val player = mediaPlayer
        if (player != null) {
            if (state.isPlaying) {
                runCatching { player.pause() }
                _musicState.update { it.copy(isPlaying = false) }
                stopProgressTicker()
            } else {
                runCatching { player.start() }
                _musicState.update { it.copy(isPlaying = true) }
                startProgressTicker()
            }
        } else {
            loadAndPlayTrack(state.currentIndex, autoPlay = true)
        }
    }

    fun nextTrack() {
        val state = _musicState.value
        if (state.tracks.isEmpty()) return
        val next = (state.currentIndex + 1) % state.tracks.size
        loadAndPlayTrack(next, autoPlay = true)
    }

    fun previousTrack() {
        val state = _musicState.value
        if (state.tracks.isEmpty()) return
        val prev = if (state.currentIndex - 1 < 0) state.tracks.lastIndex else state.currentIndex - 1
        loadAndPlayTrack(prev, autoPlay = true)
    }

    fun seekToFraction(fraction: Float) {
        val player = mediaPlayer ?: return
        val duration = _musicState.value.durationMs
        if (duration <= 0L) return
        val target = (duration * fraction.coerceIn(0f, 1f)).toInt()
        runCatching { player.seekTo(target) }
        _musicState.update { it.copy(positionMs = target.toLong()) }
    }

    fun loadExternalAudio(uri: Uri) {
        scope.launch {
            val metadata = withContext(Dispatchers.IO) {
                extractAudioMetadata(uri)
            }
            val newTrack = AudioTrackItem(
                id = "user_${uri.hashCode()}",
                title = metadata.first,
                artist = metadata.second,
                accentHex = 0xFFFFFFFF,
                uri = uri,
            )
            val updatedList = _musicState.value.tracks + newTrack
            val newIndex = updatedList.lastIndex
            _musicState.update { it.copy(tracks = updatedList, currentIndex = newIndex) }
            loadAndPlayTrack(newIndex, autoPlay = true)
        }
    }

    private fun extractAudioMetadata(uri: Uri): Pair<String, String> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Local Audio"
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?: "Device Library"
            title to artist
        } catch (_: Exception) {
            "Local Audio" to "Device Library"
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun loadAndPlayTrack(index: Int, autoPlay: Boolean) {
        val track = _musicState.value.tracks.getOrElse(index) { return }
        val fileUri = track.uri ?: return
        _musicState.update { it.copy(currentIndex = index, isPreparing = true, positionMs = 0L) }

        scope.launch {
            releasePlayer()
            val preparedPlayer = withContext(Dispatchers.IO) {
                try {
                    MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build(),
                        )
                        setDataSource(context, fileUri)
                        isLooping = false
                        prepare()
                    }
                } catch (_: Exception) {
                    null
                }
            }

            if (preparedPlayer == null) {
                _musicState.update { it.copy(isPreparing = false, isPlaying = false) }
                return@launch
            }

            preparedPlayer.setOnCompletionListener {
                if (_musicState.value.tracks.size > 1) {
                    nextTrack()
                } else {
                    _musicState.update { it.copy(isPlaying = false, positionMs = 0L) }
                    stopProgressTicker()
                }
            }

            mediaPlayer = preparedPlayer
            val dur = preparedPlayer.duration.toLong().coerceAtLeast(1000L)
            if (autoPlay) {
                runCatching { preparedPlayer.start() }
            }
            _musicState.update {
                it.copy(
                    isPreparing = false,
                    isPlaying = autoPlay,
                    durationMs = dur,
                    positionMs = 0L,
                )
            }
            if (autoPlay) {
                startProgressTicker()
            }
        }
    }

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && _musicState.value.isPlaying) {
                    val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                    _musicState.update { it.copy(positionMs = pos) }
                }
                delay(200L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releasePlayer() {
        stopProgressTicker()
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null
    }

    fun release() {
        releasePlayer()
    }
}
