package com.example.ui.viewmodel

import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesRepository
import com.example.data.model.AppSettings
import com.example.data.model.DurationFilter
import com.example.data.model.FolderSummary
import com.example.data.model.LibraryStats
import com.example.data.model.LinkedFolder
import com.example.data.model.LocalVideoItem
import com.example.data.model.SortOrder
import com.example.data.model.ThemeMode
import com.example.data.model.VideoMetadataDetail
import com.example.data.repository.GitHubReleaseInfo
import com.example.data.repository.GitHubUpdateRepository
import com.example.data.repository.UpdateCheckResult
import com.example.data.repository.VideoFileRepository
import com.example.data.repository.VideoLibraryRepository
import com.example.ui.components.UpdateDialogState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class AppScreen {
    HOME,
    ACCOUNT,
    SETTINGS
}

data class VideoMetaCacheEntry(
    val durationMs: Long,
    val width: Int,
    val height: Int
)

data class PendingDeleteRequest(
    val intentSender: IntentSender,
    val video: LocalVideoItem,
    val targetFolderNameForMove: String? = null
)

data class MonoReelUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val hasMediaPermission: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val isScanning: Boolean = false,
    val isWorkingFileOp: Boolean = false,
    val linkedFolders: List<LinkedFolder> = emptyList(),
    val folderSummaries: List<FolderSummary> = emptyList(),
    val availableFolderNames: List<String> = emptyList(),
    val selectedFolderName: String? = null, // null = "All"
    val searchQuery: String = "",
    val feedVideos: List<LocalVideoItem> = emptyList(),
    val allVideos: List<LocalVideoItem> = emptyList(),
    val likedVideos: List<LocalVideoItem> = emptyList(),
    val favoriteVideos: List<LocalVideoItem> = emptyList(),
    val collectionNames: List<String> = listOf("Favorit"),
    val searchResults: List<LocalVideoItem> = emptyList(),
    val stats: LibraryStats = LibraryStats(),
    val settings: AppSettings = AppSettings(),
    val isMuted: Boolean = false,
    val isLooping: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val pendingJumpVideoUri: String? = null,
    val lastPlayedVideoUri: String? = null,
    val lastPlayedIndex: Int = 0,
    val feedResetToken: Int = 0,
    val allFilesPromptShown: Boolean? = null,
    val videoPositions: Map<String, Long> = emptyMap(),
    val isLoadingDetail: Boolean = false,
    val activeDetail: VideoMetadataDetail? = null
)

private data class ScanState(
    val rawVideos: List<LocalVideoItem> = emptyList(),
    val metaCache: Map<String, VideoMetaCacheEntry> = emptyMap(),
    val hasMediaPermission: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val isScanning: Boolean = false,
    val isWorkingFileOp: Boolean = false
)

private data class NavFilterState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val selectedFolderName: String? = null,
    val searchQuery: String = "",
    val pendingJumpVideoUri: String? = null,
    val lastPlayedVideoUri: String? = null,
    val lastPlayedIndex: Int = 0,
    val feedResetToken: Int = 0
)

private data class PlaybackRuntimeState(
    val isMuted: Boolean = false,
    val isLooping: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val initializedFromPrefs: Boolean = false
)

