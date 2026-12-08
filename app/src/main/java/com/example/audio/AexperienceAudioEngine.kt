package com.example.audio

import android.content.Context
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.sin

data class AudioTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val accentHex: Long,
    val uri: Uri? = null,
    val baseFreqHz: Double = 220.0,
)

data class MusicState(
    val tracks: List<AudioTrackItem> = defaultTracks(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 18000L,
    val isPreparing: Boolean = false,
    val artwork: android.graphics.Bitmap? = null,
) {
    val currentTrack: AudioTrackItem
        get() = tracks.getOrElse(currentIndex) { tracks.first() }

    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

private fun defaultTracks(): List<AudioTrackItem> = listOf(
    AudioTrackItem(
        id = "ambient_horizon",
        title = "Glass Horizon",
        artist = "Aexperience Spatial",
        accentHex = 0xFF6AE2FF,
        baseFreqHz = 196.0,
    ),
    AudioTrackItem(
        id = "obsidian_pulse",
        title = "Obsidian Drift",
        artist = "Aexperience Spatial",
        accentHex = 0xFF4D8DFF,
        baseFreqHz = 220.0,
    ),
    AudioTrackItem(
        id = "velvet_echo",
        title = "Arctic Resonance",
        artist = "Aexperience Spatial",
        accentHex = 0xFF8B7BFF,
        baseFreqHz = 246.94,
    ),
)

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
        val next = (state.currentIndex + 1) % state.tracks.size
        loadAndPlayTrack(next, autoPlay = true)
    }

    fun previousTrack() {
        val state = _musicState.value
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
                accentHex = 0xFF4BE3A6,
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
        _musicState.update { it.copy(currentIndex = index, isPreparing = true, positionMs = 0L) }

        scope.launch {
            releasePlayer()
            val preparedPlayer = withContext(Dispatchers.IO) {
                try {
                    val fileUri = track.uri ?: Uri.fromFile(ensureAmbientWavFile(track))
                    MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build(),
                        )
                        setDataSource(context, fileUri)
                        isLooping = track.uri == null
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
                if (!preparedPlayer.isLooping) {
                    nextTrack()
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

    private fun ensureAmbientWavFile(track: AudioTrackItem): File {
        val outFile = File(context.cacheDir, "${track.id}.wav")
        if (outFile.exists() && outFile.length() > 1024L) {
            return outFile
        }
        val sampleRate = 22050
        val durationSec = 12
        val totalSamples = sampleRate * durationSec
        val pcmBytes = ByteArray(totalSamples * 2)
        val f1 = track.baseFreqHz
        val f2 = f1 * 1.25 // Major third
        val f3 = f1 * 1.50 // Perfect fifth

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate.toDouble()
            // Slow breathing envelope for seamless ambient chord
            val envelope = 0.55 + 0.35 * sin(2.0 * PI * 0.25 * t)
            val fade = when {
                i < sampleRate / 2 -> i.toDouble() / (sampleRate / 2.0)
                i > totalSamples - sampleRate / 2 -> (totalSamples - i).toDouble() / (sampleRate / 2.0)
                else -> 1.0
            }
            val wave = (
                0.50 * sin(2.0 * PI * f1 * t) +
                    0.30 * sin(2.0 * PI * f2 * t) +
                    0.20 * sin(2.0 * PI * f3 * t)
                ) * envelope * fade
            val sampleInt = (wave * 11000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcmBytes[i * 2] = (sampleInt and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((sampleInt shr 8) and 0xFF).toByte()
        }

        val header = buildWavHeader(pcmBytes.size, sampleRate, 1, 16)
        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
        return outFile
    }

    private fun buildWavHeader(
        pcmDataSize: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val totalDataLen = pcmDataSize + 36
        val stream = ByteArrayOutputStream(44)
        fun writeIntLE(v: Int) {
            stream.write(v and 0xFF)
            stream.write((v shr 8) and 0xFF)
            stream.write((v shr 16) and 0xFF)
            stream.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            stream.write(v and 0xFF)
            stream.write((v shr 8) and 0xFF)
        }
        stream.write("RIFF".toByteArray())
        writeIntLE(totalDataLen)
        stream.write("WAVE".toByteArray())
        stream.write("fmt ".toByteArray())
        writeIntLE(16)
        writeShortLE(1)
        writeShortLE(channels)
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(channels * bitsPerSample / 8)
        writeShortLE(bitsPerSample)
        stream.write("data".toByteArray())
        writeIntLE(pcmDataSize)
        return stream.toByteArray()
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
