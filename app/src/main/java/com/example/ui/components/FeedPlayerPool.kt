package com.example.ui.components

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.mutableStateMapOf
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.LocalVideoItem

data class SlotVisualState(
    val firstFrameRendered: Boolean = false,
    val decodedAspectRatio: Float? = null,
    val durationMs: Long = 0L,
    val playbackError: Boolean = false
)

/**
 * Bounded ExoPlayer pool keeping at most 3 players alive (active + 1 above + 1 below).
 * Outer radius videos rely on lightweight Coil thumbnail preloading so hardware MediaCodec
 * decoders are never exhausted on heavy 1080p/4K/HEVC clips.
 */
@OptIn(UnstableApi::class)
class FeedPlayerPool(
    private val context: Context,
    private val onActiveVideoEnded: () -> Unit
) {
    private val players = linkedMapOf<String, ExoPlayer>()
    private val listeners = mutableMapOf<String, Player.Listener>()

    /** Observable visual state per URI so Compose crossfades smoothly only once frame & size are ready. */
    val slotStates = mutableStateMapOf<String, SlotVisualState>()

    private var activeUri: String? = null
    private var decoderFallbackToSingle: Boolean = false

    fun getPlayer(uriString: String): ExoPlayer? = players[uriString]

    fun getActivePlayer(): ExoPlayer? = activeUri?.let { players[it] }

    fun getState(uriString: String): SlotVisualState = slotStates[uriString] ?: SlotVisualState()

    fun updateWindow(
        activeVideo: LocalVideoItem,
        neighbors: List<LocalVideoItem>,
        resumePositionMs: Long,
        userPaused: Boolean,
        isMuted: Boolean,
        isLooping: Boolean,
        playbackSpeed: Float,
        onResetVideoPosition: (String) -> Unit
    ) {
        val previousActiveUri = activeUri
        val targetNeighbors = if (decoderFallbackToSingle) emptyList() else neighbors.take(2)
        val desiredUris = buildSet {
            add(activeVideo.uriString)
            targetNeighbors.forEach { add(it.uriString) }
        }

        // Evict players outside radius 1
        val toEvict = players.keys.filter { it !in desiredUris }
        for (uri in toEvict) {
            releaseSlot(uri)
        }

        // Reset previous active video back to 0:00 when user scrolled away
        if (previousActiveUri != null && previousActiveUri != activeVideo.uriString) {
            onResetVideoPosition(previousActiveUri)
            players[previousActiveUri]?.let { prevPlayer ->
                prevPlayer.volume = 0f
                prevPlayer.playWhenReady = false
                runCatching { prevPlayer.seekTo(0L) }
            }
        }

        activeUri = activeVideo.uriString

        // Ensure active player exists and plays immediately
        val activePlayer = getOrCreateSlot(
            video = activeVideo,
            isActiveSlot = true,
            initialSeekMs = resumePositionMs,
            isMuted = isMuted,
            isLooping = isLooping,
            playbackSpeed = playbackSpeed
        )
        if (activePlayer != null) {
            activePlayer.volume = if (isMuted) 0f else 1f
            activePlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            activePlayer.setPlaybackSpeed(playbackSpeed)
            activePlayer.playWhenReady = !userPaused
        }

        // Pre-prepare radius-1 neighbors paused at 0:00 (muted) for instant glitch-free scrolling
        if (!decoderFallbackToSingle) {
            for (neighbor in targetNeighbors) {
                if (neighbor.uriString == activeVideo.uriString) continue
                val neighborPlayer = getOrCreateSlot(
                    video = neighbor,
                    isActiveSlot = false,
                    initialSeekMs = 0L,
                    isMuted = true,
                    isLooping = isLooping,
                    playbackSpeed = playbackSpeed
                )
                neighborPlayer?.apply {
                    volume = 0f
                    repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    setPlaybackSpeed(playbackSpeed)
                    playWhenReady = false
                }
            }
        }
    }

    fun syncActiveControls(
        userPaused: Boolean,
        isMuted: Boolean,
        isLooping: Boolean,
        playbackSpeed: Float
    ) {
        val active = getActivePlayer() ?: return
        active.volume = if (isMuted) 0f else 1f
        active.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        active.setPlaybackSpeed(playbackSpeed)
        active.playWhenReady = !userPaused

        // Keep neighbors ready with same loop & speed
        players.forEach { (uri, player) ->
            if (uri != activeUri) {
                player.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                player.setPlaybackSpeed(playbackSpeed)
            }
        }
    }

    fun pauseActive() {
        getActivePlayer()?.pause()
    }

    fun resumeActiveIfAllowed(userPaused: Boolean) {
        if (!userPaused) {
            getActivePlayer()?.play()
        }
    }

    fun seekActiveTo(targetMs: Long) {
        getActivePlayer()?.seekTo(targetMs.coerceAtLeast(0L))
    }

    fun getActivePositionMs(): Long {
        val active = getActivePlayer() ?: return 0L
        return runCatching { active.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
    }

    fun getActiveDurationMs(): Long {
        val active = getActivePlayer() ?: return 0L
        return runCatching { active.duration.coerceAtLeast(0L) }.getOrDefault(0L)
    }

    fun getActiveUri(): String? = activeUri

    fun releaseAll(onSaveActivePosition: (String, Long) -> Unit) {
        val currentUri = activeUri
        if (currentUri != null) {
            val pos = getActivePositionMs()
            if (pos > 0L) {
                onSaveActivePosition(currentUri, pos)
            }
        }
        val allUris = players.keys.toList()
        for (uri in allUris) {
            releaseSlot(uri)
        }
        activeUri = null
    }

    private fun getOrCreateSlot(
        video: LocalVideoItem,
        isActiveSlot: Boolean,
        initialSeekMs: Long,
        isMuted: Boolean,
        isLooping: Boolean,
        playbackSpeed: Float
    ): ExoPlayer? {
        players[video.uriString]?.let { existing ->
            // If resuming an existing paused slot with a specific non-zero position (e.g. from search/account)
            if (isActiveSlot && initialSeekMs > 0L && existing.currentPosition < 500L) {
                runCatching { existing.seekTo(initialSeekMs) }
            }
            return existing
        }

        val created = try {
            val renderersFactory = DefaultRenderersFactory(context)
                .setEnableDecoderFallback(true)
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ if (isActiveSlot) 1_500 else 1_000,
                    /* maxBufferMs = */ if (isActiveSlot) 4_000 else 2_500,
                    /* bufferForPlaybackMs = */ 400,
                    /* bufferForPlaybackAfterRebufferMs = */ 800
                )
                .setBackBuffer(0, false)
                .build()
            ExoPlayer.Builder(context, renderersFactory)
                .setLoadControl(loadControl)
                .build()
        } catch (_: Throwable) {
            // Device exhausted decoders/memory while allocating a neighbor slot — fall back to single player
            if (!isActiveSlot) {
                decoderFallbackToSingle = true
            }
            return null
        }

        val initialAspect = if (video.width > 0 && video.height > 0) {
            video.width.toFloat() / video.height.toFloat()
        } else null

        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                val cur = slotStates[video.uriString] ?: SlotVisualState()
                slotStates[video.uriString] = cur.copy(firstFrameRendered = true, playbackError = false)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) /
                        videoSize.height.toFloat()
                    if (ratio.isFinite() && ratio > 0f) {
                        val cur = slotStates[video.uriString] ?: SlotVisualState()
                        slotStates[video.uriString] = cur.copy(decodedAspectRatio = ratio)
                    }
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY && created.duration > 0L) {
                    val cur = slotStates[video.uriString] ?: SlotVisualState()
                    slotStates[video.uriString] = cur.copy(durationMs = created.duration)
                } else if (state == Player.STATE_ENDED && video.uriString == activeUri) {
                    onActiveVideoEnded()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val cur = slotStates[video.uriString] ?: SlotVisualState()
                if (error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED
                ) {
                    if (!decoderFallbackToSingle && video.uriString != activeUri) {
                        // Gracefully release neighbor slot instead of letting decoders pile up
                        decoderFallbackToSingle = true
                        releaseSlot(video.uriString)
                        return
                    }
                }
                slotStates[video.uriString] = cur.copy(playbackError = true, firstFrameRendered = false)
            }
        }

        created.addListener(listener)
        created.setMediaItem(MediaItem.fromUri(video.uri))
        created.volume = if (isMuted || !isActiveSlot) 0f else 1f
        created.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        created.setPlaybackSpeed(playbackSpeed)
        created.playWhenReady = isActiveSlot
        if (initialSeekMs > 0L) {
            created.seekTo(initialSeekMs)
        }
        created.prepare()

        players[video.uriString] = created
        listeners[video.uriString] = listener
        slotStates[video.uriString] = SlotVisualState(
            firstFrameRendered = false,
            decodedAspectRatio = initialAspect,
            durationMs = video.durationMs,
            playbackError = false
        )
        return created
    }

    private fun releaseSlot(uriString: String) {
        val player = players.remove(uriString)
        val listener = listeners.remove(uriString)
        if (player != null) {
            if (listener != null) {
                runCatching { player.removeListener(listener) }
            }
            runCatching { player.release() }
        }
        slotStates.remove(uriString)
    }
}
