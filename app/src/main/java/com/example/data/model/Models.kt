package com.example.data.model

import android.net.Uri

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Cerah"),
    DARK("Gelap")
}

enum class SortOrder(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    DURATION_ASC("Terpendek"),
    DURATION_DESC("Terpanjang"),
    SIZE_DESC("Terbesar"),
    SIZE_ASC("Terkecil"),
    NAME_ASC("Nama A–Z")
}

enum class DurationPreset(val label: String, val minMs: Long, val maxMs: Long?) {
    ALL("Semua", 0L, null),
    UNDER_ONE_MIN("< 1 Menit", 0L, 60_000L),
    ONE_TO_THREE_MIN("1–3 Menit", 60_000L, 180_000L),
    OVER_THREE_MIN("> 3 Menit", 180_000L, null),
    CUSTOM("Custom", 0L, null)
}

data class DurationFilter(
    val enabled: Boolean = false,
    val preset: DurationPreset = DurationPreset.ALL,
    val minSeconds: Int = 0,
    val maxSeconds: Int? = 60
) {
    val minMs: Long get() = minSeconds.coerceAtLeast(0) * 1000L
    val maxMs: Long? get() = maxSeconds?.coerceAtLeast(minSeconds)?.times(1000L)

    fun matches(durationMs: Long): Boolean {
        if (!enabled || preset == DurationPreset.ALL) return true
        // If video metadata duration hasn't been loaded yet, keep it visible unless strictly excluded
        if (durationMs <= 0L) return true
        val lower = minMs
        val upper = maxMs
        return durationMs >= lower && (upper == null || durationMs <= upper)
    }

    fun summaryLabel(): String {
        if (!enabled || preset == DurationPreset.ALL) return "Semua durasi"
        return when (preset) {
            DurationPreset.UNDER_ONE_MIN -> "< 1 mnt"
            DurationPreset.ONE_TO_THREE_MIN -> "1–3 mnt"
            DurationPreset.OVER_THREE_MIN -> "> 3 mnt"
            DurationPreset.CUSTOM -> {
                val minText = formatCompactSeconds(minSeconds)
                val maxText = maxSeconds?.let { formatCompactSeconds(it) } ?: "∞"
                "$minText – $maxText"
            }
            DurationPreset.ALL -> "Semua durasi"
        }
    }

    private fun formatCompactSeconds(totalSeconds: Int): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return if (m > 0 && s > 0) "${m}m${s}d"
        else if (m > 0) "${m}m"
        else "${s}d"
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val durationFilter: DurationFilter = DurationFilter(),
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val autoScroll: Boolean = false,
    val defaultLoop: Boolean = true,
    val defaultMuted: Boolean = false,
    val defaultSpeed: Float = 1.0f,
    val keepScreenOn: Boolean = true
)

data class LinkedFolder(
    val treeUri: String,
    val displayName: String,
    val addedAt: Long,
    val lastVideoCount: Int = 0
)

data class FolderSummary(
    val name: String,
    val videoCount: Int,
    val isSafLinked: Boolean = false
)

data class LocalVideoItem(
    val uriString: String,
    val documentId: String,
    val folderTreeUri: String,
    val folderName: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val isLiked: Boolean = false,
    val isFavorite: Boolean = false,
    val collectionName: String = "Favorit",
    val likedAt: Long = 0L,
    val isFromMediaStore: Boolean = false,
    val relativePath: String = ""
) {
    val uri: Uri get() = Uri.parse(uriString)
    val displayTitle: String
        get() = fileName.substringBeforeLast('.').ifBlank { fileName }
}

data class VideoMetadataDetail(
    val fileName: String,
    val folderName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val bitrateBps: Long,
    val frameRate: Float?,
    val lastModified: Long,
    val readableLocation: String
)

data class LibraryStats(
    val totalVideos: Int = 0,
    val totalFolders: Int = 0,
    val likedCount: Int = 0,
    val favoriteCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val totalDurationMs: Long = 0L
)
