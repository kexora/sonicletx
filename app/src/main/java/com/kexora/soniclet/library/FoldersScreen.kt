package com.kexora.soniclet.library

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.kexora.soniclet.LocalPlayerBottomPadding
import com.kexora.soniclet.database.FolderInfo
import com.kexora.soniclet.database.Song
import com.kexora.soniclet.player.MusicViewModel
import com.kexora.soniclet.ui.components.common.DropContext
import com.kexora.soniclet.ui.components.common.DropContextItem
import com.kexora.soniclet.ui.components.common.EmptyCategoryState
import com.kexora.soniclet.ui.components.common.MadeInIndiaFooter
import com.kexora.soniclet.ui.components.common.scrollFade
import com.kexora.soniclet.utils.fuzzyMatch
import java.io.File
import java.util.Locale

enum class FolderSort {
    NAME_ASC, NAME_DESC, TRACKS_COUNT, DURATION
}

data class RealFolderBucket(
    val path: String,
    val name: String,
    val parentHint: String,
    val songs: List<Song>,
    val totalDurationMs: Long,
    val previewArtUris: List<Uri?>
)

private fun buildParentHint(cleanPath: String): String {
    val parentPath = File(cleanPath).parent?.trimEnd('/').orEmpty()
    if (parentPath.isBlank()) return ""
    val rootPrefix = "/storage/emulated/0"
    val relative = when {
        parentPath == rootPrefix -> "Internal Storage"
        parentPath.startsWith("$rootPrefix/") -> parentPath.removePrefix("$rootPrefix/")
        else -> File(parentPath).name.ifBlank { parentPath }
    }
    return relative.ifBlank { "" }
}

