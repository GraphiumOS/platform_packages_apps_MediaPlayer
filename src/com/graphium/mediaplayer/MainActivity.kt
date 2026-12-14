package com.graphium.mediaplayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.graphium.mediaplayer.ui.screens.MediaLibraryScreen
import com.graphium.mediaplayer.ui.theme.GraphiumMediaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * GraphiumOS Media Player library in Jetpack Compose using the Pixel + Graphium
 * Expressive Material 3 design language.
 */
class MainActivity : AppCompatActivity() {

    private var allVideos by mutableStateOf<List<VideoItem>>(emptyList())
    private var isLoading by mutableStateOf(false)
    private var hasPermission by mutableStateOf(false)
    private var favoritesSet by mutableStateOf<Set<String>>(emptySet())
    private var watchRecords by mutableStateOf<Map<String, PlaybackStore.WatchRecord>>(emptyMap())
    private var lastPlayed by mutableStateOf<Pair<Uri, String>?>(null)

    private var gridMode by mutableStateOf(true)
    private var sortOrder by mutableStateOf(SortOrder.DATE_DESC)
    private var themeMode by mutableStateOf(PlaybackStore.MediaThemeMode.SYSTEM)
    private var dynamicColor by mutableStateOf(false)
    private var bgAudioEnabled by mutableStateOf(false)
    private var autoPopupEnabled by mutableStateOf(false)
    private var hasOverlayPermission by mutableStateOf(false)
    private var defaultSpeed by mutableFloatStateOf(1.0f)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = hasVideoPermission()
        if (granted || hasPermission) loadLibrary()
    }

    private val pickVideoLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}
            launchSingleUri(uri, uri.lastPathSegment ?: "Video")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        syncStoreState()

        setContent {
            GraphiumMediaTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MediaLibraryScreen(
                        allVideos = allVideos,
                        isLoading = isLoading,
                        hasPermission = hasPermission,
                        favoritesSet = favoritesSet,
                        watchRecords = watchRecords,
                        lastPlayed = lastPlayed,
                        gridMode = gridMode,
                        sortOrder = sortOrder,
                        themeMode = themeMode,
                        dynamicColor = dynamicColor,
                        bgAudioEnabled = bgAudioEnabled,
                        autoPopupEnabled = autoPopupEnabled,
                        hasOverlayPermission = hasOverlayPermission,
                        defaultSpeed = defaultSpeed,
                        onRefresh = { loadLibrary() },
                        onRequestPermission = { requestVideoPermission() },
                        onToggleGridMode = {
                            gridMode = !gridMode
                            PlaybackStore.setGridMode(this, gridMode)
                        },
                        onSelectSortOrder = { order ->
                            sortOrder = order
                            PlaybackStore.setSortOrder(this, order)
                        },
                        onSelectThemeMode = { mode ->
                            themeMode = mode
                            PlaybackStore.setThemeMode(this, mode)
                        },
                        onToggleDynamicColor = { enabled ->
                            dynamicColor = enabled
                            PlaybackStore.setDynamicColorEnabled(this, enabled)
                        },
                        onToggleBgAudio = { enabled ->
                            bgAudioEnabled = enabled
                            PlaybackStore.setBackgroundAudioEnabled(this, enabled)
                        },
                        onToggleAutoPopup = { enabled ->
                            autoPopupEnabled = enabled
                            PlaybackStore.setAutoPopupEnabled(this, enabled)
                            if (enabled && !Settings.canDrawOverlays(this)) {
                                requestOverlayPermission()
                            }
                        },
                        onSelectDefaultSpeed = { spd ->
                            defaultSpeed = spd
                            PlaybackStore.setPlaybackSpeed(this, spd)
                        },
                        onPlayPlaylist = { list, idx -> launchPlaylist(list, idx) },
                        onPlayFloating = { list, idx -> launchFloatingPlaylist(list, idx) },
                        onPlaySingleUri = { uri, title -> launchSingleUri(uri, title) },
                        onPickFile = { pickVideoLauncher.launch(arrayOf("video/*", "audio/*")) },
                        onToggleFavorite = { item ->
                            PlaybackStore.toggleFavorite(this, item.uri)
                            favoritesSet = PlaybackStore.getFavorites(this)
                        },
                        onSetFavoritesBatch = { items, makeFav ->
                            items.forEach { item ->
                                val isFav = PlaybackStore.isFavorite(this, item.uri)
                                if (isFav != makeFav) {
                                    PlaybackStore.toggleFavorite(this, item.uri)
                                }
                            }
                            favoritesSet = PlaybackStore.getFavorites(this)
                            Toast.makeText(
                                this,
                                if (makeFav) "Added ${items.size} to favorites" else "Removed ${items.size} from favorites",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onShareVideo = { item -> shareVideos(listOf(item)) },
                        onShareVideos = { items -> shareVideos(items) },
                        onDeleteVideos = { items ->
                            var deleted = 0
                            items.forEach { item ->
                                if (VideoRepository.deleteVideo(this, item)) {
                                    PlaybackStore.removeRecord(this, item.uri)
                                    deleted++
                                }
                            }
                            if (deleted > 0) {
                                Toast.makeText(
                                    this,
                                    if (deleted == 1) getString(R.string.deleted_toast) else "Deleted $deleted videos",
                                    Toast.LENGTH_SHORT,
                                ).show()
                                syncStoreState()
                                loadLibrary()
                            } else {
                                Toast.makeText(this, R.string.delete_failed_toast, Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        syncStoreState()
        if (hasPermission) loadLibrary()
    }

    private fun syncStoreState() {
        hasPermission = hasVideoPermission()
        gridMode = PlaybackStore.isGridMode(this)
        sortOrder = PlaybackStore.getSortOrder(this)
        themeMode = PlaybackStore.getThemeMode(this)
        dynamicColor = PlaybackStore.isDynamicColorEnabled(this)
        bgAudioEnabled = PlaybackStore.isBackgroundAudioEnabled(this)
        autoPopupEnabled = PlaybackStore.isAutoPopupEnabled(this)
        hasOverlayPermission = Settings.canDrawOverlays(this)
        defaultSpeed = PlaybackStore.getPlaybackSpeed(this)
        favoritesSet = PlaybackStore.getFavorites(this)
        watchRecords = PlaybackStore.getAllRecords(this).associateBy { it.uri }
        lastPlayed = PlaybackStore.getLastPlayed(this)
    }

    private fun hasVideoPermission(): Boolean =
        Environment.isExternalStorageManager() ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestVideoPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionLauncher.launch(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            try {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                        .setData(Uri.parse("package:$packageName"))
                )
            } catch (_: Exception) {
                requestPermissionLauncher.launch(Manifest.permission.READ_MEDIA_VIDEO)
            }
        }
    }

    private fun loadLibrary() {
        lifecycleScope.launch {
            isLoading = true
            val videos = withContext(Dispatchers.IO) {
                VideoRepository.loadAllVideos(this@MainActivity)
            }
            allVideos = videos
            isLoading = false
        }
    }

    private fun shareVideos(items: List<VideoItem>) {
        if (items.isEmpty()) return
        val intent = if (items.size == 1) {
            val item = items.first()
            Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType
                putExtra(Intent.EXTRA_STREAM, item.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val uris = ArrayList(items.map { it.uri })
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val title = if (items.size == 1) items.first().title else "Share ${items.size} videos"
        startActivity(Intent.createChooser(intent, title))
    }

    private fun launchPlaylist(list: List<VideoItem>, startIndex: Int) {
        PlaylistHolder.items = list
        startActivity(
            Intent(this, PlayerActivity::class.java)
                .putExtra(PlayerActivity.EXTRA_POSITION, startIndex)
        )
    }

    private fun launchFloatingPlaylist(list: List<VideoItem>, startIndex: Int) {
        if (list.isEmpty()) return
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            return
        }
        val safeIdx = startIndex.coerceIn(0, list.lastIndex)
        val startItem = list[safeIdx]
        val handoff = PlaybackHandoff(
            entries = list.map { PlayableEntry(it.title, it.uri, it.mimeType) },
            index = safeIdx,
            positionMs = PlaybackStore.getResumePosition(this, startItem.uri),
            speed = PlaybackStore.getPlaybackSpeed(this),
            playWhenReady = true,
        )
        FloatingPlayerService.start(this, handoff)
        moveTaskToBack(true)
    }

    private fun requestOverlayPermission() {
        Toast.makeText(
            this,
            "Enable \"Display over other apps\" for Media Player",
            Toast.LENGTH_LONG,
        ).show()
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"),
                )
            )
        }
    }

    private fun launchSingleUri(uri: Uri, title: String) {
        PlaylistHolder.items = emptyList()
        startActivity(
            Intent(this, PlayerActivity::class.java)
                .setData(uri)
                .putExtra(PlayerActivity.EXTRA_TITLE, title)
        )
    }
}
