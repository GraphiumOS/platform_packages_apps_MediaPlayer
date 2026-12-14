package com.graphium.mediaplayer

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import android.util.Log

/** Scans all videos and movies from Android MediaStore. */
object VideoRepository {

    private const val TAG = "VideoRepository"

    fun loadAllVideos(context: Context): List<VideoItem> {
        val items = mutableListOf<VideoItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.RELATIVE_PATH,
        )
        try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC",
            )?.use { c ->
                val idxId = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val idxName = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val idxBucket = c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val idxDuration = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val idxSize = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val idxWidth = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val idxHeight = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val idxDate = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val idxMime = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val idxRelPath = c.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH)

                while (c.moveToNext()) {
                    val id = c.getLong(idxId)
                    val rawName = c.getString(idxName) ?: "Video"
                    val cleanTitle = rawName.substringBeforeLast('.')
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    items += VideoItem(
                        id = id,
                        uri = uri,
                        title = cleanTitle.ifBlank { rawName },
                        folderName = c.getString(idxBucket) ?: "Internal storage",
                        durationMs = c.getLong(idxDuration),
                        sizeBytes = c.getLong(idxSize),
                        width = c.getInt(idxWidth),
                        height = c.getInt(idxHeight),
                        dateAddedSec = c.getLong(idxDate),
                        mimeType = c.getString(idxMime) ?: "video/*",
                        relativePath = c.getString(idxRelPath) ?: "",
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query videos", e)
        }
        return items
    }

    fun groupFolders(videos: List<VideoItem>): List<VideoFolder> =
        videos.groupBy { it.folderName }
            .map { (name, list) ->
                VideoFolder(
                    name = name,
                    videos = list,
                    totalSizeBytes = list.sumOf { it.sizeBytes },
                    coverUri = list.first().uri,
                )
            }
            .sortedByDescending { it.videos.size }

    fun sortVideos(videos: List<VideoItem>, order: SortOrder): List<VideoItem> = when (order) {
        SortOrder.DATE_DESC -> videos.sortedByDescending { it.dateAddedSec }
        SortOrder.DATE_ASC -> videos.sortedBy { it.dateAddedSec }
        SortOrder.NAME_ASC -> videos.sortedBy { it.title.lowercase() }
        SortOrder.DURATION_DESC -> videos.sortedByDescending { it.durationMs }
        SortOrder.SIZE_DESC -> videos.sortedByDescending { it.sizeBytes }
    }

    fun deleteVideo(context: Context, item: VideoItem): Boolean = try {
        context.contentResolver.delete(item.uri, null, null) > 0
    } catch (e: Exception) {
        Log.w(TAG, "Failed to delete ${item.uri}", e)
        false
    }
}
