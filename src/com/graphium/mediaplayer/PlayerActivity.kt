package com.graphium.mediaplayer

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Rational
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.graphium.mediaplayer.ui.screens.CinemaPlayerOverlay
import com.graphium.mediaplayer.ui.screens.CinemaPlayerUiState
import com.graphium.mediaplayer.ui.screens.GestureHudKind
import com.graphium.mediaplayer.ui.screens.GestureHudState
import com.graphium.mediaplayer.ui.screens.PlayerSheetType
import com.graphium.mediaplayer.ui.screens.TrackChoice
import com.graphium.mediaplayer.ui.theme.GraphiumMediaTheme
import kotlin.math.abs

/**
 * Cinema video & movie player built on Media3 ExoPlayer with a Pixel + Graphium
 * Expressive Material 3 Compose HUD overlay.
 */
class PlayerActivity : AppCompatActivity() {

    private enum class GestureMode { NONE, BRIGHTNESS, VOLUME, SEEK }

    private lateinit var playerView: PlayerView
    private lateinit var gestureLayer: View

    private var player: ExoPlayer? = null
    private lateinit var audioManager: AudioManager
    private val handler = Handler(Looper.getMainLooper())

    private val items = mutableListOf<PlayableEntry>()
    private var startIndex = 0
    private var resumePositionMs = 0L
    private var currentSpeed = 1.0f
    private var initialRepeatMode = Player.REPEAT_MODE_OFF
    private var initialPlayWhenReady = true
    private var aspectIndex = 0
    private var isLandscapeLocked = false
    private var sleepEndOfVideo = false
    private var sleepEndMs = 0L
    private var handedOffToFloating = false
    private var pendingPopOutAfterPermission = false
    private var wasInPipMode = false

    private var audioTrackEntries: List<Pair<TrackGroup, Int>> = emptyList()
    private var subtitleTrackEntries: List<Pair<TrackGroup, Int>?> = emptyList()

    private var uiState by mutableStateOf(CinemaPlayerUiState())

