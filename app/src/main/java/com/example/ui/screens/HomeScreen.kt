package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.example.data.model.DurationFilter
import com.example.data.model.DurationPreset
import com.example.data.model.LinkedFolder
import com.example.data.model.LocalVideoItem
import com.example.data.model.SortOrder
import com.example.ui.components.CollectionPickerDialog
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.FeedPlayerPool
import com.example.ui.components.FolderFilterSheet
import com.example.ui.components.FolderPickerSheet
import com.example.ui.components.MoreOptionsSheet
import com.example.ui.components.SearchAndSortSheet
import com.example.ui.components.ShareActionSheet
import com.example.ui.components.VideoDetailSheet
import com.example.ui.components.VideoPlayerPage
import com.example.ui.theme.FeedCanvasBlack
import com.example.ui.theme.FeedInkPrimary
import com.example.ui.theme.FeedInkSecondary
import com.example.ui.theme.FeedPillBg
import com.example.ui.theme.FeedPillBorder
import com.example.ui.viewmodel.MonoReelUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun HomeScreen(
    uiState: MonoReelUiState,
    onSelectFolder: (String?) -> Unit,
    onRequestMediaPermission: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onAddFolderClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onActiveVideoChanged: (String, Int) -> Unit,
    onSaveVideoPosition: (String, Long) -> Unit,
    getSavedVideoPosition: (String) -> Long,
    onJumpConsumed: () -> Unit,
    onLikeToggle: (LocalVideoItem, Boolean) -> Unit,
    onFavoriteToggle: (LocalVideoItem, String?) -> Unit,
    onMuteToggle: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onShareVideo: (LocalVideoItem, String?) -> Unit,
    onCopyFileName: (LocalVideoItem) -> Unit,
    onCopyLocation: (LocalVideoItem) -> Unit,
    onCaptureFrame: (LocalVideoItem, Long) -> Unit,
    onLoadDetail: (LocalVideoItem) -> Unit,
    onClearDetail: () -> Unit,
    onCopyToFolder: (LocalVideoItem, LinkedFolder) -> Unit,
    onMoveToFolder: (LocalVideoItem, LinkedFolder) -> Unit,
    onPickNewDestinationFolder: (LocalVideoItem, Boolean) -> Unit,
    onDeleteVideo: (LocalVideoItem) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onClearDurationFilter: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVideoFromSearch: (LocalVideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val hasSourceAccess = uiState.hasMediaPermission || uiState.linkedFolders.isNotEmpty()
    val hasVideos = uiState.feedVideos.isNotEmpty()

    var showFolderFilterSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var shareTarget by remember { mutableStateOf<LocalVideoItem?>(null) }
    var moreTarget by remember { mutableStateOf<LocalVideoItem?>(null) }
    var showDetailSheet by remember { mutableStateOf(false) }
    var copyTarget by remember { mutableStateOf<LocalVideoItem?>(null) }
    var moveTarget by remember { mutableStateOf<LocalVideoItem?>(null) }
    var deleteTarget by remember { mutableStateOf<LocalVideoItem?>(null) }
    var collectionTarget by remember { mutableStateOf<LocalVideoItem?>(null) }
    var activePositionMs by remember { mutableLongStateOf(0L) }

    // Keep sheet video objects synchronized with latest liked/favorite state
    val latestShareVideo = shareTarget?.let { target ->
        uiState.allVideos.find { it.uriString == target.uriString } ?: target
    }
    val latestMoreVideo = moreTarget?.let { target ->
        uiState.allVideos.find { it.uriString == target.uriString } ?: target
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasVideos) FeedCanvasBlack else MaterialTheme.colorScheme.background)
    ) {
        when {
            !hasSourceAccess -> {
                EmptyNoFoldersView(
                    onRequestPermission = onRequestMediaPermission,
                    onAddFolderClick = onAddFolderClick,
                    modifier = Modifier.fillMaxSize()
                )
            }

            uiState.isScanning && uiState.allVideos.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Memindai folder video lokal...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            !hasVideos -> {
                EmptyFilteredVideosView(
                    selectedFolderName = uiState.selectedFolderName,
                    durationFilter = uiState.settings.durationFilter,
                    onResetFolder = { onSelectFolder(null) },
                    onClearDurationFilter = onClearDurationFilter,
                    onAddFolderClick = onAddFolderClick,
                    onRefreshClick = onRefreshClick,
                    modifier = Modifier.fillMaxSize()
                )
            }

            else -> {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current

                val restoredInitialPage = remember(uiState.feedVideos.size, uiState.selectedFolderName) {
                    val targetUri = uiState.pendingJumpVideoUri ?: uiState.lastPlayedVideoUri
                    val byUri = if (targetUri != null) {
                        uiState.feedVideos.indexOfFirst { it.uriString == targetUri }
                    } else -1
                    when {
                        byUri >= 0 -> byUri
                        uiState.lastPlayedIndex in uiState.feedVideos.indices -> uiState.lastPlayedIndex
                        else -> 0
                    }
                }
                val pagerState = rememberPagerState(
                    initialPage = restoredInitialPage,
                    pageCount = { uiState.feedVideos.size }
                )

                val activePageIndex = pagerState.settledPage.coerceIn(0, uiState.feedVideos.lastIndex)
                val currentVideo = uiState.feedVideos.getOrNull(activePageIndex)
                val currentVideoUri = currentVideo?.uriString
                val currentVideoUriLatest by rememberUpdatedState(currentVideoUri)
                val isLoopingLatest by rememberUpdatedState(uiState.isLooping)
                val autoScrollLatest by rememberUpdatedState(uiState.settings.autoScroll)
                val currentPageLatest by rememberUpdatedState(activePageIndex)
                val feedSizeLatest by rememberUpdatedState(uiState.feedVideos.size)

                var userPaused by remember { mutableStateOf(false) }

                // Bounded 3-slot ExoPlayer pool (active + 1 above + 1 below) with automatic decoder fallback
                val playerPool = remember(context) {
                    FeedPlayerPool(
                        context = context,
                        onActiveVideoEnded = {
                            if (!isLoopingLatest && autoScrollLatest) {
                                currentVideoUriLatest?.let { onSaveVideoPosition(it, 0L) }
                                val nextPage = currentPageLatest + 1
                                if (nextPage < feedSizeLatest) {
                                    scope.launch {
                                        pagerState.animateScrollToPage(nextPage)
                                    }
                                }
                            }
                        }
                    )
                }

                DisposableEffect(playerPool) {
                    onDispose {
                        // Persist exact timestamp of active video when leaving Home (e.g. to Account)
                        playerPool.releaseAll(onSaveVideoPosition)
                    }
                }

                // Maintain radius-1 ExoPlayer slots and reset previous scrolled-away video to 0:00
                LaunchedEffect(activePageIndex, uiState.feedVideos) {
                    val active = uiState.feedVideos.getOrNull(activePageIndex) ?: return@LaunchedEffect
                    val neighbors = buildList {
                        uiState.feedVideos.getOrNull(activePageIndex - 1)?.let(::add)
                        uiState.feedVideos.getOrNull(activePageIndex + 1)?.let(::add)
                    }
                    val resumeMs = getSavedVideoPosition(active.uriString).coerceAtLeast(0L)
                    userPaused = false
                    activePositionMs = resumeMs
                    playerPool.updateWindow(
                        activeVideo = active,
                        neighbors = neighbors,
                        resumePositionMs = resumeMs,
                        userPaused = false,
                        isMuted = uiState.isMuted,
                        isLooping = uiState.isLooping,
                        playbackSpeed = uiState.playbackSpeed,
                        onResetVideoPosition = { prevUri -> onSaveVideoPosition(prevUri, 0L) }
                    )

                    // Lightweight thumbnail prefetch for outer radius 2-3 (zero hardware decoder usage)
                    val imageLoader = context.imageLoader
                    for (offset in listOf(-3, -2, -1, 1, 2, 3)) {
                        val target = uiState.feedVideos.getOrNull(activePageIndex + offset) ?: continue
                        val req = ImageRequest.Builder(context)
                            .data(target.uri)
                            .videoFrameMillis(0L)
                            .size(1080)
                            .build()
                        imageLoader.enqueue(req)
                    }
                }

                // Keep active player & prepared neighbors synchronized with audio/loop/speed/playState
                LaunchedEffect(userPaused, uiState.isMuted, uiState.isLooping, uiState.playbackSpeed) {
                    playerPool.syncActiveControls(
                        userPaused = userPaused,
                        isMuted = uiState.isMuted,
                        isLooping = uiState.isLooping,
                        playbackSpeed = uiState.playbackSpeed
                    )
                }

                // Pause/resume gracefully with app lifecycle
                DisposableEffect(lifecycleOwner, playerPool) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> playerPool.pauseActive()
                            Lifecycle.Event.ON_RESUME -> playerPool.resumeActiveIfAllowed(userPaused)
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Track playback position periodically for scrub bar and Account resume
                LaunchedEffect(playerPool, currentVideoUri) {
                    while (currentVideoUri != null) {
                        if (playerPool.getActiveUri() == currentVideoUri) {
                            val pos = playerPool.getActivePositionMs()
                            activePositionMs = pos
                            onSaveVideoPosition(currentVideoUri, pos)
                        }
                        delay(200L)
                    }
                }

                // Jump back to first video only when resetToken increments while Home is already visible
                var handledResetToken by remember { mutableIntStateOf(uiState.feedResetToken) }
                LaunchedEffect(uiState.feedResetToken, uiState.feedVideos.size) {
                    if (uiState.feedResetToken != handledResetToken) {
                        handledResetToken = uiState.feedResetToken
                        activePositionMs = 0L
                        playerPool.seekActiveTo(0L)
                        currentVideoUri?.let { onSaveVideoPosition(it, 0L) }
                        if (uiState.feedVideos.isNotEmpty() && pagerState.currentPage != 0) {
                            pagerState.scrollToPage(0)
                        }
                    }
                }

                // Track active video continuously so returning from Account resumes exact video
                LaunchedEffect(activePageIndex, uiState.feedVideos) {
                    val active = uiState.feedVideos.getOrNull(activePageIndex)
                    if (active != null) {
                        onActiveVideoChanged(active.uriString, activePageIndex)
                    }
                }

                LaunchedEffect(uiState.pendingJumpVideoUri, uiState.feedVideos) {
                    val jumpUri = uiState.pendingJumpVideoUri ?: return@LaunchedEffect
                    val idx = uiState.feedVideos.indexOfFirst { it.uriString == jumpUri }
                    if (idx >= 0) {
                        pagerState.scrollToPage(idx)
                        onJumpConsumed()
                    }
                }

                // Keep pager index valid if user filters or deletes last video
                LaunchedEffect(uiState.feedVideos.size) {
                    if (uiState.feedVideos.isNotEmpty() && pagerState.currentPage >= uiState.feedVideos.size) {
                        pagerState.scrollToPage(uiState.feedVideos.lastIndex)
                    }
                }

                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 2,
                    key = { index -> uiState.feedVideos.getOrNull(index)?.uriString ?: index },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_video_pager")
                ) { page ->
                    val video = uiState.feedVideos.getOrNull(page) ?: return@VerticalPager
                    val isCurrent = activePageIndex == page
                    val slotPlayer = playerPool.getPlayer(video.uriString)
                    val slotState = playerPool.getState(video.uriString)
                    VideoPlayerPage(
                        video = video,
                        player = slotPlayer,
                        slotState = slotState,
                        isActive = isCurrent,
                        userPaused = if (isCurrent) userPaused else false,
                        currentPositionMs = if (isCurrent) activePositionMs else 0L,
                        isMuted = uiState.isMuted,
                        playbackSpeed = uiState.playbackSpeed,
                        keepScreenOnEnabled = uiState.settings.keepScreenOn,
                        onTogglePause = { userPaused = !userPaused },
                        onSeekTo = { targetMs ->
                            playerPool.seekActiveTo(targetMs)
                            activePositionMs = targetMs
                            onSaveVideoPosition(video.uriString, targetMs)
                        },
                        onLikeClick = { onLikeToggle(video, false) },
                        onDoubleTapLike = { onLikeToggle(video, true) },
                        onMuteClick = onMuteToggle,
                        onShareClick = { shareTarget = video },
                        onDeleteClick = { deleteTarget = video },
                        onMoreClick = { moreTarget = video },
                        onFolderBadgeClick = { onSelectFolder(video.folderName) }
                    )
                }
            }
        }

        // Top Bar: [ Folder picker beside All ]  [ All ]  [ Search ]
        HomeTopDirectoryBar(
            selectedFolderName = uiState.selectedFolderName,
            overVideo = hasVideos,
            durationFilter = uiState.settings.durationFilter,
            onSelectAll = { onSelectFolder(null) },
            onFolderPickerClick = { showFolderFilterSheet = true },
            onSearchClick = { showSearchSheet = true },
            onClearDurationFilter = onClearDurationFilter,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        )

        // File operation progress overlay
        if (uiState.isWorkingFileOp) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(20.dp))
                    .background(FeedPillBg)
                    .border(0.75.dp, FeedPillBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = FeedInkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Memproses file...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FeedInkPrimary
                    )
                }
            }
        }
    }

    // Bottom sheets & dialogs
    if (showFolderFilterSheet) {
        FolderFilterSheet(
            totalVideoCount = uiState.allVideos.size,
            folders = uiState.folderSummaries,
            selectedFolderName = uiState.selectedFolderName,
            onSelectFolder = onSelectFolder,
            onAddSafFolder = onAddFolderClick,
            onRefreshVideos = onRefreshClick,
            onDismiss = { showFolderFilterSheet = false }
        )
    }

    if (showSearchSheet) {
        SearchAndSortSheet(
            query = uiState.searchQuery,
            sortOrder = uiState.settings.sortOrder,
            durationFilter = uiState.settings.durationFilter,
            results = uiState.searchResults,
            onQueryChange = onSearchQueryChange,
            onSortChange = onSortChange,
            onVideoClick = { video -> onOpenVideoFromSearch(video) },
            onOpenSettingsFilter = {
                showSearchSheet = false
                onOpenSettings()
            },
            onDismiss = { showSearchSheet = false }
        )
    }

    latestShareVideo?.let { video ->
        ShareActionSheet(
            video = video,
            currentSpeed = uiState.playbackSpeed,
            onDismiss = { shareTarget = null },
            onShareToApp = { pkg -> onShareVideo(video, pkg) },
            onCopyFileName = { onCopyFileName(video) },
            onCopyLocation = { onCopyLocation(video) },
            onToggleFavorite = { onFavoriteToggle(video, null) },
            onPickCollection = { collectionTarget = video },
            onCaptureFrame = { onCaptureFrame(video, activePositionMs) },
            onSelectSpeed = onSpeedChange
        )
    }

    latestMoreVideo?.let { video ->
        MoreOptionsSheet(
            video = video,
            onDismiss = { moreTarget = null },
            onDetailClick = {
                onLoadDetail(video)
                showDetailSheet = true
            },
            onCopyClick = { copyTarget = video },
            onMoveClick = { moveTarget = video },
            onDeleteClick = { deleteTarget = video }
        )
    }

    if (showDetailSheet) {
        VideoDetailSheet(
            isLoading = uiState.isLoadingDetail,
            detail = uiState.activeDetail,
            onDismiss = {
                showDetailSheet = false
                onClearDetail()
            }
        )
    }

    copyTarget?.let { video ->
        FolderPickerSheet(
            title = "Salin ke Folder",
            subtitle = "Pilih folder tujuan untuk menyalin \"${video.fileName}\"",
            linkedFolders = uiState.linkedFolders,
            onPickExistingFolder = { folder -> onCopyToFolder(video, folder) },
            onPickNewSystemFolder = { onPickNewDestinationFolder(video, false) },
            onDismiss = { copyTarget = null }
        )
    }

    moveTarget?.let { video ->
        FolderPickerSheet(
            title = "Pindah ke Folder",
            subtitle = "File sumber akan dipindahkan ke folder tujuan yang dipilih",
            linkedFolders = uiState.linkedFolders,
            onPickExistingFolder = { folder -> onMoveToFolder(video, folder) },
            onPickNewSystemFolder = { onPickNewDestinationFolder(video, true) },
            onDismiss = { moveTarget = null }
        )
    }

    deleteTarget?.let { video ->
        DeleteConfirmDialog(
            video = video,
            hasAllFilesAccess = uiState.hasAllFilesAccess,
            onRequestAllFilesAccess = onRequestAllFilesAccess,
            onConfirm = {
                onDeleteVideo(video)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    collectionTarget?.let { video ->
        CollectionPickerDialog(
            currentCollection = video.collectionName,
            existingCollections = uiState.collectionNames,
            onSelect = { name ->
                onFavoriteToggle(video, name)
                collectionTarget = null
            },
            onDismiss = { collectionTarget = null }
        )
    }
}

@Composable
private fun HomeTopDirectoryBar(
    selectedFolderName: String?,
    overVideo: Boolean,
    durationFilter: DurationFilter,
    onSelectAll: () -> Unit,
    onFolderPickerClick: () -> Unit,
    onSearchClick: () -> Unit,
    onClearDurationFilter: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = if (overVideo) FeedInkPrimary else MaterialTheme.colorScheme.primary
    val inactiveColor = if (overVideo) FeedInkSecondary.copy(alpha = 0.72f)
    else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.weight(1f))

            // Primary default tab: "All"
            TopDirectoryTab(
                label = stringResource(R.string.tab_all),
                selected = selectedFolderName == null,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                testTag = "tab_all_videos",
                onClick = onSelectAll
            )

            Spacer(modifier = Modifier.width(6.dp))

            // Folder picker button directly beside "All"
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        when {
                            selectedFolderName != null && overVideo -> FeedInkPrimary.copy(alpha = 0.22f)
                            overVideo -> FeedPillBg
                            selectedFolderName != null -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                    .border(
                        width = 0.75.dp,
                        color = if (overVideo) FeedPillBorder else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(50)
                    )
                    .clickable(onClick = onFolderPickerClick)
                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
                    .testTag("home_folder_picker_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = "Pilih folder",
                    tint = activeColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = selectedFolderName ?: "Folder",
                    style = MaterialTheme.typography.labelLarge,
                    color = activeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 120.dp)
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = activeColor,
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Search button
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.testTag("home_search_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = activeColor,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Subtle pill when a custom duration filter is active
        if (durationFilter.enabled && durationFilter.preset != DurationPreset.ALL) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (overVideo) FeedPillBg
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        width = 0.5.dp,
                        color = if (overVideo) FeedPillBorder else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(50)
                    )
                    .clickable(onClick = onOpenSettings)
                    .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.FilterList,
                    contentDescription = null,
                    tint = activeColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = durationFilter.summaryLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    color = activeColor
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onClearDurationFilter)
                        .padding(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Hapus filter durasi",
                        tint = activeColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TopDirectoryTab(
    label: String,
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) activeColor else inactiveColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 20.dp else 0.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) activeColor else Color.Transparent)
        )
    }
}

