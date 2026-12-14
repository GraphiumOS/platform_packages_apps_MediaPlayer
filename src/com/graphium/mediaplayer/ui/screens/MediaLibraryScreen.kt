package com.graphium.mediaplayer.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.graphium.mediaplayer.FormatUtils
import com.graphium.mediaplayer.PlaybackStore
import com.graphium.mediaplayer.SortOrder
import com.graphium.mediaplayer.VideoFolder
import com.graphium.mediaplayer.VideoItem
import com.graphium.mediaplayer.VideoRepository
import com.graphium.mediaplayer.ui.components.GraphiumBrandPill
import com.graphium.mediaplayer.ui.components.GraphiumCircularIconButton
import com.graphium.mediaplayer.ui.components.GraphiumEmptyStateCard
import com.graphium.mediaplayer.ui.components.GraphiumExpressiveSwitch
import com.graphium.mediaplayer.ui.components.GraphiumFilterPill
import com.graphium.mediaplayer.ui.components.GraphiumMediaFloatingNavBar
import com.graphium.mediaplayer.ui.components.GraphiumSearchBarField
import com.graphium.mediaplayer.ui.components.GraphiumSectionHeader
import com.graphium.mediaplayer.ui.components.GraphiumSegmentedRow
import com.graphium.mediaplayer.ui.components.GraphiumSubpageTopBar
import com.graphium.mediaplayer.ui.components.GraphiumTonalIconBadge
import com.graphium.mediaplayer.ui.components.GraphiumTone
import com.graphium.mediaplayer.ui.components.GraphiumTopGradientBackdrop
import com.graphium.mediaplayer.ui.components.MediaNavTab
import com.graphium.mediaplayer.ui.components.VideoThumbnailImage
import com.graphium.mediaplayer.ui.theme.graphiumPageTitleStyle