@Composable
fun Folders(
    discoveredFolders: List<FolderInfo>,
    allSongs: List<Song>,
    searchQuery: String = "",
    isGridMode: Boolean = false,
    viewModel: MusicViewModel? = null,
    onExcludeFolder: (String) -> Unit,
    onRemoveManualFolder: (String) -> Unit = {},
    manualFolderUris: Set<String> = emptySet(),
    onAddMissingFolder: (Uri) -> Unit = {},
    onPlayFolder: (String, String) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onExcludeSong: (Long) -> Unit,
    isLoading: Boolean = false,
    onInsertNext: (Song) -> Unit = {},
    onAddToQueue: (Song) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var selectedFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var sortOrder by rememberSaveable { mutableStateOf(FolderSort.NAME_ASC) }
    var gridViewEnabled by rememberSaveable { mutableStateOf(isGridMode) }
    var folderInfoBucket by remember { mutableStateOf<RealFolderBucket?>(null) }

    // Build real, non-empty folder buckets strictly from active playable songs
    val excludedPaths = remember(discoveredFolders) {
        discoveredFolders
            .asSequence()
            .filter { it.isExcluded }
            .map { it.path.trimEnd('/') }
            .filter { it.isNotBlank() }
            .toSet()
    }

    val realFolders = remember(allSongs, excludedPaths) {
        val grouped = LinkedHashMap<String, MutableList<Song>>()
        for (song in allSongs) {
            if (song.duration <= 0L) continue
            val cleanPath = song.folderPath.trimEnd('/')
            if (cleanPath.isBlank() || cleanPath in excludedPaths) continue
            grouped.getOrPut(cleanPath) { mutableListOf() }.add(song)
        }

        grouped.mapNotNull { (cleanPath, groupSongs) ->
            if (groupSongs.isEmpty()) return@mapNotNull null
            val sortedSongs = groupSongs.sortedBy { it.title.lowercase(Locale.getDefault()) }
            val folderName = sortedSongs.firstOrNull()?.folderName?.takeIf { it.isNotBlank() }
                ?: File(cleanPath).name.ifBlank { "Music" }
            val totalDurationMs = sortedSongs.sumOf { it.duration }
            val previewArtUris = sortedSongs
                .asSequence()
                .mapNotNull { it.albumArtUri }
                .distinct()
                .take(4)
                .toList()
            RealFolderBucket(
                path = cleanPath,
                name = folderName,
                parentHint = buildParentHint(cleanPath),
                songs = sortedSongs,
                totalDurationMs = totalDurationMs,
                previewArtUris = previewArtUris
            )
        }
    }

    val duplicateFolderNames = remember(realFolders) {
        realFolders
            .groupingBy { it.name.lowercase(Locale.getDefault()) }
            .eachCount()
            .filterValues { it > 1 }
            .keys
    }

    val displayedFolders = remember(realFolders, searchQuery, sortOrder) {
        val filtered = if (searchQuery.isBlank()) {
            realFolders
        } else {
            realFolders.filter { bucket ->
                bucket.name.fuzzyMatch(searchQuery) ||
                    bucket.parentHint.fuzzyMatch(searchQuery) ||
                    bucket.songs.any { it.title.fuzzyMatch(searchQuery) || it.artist.fuzzyMatch(searchQuery) }
            }
        }

        when (sortOrder) {
            FolderSort.NAME_ASC -> filtered.sortedBy { it.name.lowercase(Locale.getDefault()) }
            FolderSort.NAME_DESC -> filtered.sortedByDescending { it.name.lowercase(Locale.getDefault()) }
            FolderSort.TRACKS_COUNT -> filtered.sortedWith(
                compareByDescending<RealFolderBucket> { it.songs.size }
                    .thenBy { it.name.lowercase(Locale.getDefault()) }
            )
            FolderSort.DURATION -> filtered.sortedWith(
                compareByDescending<RealFolderBucket> { it.totalDurationMs }
                    .thenBy { it.name.lowercase(Locale.getDefault()) }
            )
        }
    }

    val selectedBucket = remember(selectedFolderPath, realFolders) {
        val target = selectedFolderPath?.trimEnd('/') ?: return@remember null
        realFolders.firstOrNull { it.path == target }
    }

    // Auto-exit Folder Detail cleanly if its last playable track was removed/hidden
    LaunchedEffect(selectedFolderPath, selectedBucket) {
        if (selectedFolderPath != null && selectedBucket == null) {
            viewModel?.clearSelectedSongs()
            selectedFolderPath = null
        }
    }

    BackHandler(enabled = selectedBucket != null) {
        viewModel?.clearSelectedSongs()
        selectedFolderPath = null
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = selectedBucket,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
            },
            label = "folders_navigation"
        ) { activeBucket ->
            if (activeBucket != null) {
                FolderSongsDetailView(
                    bucket = activeBucket,
                    searchQuery = searchQuery,
                    viewModel = viewModel,
                    onBack = {
                        viewModel?.clearSelectedSongs()
                        selectedFolderPath = null
                    },
                    onPlaySong = { song, orderedSongs ->
                        onPlaySong(song, orderedSongs)
                    },
                    onPlayAll = { orderedSongs ->
                        if (orderedSongs.isNotEmpty()) {
                            if (viewModel != null) {
                                viewModel.playQueue(orderedSongs, 0, "Folder: ${activeBucket.name}")
                            } else {
                                onPlayFolder(activeBucket.path, activeBucket.name)
                            }
                        }
                    },
                    onShufflePlay = { orderedSongs ->
                        val shuffled = orderedSongs.shuffled()
                        if (shuffled.isNotEmpty()) {
                            if (viewModel != null) {
                                viewModel.playQueue(shuffled, 0, "Folder: ${activeBucket.name}")
                            } else {
                                onPlaySong(shuffled.first(), shuffled)
                            }
                        }
                    },
                    onAddAllToQueue = {
                        activeBucket.songs.forEach { onAddToQueue(it) }
                        Toast.makeText(
                            context,
                            "Added ${activeBucket.songs.size} tracks to queue",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onHideFolder = {
                        onExcludeFolder(activeBucket.path)
                        viewModel?.clearSelectedSongs()
                        selectedFolderPath = null
                        Toast.makeText(
                            context,
                            "Hidden ${activeBucket.name}",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onShowInfo = { folderInfoBucket = activeBucket },
                    onExcludeSong = onExcludeSong,
                    onInsertNext = onInsertNext,
                    onAddToQueue = onAddToQueue
                )
            } else {
                FoldersOverviewContent(
                    folders = displayedFolders,
                    duplicateFolderNames = duplicateFolderNames,
                    searchQuery = searchQuery,
                    isLoading = isLoading,
                    gridViewEnabled = gridViewEnabled,
                    sortOrder = sortOrder,
                    onToggleViewMode = { gridViewEnabled = !gridViewEnabled },
                    onSelectSort = { sortOrder = it },
                    onRescan = {
                        viewModel?.rescanStorage()
                        Toast.makeText(context, "Rescanning music folders…", Toast.LENGTH_SHORT).show()
                    },
                    onOpenFolder = { bucket ->
                        selectedFolderPath = bucket.path
                    },
                    onPlayBucket = { bucket ->
                        if (bucket.songs.isNotEmpty()) {
                            if (viewModel != null) {
                                viewModel.playQueue(bucket.songs, 0, "Folder: ${bucket.name}")
                            } else {
                                onPlayFolder(bucket.path, bucket.name)
                            }
                        }
                    },
                    onShuffleBucket = { bucket ->
                        val shuffled = bucket.songs.shuffled()
                        if (shuffled.isNotEmpty()) {
                            if (viewModel != null) {
                                viewModel.playQueue(shuffled, 0, "Folder: ${bucket.name}")
                            } else {
                                onPlaySong(shuffled.first(), shuffled)
                            }
                        }
                    },
                    onAddBucketToQueue = { bucket ->
                        bucket.songs.forEach { onAddToQueue(it) }
                        Toast.makeText(
                            context,
                            "Added ${bucket.songs.size} tracks to queue",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onHideBucket = { bucket ->
                        onExcludeFolder(bucket.path)
                        Toast.makeText(
                            context,
                            "Hidden ${bucket.name}",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onShowBucketInfo = { bucket ->
                        folderInfoBucket = bucket
                    }
                )
            }
        }
    }

    folderInfoBucket?.let { bucket ->
        FolderInfoDialog(
            bucket = bucket,
            onDismiss = { folderInfoBucket = null }
        )
    }
}

@Composable
private fun FoldersOverviewContent(
    folders: List<RealFolderBucket>,
    duplicateFolderNames: Set<String>,
    searchQuery: String,
    isLoading: Boolean,
    gridViewEnabled: Boolean,
    sortOrder: FolderSort,
    onToggleViewMode: () -> Unit,
    onSelectSort: (FolderSort) -> Unit,
    onRescan: () -> Unit,
    onOpenFolder: (RealFolderBucket) -> Unit,
    onPlayBucket: (RealFolderBucket) -> Unit,
    onShuffleBucket: (RealFolderBucket) -> Unit,
    onAddBucketToQueue: (RealFolderBucket) -> Unit,
    onHideBucket: (RealFolderBucket) -> Unit,
    onShowBucketInfo: (RealFolderBucket) -> Unit
) {
    val bottomPadding = LocalPlayerBottomPadding.current + 16.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        FolderControlsBar(
            folderCount = folders.size,
            gridViewEnabled = gridViewEnabled,
            sortOrder = sortOrder,
            onToggleViewMode = onToggleViewMode,
            onSelectSort = onSelectSort,
            onRescan = onRescan
        )

        when {
            isLoading && folders.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(30.dp),
                        strokeWidth = 2.6.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            folders.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyCategoryState(
                        icon = if (searchQuery.isNotBlank()) Icons.Rounded.SearchOff else Icons.Rounded.FolderOff,
                        title = if (searchQuery.isNotBlank()) "No Matching Folders" else "No Music Folders",
                        description = if (searchQuery.isNotBlank()) {
                            "No folders match \"$searchQuery\"."
                        } else {
                            "Folders with playable audio files will appear here automatically."
                        }
                    )
                }
            }

            gridViewEnabled -> {
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollFade(gridState),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = bottomPadding
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = folders,
                        key = { it.path },
                        contentType = { "folder_grid_tile" }
                    ) { bucket ->
                        val showParentHint = bucket.name.lowercase(Locale.getDefault()) in duplicateFolderNames &&
                            bucket.parentHint.isNotBlank()
                        ModernFolderGridTile(
                            bucket = bucket,
                            showParentHint = showParentHint,
                            onClick = { onOpenFolder(bucket) },
                            onPlay = { onPlayBucket(bucket) },
                            onShuffle = { onShuffleBucket(bucket) },
                            onAddToQueue = { onAddBucketToQueue(bucket) },
                            onHideFolder = { onHideBucket(bucket) },
                            onShowInfo = { onShowBucketInfo(bucket) }
                        )
                    }

                    item(
                        key = "folders_grid_brand_footer",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "brand_footer"
                    ) {
                        MadeInIndiaFooter()
                    }
                }
            }

            else -> {
                val listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollFade(listState),
                    contentPadding = PaddingValues(
                        top = 2.dp,
                        bottom = bottomPadding
                    )
                ) {
                    itemsIndexed(
                        items = folders,
                        key = { _, bucket -> bucket.path },
                        contentType = { _, _ -> "folder_list_row" }
                    ) { index, bucket ->
                        val showParentHint = bucket.name.lowercase(Locale.getDefault()) in duplicateFolderNames &&
                            bucket.parentHint.isNotBlank()
                        ModernFolderListRow(
                            bucket = bucket,
                            showParentHint = showParentHint,
                            showDivider = index < folders.lastIndex,
                            onClick = { onOpenFolder(bucket) },
                            onPlay = { onPlayBucket(bucket) },
                            onShuffle = { onShuffleBucket(bucket) },
                            onAddToQueue = { onAddBucketToQueue(bucket) },
                            onHideFolder = { onHideBucket(bucket) },
                            onShowInfo = { onShowBucketInfo(bucket) }
                        )
                    }

                    item(
                        key = "folders_list_brand_footer",
                        contentType = "brand_footer"
                    ) {
                        MadeInIndiaFooter()
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderControlsBar(
    folderCount: Int,
    gridViewEnabled: Boolean,
    sortOrder: FolderSort,
    onToggleViewMode: () -> Unit,
    onSelectSort: (FolderSort) -> Unit,
    onRescan: () -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "Folders",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = folderCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        IconButton(
            onClick = onToggleViewMode,
            modifier = Modifier
                .size(36.dp)
                .testTag("folders_view_toggle")
        ) {
            Icon(
                imageVector = if (gridViewEnabled) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                contentDescription = if (gridViewEnabled) "Switch to list view" else "Switch to grid view",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(2.dp))

        Box {
            IconButton(
                onClick = { showSortMenu = true },
                modifier = Modifier
                    .size(36.dp)
                    .testTag("folders_sort_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = "Sort folders",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropContext(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false }
            ) {
                DropContextItem(
                    text = "Name (A–Z)",
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    isSelected = sortOrder == FolderSort.NAME_ASC,
                    onClick = {
                        onSelectSort(FolderSort.NAME_ASC)
                        showSortMenu = false
                    }
                )
                DropContextItem(
                    text = "Name (Z–A)",
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    isSelected = sortOrder == FolderSort.NAME_DESC,
                    onClick = {
                        onSelectSort(FolderSort.NAME_DESC)
                        showSortMenu = false
                    }
                )
                DropContextItem(
                    text = "Most Tracks",
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    isSelected = sortOrder == FolderSort.TRACKS_COUNT,
                    onClick = {
                        onSelectSort(FolderSort.TRACKS_COUNT)
                        showSortMenu = false
                    }
                )
                DropContextItem(
                    text = "Longest Duration",
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    isSelected = sortOrder == FolderSort.DURATION,
                    onClick = {
                        onSelectSort(FolderSort.DURATION)
                        showSortMenu = false
                    }
                )
            }
        }

        Spacer(modifier = Modifier.width(2.dp))

        IconButton(
            onClick = onRescan,
            modifier = Modifier
                .size(36.dp)
                .testTag("folders_rescan_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Rescan music folders",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ModernFolderListRow(
    bucket: RealFolderBucket,
    showParentHint: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddToQueue: () -> Unit,
    onHideFolder: () -> Unit,
    onShowInfo: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    val trackLabel = "${bucket.songs.size} ${if (bucket.songs.size == 1) "track" else "tracks"}"
    val durationLabel = formatFolderDuration(bucket.totalDurationMs)
    val subtitle = if (showParentHint) {
        "$trackLabel • $durationLabel • ${bucket.parentHint}"
    } else {
        "$trackLabel • $durationLabel"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderEmblem(
                previewArtUri = bucket.previewArtUris.firstOrNull(),
                sizeDp = 48
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = bucket.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${bucket.name}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options for ${bucket.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }

                FolderActionsMenu(
                    expanded = showMenu,
                    onDismiss = { showMenu = false },
                    onPlay = onPlay,
                    onShuffle = onShuffle,
                    onAddToQueue = onAddToQueue,
                    onHideFolder = onHideFolder,
                    onShowInfo = onShowInfo
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun ModernFolderGridTile(
    bucket: RealFolderBucket,
    showParentHint: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddToQueue: () -> Unit,
    onHideFolder: () -> Unit,
    onShowInfo: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    val trackLabel = "${bucket.songs.size} ${if (bucket.songs.size == 1) "track" else "tracks"}"
    val subtitle = "$trackLabel • ${formatFolderDuration(bucket.totalDurationMs)}"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                FolderEmblem(
                    previewArtUri = bucket.previewArtUris.firstOrNull(),
                    sizeDp = 46
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .clickable(onClick = onPlay),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${bucket.name}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options for ${bucket.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FolderActionsMenu(
                            expanded = showMenu,
                            onDismiss = { showMenu = false },
                            onPlay = onPlay,
                            onShuffle = onShuffle,
                            onAddToQueue = onAddToQueue,
                            onHideFolder = onHideFolder,
                            onShowInfo = onShowInfo
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = bucket.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (showParentHint) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = bucket.parentHint,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FolderEmblem(
    previewArtUri: Uri?,
    sizeDp: Int
) {
    val context = LocalContext.current
    val artRequest = remember(previewArtUri, context) {
        previewArtUri?.let { uri ->
            ImageRequest.Builder(context)
                .data(uri)
                .size(64)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .crossfade(false)
                .build()
        }
    }

    Box(modifier = Modifier.size(sizeDp.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size((sizeDp * 0.50f).dp)
            )
        }

        if (artRequest != null) {
            AsyncImage(
                model = artRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(19.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.surface,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun FolderActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddToQueue: () -> Unit,
    onHideFolder: () -> Unit,
    onShowInfo: () -> Unit
) {
    DropContext(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        DropContextItem(
            text = "Play Folder",
            icon = Icons.Rounded.PlayArrow,
            onClick = {
                onDismiss()
                onPlay()
            }
        )
        DropContextItem(
            text = "Shuffle",
            icon = Icons.Rounded.Shuffle,
            onClick = {
                onDismiss()
                onShuffle()
            }
        )
        DropContextItem(
            text = "Add to Queue",
            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
            onClick = {
                onDismiss()
                onAddToQueue()
            }
        )
        DropContextItem(
            text = "Hide Folder",
            icon = Icons.Rounded.VisibilityOff,
            onClick = {
                onDismiss()
                onHideFolder()
            }
        )
        DropContextItem(
            text = "Folder Info",
            icon = Icons.Rounded.Info,
            onClick = {
                onDismiss()
                onShowInfo()
            }
        )
    }
}
