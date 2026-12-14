package com.graphium.mediaplayer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.graphium.mediaplayer.FormatUtils
import com.graphium.mediaplayer.ui.components.GraphiumExpressiveSwitch
import com.graphium.mediaplayer.ui.components.GraphiumFilterPill
import com.graphium.mediaplayer.ui.components.GraphiumSegmentedRow
import com.graphium.mediaplayer.ui.components.GraphiumTone
import kotlin.math.abs

enum class GestureHudKind { BRIGHTNESS, VOLUME, SEEK_FWD, SEEK_REW, ASPECT }

data class GestureHudState(
    val kind: GestureHudKind,
    val label: String,
    val percent: Int? = null,
)

data class TrackChoice(
    val label: String,
    val selected: Boolean,
)

enum class PlayerSheetType { NONE, SPEED, AUDIO, SUBTITLES, MORE, SLEEP, INFO }

data class CinemaPlayerUiState(
    val title: String = "",
    val subtitle: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasPlaylist: Boolean = false,
    val currentSpeed: Float = 1.0f,
    val aspectLabel: String = "Fit",
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val backgroundAudio: Boolean = false,
    val autoPopup: Boolean = false,
    val sleepBadge: String? = null,
    val isControlsVisible: Boolean = true,
    val isLocked: Boolean = false,
    val showUnlockButton: Boolean = false,
    val isInPip: Boolean = false,
    val gestureHud: GestureHudState? = null,
    val flashSeekLeft: Boolean = false,
    val flashSeekRight: Boolean = false,
    val activeSheet: PlayerSheetType = PlayerSheetType.NONE,
    val audioTracks: List<TrackChoice> = emptyList(),
    val subtitleTracks: List<TrackChoice> = emptyList(),
    val mediaInfoRows: List<Pair<String, String>> = emptyList(),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinemaPlayerOverlay(
    state: CinemaPlayerUiState,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleLock: (Boolean) -> Unit,
    onCycleAspect: () -> Unit,
    onToggleRotate: () -> Unit,
    onEnterPip: () -> Unit,
    onPopOutFloating: () -> Unit,
    onOpenSheet: (PlayerSheetType) -> Unit,
    onDismissSheet: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectAudioTrack: (Int) -> Unit,
    onSelectSubtitleTrack: (Int) -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onSelectSleepMinutes: (Int) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleBackgroundAudio: (Boolean) -> Unit,
    onToggleAutoPopup: (Boolean) -> Unit,
    onShare: () -> Unit,
) {
    if (state.isInPip) return

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = if (isScrubbing) {
        scrubFraction
    } else if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val shownPosMs = if (isScrubbing && state.durationMs > 0L) {
        (state.durationMs * scrubFraction).toLong()
    } else {
        state.positionMs
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Main HUD Overlay
        AnimatedVisibility(
            visible = state.isControlsVisible && !state.isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Scrim + Header
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassCircleButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.title.ifBlank { "Media Player" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (state.subtitle.isNotBlank()) {
                                    Text(
                                        text = state.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                    )
                                }
                                state.sleepBadge?.let { badge ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Speed pill
                        Surface(
                            onClick = { onOpenSheet(PlayerSheetType.SPEED) },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                        ) {
                            Text(
                                text = if (abs(state.currentSpeed - 1.0f) < 0.01f) "1.0x" else "${state.currentSpeed}x",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            )
                        }
                        GlassCircleButton(
                            icon = Icons.Rounded.Audiotrack,
                            contentDescription = "Audio track",
                            onClick = { onOpenSheet(PlayerSheetType.AUDIO) },
                        )
                        GlassCircleButton(
                            icon = Icons.Rounded.ClosedCaption,
                            contentDescription = "Subtitles",
                            onClick = { onOpenSheet(PlayerSheetType.SUBTITLES) },
                        )
                        GlassCircleButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Float over other apps",
                            onClick = onPopOutFloating,
                        )
                        GlassCircleButton(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Picture-in-Picture",
                            onClick = onEnterPip,
                        )
                        GlassCircleButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            onClick = { onOpenSheet(PlayerSheetType.MORE) },
                        )
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    GlassCircleButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        onClick = onPrev,
                        size = 46.dp,
                        alpha = if (state.hasPlaylist) 1f else 0.35f,
                    )
                    GlassCircleButton(
                        icon = Icons.Rounded.Replay10,
                        contentDescription = "Rewind 10s",
                        onClick = { onSeekBy(-10_000L) },
                        size = 50.dp,
                    )
                    Surface(
                        onClick = onPlayPause,
                        modifier = Modifier.size(68.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shadowElevation = 8.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                    GlassCircleButton(
                        icon = Icons.Rounded.Forward10,
                        contentDescription = "Forward 10s",
                        onClick = { onSeekBy(10_000L) },
                        size = 50.dp,
                    )
                    GlassCircleButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        onClick = onNext,
                        size = 46.dp,
                        alpha = if (state.hasPlaylist) 1f else 0.35f,
                    )
                }

                // Bottom Scrim + Scrubber + Utility Pills
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                            )
                        )
                        .navigationBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(shownPosMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White,
                        )
                        Slider(
                            value = liveFraction,
                            onValueChange = { frac ->
                                if (!isScrubbing) {
                                    isScrubbing = true
                                    onScrubStart()
                                }
                                scrubFraction = frac
                            },
                            onValueChangeFinished = {
                                if (state.durationMs > 0L) {
                                    onSeekTo((state.durationMs * scrubFraction).toLong())
                                }
                                isScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = FormatUtils.formatDuration(state.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPillAction(
                                icon = Icons.Rounded.Lock,
                                label = "Lock",
                                onClick = { onToggleLock(true) },
                            )
                            GlassPillAction(
                                icon = Icons.Rounded.AspectRatio,
                                label = state.aspectLabel,
                                onClick = onCycleAspect,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPillAction(
                                icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                label = when (state.repeatMode) {
                                    Player.REPEAT_MODE_ONE -> "One"
                                    Player.REPEAT_MODE_ALL -> "All"
                                    else -> "Off"
                                },
                                active = state.repeatMode != Player.REPEAT_MODE_OFF,
                                onClick = onCycleRepeat,
                            )
                            GlassPillAction(
                                icon = Icons.Rounded.ScreenRotation,
                                label = "Rotate",
                                onClick = onToggleRotate,
                            )
                        }
                    }
                }
            }
        }

        // Screen Locked Unlock Floating Pill
        AnimatedVisibility(
            visible = state.isLocked && state.showUnlockButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) {
            Surface(
                onClick = { onToggleLock(false) },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.LockOpen, null, modifier = Modifier.size(18.dp))
                    Text("Tap to Unlock", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Double-Tap Seek Flash Indicators
        AnimatedVisibility(
            visible = state.flashSeekLeft,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 44.dp),
        ) {
            SeekFlashPill(icon = Icons.Rounded.Replay10, label = "-10s")
        }

        AnimatedVisibility(
            visible = state.flashSeekRight,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 44.dp),
        ) {
            SeekFlashPill(icon = Icons.Rounded.Forward10, label = "+10s")
        }

        // Center Gesture HUD Pill (Brightness / Volume / Scrub Seek / Aspect)
        AnimatedVisibility(
            visible = state.gestureHud != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            state.gestureHud?.let { hud ->
                val icon = when (hud.kind) {
                    GestureHudKind.BRIGHTNESS -> Icons.Rounded.Brightness6
                    GestureHudKind.VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
                    GestureHudKind.SEEK_FWD -> Icons.Rounded.Forward10
                    GestureHudKind.SEEK_REW -> Icons.Rounded.Replay10
                    GestureHudKind.ASPECT -> Icons.Rounded.AspectRatio
                }
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    contentColor = Color.White,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Text(
                            text = hud.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        hud.percent?.let { pct ->
                            LinearProgressIndicator(
                                progress = { (pct / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.25f),
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Cinema Modal Bottom Sheets ----

    when (state.activeSheet) {
        PlayerSheetType.SPEED -> {
            val speeds = remember { listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f) }
            ModalBottomSheet(
                onDismissRequest = onDismissSheet,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Playback Speed", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        speeds.forEach { spd ->
                            GraphiumFilterPill(
                                label = if (spd == 1.0f) "1.0x Normal" else "${spd}x",
                                selected = abs(state.currentSpeed - spd) < 0.01f,
                                onClick = {
                                    onSelectSpeed(spd)
                                    onDismissSheet()
                                },
                            )
                        }
                    }
                }
            }
        }

        PlayerSheetType.AUDIO -> {
            ModalBottomSheet(
                onDismissRequest = onDismissSheet,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Audio Track", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (state.audioTracks.isEmpty()) {
                        Text(
                            text = "Only default audio track available.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            state.audioTracks.forEachIndexed { idx, track ->
                                GraphiumSegmentedRow(
                                    title = track.label,
                                    selected = track.selected,
                                    trailingContent = if (track.selected) {
                                        { Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    index = idx,
                                    count = state.audioTracks.size,
                                    onClick = {
                                        onSelectAudioTrack(idx)
                                        onDismissSheet()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        PlayerSheetType.SUBTITLES -> {
            ModalBottomSheet(
                onDismissRequest = onDismissSheet,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                val totalRows = state.subtitleTracks.size + 1
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Subtitles", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        state.subtitleTracks.forEachIndexed { idx, track ->
                            GraphiumSegmentedRow(
                                title = track.label,
                                selected = track.selected,
                                trailingContent = if (track.selected) {
                                    { Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                index = idx,
                                count = totalRows,
                                onClick = {
                                    onSelectSubtitleTrack(idx)
                                    onDismissSheet()
                                },
                            )
                        }
                        GraphiumSegmentedRow(
                            title = "Load external subtitle (.srt / .vtt)",
                            icon = Icons.Rounded.Subtitles,
                            tone = GraphiumTone.PRIMARY,
                            index = totalRows - 1,
                            count = totalRows,
                            onClick = {
                                onDismissSheet()
                                onPickExternalSubtitle()
                            },
                        )
                    }
                }
            }
        }

        PlayerSheetType.MORE -> {
            ModalBottomSheet(
                onDismissRequest = onDismissSheet,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Player Options", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        GraphiumSegmentedRow(
                            title = "Float Over Other Apps",
                            subtitle = "Pop out into a draggable background window",
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            tone = GraphiumTone.PRIMARY,
                            showChevron = true,
                            index = 0,
                            count = 7,
                            onClick = {
                                onDismissSheet()
                                onPopOutFloating()
                            },
                        )
                        GraphiumSegmentedRow(
                            title = "Auto-Float When Leaving",
                            subtitle = "Automatically pop out when switching apps",
                            icon = Icons.Rounded.PictureInPictureAlt,
                            tone = GraphiumTone.SECONDARY,
                            index = 1,
                            count = 7,
                            onClick = { onToggleAutoPopup(!state.autoPopup) },
                            trailingContent = {
                                GraphiumExpressiveSwitch(
                                    checked = state.autoPopup,
                                    onCheckedChange = onToggleAutoPopup,
                                )
                            },
                        )
                        GraphiumSegmentedRow(
                            title = "Sleep Timer",
                            subtitle = state.sleepBadge ?: "Off",
                            icon = Icons.Rounded.Bedtime,
                            tone = GraphiumTone.PRIMARY,
                            showChevron = true,
                            index = 2,
                            count = 7,
                            onClick = { onOpenSheet(PlayerSheetType.SLEEP) },
                        )
                        GraphiumSegmentedRow(
                            title = "Repeat Mode",
                            subtitle = when (state.repeatMode) {
                                Player.REPEAT_MODE_ONE -> "Repeat One"
                                Player.REPEAT_MODE_ALL -> "Repeat All"
                                else -> "Off"
                            },
                            icon = Icons.Rounded.Repeat,
                            tone = GraphiumTone.SECONDARY,
                            index = 3,
                            count = 7,
                            onClick = onCycleRepeat,
                        )
                        GraphiumSegmentedRow(
                            title = "Background Audio",
                            subtitle = "Keep audio playing when minimized",
                            icon = Icons.Rounded.Headphones,
                            tone = GraphiumTone.TERTIARY,
                            index = 4,
                            count = 7,
                            onClick = { onToggleBackgroundAudio(!state.backgroundAudio) },
                            trailingContent = {
                                GraphiumExpressiveSwitch(
                                    checked = state.backgroundAudio,
                                    onCheckedChange = onToggleBackgroundAudio,
                                )
                            },
                        )
                        GraphiumSegmentedRow(
                            title = "Share Video",
                            icon = Icons.Rounded.Share,
                            tone = GraphiumTone.PRIMARY,
                            index = 5,
                            count = 7,
                            onClick = {
                                onDismissSheet()
                                onShare()
                            },
                        )
                        GraphiumSegmentedRow(
                            title = "Media Info & Codecs",
                            icon = Icons.Rounded.Info,
                            tone = GraphiumTone.SECONDARY,
                            showChevron = true,
                            index = 6,
                            count = 7,
                            onClick = { onOpenSheet(PlayerSheetType.INFO) },
                        )
                    }
                }
            }
        }

        PlayerSheetType.SLEEP -> {
            val sleepChoices = remember {
                listOf(
                    "Off" to 0,
                    "15 minutes" to 15,
                    "30 minutes" to 30,
                    "45 minutes" to 45,
                    "60 minutes" to 60,
                    "End of video" to -1,
                )
            }
            ModalBottomSheet(
                onDismissRequest = onDismissSheet,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Sleep Timer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        sleepChoices.forEachIndexed { idx, (label, mins) ->
                            GraphiumSegmentedRow(
                                title = label,
                                index = idx,
                                count = sleepChoices.size,
                                onClick = {
                                    onSelectSleepMinutes(mins)
                                    onDismissSheet()
                                },
                            )
                        }
                    }
                }
            }
        }

        PlayerSheetType.INFO -> {
            ModalBottomSheet(
                onDismissRequest = onDismissSheet,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = state.title.ifBlank { "Media Info" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        state.mediaInfoRows.forEachIndexed { idx, (k, v) ->
                            GraphiumSegmentedRow(
                                title = k,
                                subtitle = v,
                                index = idx,
                                count = state.mediaInfoRows.size,
                            )
                        }
                    }
                }
            }
        }

        PlayerSheetType.NONE -> Unit
    }
}

@Composable
private fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp = 40.dp,
    alpha: Float = 1f,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.16f * alpha),
        contentColor = Color.White.copy(alpha = alpha),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

@Composable
private fun GlassPillAction(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
        else Color.White.copy(alpha = 0.16f),
        contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, null, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SeekFlashPill(
    icon: ImageVector,
    label: String,
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.65f),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(icon, null, modifier = Modifier.size(26.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}
