package com.graphium.mediaplayer

import android.net.Uri
import androidx.media3.common.Player

data class PlayableEntry(
    val title: String,
    val uri: Uri,
    val mime: String = "video/*",
    var externalSubUri: Uri? = null,
)

data class PlaybackHandoff(
    val entries: List<PlayableEntry>,
    val index: Int = 0,
    val positionMs: Long = 0L,
    val speed: Float = 1.0f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playWhenReady: Boolean = true,
)

/** Holds active playlists and seamless handoff state between [MainActivity], [PlayerActivity], and [FloatingPlayerService]. */
object PlaylistHolder {
    var items: List<VideoItem> = emptyList()
    var pendingHandoff: PlaybackHandoff? = null
}
