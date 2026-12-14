package com.graphium.mediaplayer

import android.net.Uri
import java.util.Locale

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val mimeType: String,
    val relativePath: String,
) {
    val isMovie: Boolean
        get() = durationMs >= MOVIE_DURATION_MS ||
            folderName.contains("movie", ignoreCase = true) ||
            folderName.contains("film", ignoreCase = true) ||
            folderName.contains("cinema", ignoreCase = true) ||
            folderName.contains("series", ignoreCase = true)

    val resolutionTag: String
        get() {
            val shortSide = minOf(width, height)
            val longSide = maxOf(width, height)
            return when {
                shortSide >= 2160 || longSide >= 3840 -> "4K"
                shortSide >= 1440 || longSide >= 2560 -> "2K"
                shortSide >= 1080 || longSide >= 1920 -> "1080p"
                shortSide >= 720 || longSide >= 1280 -> "720p"
                shortSide >= 480 -> "480p"
                else -> ""
            }
        }

    companion object {
        private const val MOVIE_DURATION_MS = 10 * 60 * 1000L // 10+ minutes
    }
}

data class VideoFolder(
    val name: String,
    val videos: List<VideoItem>,
    val totalSizeBytes: Long,
    val coverUri: Uri,
)

enum class SortOrder {
    DATE_DESC,
    DATE_ASC,
    NAME_ASC,
    DURATION_DESC,
    SIZE_DESC,
}

object FormatUtils {
    fun formatDuration(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }
}