private enum class SavedSubTab(val label: String) { FAVORITES("Favorites"), RECENT("Recent") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaLibraryScreen(
    allVideos: List<VideoItem>,
    isLoading: Boolean,
    hasPermission: Boolean,
    favoritesSet: Set<String>,
    watchRecords: Map<String, PlaybackStore.WatchRecord>,
    lastPlayed: Pair<Uri, String>?,
    gridMode: Boolean,
    sortOrder: SortOrder,
    themeMode: PlaybackStore.MediaThemeMode,
    dynamicColor: Boolean,
    bgAudioEnabled: Boolean,
    autoPopupEnabled: Boolean,
    hasOverlayPermission: Boolean,
    defaultSpeed: Float,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onToggleGridMode: () -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onSelectThemeMode: (PlaybackStore.MediaThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleBgAudio: (Boolean) -> Unit,
    onToggleAutoPopup: (Boolean) -> Unit,
    onSelectDefaultSpeed: (Float) -> Unit,
    onPlayPlaylist: (List<VideoItem>, Int) -> Unit,
    onPlayFloating: (List<VideoItem>, Int) -> Unit,
    onPlaySingleUri: (Uri, String) -> Unit,
    onPickFile: () -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onSetFavoritesBatch: (List<VideoItem>, Boolean) -> Unit,
    onShareVideo: (VideoItem) -> Unit,
    onShareVideos: (List<VideoItem>) -> Unit,
    onDeleteVideos: (List<VideoItem>) -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableStateOf(MediaNavTab.ALL) }
    var savedSubTab by rememberSaveable { mutableStateOf(SavedSubTab.FAVORITES) }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    var showSortSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showStreamDialog by remember { mutableStateOf(false) }
    var activeVideoMenu by remember { mutableStateOf<VideoItem?>(null) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingDeleteVideos by remember { mutableStateOf<List<VideoItem>?>(null) }

    val scrollHolder = rememberSaveableStateHolder()
    val isSelectionMode = selectedIds.isNotEmpty()

    fun toggleSelection(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    BackHandler(enabled = isSelectionMode || selectedFolder != null || searchQuery.isNotEmpty() || selectedTab != MediaNavTab.ALL) {
        when {
            isSelectionMode -> selectedIds = emptySet()
            selectedFolder != null -> selectedFolder = null
            searchQuery.isNotEmpty() -> searchQuery = ""
            selectedTab != MediaNavTab.ALL -> selectedTab = MediaNavTab.ALL
        }
    }

    val continueEntries = remember(allVideos, watchRecords) {
        val byUri = allVideos.associateBy { it.uri.toString() }
        watchRecords.values
            .filter { it.isInProgress }
            .sortedByDescending { it.lastWatchedMs }
            .mapNotNull { rec -> byUri[rec.uri]?.let { it to rec } }
            .take(10)
    }

    val folders = remember(allVideos) { VideoRepository.groupFolders(allVideos) }

    val showingFolderList = selectedTab == MediaNavTab.FOLDERS && selectedFolder == null && searchQuery.isBlank()

    val displayedVideos = remember(allVideos, selectedTab, savedSubTab, selectedFolder, searchQuery, sortOrder, favoritesSet, watchRecords) {
        val base = when {
            selectedFolder != null -> allVideos.filter { it.folderName == selectedFolder }
            selectedTab == MediaNavTab.MOVIES -> allVideos.filter { it.isMovie }
            selectedTab == MediaNavTab.SAVED && savedSubTab == SavedSubTab.FAVORITES ->
                allVideos.filter { it.uri.toString() in favoritesSet }
            selectedTab == MediaNavTab.SAVED && savedSubTab == SavedSubTab.RECENT -> {
                val orderMap = watchRecords.values
                    .sortedByDescending { it.lastWatchedMs }
                    .mapIndexed { idx, rec -> rec.uri to idx }
                    .toMap()
                allVideos.filter { it.uri.toString() in orderMap }
                    .sortedBy { orderMap[it.uri.toString()] ?: Int.MAX_VALUE }
            }
            else -> allVideos
        }
        val filtered = if (searchQuery.isBlank()) {
            base
        } else {
            val q = searchQuery.trim()
            base.filter {
                it.title.contains(q, ignoreCase = true) || it.folderName.contains(q, ignoreCase = true)
            }
        }
        if (selectedTab == MediaNavTab.SAVED && savedSubTab == SavedSubTab.RECENT && selectedFolder == null) {
            filtered
        } else {
            VideoRepository.sortVideos(filtered, sortOrder)
        }
    }

    val showContinueCarousel = selectedTab == MediaNavTab.ALL &&
        selectedFolder == null &&
        searchQuery.isBlank() &&
        continueEntries.isNotEmpty()

    val sectionCountLabel = if (showingFolderList) {
        "${folders.size} folders • ${allVideos.size} videos"
    } else {
        "${displayedVideos.size} videos • ${FormatUtils.formatSize(displayedVideos.sumOf { it.sizeBytes })}"
    }

    val pageTitle = when (selectedTab) {
        MediaNavTab.ALL -> "Media"
        MediaNavTab.MOVIES -> "Movies"
        MediaNavTab.FOLDERS -> "Folders"
        MediaNavTab.SAVED -> "Saved"
    }

    val showBottomNav = selectedFolder == null && !isSelectionMode
    val selectedItems = remember(displayedVideos, selectedIds) {
        displayedVideos.filter { it.id in selectedIds }
    }
    val allDisplayedSelected = displayedVideos.isNotEmpty() && selectedItems.size == displayedVideos.size

    Box(modifier = Modifier.fillMaxSize()) {
        GraphiumTopGradientBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Top Bar (Selection mode vs Folder drill-down vs Root Tab header)
            if (isSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GraphiumCircularIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        onClick = { selectedIds = emptySet() },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedItems.size} selected",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = FormatUtils.formatSize(selectedItems.sumOf { it.sizeBytes }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GraphiumCircularIconButton(
                        icon = if (allDisplayedSelected) Icons.Rounded.Deselect else Icons.Rounded.SelectAll,
                        contentDescription = if (allDisplayedSelected) "Deselect all" else "Select all",
                        onClick = {
                            selectedIds = if (allDisplayedSelected) {
                                emptySet()
                            } else {
                                displayedVideos.map { it.id }.toSet()
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            } else if (selectedFolder != null) {
                GraphiumSubpageTopBar(
                    title = selectedFolder!!,
                    subtitle = sectionCountLabel,
                    onBack = { selectedFolder = null },
                    actions = {
                        GraphiumCircularIconButton(
                            icon = if (gridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Toggle layout",
                            onClick = onToggleGridMode,
                        )
                        GraphiumCircularIconButton(
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort",
                            onClick = { showSortSheet = true },
                        )
                    },
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GraphiumBrandPill(label = "Graphium Cinema")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphiumCircularIconButton(
                                icon = if (gridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = "Toggle layout",
                                onClick = onToggleGridMode,
                            )
                            GraphiumCircularIconButton(
                                icon = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort",
                                onClick = { showSortSheet = true },
                            )
                            GraphiumCircularIconButton(
                                icon = Icons.Rounded.Settings,
                                contentDescription = "Settings & Open",
                                onClick = { showSettingsSheet = true },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = pageTitle,
                            style = graphiumPageTitleStyle(),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = sectionCountLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }

                    GraphiumSearchBarField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                    )

                    if (selectedTab == MediaNavTab.SAVED) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SavedSubTab.entries.forEach { sub ->
                                GraphiumFilterPill(
                                    label = sub.label,
                                    selected = savedSubTab == sub,
                                    onClick = { savedSubTab = sub },
                                )
                            }
                        }
                    }
                }
            }

            // Permission Banner
            if (!hasPermission) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        GraphiumTonalIconBadge(
                            icon = Icons.Rounded.Security,
                            tone = GraphiumTone.ERROR,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow access to videos",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "Grant media access to scan and play your local movies and clips.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                            )
                        }
                        Button(
                            onClick = onRequestPermission,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }

            // Scrollable Content Area (preserved per tab/folder!)
            val contentScopeKey = when {
                selectedFolder != null -> "folder_${selectedFolder}_${gridMode}"
                showingFolderList -> "folders_root"
                else -> "tab_${selectedTab.name}_${savedSubTab.name}_${gridMode}"
            }

            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                scrollHolder.SaveableStateProvider(key = contentScopeKey) {
                    val bottomSpace = if (showBottomNav) 160.dp else 32.dp

                    when {
                        showingFolderList -> {
                            val listState = rememberLazyListState()
                            if (folders.isEmpty()) {
                                GraphiumEmptyStateCard(
                                    icon = Icons.Rounded.FolderOpen,
                                    title = "No video folders found",
                                    subtitle = "Videos stored on your device will automatically group by folder here.",
                                )
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = bottomSpace,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    itemsIndexed(folders, key = { _, f -> f.name }) { idx, folder ->
                                        FolderSegmentedRow(
                                            folder = folder,
                                            index = idx,
                                            count = folders.size,
                                            onClick = { selectedFolder = folder.name },
                                        )
                                    }
                                }
                            }
                        }

                        displayedVideos.isEmpty() && !showContinueCarousel -> {
                            val (emptyIcon, emptyTitle, emptySub) = when {
                                selectedTab == MediaNavTab.MOVIES -> Triple(
                                    Icons.Rounded.Movie,
                                    "No movies found",
                                    "Longer videos (10+ min) or clips in Movies folders appear here.",
                                )
                                selectedTab == MediaNavTab.SAVED && savedSubTab == SavedSubTab.FAVORITES -> Triple(
                                    Icons.Rounded.StarOutline,
                                    "No favorites yet",
                                    "Tap the star on any video to bookmark it for quick playback.",
                                )
                                selectedTab == MediaNavTab.SAVED && savedSubTab == SavedSubTab.RECENT -> Triple(
                                    Icons.Rounded.History,
                                    "No watch history yet",
                                    "Videos you play will appear here with auto-resume progress.",
                                )
                                else -> Triple(
                                    Icons.Rounded.VideoLibrary,
                                    "No videos found",
                                    "Try clearing your search or tap Settings to open a file or stream URL.",
                                )
                            }
                            GraphiumEmptyStateCard(
                                icon = emptyIcon,
                                title = emptyTitle,
                                subtitle = emptySub,
                            )
                        }

                        gridMode -> {
                            val gridState = rememberLazyGridState()
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 6.dp,
                                    bottom = bottomSpace,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (showContinueCarousel) {
                                    item(key = "continue_section", span = { GridItemSpan(2) }) {
                                        ContinueWatchingSection(
                                            entries = continueEntries,
                                            onPlay = { video ->
                                                val list = listOf(video) + allVideos.filter { it.id != video.id }
                                                onPlayPlaylist(list, 0)
                                            },
                                        )
                                    }
                                    item(key = "all_videos_hdr", span = { GridItemSpan(2) }) {
                                        GraphiumSectionHeader(
                                            title = "ALL VIDEOS",
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                        )
                                    }
                                }
                                items(displayedVideos, key = { it.id }) { item ->
                                    val idx = displayedVideos.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                    val rec = watchRecords[item.uri.toString()]
                                    val isSelected = item.id in selectedIds
                                    VideoGridCard(
                                        item = item,
                                        isFavorite = item.uri.toString() in favoritesSet,
                                        progressFraction = if (rec?.isInProgress == true) rec.progressFraction else 0f,
                                        isSelectionMode = isSelectionMode,
                                        selected = isSelected,
                                        onPlay = {
                                            if (isSelectionMode) toggleSelection(item.id)
                                            else onPlayPlaylist(displayedVideos, idx)
                                        },
                                        onLongClick = { toggleSelection(item.id) },
                                        onToggleFavorite = { onToggleFavorite(item) },
                                        onMore = { activeVideoMenu = item },
                                    )
                                }
                            }
                        }

                        else -> {
                            val listState = rememberLazyListState()
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 6.dp,
                                    bottom = bottomSpace,
                                ),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (showContinueCarousel) {
                                    item(key = "continue_section") {
                                        ContinueWatchingSection(
                                            entries = continueEntries,
                                            onPlay = { video ->
                                                val list = listOf(video) + allVideos.filter { it.id != video.id }
                                                onPlayPlaylist(list, 0)
                                            },
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        GraphiumSectionHeader(
                                            title = "ALL VIDEOS",
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                        )
                                        Spacer(Modifier.height(6.dp))
                                    }
                                }
                                itemsIndexed(displayedVideos, key = { _, it -> it.id }) { idx, item ->
                                    val rec = watchRecords[item.uri.toString()]
                                    val isSelected = item.id in selectedIds
                                    VideoListSegmentedRow(
                                        item = item,
                                        isFavorite = item.uri.toString() in favoritesSet,
                                        progressFraction = if (rec?.isInProgress == true) rec.progressFraction else 0f,
                                        isSelectionMode = isSelectionMode,
                                        selected = isSelected,
                                        index = idx,
                                        count = displayedVideos.size,
                                        onPlay = {
                                            if (isSelectionMode) toggleSelection(item.id)
                                            else onPlayPlaylist(displayedVideos, idx)
                                        },
                                        onLongClick = { toggleSelection(item.id) },
                                        onToggleFavorite = { onToggleFavorite(item) },
                                        onMore = { activeVideoMenu = item },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Overlay: Resume / Open File Pill + Floating Pixel Pill Navigation Bar
        AnimatedVisibility(
            visible = showBottomNav,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (lastPlayed != null) {
                    Surface(
                        onClick = {
                            val matchIdx = allVideos.indexOfFirst { it.uri == lastPlayed.first }
                            if (matchIdx >= 0) {
                                onPlayPlaylist(allVideos, matchIdx)
                            } else {
                                onPlaySingleUri(lastPlayed.first, lastPlayed.second)
                            }
                        },
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shadowElevation = 6.dp,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Resume",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Resume Watching",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                )
                                Text(
                                    text = lastPlayed.second,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                GraphiumMediaFloatingNavBar(
                    selectedTab = selectedTab,
                    onSelectTab = { tab ->
                        selectedIds = emptySet()
                        selectedFolder = null
                        selectedTab = tab
                    },
                )
            }
        }

        // Floating Contextual Multi-Selection Action Pill Bar
        AnimatedVisibility(
            visible = isSelectionMode && selectedItems.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            val allFav = selectedItems.all { it.uri.toString() in favoritesSet }
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            val queue = selectedItems
                            selectedIds = emptySet()
                            onPlayPlaylist(queue, 0)
                        },
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play selected")
                    }
                    IconButton(
                        onClick = {
                            val queue = selectedItems
                            selectedIds = emptySet()
                            onPlayFloating(queue, 0)
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Play floating")
                    }
                    IconButton(
                        onClick = {
                            onSetFavoritesBatch(selectedItems, !allFav)
                            selectedIds = emptySet()
                        },
                    ) {
                        Icon(
                            imageVector = if (allFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = if (allFav) "Remove favorites" else "Add favorites",
                        )
                    }
                    IconButton(
                        onClick = {
                            onShareVideos(selectedItems)
                            selectedIds = emptySet()
                        },
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share selected")
                    }
                    IconButton(
                        onClick = { pendingDeleteVideos = selectedItems },
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete selected")
                    }
                }
            }
        }
    }

    // ---- Modal Bottom Sheets & Dialogs ----

    // Sort Sheet
    if (showSortSheet) {
        val sortChoices = remember {
            listOf(
                "Date (Newest first)" to SortOrder.DATE_DESC,
                "Date (Oldest first)" to SortOrder.DATE_ASC,
                "Name (A–Z)" to SortOrder.NAME_ASC,
                "Duration (Longest)" to SortOrder.DURATION_DESC,
                "Size (Largest)" to SortOrder.SIZE_DESC,
            )
        }
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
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
                Text(
                    text = "Sort library",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    sortChoices.forEachIndexed { idx, (label, order) ->
                        val isSel = sortOrder == order
                        GraphiumSegmentedRow(
                            title = label,
                            selected = isSel,
                            trailingContent = if (isSel) {
                                { Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                            index = idx,
                            count = sortChoices.size,
                            onClick = {
                                onSelectSortOrder(order)
                                showSortSheet = false
                            },
                        )
                    }
                }
            }
        }
    }

    // Settings & Open Sources Sheet
    if (showSettingsSheet) {
        val speedPresets = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Media & Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )

                GraphiumSectionHeader(title = "OPEN MEDIA", modifier = Modifier.padding(horizontal = 0.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    GraphiumSegmentedRow(
                        title = "Open Local File",
                        subtitle = "Browse storage for any video or audio file",
                        icon = Icons.Rounded.FolderOpen,
                        tone = GraphiumTone.PRIMARY,
                        showChevron = true,
                        index = 0,
                        count = 2,
                        onClick = {
                            showSettingsSheet = false
                            onPickFile()
                        },
                    )
                    GraphiumSegmentedRow(
                        title = "Open Stream URL",
                        subtitle = "Play an HTTP or HTTPS network stream",
                        icon = Icons.Rounded.Link,
                        tone = GraphiumTone.SECONDARY,
                        showChevron = true,
                        index = 1,
                        count = 2,
                        onClick = {
                            showSettingsSheet = false
                            showStreamDialog = true
                        },
                    )
                }

                GraphiumSectionHeader(title = "APPEARANCE", modifier = Modifier.padding(horizontal = 0.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Theme Mode",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlaybackStore.MediaThemeMode.entries.forEach { mode ->
                                GraphiumFilterPill(
                                    label = mode.label,
                                    selected = themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    GraphiumSegmentedRow(
                        title = "Dynamic Wallpaper Color",
                        subtitle = "Adapt colors from your wallpaper (off uses Graphium Sky)",
                        icon = Icons.Rounded.Palette,
                        tone = GraphiumTone.PRIMARY,
                        index = 0,
                        count = 3,
                        onClick = { onToggleDynamicColor(!dynamicColor) },
                        trailingContent = {
                            GraphiumExpressiveSwitch(
                                checked = dynamicColor,
                                onCheckedChange = onToggleDynamicColor,
                            )
                        },
                    )
                    GraphiumSegmentedRow(
                        title = "Auto-Float Over Other Apps",
                        subtitle = if (hasOverlayPermission) {
                            "Pop out into a floating window when leaving the player"
                        } else {
                            "Permission required • Display over other apps"
                        },
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        tone = GraphiumTone.SECONDARY,
                        index = 1,
                        count = 3,
                        onClick = { onToggleAutoPopup(!autoPopupEnabled) },
                        trailingContent = {
                            GraphiumExpressiveSwitch(
                                checked = autoPopupEnabled,
                                onCheckedChange = onToggleAutoPopup,
                            )
                        },
                    )
                    GraphiumSegmentedRow(
                        title = "Background Audio Playback",
                        subtitle = "Keep playing audio when switching apps or locking screen",
                        icon = Icons.Rounded.Headphones,
                        tone = GraphiumTone.TERTIARY,
                        index = 2,
                        count = 3,
                        onClick = { onToggleBgAudio(!bgAudioEnabled) },
                        trailingContent = {
                            GraphiumExpressiveSwitch(
                                checked = bgAudioEnabled,
                                onCheckedChange = onToggleBgAudio,
                            )
                        },
                    )
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Default Playback Speed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            speedPresets.forEach { spd ->
                                GraphiumFilterPill(
                                    label = "${spd}x",
                                    selected = kotlin.math.abs(defaultSpeed - spd) < 0.01f,
                                    onClick = { onSelectDefaultSpeed(spd) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Video Actions Sheet
    activeVideoMenu?.let { item ->
        val isFav = item.uri.toString() in favoritesSet
        ModalBottomSheet(
            onDismissRequest = { activeVideoMenu = null },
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
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.folderName} • ${FormatUtils.formatDuration(item.durationMs)} • ${FormatUtils.formatSize(item.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    GraphiumSegmentedRow(
                        title = "Play",
                        icon = Icons.Rounded.PlayArrow,
                        tone = GraphiumTone.PRIMARY,
                        index = 0,
                        count = 6,
                        onClick = {
                            activeVideoMenu = null
                            onPlayPlaylist(listOf(item), 0)
                        },
                    )
                    GraphiumSegmentedRow(
                        title = "Play Over Other Apps",
                        subtitle = "Open in a floating window",
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        tone = GraphiumTone.SECONDARY,
                        index = 1,
                        count = 6,
                        onClick = {
                            activeVideoMenu = null
                            onPlayFloating(listOf(item), 0)
                        },
                    )
                    GraphiumSegmentedRow(
                        title = if (isFav) "Remove from Favorites" else "Add to Favorites",
                        icon = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        tone = GraphiumTone.SECONDARY,
                        index = 2,
                        count = 6,
                        onClick = {
                            activeVideoMenu = null
                            onToggleFavorite(item)
                        },
                    )
                    GraphiumSegmentedRow(
                        title = "Share",
                        icon = Icons.Rounded.Share,
                        tone = GraphiumTone.TERTIARY,
                        index = 3,
                        count = 6,
                        onClick = {
                            activeVideoMenu = null
                            onShareVideo(item)
                        },
                    )
                    GraphiumSegmentedRow(
                        title = "Video Details",
                        icon = Icons.Rounded.Info,
                        tone = GraphiumTone.PRIMARY,
                        index = 4,
                        count = 6,
                        onClick = {
                            activeVideoMenu = null
                            infoVideo = item
                        },
                    )
                    GraphiumSegmentedRow(
                        title = "Delete",
                        icon = Icons.Rounded.DeleteOutline,
                        tone = GraphiumTone.ERROR,
                        index = 5,
                        count = 6,
                        onClick = {
                            activeVideoMenu = null
                            pendingDeleteVideos = listOf(item)
                        },
                    )
                }
            }
        }
    }

    // Video Info Sheet
    infoVideo?.let { item ->
        val rows = buildList {
            add("Folder" to item.folderName)
            if (item.relativePath.isNotBlank()) add("Path" to item.relativePath)
            add("Duration" to FormatUtils.formatDuration(item.durationMs))
            add("Size" to FormatUtils.formatSize(item.sizeBytes))
            if (item.width > 0 && item.height > 0) {
                val res = buildString {
                    append("${item.width} × ${item.height}")
                    if (item.resolutionTag.isNotEmpty()) append(" (${item.resolutionTag})")
                }
                add("Resolution" to res)
            }
            add("Format" to item.mimeType)
        }
        ModalBottomSheet(
            onDismissRequest = { infoVideo = null },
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
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    rows.forEachIndexed { idx, (k, v) ->
                        GraphiumSegmentedRow(
                            title = k,
                            subtitle = v,
                            index = idx,
                            count = rows.size,
                        )
                    }
                }
            }
        }
    }

    // Open Stream URL Dialog
    if (showStreamDialog) {
        var urlText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showStreamDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Open Stream URL", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    placeholder = { Text("https://example.com/video.mp4") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = urlText.trim()
                        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                            val uri = Uri.parse(trimmed)
                            showStreamDialog = false
                            onPlaySingleUri(uri, uri.lastPathSegment ?: trimmed)
                        } else {
                            Toast.makeText(context, "Enter a valid http:// or https:// URL", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(50),
                ) {
                    Text("Play")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStreamDialog = false }) { Text("Cancel") }
            },
        )
    }

    // Delete Confirm Dialog (Single or Batch)
    pendingDeleteVideos?.let { targets ->
        AlertDialog(
            onDismissRequest = { pendingDeleteVideos = null },
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = if (targets.size == 1) "Delete video?" else "Delete ${targets.size} videos?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    if (targets.size == 1) {
                        "Permanently delete \"${targets.first().title}\"?"
                    } else {
                        "Permanently delete ${targets.size} selected videos (${FormatUtils.formatSize(targets.sumOf { it.sizeBytes })})?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteVideos = null
                        selectedIds = emptySet()
                        onDeleteVideos(targets)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = RoundedCornerShape(50),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteVideos = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ContinueWatchingSection(
    entries: List<Pair<VideoItem, PlaybackStore.WatchRecord>>,
    onPlay: (VideoItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GraphiumSectionHeader(
            title = "CONTINUE WATCHING",
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(entries, key = { it.first.id }) { (video, rec) ->
                val remaining = (rec.durationMs - rec.positionMs).coerceAtLeast(0L)
                Surface(
                    onClick = { onPlay(video) },
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.width(216.dp),
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp),
                        ) {
                            VideoThumbnailImage(
                                uri = video.uri,
                                widthPx = 440,
                                heightPx = 240,
                                cornerRadius = 0.dp,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color.Black.copy(alpha = 0.72f),
                                            )
                                        )
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Resume",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                            ) {
                                Text(
                                    text = "${FormatUtils.formatDuration(remaining)} left",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            LinearProgressIndicator(
                                progress = { rec.progressFraction },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.25f),
                            )
                        }
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoGridCard(
    item: VideoItem,
    isFavorite: Boolean,
    progressFraction: Float,
    isSelectionMode: Boolean,
    selected: Boolean,
    onPlay: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMore: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(onClick = onPlay, onLongClick = onLongClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.55f),
            ) {
                VideoThumbnailImage(
                    uri = item.uri,
                    widthPx = 420,
                    heightPx = 270,
                    cornerRadius = 0.dp,
                    modifier = Modifier.fillMaxSize(),
                )
                if (item.resolutionTag.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = item.resolutionTag,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else Color.Black.copy(alpha = 0.5f)
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(onClick = onToggleFavorite),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Color(0xFFFACC15) else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                ) {
                    Text(
                        text = FormatUtils.formatDuration(item.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                if (progressFraction > 0f) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.5.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.folderName} • ${FormatUtils.formatSize(item.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!isSelectionMode) {
                    IconButton(onClick = onMore, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoListSegmentedRow(
    item: VideoItem,
    isFavorite: Boolean,
    progressFraction: Float,
    isSelectionMode: Boolean,
    selected: Boolean,
    index: Int,
    count: Int,
    onPlay: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMore: () -> Unit,
) {
    val meta = buildString {
        append(item.folderName)
        if (item.resolutionTag.isNotEmpty()) append(" • ${item.resolutionTag}")
        append(" • ${FormatUtils.formatSize(item.sizeBytes)}")
    }
    GraphiumSegmentedRow(
        title = item.title,
        subtitle = meta,
        selected = selected,
        index = index,
        count = count,
        onClick = onPlay,
        onLongClick = onLongClick,
        leadingContent = {
            Box(
                modifier = Modifier
                    .width(92.dp)
                    .height(56.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                VideoThumbnailImage(
                    uri = item.uri,
                    widthPx = 220,
                    heightPx = 140,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp),
                ) {
                    Text(
                        text = FormatUtils.formatDuration(item.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                if (progressFraction > 0f) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                }
            }
        },
        trailingContent = {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (selected) "Selected" else "Not selected",
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onMore, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun FolderSegmentedRow(
    folder: VideoFolder,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    GraphiumSegmentedRow(
        title = folder.name,
        subtitle = "${folder.videos.size} videos • ${FormatUtils.formatSize(folder.totalSizeBytes)}",
        showChevron = true,
        index = index,
        count = count,
        onClick = onClick,
        leadingContent = {
            VideoThumbnailImage(
                uri = folder.coverUri,
                widthPx = 180,
                heightPx = 120,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .width(68.dp)
                    .height(48.dp),
            )
        },
    )
}
