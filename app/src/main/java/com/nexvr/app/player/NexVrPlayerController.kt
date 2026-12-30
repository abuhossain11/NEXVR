package com.nexvr.app.player

import android.content.Context
import android.net.Uri
import android.view.Surface
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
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

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val volume: Float = 1.0f,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

class NexVrPlayerController(
    context: Context,
    private val scope: CoroutineScope,
    private val onVideoSizeChanged: (Int, Int) -> Unit,
    private val onProgressPersist: (Long, Long) -> Unit
) {
    private val appContext = context.applicationContext

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val exoPlayer: ExoPlayer
    private var progressJob: Job? = null
    private var attachedSurface: Surface? = null
    private var pendingSeekMs: Long = 0L
    private var hasAppliedInitialSeek = false

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _uiState.update { it.copy(isBuffering = true, isEnded = false) }
                }
                Player.STATE_READY -> {
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    if (!hasAppliedInitialSeek && pendingSeekMs > 2_000L && (dur == 0L || pendingSeekMs < dur - 2_000L)) {
                        exoPlayer.seekTo(pendingSeekMs)
                    }
                    hasAppliedInitialSeek = true
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            isEnded = false,
                            durationMs = dur,
                            errorMessage = null
                        )
                    }
                }
                Player.STATE_ENDED -> {
                    _uiState.update { it.copy(isBuffering = false, isEnded = true, isPlaying = false) }
                    onProgressPersist(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                }
                Player.STATE_IDLE -> {
                    _uiState.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _uiState.update {
                    it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
                }
                onVideoSizeChanged(videoSize.width, videoSize.height)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val friendly = when (error.errorCode) {
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FAILED ->
                    "Unsupported video codec or resolution for this device's hardware decoder."
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                    "Unable to access the video file. Permission may have expired — try importing it again."
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                    "Unsupported or corrupted media container format."
                else ->
                    "Playback error (${error.errorCodeName}): ${error.localizedMessage ?: "Unable to play media."}"
            }
            _uiState.update {
                it.copy(isBuffering = false, isPlaying = false, errorMessage = friendly)
            }
        }
    }

    init {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 45_000, 1_500, 3_000)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        exoPlayer = ExoPlayer.Builder(appContext)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer.addListener(listener)
        startProgressTicker()
    }

    fun attachSurface(surface: Surface) {
        attachedSurface = surface
        exoPlayer.setVideoSurface(surface)
    }

    fun loadMedia(uriString: String, startPositionMs: Long = 0L, initialVolume: Float = 1.0f) {
        pendingSeekMs = startPositionMs.coerceAtLeast(0L)
        hasAppliedInitialSeek = false
        exoPlayer.volume = initialVolume.coerceIn(0f, 1f)
        _uiState.update {
            it.copy(
                errorMessage = null,
                isBuffering = true,
                isEnded = false,
                volume = exoPlayer.volume
            )
        }
        val mediaItem = MediaItem.fromUri(Uri.parse(uriString))
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun togglePlayPause() {
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
            exoPlayer.playWhenReady = true
            exoPlayer.play()
            return
        }
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    fun pause() {
        exoPlayer.pause()
        persistCurrentProgress()
    }

    fun play() {
        exoPlayer.play()
    }

    fun seekTo(positionMs: Long) {
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        val target = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        exoPlayer.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(exoPlayer.currentPosition + deltaMs)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        exoPlayer.volume = clamped
        _uiState.update { it.copy(volume = clamped) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        exoPlayer.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun persistCurrentProgress() {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        if (pos > 0L || dur > 0L) {
            onProgressPersist(pos, dur)
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            var persistTick = 0
            while (isActive) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                val buf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                _uiState.update {
                    it.copy(
                        positionMs = pos,
                        durationMs = dur,
                        bufferedPositionMs = buf
                    )
                }
                if (exoPlayer.isPlaying) {
                    persistTick++
                    if (persistTick >= 10) { // Every ~4s
                        persistTick = 0
                        onProgressPersist(pos, dur)
                    }
                }
                delay(400L)
            }
        }
    }

    fun release() {
        persistCurrentProgress()
        progressJob?.cancel()
        exoPlayer.removeListener(listener)
        exoPlayer.clearVideoSurface()
        exoPlayer.release()
        attachedSurface = null
    }
}
