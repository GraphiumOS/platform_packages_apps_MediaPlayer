package com.graphium.mediaplayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlin.math.abs

/**
 * Foreground overlay video player service allowing draggable, resizable playback
 * floating over other apps in the background.
 */
class FloatingPlayerService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var layoutParams: WindowManager.LayoutParams
    private var rootView: FrameLayout? = null
    private var playerView: PlayerView? = null
    private var controlsContainer: FrameLayout? = null
    private var tvTitle: TextView? = null
    private var btnPlayPause: ImageView? = null
    private var btnPrev: ImageView? = null
    private var btnNext: ImageView? = null
    private var progressBar: ProgressBar? = null

    private var player: ExoPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    private var entries: List<PlayableEntry> = emptyList()
    private var currentSpeed: Float = 1.0f
    private var currentRepeatMode: Int = Player.REPEAT_MODE_OFF
    private var sizePresetIndex: Int = 1 // 0 = Small, 1 = Medium, 2 = Large
    private var controlsVisible: Boolean = true
    private var videoAspectRatio: Float = 16f / 9f

    private val sizeWidthsDp = intArrayOf(220, 290, 356)

    private val hideControlsRunnable = Runnable { setControlsVisible(false) }

    private val progressUpdater = object : Runnable {
        override fun run() {
            val exo = player
            if (exo != null) {
                val dur = exo.duration
                val pos = exo.currentPosition.coerceAtLeast(0L)
                if (dur > 0L) {
                    progressBar?.progress = ((pos * 1000L) / dur).toInt().coerceIn(0, 1000)
                }
            }
            handler.postDelayed(this, 400L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY -> {
                player?.let { if (it.isPlaying) it.pause() else it.play() }
                updateNotification()
                return START_NOT_STICKY
            }
            ACTION_EXPAND -> {
                expandToFullscreen()
                return START_NOT_STICKY
            }
            ACTION_CLOSE -> {
                saveCurrentProgress()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" to use Floating Player", Toast.LENGTH_LONG).show()
            stopSelf()
            return START_NOT_STICKY
        }

        val handoff = PlaylistHolder.pendingHandoff
        if (handoff == null || handoff.entries.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }
        PlaylistHolder.pendingHandoff = null

        entries = handoff.entries
        currentSpeed = handoff.speed
        currentRepeatMode = handoff.repeatMode

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(entries.getOrNull(handoff.index)?.title ?: "Media Player", handoff.playWhenReady),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (rootView == null) {
            createOverlayView()
        }
        initOrUpdatePlayer(handoff)
        handler.removeCallbacks(progressUpdater)
        handler.post(progressUpdater)
        setControlsVisible(true)
        return START_NOT_STICKY
    }

    private fun createOverlayView() {
        val screenW = resources.displayMetrics.widthPixels
        val initWidth = dp(sizeWidthsDp[sizePresetIndex]).coerceAtMost((screenW * 0.92f).toInt())
        val initHeight = (initWidth / videoAspectRatio).toInt().coerceAtLeast(dp(124))

        layoutParams = WindowManager.LayoutParams(
            initWidth,
            initHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenW - initWidth) / 2
            y = dp(96)
        }

        val cornerRadiusPx = dp(22).toFloat()
        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0B1220"))
            elevation = dp(14).toFloat()
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
                }
            }
            clipToOutline = true
        }

        val pv = PlayerView(this).apply {
            useController = false
            keepScreenOn = true
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            setShutterBackgroundColor(Color.BLACK)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }
        container.addView(pv)
        playerView = pv

        // Bottom slim progress bar always visible
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = 0
            progressDrawable = GradientDrawable().apply {
                setColor(Color.parseColor("#38BDF8"))
            }
            setBackgroundColor(Color.parseColor("#44FFFFFF"))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(3),
                Gravity.BOTTOM,
            )
        }

        // Interactive Controls Overlay
        val controls = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#7A060B14"))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }

        // Top Bar: Title + Resize + Expand + Close
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(8), dp(6))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP,
            )
        }

        val titleView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        }
        tvTitle = titleView
        topBar.addView(titleView)

        topBar.addView(
            makeCircleBtn(R.drawable.ic_aspect_ratio, dp(30), Color.parseColor("#33FFFFFF"), Color.WHITE) {
                cycleWindowSize()
                scheduleAutoHide()
            }
        )
        topBar.addView(spacer(dp(6)))
        topBar.addView(
            makeCircleBtn(R.drawable.ic_pip, dp(30), Color.parseColor("#33FFFFFF"), Color.WHITE) {
                expandToFullscreen()
            }
        )
        topBar.addView(spacer(dp(6)))
        topBar.addView(
            makeCircleBtn(R.drawable.ic_close, dp(30), Color.parseColor("#55EF4444"), Color.WHITE) {
                saveCurrentProgress()
                stopSelf()
            }
        )
        controls.addView(topBar)

        // Center Row: Prev, -10s, Play/Pause, +10s, Next
        val centerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
        }

        val prevBtn = makeCircleBtn(R.drawable.ic_skip_previous, dp(32), Color.parseColor("#33FFFFFF"), Color.WHITE) {
            saveCurrentProgress()
            player?.seekToPreviousMediaItem()
            scheduleAutoHide()
        }
        btnPrev = prevBtn
        centerRow.addView(prevBtn)
        centerRow.addView(spacer(dp(8)))

        centerRow.addView(
            makeCircleBtn(R.drawable.ic_replay_10, dp(34), Color.parseColor("#33FFFFFF"), Color.WHITE) {
                seekBy(-10_000L)
                scheduleAutoHide()
            }
        )
        centerRow.addView(spacer(dp(10)))

        val playBtn = makeCircleBtn(
            R.drawable.ic_pause,
            dp(44),
            Color.parseColor("#0C4A6E"),
            Color.parseColor("#E0F2FE"),
        ) {
            player?.let { if (it.isPlaying) it.pause() else it.play() }
            scheduleAutoHide()
        }
        btnPlayPause = playBtn
        centerRow.addView(playBtn)
        centerRow.addView(spacer(dp(10)))

        centerRow.addView(
            makeCircleBtn(R.drawable.ic_forward_10, dp(34), Color.parseColor("#33FFFFFF"), Color.WHITE) {
                seekBy(10_000L)
                scheduleAutoHide()
            }
        )
        centerRow.addView(spacer(dp(8)))

        val nextBtn = makeCircleBtn(R.drawable.ic_skip_next, dp(32), Color.parseColor("#33FFFFFF"), Color.WHITE) {
            saveCurrentProgress()
            player?.seekToNextMediaItem()
            scheduleAutoHide()
        }
        btnNext = nextBtn
        centerRow.addView(nextBtn)
        controls.addView(centerRow)

        container.addView(controls)
        container.addView(pb)
        controlsContainer = controls
        progressBar = pb

        attachDragAndPinch(container)

        rootView = container
        windowManager.addView(container, layoutParams)
    }

    private fun attachDragAndPinch(container: FrameLayout) {
        val scaleDetector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val screenW = resources.displayMetrics.widthPixels
                    val minW = dp(180)
                    val maxW = (screenW * 0.94f).toInt()
                    val nextW = (layoutParams.width * detector.scaleFactor).toInt().coerceIn(minW, maxW)
                    val nextH = (nextW / videoAspectRatio).toInt().coerceIn(dp(104), (resources.displayMetrics.heightPixels * 0.65f).toInt())
                    layoutParams.width = nextW
                    layoutParams.height = nextH
                    safeUpdateLayout()
                    return true
                }
            },
        )

        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false
        val slop = dp(10)

        container.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            if (scaleDetector.isInProgress) return@setOnTouchListener true

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = layoutParams.x
                    startY = layoutParams.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (!isDragging && (abs(dx) > slop || abs(dy) > slop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val maxX = (resources.displayMetrics.widthPixels - layoutParams.width).coerceAtLeast(0)
                        val maxY = (resources.displayMetrics.heightPixels - layoutParams.height).coerceAtLeast(0)
                        layoutParams.x = (startX + dx).coerceIn(0, maxX)
                        layoutParams.y = (startY + dy).coerceIn(0, maxY)
                        safeUpdateLayout()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        setControlsVisible(!controlsVisible)
                    }
                    isDragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun cycleWindowSize() {
        sizePresetIndex = (sizePresetIndex + 1) % sizeWidthsDp.size
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val nextW = dp(sizeWidthsDp[sizePresetIndex]).coerceAtMost((screenW * 0.94f).toInt())
        val nextH = (nextW / videoAspectRatio).toInt().coerceIn(dp(116), (screenH * 0.6f).toInt())
        layoutParams.width = nextW
        layoutParams.height = nextH
        layoutParams.x = layoutParams.x.coerceIn(0, (screenW - nextW).coerceAtLeast(0))
        layoutParams.y = layoutParams.y.coerceIn(0, (screenH - nextH).coerceAtLeast(0))
        safeUpdateLayout()
    }

    private fun safeUpdateLayout() {
        val v = rootView ?: return
        runCatching { windowManager.updateViewLayout(v, layoutParams) }
    }

    private fun initOrUpdatePlayer(handoff: PlaybackHandoff) {
        val exo = player ?: ExoPlayer.Builder(this)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .setHandleAudioBecomingNoisy(true)
            .build().also { created ->
                val attrs = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build()
                created.setAudioAttributes(attrs, true)
                created.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        btnPlayPause?.setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                        if (isPlaying) scheduleAutoHide() else handler.removeCallbacks(hideControlsRunnable)
                        updateNotification()
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        updateMetadataUi()
                        updateNotification()
                    }

                    override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            val ratio = (videoSize.width.toFloat() / videoSize.height.toFloat()).coerceIn(0.65f, 2.2f)
                            videoAspectRatio = ratio
                            val screenH = resources.displayMetrics.heightPixels
                            layoutParams.height = (layoutParams.width / ratio).toInt().coerceIn(dp(116), (screenH * 0.6f).toInt())
                            safeUpdateLayout()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (created.hasNextMediaItem()) {
                            created.seekToNextMediaItem()
                            created.prepare()
                        }
                    }
                })
                player = created
                playerView?.player = created
            }

        exo.playbackParameters = PlaybackParameters(currentSpeed)
        exo.repeatMode = currentRepeatMode
        val mediaItems = entries.map { buildMediaItem(it) }
        val startIdx = handoff.index.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0))
        exo.setMediaItems(mediaItems, startIdx, handoff.positionMs.coerceAtLeast(0L))
        exo.prepare()
        exo.playWhenReady = handoff.playWhenReady
        updateMetadataUi()
        updateNotification()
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

    private fun updateMetadataUi() {
        val idx = player?.currentMediaItemIndex ?: 0
        val title = entries.getOrNull(idx)?.title ?: "Media Player"
        tvTitle?.text = title
        val hasQueue = entries.size > 1
        btnPrev?.visibility = if (hasQueue) View.VISIBLE else View.GONE
        btnNext?.visibility = if (hasQueue) View.VISIBLE else View.GONE
    }

    private fun seekBy(deltaMs: Long) {
        val exo = player ?: return
        val dur = exo.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        exo.seekTo((exo.currentPosition + deltaMs).coerceIn(0L, dur))
    }

    private fun setControlsVisible(visible: Boolean) {
        controlsVisible = visible
        controlsContainer?.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) scheduleAutoHide() else handler.removeCallbacks(hideControlsRunnable)
    }

    private fun scheduleAutoHide() {
        handler.removeCallbacks(hideControlsRunnable)
        if (player?.isPlaying == true) {
            handler.postDelayed(hideControlsRunnable, 3500L)
        }
    }

    private fun saveCurrentProgress() {
        val exo = player ?: return
        val entry = entries.getOrNull(exo.currentMediaItemIndex) ?: return
        val dur = exo.duration
        if (dur > 0L) {
            PlaybackStore.saveProgress(this, entry.uri, entry.title, exo.currentPosition, dur)
        }
    }

    private fun expandToFullscreen() {
        val exo = player
        if (exo != null && entries.isNotEmpty()) {
            PlaylistHolder.pendingHandoff = PlaybackHandoff(
                entries = entries,
                index = exo.currentMediaItemIndex.coerceIn(0, entries.lastIndex),
                positionMs = exo.currentPosition.coerceAtLeast(0L),
                speed = currentSpeed,
                repeatMode = exo.repeatMode,
                playWhenReady = exo.isPlaying || exo.playWhenReady,
            )
        }
        val intent = Intent(this, PlayerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(PlayerActivity.EXTRA_FROM_FLOATING, true)
        }
        startActivity(intent)
        stopSelf()
    }

    private fun makeCircleBtn(
        iconRes: Int,
        sizePx: Int,
        bgColor: Int,
        tintColor: Int,
        onClick: () -> Unit,
    ): ImageView = ImageView(this).apply {
        setImageResource(iconRes)
        setColorFilter(tintColor)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = (sizePx * 0.22f).toInt()
        setPadding(pad, pad, pad, pad)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
        }
        layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        setOnClickListener { onClick() }
    }

    private fun spacer(widthPx: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(widthPx, 1)
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Floating Video Player",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Controls for floating background video playback"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun updateNotification() {
        val exo = player ?: return
        val title = entries.getOrNull(exo.currentMediaItemIndex)?.title ?: "Media Player"
        val isPlaying = exo.isPlaying
        val notification = buildNotification(title, isPlaying)
        if (isPlaying) {
            try {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } catch (_: Exception) {
                runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification) }
            }
        } else {
            // Detach foreground while paused so the notification can be cleanly swiped away.
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification) }
        }
    }

    private fun buildNotification(title: String, isPlaying: Boolean): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val expandPi = PendingIntent.getService(
            this, 1, Intent(this, FloatingPlayerService::class.java).setAction(ACTION_EXPAND), flags,
        )
        val togglePi = PendingIntent.getService(
            this, 2, Intent(this, FloatingPlayerService::class.java).setAction(ACTION_TOGGLE_PLAY), flags,
        )
        val closePi = PendingIntent.getService(
            this, 3, Intent(this, FloatingPlayerService::class.java).setAction(ACTION_CLOSE), flags,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_movie)
            .setContentTitle(title)
            .setContentText(if (isPlaying) "Playing over other apps" else "Paused in floating window")
            .setOngoing(isPlaying)
            .setSilent(true)
            .setContentIntent(expandPi)
            .setDeleteIntent(closePi)
            .addAction(
                if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                if (isPlaying) "Pause" else "Play",
                togglePi,
            )
            .addAction(R.drawable.ic_pip, "Fullscreen", expandPi)
            .addAction(R.drawable.ic_close, "Close", closePi)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        saveCurrentProgress()
        player?.release()
        player = null
        playerView?.player = null
        rootView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        rootView = null
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val CHANNEL_ID = "graphium_floating_player"
        private const val NOTIFICATION_ID = 4207
        private const val ACTION_TOGGLE_PLAY = "com.graphium.mediaplayer.action.TOGGLE_PLAY"
        private const val ACTION_EXPAND = "com.graphium.mediaplayer.action.EXPAND"
        private const val ACTION_CLOSE = "com.graphium.mediaplayer.action.CLOSE"

        fun start(context: Context, handoff: PlaybackHandoff) {
            PlaylistHolder.pendingHandoff = handoff
            val intent = Intent(context, FloatingPlayerService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingPlayerService::class.java))
        }
    }
}
