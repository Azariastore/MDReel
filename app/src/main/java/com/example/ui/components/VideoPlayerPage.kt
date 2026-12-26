package com.example.ui.components

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.LocalVideoItem
import com.example.ui.theme.FeedCanvasBlack
import com.example.ui.theme.FeedInkPrimary
import com.example.ui.theme.FeedInkSecondary
import com.example.ui.theme.FeedLikedRed
import com.example.ui.theme.FeedPillBg
import com.example.ui.theme.FeedPillBorder
import com.example.ui.theme.FeedScrimDark
import com.example.ui.util.formatDuration
import com.example.ui.util.formatFileSize
import com.example.ui.util.formatSpeed
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerPage(
    video: LocalVideoItem,
    isActive: Boolean,
    initialPositionMs: Long,
    resetToken: Int,
    isMuted: Boolean,
    isLooping: Boolean,
    playbackSpeed: Float,
    autoScrollEnabled: Boolean,
    keepScreenOnEnabled: Boolean,
    onPositionUpdate: (Long) -> Unit,
    onVideoEnded: () -> Unit,
    onLikeClick: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onMuteClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onMoreClick: () -> Unit,
    onFolderBadgeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var userPaused by remember(video.uriString) { mutableStateOf(false) }
    var currentPositionMs by remember(video.uriString) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
    var totalDurationMs by remember(video.uriString) { mutableLongStateOf(video.durationMs) }
    var isScrubbing by remember(video.uriString) { mutableStateOf(false) }
    var scrubFraction by remember(video.uriString) { mutableFloatStateOf(0f) }

    var showHeartBurst by remember { mutableStateOf(false) }
    var heartTapOffset by remember { mutableStateOf(Offset.Zero) }
    var playbackError by remember(video.uriString) { mutableStateOf(false) }

    val exoPlayer = remember(video.uriString) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.uri))
            repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            volume = if (isMuted) 0f else 1f
            setPlaybackSpeed(playbackSpeed)
            if (initialPositionMs > 0L) {
                seekTo(initialPositionMs)
            }
            prepare()
        }
    }

    val isActiveLatest by rememberUpdatedState(isActive)
    var wasActive by remember(video.uriString) { mutableStateOf(isActive) }
    var lastResetToken by remember(video.uriString) { mutableIntStateOf(resetToken) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY && exoPlayer.duration > 0L) {
                    totalDurationMs = exoPlayer.duration
                } else if (state == Player.STATE_ENDED && !isLooping && autoScrollEnabled && isActiveLatest) {
                    onVideoEnded()
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playbackError = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val finalPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (isActiveLatest && finalPos > 0L) {
                onPositionUpdate(finalPos)
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isActive, userPaused) {
        if (isActive) {
            wasActive = true
            exoPlayer.playWhenReady = !userPaused
        } else {
            exoPlayer.playWhenReady = false
            userPaused = false
            // Reset video back to 0:00 when user scrolls away inside Home
            if (wasActive) {
                wasActive = false
                exoPlayer.seekTo(0L)
                currentPositionMs = 0L
                onPositionUpdate(0L)
            }
        }
    }

    // Reset current video back to 0:00 if folder/sort/duration filter changed while staying on the same URI
    LaunchedEffect(resetToken) {
        if (resetToken != lastResetToken) {
            lastResetToken = resetToken
            exoPlayer.seekTo(0L)
            currentPositionMs = 0L
            onPositionUpdate(0L)
        }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isLooping) {
        exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    DisposableEffect(lifecycleOwner, exoPlayer, isActive, userPaused) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> if (isActive && !userPaused) exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(exoPlayer, isActive, isScrubbing) {
        while (isActive) {
            if (!isScrubbing) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                currentPositionMs = pos
                onPositionUpdate(pos)
                if (exoPlayer.duration > 0L) totalDurationMs = exoPlayer.duration
            }
            delay(180L)
        }
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650L)
            showHeartBurst = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FeedCanvasBlack)
            .pointerInput(video.uriString) {
                detectTapGestures(
                    onTap = {
                        userPaused = !userPaused
                    },
                    onDoubleTap = { offset ->
                        heartTapOffset = offset
                        showHeartBurst = true
                        onDoubleTapLike()
                    }
                )
            }
    ) {
        // Video surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    player = exoPlayer
                    keepScreenOn = keepScreenOnEnabled && isActive && !userPaused
                }
            },
            update = { view ->
                if (view.player != exoPlayer) view.player = exoPlayer
                view.keepScreenOn = keepScreenOnEnabled && isActive && !userPaused
            },
            onRelease = { view ->
                view.keepScreenOn = false
            },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle monochrome top & bottom scrims for guaranteed contrast
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(FeedScrimDark, Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, FeedScrimDark.copy(alpha = 0.85f))
                    )
                )
        )

        // Playback error message
        if (playbackError) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(FeedPillBg)
                    .border(0.5.dp, FeedPillBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Format video tidak didukung atau file dipindahkan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FeedInkPrimary
                )
            }
        }

        // Centered pause indicator
        AnimatedVisibility(
            visible = userPaused && !playbackError,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(FeedPillBg)
                    .border(1.dp, FeedPillBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Lanjutkan pemutaran",
                    tint = FeedInkPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        // Double-tap heart burst animation
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn(
                initialScale = 0.35f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeIn(),
            exit = scaleOut(targetScale = 1.35f) + fadeOut(),
            modifier = Modifier.offset {
                IntOffset(
                    x = (heartTapOffset.x - 120f).roundToInt().coerceAtLeast(0),
                    y = (heartTapOffset.y - 120f).roundToInt().coerceAtLeast(0)
                )
            }
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = FeedLikedRed,
                modifier = Modifier.size(92.dp)
            )
        }

        // Right-side TikTok-style borderless outline action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val likeScale by animateFloatAsState(
                targetValue = if (video.isLiked) 1.18f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "like_scale"
            )
            FeedRailAction(
                icon = if (video.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                label = if (video.isLiked) "Disukai" else "Suka",
                iconTint = if (video.isLiked) FeedLikedRed else FeedInkPrimary,
                highlighted = video.isLiked,
                iconModifier = Modifier.scale(likeScale),
                testTag = "video_like_button",
                onClick = onLikeClick
            )
            FeedRailAction(
                icon = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                label = if (isMuted) "Bisu" else "Suara",
                iconTint = FeedInkPrimary,
                highlighted = isMuted,
                testTag = "video_mute_button",
                onClick = onMuteClick
            )
            FeedRailAction(
                icon = Icons.Outlined.Share,
                label = "Bagikan",
                iconTint = FeedInkPrimary,
                highlighted = video.isFavorite,
                testTag = "video_share_button",
                onClick = onShareClick
            )
            FeedRailAction(
                icon = Icons.Outlined.Delete,
                label = "Hapus",
                iconTint = FeedInkPrimary,
                highlighted = false,
                testTag = "video_delete_button",
                onClick = onDeleteClick
            )
            FeedRailAction(
                icon = Icons.Filled.MoreVert,
                label = "Lainnya",
                iconTint = FeedInkPrimary,
                highlighted = false,
                testTag = "video_more_button",
                onClick = onMoreClick
            )
        }

        // Bottom-left metadata & filename info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 86.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(FeedPillBg)
                        .border(0.5.dp, FeedPillBorder, RoundedCornerShape(50))
                        .clickable(onClick = onFolderBadgeClick)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = FeedInkPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = video.folderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = FeedInkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (playbackSpeed != 1.0f) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(FeedInkPrimary)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = formatSpeed(playbackSpeed),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = FeedCanvasBlack
                        )
                    }
                }

                if (video.isFavorite) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(FeedPillBg)
                            .border(0.5.dp, FeedPillBorder, RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = null,
                                tint = FeedInkPrimary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = video.collectionName,
                                style = MaterialTheme.typography.labelSmall,
                                color = FeedInkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Text(
                text = video.displayTitle,
                style = MaterialTheme.typography.titleMedium,
                color = FeedInkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${formatDuration(totalDurationMs)}  •  ${formatFileSize(video.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = FeedInkSecondary
            )
        }

        // Floating scrub timestamp indicator
        AnimatedVisibility(
            visible = isScrubbing && totalDurationMs > 0L,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 104.dp)
        ) {
            val previewMs = (scrubFraction * totalDurationMs).toLong()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(FeedPillBg)
                    .border(0.5.dp, FeedPillBorder, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${formatDuration(previewMs)} / ${formatDuration(totalDurationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = FeedInkPrimary
                )
            }
        }

        // Interactive thin bottom scrubber bar
        val progress = if (isScrubbing) {
            scrubFraction
        } else if (totalDurationMs > 0L) {
            (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        Slider(
            value = progress,
            onValueChange = { fraction ->
                isScrubbing = true
                scrubFraction = fraction
            },
            onValueChangeFinished = {
                if (totalDurationMs > 0L) {
                    val targetMs = (scrubFraction * totalDurationMs).toLong()
                    exoPlayer.seekTo(targetMs)
                    currentPositionMs = targetMs
                    onPositionUpdate(targetMs)
                }
                isScrubbing = false
            },
            colors = SliderDefaults.colors(
                thumbColor = FeedInkPrimary,
                activeTrackColor = FeedInkPrimary,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .height(28.dp)
                .testTag("video_seek_slider")
        )
    }
}

@Composable
private fun FeedRailAction(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit,
    iconModifier: Modifier = Modifier
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Pure outline/shape icon with soft subtle shadow for readability over any video
        Box(
            modifier = Modifier.size(34.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.45f),
                modifier = iconModifier
                    .offset(x = 1.dp, y = 1.5.dp)
                    .size(30.dp)
            )
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = iconModifier.size(30.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (highlighted) FeedInkPrimary else FeedInkSecondary
        )
    }
}