@Composable
private fun EmptyNoFoldersView(
    onRequestPermission: () -> Unit,
    onAddFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_reels_1798263865757)
    } else null

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AsyncImage(
                model = R.drawable.img_empty_reels_1798263865757,
                contentDescription = stringResource(R.string.cd_empty_illustration),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(28.dp)
                    )
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Putar Video Lokal Otomatis",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Izinkan akses video agar semua koleksi langsung tampil di Home tanpa memilih folder, atau tambahkan folder tertentu lewat SAF.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("empty_grant_media_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.VideoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Izinkan Akses Video",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = onAddFolderClick,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_add_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pilih Folder SAF Saja",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyFilteredVideosView(
    selectedFolderName: String?,
    durationFilter: DurationFilter,
    onResetFolder: () -> Unit,
    onClearDurationFilter: () -> Unit,
    onAddFolderClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Belum ada video di tampilan ini",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = when {
                    durationFilter.enabled -> "Tidak ada video yang sesuai dengan filter durasi (${durationFilter.summaryLabel()})."
                    selectedFolderName != null -> "Folder \"$selectedFolderName\" tidak memiliki file video yang didukung."
                    else -> "Tambahkan folder lain yang berisi video atau segarkan pemindaian."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (durationFilter.enabled) {
                Button(
                    onClick = onClearDurationFilter,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Tampilkan Semua Durasi")
                }
            }
            if (selectedFolderName != null) {
                OutlinedButton(
                    onClick = onResetFolder,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Buka Tab All")
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onRefreshClick,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Segarkan")
                }
                Button(
                    onClick = onAddFolderClick,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Folder")
                }
            }
        }
    }
}