class MonoReelViewModel(
    private val fileRepository: VideoFileRepository,
    private val libraryRepository: VideoLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val updateRepository: GitHubUpdateRepository
) : ViewModel() {

    private val scanState = MutableStateFlow(
        ScanState(
            hasMediaPermission = fileRepository.hasMediaReadPermission(),
            hasAllFilesAccess = fileRepository.hasAllFilesAccess()
        )
    )
    private val navFilterState = MutableStateFlow(NavFilterState())
    private val playbackState = MutableStateFlow(PlaybackRuntimeState())
    private val detailLoading = MutableStateFlow(false)
    private val activeDetail = MutableStateFlow<VideoMetadataDetail?>(null)
    // Kept in-memory inside ViewModel so switching Home <-> Account resumes at exact second without extra recompositions on every tick
    private val savedVideoPositions = mutableMapOf<String, Long>()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage = _toastMessage.asSharedFlow()

    private val _deleteRequest = MutableSharedFlow<PendingDeleteRequest>(extraBufferCapacity = 4)
    val deleteRequest = _deleteRequest.asSharedFlow()

    private var scanJob: Job? = null
    private var metadataJob: Job? = null
    private var updateDownloadJob: Job? = null

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateDialogState = MutableStateFlow<UpdateDialogState>(UpdateDialogState.Hidden)
    val updateDialogState: StateFlow<UpdateDialogState> = _updateDialogState.asStateFlow()

    val currentVersionName: String
        get() = updateRepository.currentVersionName()

    val uiState: StateFlow<MonoReelUiState> = combine(
        combine(
            libraryRepository.linkedFoldersFlow,
            libraryRepository.interactionsFlow,
            preferencesRepository.settingsFlow,
            preferencesRepository.allFilesPromptShownFlow
        ) { folders, interactions, settings, promptShown ->
            Pair(Triple(folders, interactions, settings), promptShown)
        },
        scanState,
        navFilterState,
        playbackState,
        combine(detailLoading, activeDetail) { loading, detail -> loading to detail }
    ) { (coreData, promptShown), scan, nav, playback, (isLoadingDet, det) ->
        val (folders, interactions, settings) = coreData

        val enrichedVideos = scan.rawVideos.map { video ->
            val cached = scan.metaCache[video.uriString]
            val inter = interactions[video.uriString]
            video.copy(
                durationMs = cached?.durationMs ?: video.durationMs,
                width = cached?.width ?: video.width,
                height = cached?.height ?: video.height,
                isLiked = inter?.isLiked ?: false,
                isFavorite = inter?.isFavorite ?: false,
                collectionName = inter?.collectionName ?: "Favorit",
                likedAt = inter?.likedAt ?: 0L
            )
        }

        val safFolderNames = folders.map { it.displayName }.toSet()
        val folderCounts = enrichedVideos.groupingBy { it.folderName }.eachCount()
        val folderSummaries = folderCounts.entries
            .map { (name, count) ->
                FolderSummary(
                    name = name,
                    videoCount = count,
                    isSafLinked = name in safFolderNames
                )
            }
            .sortedBy { it.name.lowercase() }

        val folderNames = folderSummaries.map { it.name }

        val activeFolderFilter = nav.selectedFolderName?.takeIf { it in folderNames }

        val filteredFeed = sortVideos(
            enrichedVideos.filter { video ->
                val matchesFolder = activeFolderFilter == null || video.folderName == activeFolderFilter
                val matchesDuration = settings.durationFilter.matches(video.durationMs)
                matchesFolder && matchesDuration
            },
            settings.sortOrder
        )

        val query = nav.searchQuery.trim()
        val searchMatches = sortVideos(
            enrichedVideos.filter { video ->
                val matchesQuery = query.isEmpty() ||
                    video.fileName.contains(query, ignoreCase = true) ||
                    video.folderName.contains(query, ignoreCase = true)
                val matchesDuration = settings.durationFilter.matches(video.durationMs)
                matchesQuery && matchesDuration
            },
            settings.sortOrder
        )

        val liked = enrichedVideos
            .filter { it.isLiked }
            .sortedByDescending { it.likedAt }

        val favorites = enrichedVideos
            .filter { it.isFavorite }
            .sortedByDescending { it.lastModified }

        val collections = (listOf("Favorit") + favorites.map { it.collectionName })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val stats = LibraryStats(
            totalVideos = enrichedVideos.size,
            totalFolders = folderSummaries.size.coerceAtLeast(folders.size),
            likedCount = liked.size,
            favoriteCount = favorites.size,
            totalSizeBytes = enrichedVideos.sumOf { it.sizeBytes },
            totalDurationMs = enrichedVideos.sumOf { it.durationMs }
        )

        MonoReelUiState(
            currentScreen = nav.currentScreen,
            hasMediaPermission = scan.hasMediaPermission,
            hasAllFilesAccess = scan.hasAllFilesAccess,
            isScanning = scan.isScanning,
            isWorkingFileOp = scan.isWorkingFileOp,
            linkedFolders = folders,
            folderSummaries = folderSummaries,
            availableFolderNames = folderNames,
            selectedFolderName = activeFolderFilter,
            searchQuery = nav.searchQuery,
            feedVideos = filteredFeed,
            allVideos = enrichedVideos,
            likedVideos = liked,
            favoriteVideos = favorites,
            collectionNames = collections,
            searchResults = searchMatches,
            stats = stats,
            settings = settings,
            isMuted = if (playback.initializedFromPrefs) playback.isMuted else settings.defaultMuted,
            isLooping = if (playback.initializedFromPrefs) playback.isLooping else settings.defaultLoop,
            playbackSpeed = if (playback.initializedFromPrefs) playback.playbackSpeed else settings.defaultSpeed,
            pendingJumpVideoUri = nav.pendingJumpVideoUri,
            lastPlayedVideoUri = nav.lastPlayedVideoUri,
            lastPlayedIndex = nav.lastPlayedIndex,
            feedResetToken = nav.feedResetToken,
            allFilesPromptShown = promptShown,
            videoPositions = savedVideoPositions.toMap(),
            isLoadingDetail = isLoadingDet,
            activeDetail = det
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonoReelUiState()
    )

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.settingsFlow.first()
            if (!playbackState.value.initializedFromPrefs) {
                playbackState.value = PlaybackRuntimeState(
                    isMuted = prefs.defaultMuted,
                    isLooping = prefs.defaultLoop,
                    playbackSpeed = prefs.defaultSpeed,
                    initializedFromPrefs = true
                )
            }
        }
        refreshVideos()
        checkForUpdates(manual = false)
    }

    fun navigateTo(screen: AppScreen) {
        navFilterState.value = navFilterState.value.copy(currentScreen = screen)
    }

    fun selectFolder(folderName: String?) {
        val current = navFilterState.value
        if (current.selectedFolderName != folderName) {
            savedVideoPositions.clear()
            navFilterState.value = current.copy(
                selectedFolderName = folderName,
                pendingJumpVideoUri = null,
                lastPlayedVideoUri = null,
                lastPlayedIndex = 0,
                feedResetToken = current.feedResetToken + 1
            )
        }
    }

    private fun resetFeedToStart() {
        savedVideoPositions.clear()
        val current = navFilterState.value
        navFilterState.value = current.copy(
            pendingJumpVideoUri = null,
            lastPlayedVideoUri = null,
            lastPlayedIndex = 0,
            feedResetToken = current.feedResetToken + 1
        )
    }

    fun markAllFilesPromptShown() {
        viewModelScope.launch {
            preferencesRepository.setAllFilesPromptShown(true)
        }
    }

    fun updateSearchQuery(query: String) {
        navFilterState.value = navFilterState.value.copy(searchQuery = query)
    }

    fun openVideoInFeed(video: LocalVideoItem, switchToAll: Boolean = true) {
        navFilterState.value = navFilterState.value.copy(
            currentScreen = AppScreen.HOME,
            selectedFolderName = if (switchToAll) null else navFilterState.value.selectedFolderName,
            pendingJumpVideoUri = video.uriString,
            lastPlayedVideoUri = video.uriString
        )
    }

    fun onActiveVideoChanged(videoUri: String, index: Int) {
        val current = navFilterState.value
        if (current.lastPlayedVideoUri != videoUri || current.lastPlayedIndex != index) {
            navFilterState.value = current.copy(
                lastPlayedVideoUri = videoUri,
                lastPlayedIndex = index
            )
        }
    }

    fun saveVideoPosition(videoUri: String, positionMs: Long) {
        savedVideoPositions[videoUri] = positionMs.coerceAtLeast(0L)
    }

    fun getSavedVideoPosition(videoUri: String): Long {
        return savedVideoPositions[videoUri] ?: 0L
    }

    fun refreshAllFilesAccess() {
        val granted = fileRepository.hasAllFilesAccess()
        if (scanState.value.hasAllFilesAccess != granted) {
            scanState.value = scanState.value.copy(hasAllFilesAccess = granted)
        }
    }

    fun consumeJumpRequest() {
        if (navFilterState.value.pendingJumpVideoUri != null) {
            navFilterState.value = navFilterState.value.copy(pendingJumpVideoUri = null)
        }
    }

    fun addLinkedFolder(treeUri: Uri) {
        viewModelScope.launch {
            val granted = fileRepository.persistFolderPermission(treeUri)
            if (!granted) {
                emitToast("Gagal menyimpan izin akses folder")
                return@launch
            }
            val displayName = fileRepository.resolveFolderDisplayName(treeUri)
            libraryRepository.saveFolder(treeUri.toString(), displayName)
            emitToast("Folder \"$displayName\" ditambahkan")
            refreshVideos()
        }
    }

    fun removeLinkedFolder(folder: LinkedFolder) {
        viewModelScope.launch {
            runCatching { fileRepository.releaseFolderPermission(Uri.parse(folder.treeUri)) }
            libraryRepository.removeFolder(folder.treeUri)
            if (navFilterState.value.selectedFolderName == folder.displayName) {
                navFilterState.value = navFilterState.value.copy(selectedFolderName = null)
            }
            emitToast("Folder \"${folder.displayName}\" dilepas")
            refreshVideos()
        }
    }

    fun onMediaPermissionUpdated(granted: Boolean) {
        val previouslyGranted = scanState.value.hasMediaPermission
        scanState.value = scanState.value.copy(hasMediaPermission = granted)
        if (granted && (!previouslyGranted || scanState.value.rawVideos.isEmpty())) {
            refreshVideos()
        } else if (granted) {
            refreshVideos()
        }
    }

    fun refreshVideos() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val permissionNow = fileRepository.hasMediaReadPermission()
            scanState.value = scanState.value.copy(
                isScanning = true,
                hasMediaPermission = permissionNow
            )

            val allFound = mutableListOf<LocalVideoItem>()
            val seenSignatures = mutableSetOf<String>()

            // 1. Default automatic scan from MediaStore
            if (permissionNow) {
                val mediaStoreVideos = fileRepository.scanMediaStoreVideos()
                for (video in mediaStoreVideos) {
                    val sig = "${video.fileName.lowercase()}|${video.sizeBytes}|${video.folderName.lowercase()}"
                    if (seenSignatures.add(sig)) {
                        allFound.add(video)
                    }
                }
            }

            // 2. Also include any extra folders manually added via SAF
            val folders = libraryRepository.getFoldersOnce()
            for (folder in folders) {
                val found = fileRepository.scanFolder(folder)
                libraryRepository.updateFolderVideoCount(folder.treeUri, found.size)
                for (video in found) {
                    val sig = "${video.fileName.lowercase()}|${video.sizeBytes}|${video.folderName.lowercase()}"
                    if (seenSignatures.add(sig)) {
                        allFound.add(video)
                    }
                }
            }

            val distinctVideos = allFound.distinctBy { it.uriString }
            scanState.value = scanState.value.copy(
                rawVideos = distinctVideos,
                isScanning = false
            )
            enrichDurationsInBackground(distinctVideos)
        }
    }

    private fun enrichDurationsInBackground(videos: List<LocalVideoItem>) {
        metadataJob?.cancel()
        metadataJob = viewModelScope.launch {
            val existingCache = scanState.value.metaCache.toMutableMap()
            var dirty = 0
            for (video in videos) {
                if (existingCache.containsKey(video.uriString)) continue
                // Skip MediaMetadataRetriever when MediaStore already provided duration & dimensions
                if (video.durationMs > 0L && video.width > 0 && video.height > 0) continue
                val (duration, width, height) = fileRepository.loadQuickDurationAndSize(video.uri)
                existingCache[video.uriString] = VideoMetaCacheEntry(duration, width, height)
                dirty++
                if (dirty >= 10) {
                    scanState.value = scanState.value.copy(metaCache = existingCache.toMap())
                    dirty = 0
                }
            }
            if (dirty > 0) {
                scanState.value = scanState.value.copy(metaCache = existingCache.toMap())
            }
        }
    }

    fun toggleLike(video: LocalVideoItem, forceLike: Boolean = false) {
        viewModelScope.launch {
            val target = if (forceLike) true else !video.isLiked
            libraryRepository.setLiked(video.uriString, target)
        }
    }

    fun toggleFavorite(video: LocalVideoItem, collectionName: String? = null) {
        viewModelScope.launch {
            val newFavorite = if (collectionName != null) true else !video.isFavorite
            libraryRepository.setFavorite(video.uriString, newFavorite, collectionName)
            val msg = if (newFavorite) {
                "Disimpan ke ${collectionName ?: video.collectionName}"
            } else {
                "Dihapus dari favorit"
            }
            emitToast(msg)
        }
    }

    fun toggleMute() {
        val current = playbackState.value
        playbackState.value = current.copy(isMuted = !current.isMuted, initializedFromPrefs = true)
    }

    fun toggleLoop() {
        val current = playbackState.value
        val next = !current.isLooping
        playbackState.value = current.copy(isLooping = next, initializedFromPrefs = true)
        emitToast(if (next) "Ulangi video aktif" else "Ulangi video nonaktif")
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackState.value = playbackState.value.copy(
            playbackSpeed = speed.coerceIn(0.5f, 2.0f),
            initializedFromPrefs = true
        )
        viewModelScope.launch {
            preferencesRepository.setDefaultSpeed(speed)
        }
    }

    fun loadVideoDetail(video: LocalVideoItem) {
        viewModelScope.launch {
            detailLoading.value = true
            activeDetail.value = null
            val detail = fileRepository.loadMetadataDetail(video)
            activeDetail.value = detail
            detailLoading.value = false
        }
    }

    fun clearVideoDetail() {
        activeDetail.value = null
        detailLoading.value = false
    }

    fun copyVideoToFolder(video: LocalVideoItem, targetFolderUri: Uri, targetFolderName: String) {
        viewModelScope.launch {
            scanState.value = scanState.value.copy(isWorkingFileOp = true)
            val result = fileRepository.copyVideoToFolder(video, targetFolderUri)
            scanState.value = scanState.value.copy(isWorkingFileOp = false)
            result.fold(
                onSuccess = {
                    emitToast("Berhasil disalin ke $targetFolderName")
                    refreshVideos()
                },
                onFailure = {
                    emitToast(it.message ?: "Gagal menyalin video")
                }
            )
        }
    }

    fun moveVideoToFolder(video: LocalVideoItem, targetFolderUri: Uri, targetFolderName: String) {
        viewModelScope.launch {
            scanState.value = scanState.value.copy(isWorkingFileOp = true)
            val copied = fileRepository.copyVideoToFolder(video, targetFolderUri)
            if (copied.isFailure) {
                scanState.value = scanState.value.copy(isWorkingFileOp = false)
                emitToast(copied.exceptionOrNull()?.message ?: "Gagal memindahkan video")
                return@launch
            }
            when (val deleteOutcome = fileRepository.deleteVideoWithConfirmation(video)) {
                is VideoFileRepository.DeleteOutcome.Deleted -> {
                    scanState.value = scanState.value.copy(isWorkingFileOp = false)
                    libraryRepository.removeInteraction(video.uriString)
                    emitToast("Berhasil dipindah ke $targetFolderName")
                    refreshVideos()
                }
                is VideoFileRepository.DeleteOutcome.RequiresSystemConfirmation -> {
                    scanState.value = scanState.value.copy(isWorkingFileOp = false)
                    _deleteRequest.tryEmit(
                        PendingDeleteRequest(
                            intentSender = deleteOutcome.intentSender,
                            video = video,
                            targetFolderNameForMove = targetFolderName
                        )
                    )
                }
                is VideoFileRepository.DeleteOutcome.Failed -> {
                    scanState.value = scanState.value.copy(isWorkingFileOp = false)
                    emitToast("Disalin ke $targetFolderName, sumber gagal dihapus")
                    refreshVideos()
                }
            }
        }
    }

    fun deleteVideo(video: LocalVideoItem) {
        viewModelScope.launch {
            scanState.value = scanState.value.copy(isWorkingFileOp = true)
            when (val outcome = fileRepository.deleteVideoWithConfirmation(video)) {
                is VideoFileRepository.DeleteOutcome.Deleted -> {
                    scanState.value = scanState.value.copy(isWorkingFileOp = false)
                    libraryRepository.removeInteraction(video.uriString)
                    scanState.value = scanState.value.copy(
                        rawVideos = scanState.value.rawVideos.filterNot { it.uriString == video.uriString }
                    )
                    emitToast("Video \"${video.fileName}\" dihapus")
                }
                is VideoFileRepository.DeleteOutcome.RequiresSystemConfirmation -> {
                    scanState.value = scanState.value.copy(isWorkingFileOp = false)
                    _deleteRequest.tryEmit(
                        PendingDeleteRequest(
                            intentSender = outcome.intentSender,
                            video = video
                        )
                    )
                }
                is VideoFileRepository.DeleteOutcome.Failed -> {
                    scanState.value = scanState.value.copy(isWorkingFileOp = false)
                    emitToast(outcome.message)
                }
            }
        }
    }

    fun onSystemDeleteConfirmed(request: PendingDeleteRequest, confirmed: Boolean) {
        viewModelScope.launch {
            if (confirmed) {
                libraryRepository.removeInteraction(request.video.uriString)
                scanState.value = scanState.value.copy(
                    rawVideos = scanState.value.rawVideos.filterNot { it.uriString == request.video.uriString }
                )
                val msg = if (request.targetFolderNameForMove != null) {
                    "Berhasil dipindah ke ${request.targetFolderNameForMove}"
                } else {
                    "Video \"${request.video.fileName}\" dihapus"
                }
                emitToast(msg)
                refreshVideos()
            } else {
                val msg = if (request.targetFolderNameForMove != null) {
                    "Video disalin ke ${request.targetFolderNameForMove}, file asli tetap ada"
                } else {
                    "Penghapusan dibatalkan"
                }
                emitToast(msg)
            }
        }
    }

    fun captureFrame(video: LocalVideoItem, positionMs: Long) {
        viewModelScope.launch {
            val result = fileRepository.captureFrameToGallery(video, positionMs)
            result.fold(
                onSuccess = { path ->
                    emitToast("Frame tersimpan di $path")
                },
                onFailure = {
                    emitToast(it.message ?: "Gagal menangkap frame")
                }
            )
        }
    }

    fun shareVideo(video: LocalVideoItem, targetPackage: String? = null) {
        val ok = fileRepository.shareVideo(video, targetPackage)
        if (!ok) {
            val label = if (targetPackage != null) "Aplikasi tujuan tidak tersedia" else "Tidak dapat membagikan video"
            emitToast(label)
        }
    }

    fun copyFileName(video: LocalVideoItem) {
        fileRepository.copyToClipboard("Nama file video", video.fileName)
        emitToast("Nama file disalin")
    }

    fun copyFileLocation(video: LocalVideoItem) {
        fileRepository.copyToClipboard("Lokasi file video", "${video.folderName}/${video.fileName}\n${video.uriString}")
        emitToast("Lokasi file disalin")
    }

    // Settings updates
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setSortOrder(order: SortOrder) {
        resetFeedToStart()
        viewModelScope.launch { preferencesRepository.setSortOrder(order) }
    }

    fun setDurationFilter(filter: DurationFilter) {
        resetFeedToStart()
        viewModelScope.launch { preferencesRepository.setDurationFilter(filter) }
    }

    fun setAutoScroll(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoScroll(enabled) }
    }

    fun setDefaultLoop(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDefaultLoop(enabled)
            playbackState.value = playbackState.value.copy(isLooping = enabled, initializedFromPrefs = true)
        }
    }

    fun setDefaultMuted(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDefaultMuted(enabled)
            playbackState.value = playbackState.value.copy(isMuted = enabled, initializedFromPrefs = true)
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setKeepScreenOn(enabled)
        }
    }

    // GitHub Releases update management
    fun checkForUpdates(manual: Boolean) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            val result = updateRepository.checkLatestRelease()
            _isCheckingUpdate.value = false

            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val skipped = if (!manual) {
                        preferencesRepository.skippedUpdateVersionFlow.first()
                    } else {
                        null
                    }
                    if (!manual && skipped == result.release.normalizedVersion) {
                        return@launch
                    }
                    _updateDialogState.value = UpdateDialogState.Available(result.release)
                }
                UpdateCheckResult.UpToDate -> {
                    if (manual) emitToast("Aplikasi sudah menggunakan versi terbaru (v$currentVersionName)")
                }
                UpdateCheckResult.Offline -> {
                    if (manual) emitToast("Tidak ada koneksi internet untuk memeriksa pembaruan")
                }
                is UpdateCheckResult.Error -> {
                    if (manual) emitToast(result.message)
                }
            }
        }
    }

    fun startUpdateDownload(release: GitHubReleaseInfo) {
        updateDownloadJob?.cancel()
        _updateDialogState.value = UpdateDialogState.Downloading(
            release = release,
            downloadedBytes = 0L,
            totalBytes = release.apkSizeBytes
        )
        updateDownloadJob = viewModelScope.launch {
            val outcome = updateRepository.downloadApk(release) { progress ->
                _updateDialogState.value = UpdateDialogState.Downloading(
                    release = release,
                    downloadedBytes = progress.downloadedBytes,
                    totalBytes = progress.totalBytes
                )
            }
            outcome.fold(
                onSuccess = { apkFile ->
                    val needsPermission = !updateRepository.canRequestPackageInstalls()
                    _updateDialogState.value = UpdateDialogState.ReadyToInstall(
                        release = release,
                        apkFile = apkFile,
                        needsInstallPermission = needsPermission
                    )
                    if (!needsPermission) {
                        installDownloadedApk(apkFile)
                    }
                },
                onFailure = { err ->
                    if (err is kotlinx.coroutines.CancellationException) {
                        _updateDialogState.value = UpdateDialogState.Available(release)
                    } else {
                        _updateDialogState.value = UpdateDialogState.Error(
                            release = release,
                            message = err.message ?: "Gagal mengunduh file APK."
                        )
                    }
                }
            )
        }
    }

    fun cancelUpdateDownload() {
        val current = _updateDialogState.value
        updateDownloadJob?.cancel()
        if (current is UpdateDialogState.Downloading) {
            _updateDialogState.value = UpdateDialogState.Available(current.release)
        }
    }

    fun refreshInstallPermissionState() {
        val current = _updateDialogState.value
        if (current is UpdateDialogState.ReadyToInstall && current.needsInstallPermission) {
            if (updateRepository.canRequestPackageInstalls()) {
                _updateDialogState.value = current.copy(needsInstallPermission = false)
            }
        }
    }

    fun installDownloadedApk(apkFile: File) {
        val ok = updateRepository.launchApkInstaller(apkFile)
        if (!ok) {
            emitToast("Tidak dapat membuka installer APK")
        }
    }

    fun openReleaseInBrowser(release: GitHubReleaseInfo) {
        val ok = updateRepository.openReleasePage(release.htmlUrl)
        if (!ok) {
            emitToast("Gagal membuka halaman rilis GitHub")
        }
    }

    fun skipUpdateVersion(release: GitHubReleaseInfo) {
        viewModelScope.launch {
            preferencesRepository.setSkippedUpdateVersion(release.normalizedVersion)
            _updateDialogState.value = UpdateDialogState.Hidden
            emitToast("Pembaruan ${release.tagName} dilewati")
        }
    }

    fun dismissUpdateDialog() {
        if (_updateDialogState.value !is UpdateDialogState.Downloading) {
            _updateDialogState.value = UpdateDialogState.Hidden
        }
    }

    fun clearAllInteractions() {
        viewModelScope.launch {
            libraryRepository.clearAllInteractions()
            emitToast("Riwayat suka & favorit dibersihkan")
        }
    }

    private fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    private fun sortVideos(videos: List<LocalVideoItem>, order: SortOrder): List<LocalVideoItem> {
        return when (order) {
            SortOrder.NEWEST -> videos.sortedByDescending { it.lastModified }
            SortOrder.OLDEST -> videos.sortedBy { it.lastModified }
            SortOrder.DURATION_ASC -> videos.sortedBy { if (it.durationMs <= 0L) Long.MAX_VALUE else it.durationMs }
            SortOrder.DURATION_DESC -> videos.sortedByDescending { it.durationMs }
            SortOrder.SIZE_DESC -> videos.sortedByDescending { it.sizeBytes }
            SortOrder.SIZE_ASC -> videos.sortedBy { it.sizeBytes }
            SortOrder.NAME_ASC -> videos.sortedBy { it.fileName.lowercase() }
        }
    }

    class Factory(
        private val fileRepository: VideoFileRepository,
        private val libraryRepository: VideoLibraryRepository,
        private val preferencesRepository: PreferencesRepository,
        private val updateRepository: GitHubUpdateRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MonoReelViewModel(
                fileRepository = fileRepository,
                libraryRepository = libraryRepository,
                preferencesRepository = preferencesRepository,
                updateRepository = updateRepository
            ) as T
        }
    }
}