    private val aspectModes = intArrayOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT,
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
        AspectRatioFrameLayout.RESIZE_MODE_FILL,
        AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH,
        AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT,
    )
    private val aspectLabels = intArrayOf(
        R.string.aspect_fit,
        R.string.aspect_fill,
        R.string.aspect_stretch,
        R.string.aspect_fixed_width,
        R.string.aspect_fixed_height,
    )

    private val hideControlsRunnable = Runnable { setControlsVisible(false) }
    private val hideUnlockRunnable = Runnable { uiState = uiState.copy(showUnlockButton = false) }
    private val hideGestureHudRunnable = Runnable { uiState = uiState.copy(gestureHud = null) }
    private val hideSeekLeftRunnable = Runnable { uiState = uiState.copy(flashSeekLeft = false) }
    private val hideSeekRightRunnable = Runnable { uiState = uiState.copy(flashSeekRight = false) }
    private val sleepPauseRunnable = Runnable {
        sleepEndMs = 0L
        uiState = uiState.copy(sleepBadge = null)
        player?.pause()
        Toast.makeText(this, R.string.sleep_timer_triggered, Toast.LENGTH_LONG).show()
    }

    private val progressUpdater = object : Runnable {
        override fun run() {
            updateProgressUi()
            handler.postDelayed(this, 350L)
        }
    }

    private val pickSubtitleLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) attachExternalSubtitle(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        FloatingPlayerService.stop(this)
        audioManager = getSystemService(AudioManager::class.java)
        currentSpeed = PlaybackStore.getPlaybackSpeed(this)
        uiState = uiState.copy(
            currentSpeed = currentSpeed,
            backgroundAudio = PlaybackStore.isBackgroundAudioEnabled(this),
            autoPopup = PlaybackStore.isAutoPopupEnabled(this),
            aspectLabel = getString(aspectLabels[aspectIndex]),
        )

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        playerView = PlayerView(this).apply {
            useController = false
            keepScreenOn = true
            setShutterBackgroundColor(Color.BLACK)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }

        gestureLayer = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }

        val dynamicColor = PlaybackStore.isDynamicColorEnabled(this)
        val composeOverlay = ComposeView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                GraphiumMediaTheme(
                    forceDark = true,
                    dynamicColor = dynamicColor,
                    syncSystemBars = false,
                ) {
                    CinemaPlayerOverlay(
                        state = uiState,
                        onBack = { finish() },
                        onPlayPause = {
                            val exo = player ?: return@CinemaPlayerOverlay
                            if (exo.isPlaying) exo.pause() else exo.play()
                            scheduleControlsAutoHide()
                        },
                        onSeekBy = { delta ->
                            seekBy(delta)
                            flashSeekBadge(left = delta < 0L)
                            scheduleControlsAutoHide()
                        },
                        onSeekTo = { posMs ->
                            player?.seekTo(posMs)
                            updateProgressUi()
                            scheduleControlsAutoHide()
                        },
                        onScrubStart = { handler.removeCallbacks(hideControlsRunnable) },
                        onPrev = {
                            saveCurrentProgress()
                            player?.seekToPreviousMediaItem()
                            scheduleControlsAutoHide()
                        },
                        onNext = {
                            saveCurrentProgress()
                            player?.seekToNextMediaItem()
                            scheduleControlsAutoHide()
                        },
                        onToggleLock = { locked -> setScreenLocked(locked) },
                        onCycleAspect = {
                            aspectIndex = (aspectIndex + 1) % aspectModes.size
                            applyAspectMode()
                            scheduleControlsAutoHide()
                        },
                        onToggleRotate = {
                            isLandscapeLocked = !isLandscapeLocked
                            requestedOrientation = if (isLandscapeLocked) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            }
                            scheduleControlsAutoHide()
                        },
                        onEnterPip = { enterPip() },
                        onPopOutFloating = { popOutToFloating(requestPermissionIfNeeded = true) },
                        onOpenSheet = { type -> openSheet(type) },
                        onDismissSheet = {
                            uiState = uiState.copy(activeSheet = PlayerSheetType.NONE)
                            scheduleControlsAutoHide()
                        },
                        onSelectSpeed = { spd ->
                            currentSpeed = spd
                            player?.playbackParameters = PlaybackParameters(currentSpeed)
                            PlaybackStore.setPlaybackSpeed(this@PlayerActivity, currentSpeed)
                            uiState = uiState.copy(currentSpeed = currentSpeed)
                        },
                        onSelectAudioTrack = { idx -> selectAudioTrack(idx) },
                        onSelectSubtitleTrack = { idx -> selectSubtitleTrack(idx) },
                        onPickExternalSubtitle = { pickSubtitleLauncher.launch(arrayOf("*/*")) },
                        onSelectSleepMinutes = { mins -> applySleepTimer(mins) },
                        onCycleRepeat = { cycleRepeatMode() },
                        onToggleBackgroundAudio = { enabled ->
                            PlaybackStore.setBackgroundAudioEnabled(this@PlayerActivity, enabled)
                            uiState = uiState.copy(backgroundAudio = enabled)
                            Toast.makeText(
                                this@PlayerActivity,
                                if (enabled) R.string.background_play_on else R.string.background_play_off,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onToggleAutoPopup = { enabled ->
                            PlaybackStore.setAutoPopupEnabled(this@PlayerActivity, enabled)
                            uiState = uiState.copy(autoPopup = enabled)
                            if (enabled && !Settings.canDrawOverlays(this@PlayerActivity)) {
                                requestOverlayPermission()
                            }
                            updatePipParams()
                        },
                        onShare = { shareCurrent() },
                    )
                }
            }
        }

        root.addView(playerView)
        root.addView(gestureLayer)
        root.addView(composeOverlay)
        setContentView(root)

        hideSystemBars()
        loadPlaylist(savedInstanceState)
        setupGestures()
        setupBackHandler()
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        uiState.activeSheet != PlayerSheetType.NONE -> {
                            uiState = uiState.copy(activeSheet = PlayerSheetType.NONE)
                            scheduleControlsAutoHide()
                        }
                        uiState.isLocked -> {
                            uiState = uiState.copy(showUnlockButton = true)
                            handler.removeCallbacks(hideUnlockRunnable)
                            handler.postDelayed(hideUnlockRunnable, 2500L)
                        }
                        !isInPictureInPictureMode && player?.isPlaying == true -> {
                            if (PlaybackStore.isAutoPopupEnabled(this@PlayerActivity) && Settings.canDrawOverlays(this@PlayerActivity)) {
                                popOutToFloating(requestPermissionIfNeeded = false)
                            } else if (packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
                                enterPip()
                            } else {
                                finish()
                            }
                        }
                        else -> finish()
                    }
                }
            },
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        FloatingPlayerService.stop(this)
        handedOffToFloating = false
        saveCurrentProgress()
        items.clear()
        loadPlaylist(null)
        prepareMediaItems()
    }

    override fun onResume() {
        super.onResume()
        if (pendingPopOutAfterPermission) {
            pendingPopOutAfterPermission = false
            if (Settings.canDrawOverlays(this)) {
                popOutToFloating(requestPermissionIfNeeded = false)
                return
            }
        }
        updatePipParams()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (handedOffToFloating || isFinishing || isInPictureInPictureMode || pendingPopOutAfterPermission) return
        val exo = player ?: return
        if (!exo.isPlaying) return
        if (PlaybackStore.isAutoPopupEnabled(this) && Settings.canDrawOverlays(this)) {
            popOutToFloating(requestPermissionIfNeeded = false)
        } else if (packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            enterPip()
        }
    }

    private fun loadPlaylist(state: Bundle?) {
        val handoff = if (intent.getBooleanExtra(EXTRA_FROM_FLOATING, false)) {
            PlaylistHolder.pendingHandoff?.also { PlaylistHolder.pendingHandoff = null }
        } else null

        if (handoff != null && handoff.entries.isNotEmpty()) {
            items.addAll(handoff.entries)
            startIndex = handoff.index.coerceIn(0, (items.size - 1).coerceAtLeast(0))
            resumePositionMs = handoff.positionMs
            currentSpeed = handoff.speed
            initialRepeatMode = handoff.repeatMode
            initialPlayWhenReady = handoff.playWhenReady
            uiState = uiState.copy(currentSpeed = currentSpeed, repeatMode = initialRepeatMode)
            return
        }

        val fromLibrary = PlaylistHolder.items
        val intentUri = intent.data
        if (intentUri == null && fromLibrary.isNotEmpty()) {
            for (v in fromLibrary) {
                items += PlayableEntry(v.title, v.uri, v.mimeType)
            }
            startIndex = intent.getIntExtra(EXTRA_POSITION, 0).coerceIn(0, (items.size - 1).coerceAtLeast(0))
        } else if (intentUri != null) {
            val title = intent.getStringExtra(EXTRA_TITLE) ?: resolveDisplayName(intentUri)
            val mime = intent.type ?: contentResolver.getType(intentUri) ?: "video/*"
            items += PlayableEntry(title, intentUri, mime)
            startIndex = 0
        }

        if (state != null) {
            startIndex = state.getInt(STATE_INDEX, startIndex).coerceIn(0, (items.size - 1).coerceAtLeast(0))
            resumePositionMs = state.getLong(STATE_POS, 0L)
        } else {
            val entry = items.getOrNull(startIndex)
            resumePositionMs = if (entry != null) PlaybackStore.getResumePosition(this, entry.uri) else 0L
        }

        if (items.isEmpty()) {
            Toast.makeText(this, R.string.nothing_to_play, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)
                    if (!name.isNullOrBlank()) return name.substringBeforeLast('.').ifBlank { name }
                }
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment?.substringBeforeLast('.')?.ifBlank { "Video" } ?: "Video"
    }

    private fun setupGestures() {
        val scaleDetector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    if (uiState.isLocked) return false
                    if (detector.scaleFactor > 1.08f && aspectIndex != 1) {
                        aspectIndex = 1
                        applyAspectMode()
                    } else if (detector.scaleFactor < 0.92f && aspectIndex != 0) {
                        aspectIndex = 0
                        applyAspectMode()
                    }
                    return true
                }
            },
        )

        val tapDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    if (uiState.isLocked) {
                        uiState = uiState.copy(showUnlockButton = true)
                        handler.removeCallbacks(hideUnlockRunnable)
                        handler.postDelayed(hideUnlockRunnable, 2500L)
                    } else {
                        setControlsVisible(!uiState.isControlsVisible)
                    }
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (uiState.isLocked) return true
                    val w = gestureLayer.width.coerceAtLeast(1)
                    val x = e.x
                    when {
                        x < w * 0.38f -> {
                            seekBy(-10_000L)
                            flashSeekBadge(left = true)
                        }
                        x > w * 0.62f -> {
                            seekBy(10_000L)
                            flashSeekBadge(left = false)
                        }
                        else -> {
                            val exo = player ?: return true
                            if (exo.isPlaying) exo.pause() else exo.play()
                            setControlsVisible(true)
                        }
                    }
                    return true
                }
            },
        )

        var mode = GestureMode.NONE
        var startX = 0f
        var startY = 0f
        var startBrightness = 0.5f
        var startVolume = 0
        var maxVolume = 15
        var startSeekPos = 0L
        var targetSeekPos = 0L
        val slop = dp(18).toFloat()

        gestureLayer.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            tapDetector.onTouchEvent(event)
            if (uiState.isLocked || scaleDetector.isInProgress) return@setOnTouchListener true

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    mode = GestureMode.NONE
                    startX = event.x
                    startY = event.y
                    val lpBright = window.attributes.screenBrightness
                    startBrightness = if (lpBright in 0f..1f) lpBright else 0.5f
                    maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    startSeekPos = player?.currentPosition ?: 0L
                    targetSeekPos = startSeekPos
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - startX
                    val dy = event.y - startY
                    if (mode == GestureMode.NONE && (abs(dx) > slop || abs(dy) > slop)) {
                        mode = if (abs(dx) > abs(dy)) {
                            GestureMode.SEEK
                        } else if (startX < gestureLayer.width / 2f) {
                            GestureMode.BRIGHTNESS
                        } else {
                            GestureMode.VOLUME
                        }
                    }
                    val viewH = gestureLayer.height.coerceAtLeast(1).toFloat()
                    val viewW = gestureLayer.width.coerceAtLeast(1).toFloat()
                    when (mode) {
                        GestureMode.BRIGHTNESS -> {
                            val delta = (-dy / (viewH * 0.65f))
                            val next = (startBrightness + delta).coerceIn(0.05f, 1.0f)
                            val lp = window.attributes
                            lp.screenBrightness = next
                            window.attributes = lp
                            val pct = (next * 100f).toInt()
                            showGestureHud(GestureHudKind.BRIGHTNESS, "$pct%", pct)
                        }
                        GestureMode.VOLUME -> {
                            val delta = (-dy / (viewH * 0.65f)) * maxVolume
                            val next = (startVolume + delta).toInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                            val pct = ((next.toFloat() / maxVolume) * 100f).toInt()
                            showGestureHud(GestureHudKind.VOLUME, "$pct%", pct)
                        }
                        GestureMode.SEEK -> {
                            val dur = player?.duration?.takeIf { it > 0 } ?: 0L
                            val seekDeltaMs = ((dx / viewW) * 120_000f).toLong()
                            targetSeekPos = (startSeekPos + seekDeltaMs).coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
                            val diffSec = (targetSeekPos - startSeekPos) / 1000L
                            val sign = if (diffSec >= 0) "+" else ""
                            val label = "${sign}${diffSec}s\n${FormatUtils.formatDuration(targetSeekPos)} / ${FormatUtils.formatDuration(dur)}"
                            showGestureHud(
                                if (diffSec >= 0) GestureHudKind.SEEK_FWD else GestureHudKind.SEEK_REW,
                                label,
                                null,
                            )
                        }
                        GestureMode.NONE -> Unit
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (mode == GestureMode.SEEK) {
                        player?.seekTo(targetSeekPos)
                    }
                    if (mode != GestureMode.NONE) {
                        handler.removeCallbacks(hideGestureHudRunnable)
                        handler.postDelayed(hideGestureHudRunnable, 600L)
                    }
                    mode = GestureMode.NONE
                }
            }
            true
        }
    }

    private fun showGestureHud(kind: GestureHudKind, label: String, percent: Int?) {
        handler.removeCallbacks(hideGestureHudRunnable)
        uiState = uiState.copy(gestureHud = GestureHudState(kind, label, percent))
    }

    private fun flashSeekBadge(left: Boolean) {
        if (left) {
            uiState = uiState.copy(flashSeekLeft = true)
            handler.removeCallbacks(hideSeekLeftRunnable)
            handler.postDelayed(hideSeekLeftRunnable, 650L)
        } else {
            uiState = uiState.copy(flashSeekRight = true)
            handler.removeCallbacks(hideSeekRightRunnable)
            handler.postDelayed(hideSeekRightRunnable, 650L)
        }
    }

    // ---- Player Lifecycle ----

    override fun onStart() {
        super.onStart()
        if (items.isEmpty()) return
        if (player == null) initPlayer()
        handler.post(progressUpdater)
    }

    override fun onPause() {
        super.onPause()
        saveCurrentProgress()
        if (!isInPictureInPictureMode && !PlaybackStore.isBackgroundAudioEnabled(this)) {
            player?.pause()
        }
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(progressUpdater)
        saveCurrentProgress()
        val closedFromPip = (wasInPipMode || isInPictureInPictureMode) && !isChangingConfigurations
        if (closedFromPip) {
            wasInPipMode = false
            player?.pause()
            releasePlayer()
            if (!isFinishing) finish()
            return
        }
        if (!PlaybackStore.isBackgroundAudioEnabled(this) || isFinishing) {
            releasePlayer()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releasePlayer()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_INDEX, player?.currentMediaItemIndex ?: startIndex)
        outState.putLong(STATE_POS, player?.currentPosition ?: resumePositionMs)
    }

    private fun initPlayer() {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val exo = ExoPlayer.Builder(this)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo.setAudioAttributes(attrs, true)
        exo.playbackParameters = PlaybackParameters(currentSpeed)
        exo.repeatMode = initialRepeatMode
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                uiState = uiState.copy(isPlaying = isPlaying)
                if (isPlaying) scheduleControlsAutoHide() else handler.removeCallbacks(hideControlsRunnable)
                updatePipParams()
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                showCurrentMetadata()
                updatePipParams()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (sleepEndOfVideo && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    sleepEndOfVideo = false
                    uiState = uiState.copy(sleepBadge = null)
                    exo.pause()
                    Toast.makeText(this@PlayerActivity, R.string.sleep_timer_triggered, Toast.LENGTH_LONG).show()
                }
                showCurrentMetadata()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && sleepEndOfVideo) {
                    sleepEndOfVideo = false
                    uiState = uiState.copy(sleepBadge = null)
                }
                updateProgressUi()
                showCurrentMetadata()
            }

            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(this@PlayerActivity, R.string.cannot_play_file, Toast.LENGTH_SHORT).show()
                if (exo.hasNextMediaItem()) {
                    exo.seekToNextMediaItem()
                    exo.prepare()
                }
            }
        })
        player = exo
        playerView.player = exo
        prepareMediaItems()
        setControlsVisible(true)
    }

    private fun prepareMediaItems() {
        val exo = player ?: return
        exo.setMediaItems(items.map { buildMediaItem(it) }, startIndex, resumePositionMs)
        exo.prepare()
        exo.playWhenReady = initialPlayWhenReady
        showCurrentMetadata()
    }

    private fun releasePlayer() {
        player?.let {
            startIndex = it.currentMediaItemIndex
            resumePositionMs = it.currentPosition
            it.release()
        }
        playerView.player = null
        player = null
    }

    private fun buildMediaItem(entry: PlayableEntry): MediaItem {
        val b = MediaItem.Builder()
            .setUri(entry.uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(entry.title).build())
        val sub = entry.externalSubUri
        if (sub != null) {
            val subMime = when {
                sub.toString().endsWith(".vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
                sub.toString().endsWith(".ass", ignoreCase = true) ||
                    sub.toString().endsWith(".ssa", ignoreCase = true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(sub)
                .setMimeType(subMime)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            b.setSubtitleConfigurations(listOf(subConfig))
        }
        return b.build()
    }

    private fun saveCurrentProgress() {
        val exo = player ?: return
        val entry = items.getOrNull(exo.currentMediaItemIndex) ?: return
        val dur = exo.duration
        if (dur > 0L) {
            PlaybackStore.saveProgress(this, entry.uri, entry.title, exo.currentPosition, dur)
        }
    }

    private fun showCurrentMetadata() {
        val idx = player?.currentMediaItemIndex ?: startIndex
        val entry = items.getOrNull(idx) ?: return
        val parts = mutableListOf<String>()
        if (items.size > 1) parts += "${idx + 1} / ${items.size}"
        val vf = player?.videoFormat
        if (vf != null && vf.width > 0 && vf.height > 0) {
            parts += "${vf.width}×${vf.height}"
        }
        uiState = uiState.copy(
            title = entry.title,
            subtitle = parts.joinToString(" · "),
            hasPlaylist = items.size > 1,
        )
    }

    private fun updateProgressUi() {
        val exo = player ?: return
        val dur = exo.duration.coerceAtLeast(0L)
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val badge = when {
            sleepEndMs > 0L -> {
                val rem = ((sleepEndMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
                "Sleep ${rem + 1}m"
            }
            sleepEndOfVideo -> "Sleep: End"
            else -> null
        }
        uiState = uiState.copy(
            positionMs = pos,
            durationMs = dur,
            sleepBadge = badge,
        )
    }

    private fun seekBy(deltaMs: Long) {
        val exo = player ?: return
        val dur = exo.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        exo.seekTo((exo.currentPosition + deltaMs).coerceIn(0L, dur))
        updateProgressUi()
    }

    private fun setControlsVisible(visible: Boolean) {
        if (isInPictureInPictureMode) {
            uiState = uiState.copy(isControlsVisible = false)
            return
        }
        uiState = uiState.copy(isControlsVisible = visible)
        if (visible) {
            scheduleControlsAutoHide()
        } else {
            handler.removeCallbacks(hideControlsRunnable)
            hideSystemBars()
        }
    }

    private fun scheduleControlsAutoHide() {
        handler.removeCallbacks(hideControlsRunnable)
        if (player?.isPlaying == true && uiState.activeSheet == PlayerSheetType.NONE) {
            handler.postDelayed(hideControlsRunnable, 4000L)
        }
    }

    private fun setScreenLocked(locked: Boolean) {
        if (locked) {
            uiState = uiState.copy(isLocked = true, isControlsVisible = false, showUnlockButton = true)
            handler.removeCallbacks(hideUnlockRunnable)
            handler.postDelayed(hideUnlockRunnable, 2000L)
            Toast.makeText(this, R.string.screen_locked, Toast.LENGTH_SHORT).show()
        } else {
            uiState = uiState.copy(isLocked = false, showUnlockButton = false, isControlsVisible = true)
            scheduleControlsAutoHide()
            Toast.makeText(this, R.string.screen_unlocked, Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyAspectMode() {
        playerView.resizeMode = aspectModes[aspectIndex]
        val label = getString(aspectLabels[aspectIndex])
        uiState = uiState.copy(aspectLabel = label)
        showGestureHud(GestureHudKind.ASPECT, label, null)
        handler.removeCallbacks(hideGestureHudRunnable)
        handler.postDelayed(hideGestureHudRunnable, 900L)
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

    private fun popOutToFloating(requestPermissionIfNeeded: Boolean) {
        if (!Settings.canDrawOverlays(this)) {
            if (requestPermissionIfNeeded) {
                pendingPopOutAfterPermission = true
                requestOverlayPermission()
            }
            return
        }
        val exo = player ?: return
        if (items.isEmpty()) return
        handedOffToFloating = true
        val handoff = PlaybackHandoff(
            entries = items.toList(),
            index = exo.currentMediaItemIndex.coerceIn(0, items.lastIndex),
            positionMs = exo.currentPosition.coerceAtLeast(0L),
            speed = currentSpeed,
            repeatMode = exo.repeatMode,
            playWhenReady = exo.isPlaying || exo.playWhenReady,
        )
        releasePlayer()
        FloatingPlayerService.start(this, handoff)
        finish()
    }

    private fun buildPipParams(autoEnter: Boolean): PictureInPictureParams {
        val vf = player?.videoFormat
        val ratio = if (vf != null && vf.width > 0 && vf.height > 0) {
            val r = vf.width.toFloat() / vf.height.toFloat()
            when {
                r > 2.35f -> Rational(235, 100)
                r < 0.45f -> Rational(45, 100)
                else -> Rational(vf.width, vf.height)
            }
        } else {
            Rational(16, 9)
        }
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setAutoEnterEnabled(autoEnter)
            .setSeamlessResizeEnabled(true)
        if (::playerView.isInitialized && playerView.isAttachedToWindow) {
            val rect = Rect()
            if (playerView.getGlobalVisibleRect(rect) && !rect.isEmpty) {
                builder.setSourceRectHint(rect)
            }
        }
        return builder.build()
    }

    private fun updatePipParams() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val useFloatingInstead = PlaybackStore.isAutoPopupEnabled(this) && Settings.canDrawOverlays(this)
        val shouldAutoEnterPip = !handedOffToFloating &&
            !pendingPopOutAfterPermission &&
            !useFloatingInstead &&
            player?.isPlaying == true
        runCatching { setPictureInPictureParams(buildPipParams(autoEnter = shouldAutoEnterPip)) }
    }

    private fun enterPip() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            Toast.makeText(this, R.string.pip_unsupported, Toast.LENGTH_SHORT).show()
            return
        }
        uiState = uiState.copy(isControlsVisible = false, activeSheet = PlayerSheetType.NONE)
        enterPictureInPictureMode(buildPipParams(autoEnter = true))
    }

    override fun onPictureInPictureModeChanged(isInPip: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPip, newConfig)
        if (isInPip) {
            wasInPipMode = true
            uiState = uiState.copy(
                isInPip = true,
                isControlsVisible = false,
                gestureHud = null,
                showUnlockButton = false,
                activeSheet = PlayerSheetType.NONE,
            )
        } else {
            wasInPipMode = false
            uiState = uiState.copy(isInPip = false)
            if (lifecycle.currentState == Lifecycle.State.CREATED) {
                // User dismissed/closed the PiP window via X or swipe-away
                saveCurrentProgress()
                player?.pause()
                releasePlayer()
                if (!isFinishing) finish()
                return
            }
            if (!uiState.isLocked) setControlsVisible(true)
        }
    }

    private fun hideSystemBars() {
        val ctrl = WindowInsetsControllerCompat(window, window.decorView)
        ctrl.hide(WindowInsetsCompat.Type.systemBars())
        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    // ---- Modal Sheet Preparation ----

    private fun openSheet(type: PlayerSheetType) {
        handler.removeCallbacks(hideControlsRunnable)
        when (type) {
            PlayerSheetType.AUDIO -> {
                val exo = player
                val choices = mutableListOf<TrackChoice>()
                val pairs = mutableListOf<Pair<TrackGroup, Int>>()
                if (exo != null) {
                    for (group in exo.currentTracks.groups) {
                        if (group.type != C.TRACK_TYPE_AUDIO) continue
                        for (i in 0 until group.length) {
                            if (!group.isTrackSupported(i)) continue
                            val fmt = group.getTrackFormat(i)
                            val label = buildString {
                                append(fmt.label ?: fmt.language?.uppercase() ?: "Audio ${choices.size + 1}")
                                if (fmt.channelCount > 0) append(" (${fmt.channelCount}ch)")
                            }
                            choices += TrackChoice(label, group.isTrackSelected(i))
                            pairs += (group.mediaTrackGroup to i)
                        }
                    }
                }
                audioTrackEntries = pairs
                uiState = uiState.copy(audioTracks = choices, activeSheet = type)
            }

            PlayerSheetType.SUBTITLES -> {
                val exo = player
                val choices = mutableListOf<TrackChoice>()
                val pairs = mutableListOf<Pair<TrackGroup, Int>?>()
                var anySelected = false
                if (exo != null) {
                    for (group in exo.currentTracks.groups) {
                        if (group.type != C.TRACK_TYPE_TEXT) continue
                        for (i in 0 until group.length) {
                            if (!group.isTrackSupported(i)) continue
                            val fmt = group.getTrackFormat(i)
                            val name = fmt.label ?: fmt.language?.uppercase() ?: "Subtitle ${choices.size + 1}"
                            val sel = group.isTrackSelected(i)
                            if (sel) anySelected = true
                            choices += TrackChoice(name, sel)
                            pairs += (group.mediaTrackGroup to i)
                        }
                    }
                }
                val finalChoices = listOf(TrackChoice(getString(R.string.subtitles_off), !anySelected)) + choices
                subtitleTrackEntries = listOf(null) + pairs
                uiState = uiState.copy(subtitleTracks = finalChoices, activeSheet = type)
            }

            PlayerSheetType.INFO -> {
                val exo = player
                val entry = items.getOrNull(exo?.currentMediaItemIndex ?: startIndex)
                val vf = exo?.videoFormat
                val af = exo?.audioFormat
                val rows = buildList {
                    add("Duration" to FormatUtils.formatDuration(exo?.duration ?: 0L))
                    if (vf != null) {
                        val vText = buildString {
                            append("${vf.width} × ${vf.height}")
                            if (vf.frameRate > 0f) append(" @ ${"%.1f".format(vf.frameRate)} fps")
                            if (!vf.sampleMimeType.isNullOrBlank()) append(" (${vf.sampleMimeType})")
                        }
                        add("Video" to vText)
                    }
                    if (af != null) {
                        val aText = buildString {
                            if (af.channelCount > 0) append("${af.channelCount} ch ")
                            if (af.sampleRate > 0) append("${af.sampleRate} Hz ")
                            if (!af.sampleMimeType.isNullOrBlank()) append("(${af.sampleMimeType})")
                        }.trim()
                        if (aText.isNotEmpty()) add("Audio" to aText)
                    }
                    if (entry != null) add("Source URI" to entry.uri.toString())
                }
                uiState = uiState.copy(mediaInfoRows = rows, activeSheet = type)
            }

            else -> {
                uiState = uiState.copy(activeSheet = type)
            }
        }
    }

    private fun selectAudioTrack(index: Int) {
        val exo = player ?: return
        val (tg, trackIdx) = audioTrackEntries.getOrNull(index) ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .addOverride(TrackSelectionOverride(tg, trackIdx))
            .build()
    }

    private fun selectSubtitleTrack(index: Int) {
        val exo = player ?: return
        if (index == 0) {
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            return
        }
        val (tg, trackIdx) = subtitleTrackEntries.getOrNull(index) ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .addOverride(TrackSelectionOverride(tg, trackIdx))
            .build()
    }

    private fun attachExternalSubtitle(subUri: Uri) {
        val exo = player ?: return
        val idx = exo.currentMediaItemIndex
        val entry = items.getOrNull(idx) ?: return
        entry.externalSubUri = subUri
        val pos = exo.currentPosition
        val wasPlaying = exo.isPlaying
        exo.replaceMediaItem(idx, buildMediaItem(entry))
        exo.seekTo(idx, pos)
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        exo.playWhenReady = wasPlaying
        Toast.makeText(this, "Subtitle loaded", Toast.LENGTH_SHORT).show()
    }

    private fun cycleRepeatMode() {
        val exo = player ?: return
        val next = when (exo.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        exo.repeatMode = next
        uiState = uiState.copy(repeatMode = next)
        val msg = when (next) {
            Player.REPEAT_MODE_ONE -> R.string.repeat_one
            Player.REPEAT_MODE_ALL -> R.string.repeat_all
            else -> R.string.repeat_off
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun applySleepTimer(mins: Int) {
        handler.removeCallbacks(sleepPauseRunnable)
        sleepEndOfVideo = false
        sleepEndMs = 0L
        var badge: String? = null
        val label = when {
            mins > 0 -> {
                val delay = mins * 60_000L
                sleepEndMs = System.currentTimeMillis() + delay
                handler.postDelayed(sleepPauseRunnable, delay)
                badge = "Sleep ${mins}m"
                "$mins min"
            }
            mins == -1 -> {
                sleepEndOfVideo = true
                badge = "Sleep: End"
                getString(R.string.sleep_timer_end_of_video)
            }
            else -> getString(R.string.sleep_timer_off)
        }
        uiState = uiState.copy(sleepBadge = badge)
        Toast.makeText(this, getString(R.string.sleep_timer_set, label), Toast.LENGTH_SHORT).show()
    }

    private fun shareCurrent() {
        val entry = items.getOrNull(player?.currentMediaItemIndex ?: startIndex) ?: return
        val i = Intent(Intent.ACTION_SEND).apply {
            type = entry.mime
            putExtra(Intent.EXTRA_STREAM, entry.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(i, entry.title))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_POSITION = "position"
        const val EXTRA_TITLE = "title"
        const val EXTRA_FROM_FLOATING = "from_floating"
        private const val STATE_INDEX = "state_index"
        private const val STATE_POS = "state_pos"
    }
}
