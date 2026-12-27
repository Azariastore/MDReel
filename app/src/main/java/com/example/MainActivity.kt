package com.example

import android.app.Activity
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.DurationFilter
import com.example.data.model.DurationPreset
import com.example.data.model.LocalVideoItem
import com.example.data.model.ThemeMode
import com.example.data.repository.GitHubUpdateRepository
import com.example.data.repository.VideoFileRepository
import com.example.ui.components.AllFilesAccessPromptDialog
import com.example.ui.components.GitHubUpdateDialog
import com.example.ui.components.MonoReelBottomBar
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MonoReelTheme
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.MonoReelViewModel
import com.example.ui.viewmodel.PendingDeleteRequest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as MonoReelApplication).container

        setContent {
            val viewModel: MonoReelViewModel = viewModel(
                factory = MonoReelViewModel.Factory(
                    fileRepository = container.fileRepository,
                    libraryRepository = container.libraryRepository,
                    preferencesRepository = container.preferencesRepository,
                    updateRepository = container.updateRepository
                )
            )
            MonoReelApp(
                viewModel = viewModel,
                fileRepository = container.fileRepository,
                updateRepository = container.updateRepository
            )
        }
    }
}

@Composable
private fun MonoReelApp(
    viewModel: MonoReelViewModel,
    fileRepository: VideoFileRepository,
    updateRepository: GitHubUpdateRepository
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val updateDialogState by viewModel.updateDialogState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val immersiveVideoShowing = uiState.currentScreen == AppScreen.HOME && uiState.feedVideos.isNotEmpty()
    val appUsesDark = when (uiState.settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Ensure status bar icon contrast always matches background
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? ComponentActivity)?.window ?: return@SideEffect
            val lightIcons = immersiveVideoShowing || appUsesDark
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !lightIcons
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !lightIcons
        }
    }

    // Runtime permission launcher for automatic MediaStore video loading
    var mediaPermissionCheckDone by rememberSaveable { mutableStateOf(false) }
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMediaPermissionUpdated(granted)
        mediaPermissionCheckDone = true
    }

    // Auto-request media video permission once on initial launch if not yet granted
    var askedPermissionOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!fileRepository.hasMediaReadPermission() && !askedPermissionOnce) {
            askedPermissionOnce = true
            mediaPermissionLauncher.launch(fileRepository.requiredMediaPermission())
        } else if (fileRepository.hasMediaReadPermission()) {
            viewModel.onMediaPermissionUpdated(true)
            mediaPermissionCheckDone = true
        } else {
            mediaPermissionCheckDone = true
        }
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAllFilesAccess()
                viewModel.refreshInstallPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openAllFilesAccessSettings: () -> Unit = {
        runCatching {
            context.startActivity(fileRepository.buildAllFilesAccessIntent())
        }.onFailure {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                )
            }
        }
    }

    // Android 10+/11+ native delete confirmation launcher for MediaStore videos
    var pendingSystemDelete by remember { mutableStateOf<PendingDeleteRequest?>(null) }
    val systemDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val req = pendingSystemDelete
        pendingSystemDelete = null
        if (req != null) {
            viewModel.onSystemDeleteConfirmed(req, result.resultCode == Activity.RESULT_OK)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.deleteRequest.collect { request ->
            pendingSystemDelete = request
            systemDeleteLauncher.launch(
                IntentSenderRequest.Builder(request.intentSender).build()
            )
        }
    }

    // Pending copy/move destination picked via SAF OpenDocumentTree
    var pendingTransfer by remember { mutableStateOf<Pair<LocalVideoItem, Boolean>?>(null) }

    val addFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addLinkedFolder(uri)
        }
    }

    val destinationFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        val transfer = pendingTransfer
        pendingTransfer = null
        if (uri != null && transfer != null) {
            val (video, isMove) = transfer
            fileRepository.persistFolderPermission(uri)
            val folderName = fileRepository.resolveFolderDisplayName(uri)
            if (isMove) {
                viewModel.moveVideoToFolder(video, uri, folderName)
            } else {
                viewModel.copyVideoToFolder(video, uri, folderName)
            }
        }
    }

    MonoReelTheme(themeMode = uiState.settings.themeMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            val contentModifier = if (!immersiveVideoShowing && uiState.currentScreen != AppScreen.SETTINGS) {
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 60.dp)
            } else {
                Modifier.fillMaxSize()
            }

            Box(modifier = contentModifier) {
                Crossfade(
                    targetState = uiState.currentScreen,
                    label = "screen_crossfade"
                ) { screen ->
                    when (screen) {
                            AppScreen.HOME -> {
                                HomeScreen(
                                    uiState = uiState,
                                    onSelectFolder = viewModel::selectFolder,
                                    onRequestMediaPermission = {
                                        mediaPermissionLauncher.launch(
                                            fileRepository.requiredMediaPermission()
                                        )
                                    },
                                    onRequestAllFilesAccess = openAllFilesAccessSettings,
                                    onAddFolderClick = { addFolderLauncher.launch(null) },
                                    onRefreshClick = viewModel::refreshVideos,
                                    onActiveVideoChanged = viewModel::onActiveVideoChanged,
                                    onSaveVideoPosition = viewModel::saveVideoPosition,
                                    getSavedVideoPosition = viewModel::getSavedVideoPosition,
                                    onJumpConsumed = viewModel::consumeJumpRequest,
                                    onLikeToggle = viewModel::toggleLike,
                                    onFavoriteToggle = viewModel::toggleFavorite,
                                    onMuteToggle = viewModel::toggleMute,
                                    onSpeedChange = viewModel::setPlaybackSpeed,
                                    onShareVideo = viewModel::shareVideo,
                                    onCopyFileName = viewModel::copyFileName,
                                    onCopyLocation = viewModel::copyFileLocation,
                                    onCaptureFrame = viewModel::captureFrame,
                                    onLoadDetail = viewModel::loadVideoDetail,
                                    onClearDetail = viewModel::clearVideoDetail,
                                    onCopyToFolder = { video, folder ->
                                        viewModel.copyVideoToFolder(
                                            video,
                                            Uri.parse(folder.treeUri),
                                            folder.displayName
                                        )
                                    },
                                    onMoveToFolder = { video, folder ->
                                        viewModel.moveVideoToFolder(
                                            video,
                                            Uri.parse(folder.treeUri),
                                            folder.displayName
                                        )
                                    },
                                    onPickNewDestinationFolder = { video, isMove ->
                                        pendingTransfer = video to isMove
                                        destinationFolderLauncher.launch(null)
                                    },
                                    onDeleteVideo = viewModel::deleteVideo,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onSortChange = viewModel::setSortOrder,
                                    onClearDurationFilter = {
                                        viewModel.setDurationFilter(
                                            DurationFilter(enabled = false, preset = DurationPreset.ALL)
                                        )
                                    },
                                    onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
                                    onOpenVideoFromSearch = { video ->
                                        viewModel.openVideoInFeed(video, switchToAll = true)
                                    }
                                )
                            }

                            AppScreen.ACCOUNT -> {
                                AccountScreen(
                                    uiState = uiState,
                                    onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
                                    onAddFolderClick = { addFolderLauncher.launch(null) },
                                    onRemoveFolder = viewModel::removeLinkedFolder,
                                    onRefreshClick = viewModel::refreshVideos,
                                    onVideoClick = { video ->
                                        viewModel.openVideoInFeed(video, switchToAll = true)
                                    }
                                )
                            }

                            AppScreen.SETTINGS -> {
                                SettingsScreen(
                                    settings = uiState.settings,
                                    folderCount = uiState.linkedFolders.size,
                                    hasAllFilesAccess = uiState.hasAllFilesAccess,
                                    onRequestAllFilesAccess = openAllFilesAccessSettings,
                                    onBack = { viewModel.navigateTo(AppScreen.ACCOUNT) },
                                    onThemeModeChange = viewModel::setThemeMode,
                                    onDurationFilterChange = viewModel::setDurationFilter,
                                    onSortOrderChange = viewModel::setSortOrder,
                                    onAutoScrollChange = viewModel::setAutoScroll,
                                    onDefaultLoopChange = viewModel::setDefaultLoop,
                                    onDefaultMutedChange = viewModel::setDefaultMuted,
                                    onKeepScreenOnChange = viewModel::setKeepScreenOn,
                                    currentVersionName = viewModel.currentVersionName,
                                    isCheckingUpdate = isCheckingUpdate,
                                    onCheckUpdateClick = { viewModel.checkForUpdates(manual = true) },
                                    onAddFolderClick = { addFolderLauncher.launch(null) },
                                    onRefreshClick = viewModel::refreshVideos,
                                    onClearInteractions = viewModel::clearAllInteractions
                                )
                        }
                    }
                }
            }

            // Bottom navigation bar floats directly over fullscreen video on Home
            if (uiState.currentScreen != AppScreen.SETTINGS) {
                MonoReelBottomBar(
                    currentScreen = uiState.currentScreen,
                    immersiveDark = immersiveVideoShowing,
                    onSelect = viewModel::navigateTo,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 72.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                )
            }

            // One-time prompt for instant delete (All Files Access) right after media permission flow
            val shouldShowAllFilesPrompt = mediaPermissionCheckDone &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                !uiState.hasAllFilesAccess &&
                uiState.allFilesPromptShown == false

            if (shouldShowAllFilesPrompt) {
                AllFilesAccessPromptDialog(
                    onEnableClick = {
                        viewModel.markAllFilesPromptShown()
                        openAllFilesAccessSettings()
                    },
                    onLaterClick = {
                        viewModel.markAllFilesPromptShown()
                    }
                )
            }

            GitHubUpdateDialog(
                currentVersion = viewModel.currentVersionName,
                state = updateDialogState,
                onStartDownload = viewModel::startUpdateDownload,
                onCancelDownload = viewModel::cancelUpdateDownload,
                onInstallApk = viewModel::installDownloadedApk,
                onOpenInstallPermission = {
                    runCatching {
                        context.startActivity(updateRepository.buildInstallPermissionIntent())
                    }
                },
                onOpenInBrowser = viewModel::openReleaseInBrowser,
                onSkipVersion = viewModel::skipUpdateVersion,
                onDismiss = viewModel::dismissUpdateDialog
            )
        }
    }
}
