package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatDurationSummary(durationMs: Long): String {
    if (durationMs <= 0L) return "0 mnt"
    val totalMinutes = durationMs / 60_000L
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return when {
        hours > 0 -> "${hours}j ${mins}m"
        totalMinutes > 0 -> "${totalMinutes} mnt"
        else -> "${durationMs / 1000L} dtk"
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun formatDate(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Tidak diketahui"
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
    return formatter.format(Date(timestampMs))
}

fun formatBitrate(bps: Long): String {
    if (bps <= 0L) return "—"
    val mbps = bps / 1_000_000.0
    return if (mbps >= 1.0) {
        String.format(Locale.US, "%.1f Mbps", mbps)
    } else {
        "${bps / 1000L} kbps"
    }
}

fun formatSpeed(speed: Float): String {
    return if (abs(speed - speed.toInt()) < 0.01f) {
        "${speed.toInt()}.0x"
    } else {
        "${String.format(Locale.US, "%.2f", speed).trimEnd('0')}x"
    }
}

fun formatAspectRatio(width: Int, height: Int): String {
    if (width <= 0 || height <= 0) return "—"
    fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
    val d = gcd(width, height)
    val rw = width / d
    val rh = height / d
    return if (rw > 40 || rh > 40) {
        String.format(Locale.US, "%.2f:1", width.toFloat() / height.toFloat())
    } else {
        "$rw:$rh"
    }
}
