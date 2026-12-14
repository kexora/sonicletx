package com.kexora.soniclet.library

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kexora.soniclet.LocalPlayerBottomPadding
import com.kexora.soniclet.database.Song
import com.kexora.soniclet.player.MusicUiState
import com.kexora.soniclet.player.MusicViewModel
import com.kexora.soniclet.ui.components.common.DropContext
import com.kexora.soniclet.ui.components.common.DropContextItem
import com.kexora.soniclet.ui.components.common.MadeInIndiaFooter
import com.kexora.soniclet.ui.components.common.SongItemRow
import com.kexora.soniclet.ui.components.common.scrollFade
import com.kexora.soniclet.utils.fuzzyMatch
import java.util.Locale

enum class FolderTrackSort {
    TITLE_ASC, ARTIST, DURATION, RECENTLY_ADDED
}

@Composable
fun FolderSongsDetailView(
    bucket: RealFolderBucket,
    searchQuery: String,
    viewModel: MusicViewModel?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onAddAllToQueue: () -> Unit,
    onHideFolder: () -> Unit,
    onShowInfo: () -> Unit,
    onExcludeSong: (Long) -> Unit,
    onInsertNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit
) {
    val context = LocalContext.current
    val uiState = viewModel?.uiState?.collectAsState()?.value ?: remember { MusicUiState() }
    val selectedSongIds = uiState.selectedSongIds
    val isMultiSelectMode = selectedSongIds.isNotEmpty()

    var localSearch by rememberSaveable(bucket.path) { mutableStateOf("") }
    var trackSort by rememberSaveable(bucket.path) { mutableStateOf(FolderTrackSort.TITLE_ASC) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    // Never display an empty ghost folder view
    LaunchedEffect(bucket.songs.isEmpty()) {
        if (bucket.songs.isEmpty()) {
            onBack()
        }
    }

    // First Back press clears multi-select mode cleanly before exiting folder detail
    BackHandler(enabled = isMultiSelectMode) {
        viewModel?.clearSelectedSongs()
    }

    val activeQuery = if (localSearch.isNotBlank()) localSearch else searchQuery

    val displayedSongs = remember(bucket.songs, activeQuery, trackSort) {
        val filtered = if (activeQuery.isBlank()) {
            bucket.songs
        } else {
            bucket.songs.filter { song ->
                song.title.fuzzyMatch(activeQuery) ||
                    song.artist.fuzzyMatch(activeQuery) ||
                    song.album.fuzzyMatch(activeQuery)
            }
        }

        when (trackSort) {
            FolderTrackSort.TITLE_ASC -> filtered.sortedBy { it.title.lowercase(Locale.getDefault()) }
            FolderTrackSort.ARTIST -> filtered.sortedWith(
                compareBy<Song> { it.artist.lowercase(Locale.getDefault()) }
                    .thenBy { it.title.lowercase(Locale.getDefault()) }
            )
            FolderTrackSort.DURATION -> filtered.sortedWith(
                compareByDescending<Song> { it.duration }
                    .thenBy { it.title.lowercase(Locale.getDefault()) }
            )
            FolderTrackSort.RECENTLY_ADDED -> filtered.sortedWith(
                compareByDescending<Song> { it.dateAdded }
                    .thenBy { it.title.lowercase(Locale.getDefault()) }
            )
        }
    }

    val trackCountLabel = "${bucket.songs.size} ${if (bucket.songs.size == 1) "track" else "tracks"}"
    val headerSubtitle = "$trackCountLabel • ${formatFolderDuration(bucket.totalDurationMs)}"
    val listState = rememberLazyListState()
    val bottomPadding = LocalPlayerBottomPadding.current + if (isMultiSelectMode) 80.dp else 16.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        // Slim sticky top header (swaps smoothly into selection header during multi-select)
        if (isMultiSelectMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel?.clearSelectedSongs() },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("folder_selection_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Text(
                    text = "${selectedSongIds.size} selected",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                )

                TextButton(
                    onClick = { viewModel?.selectAllSongs(displayedSongs.map { it.id }) },
                    modifier = Modifier.testTag("folder_selection_select_all")
                ) {
                    Text(
                        text = "Select All",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                TextButton(
                    onClick = { viewModel?.clearSelectedSongs() },
                    modifier = Modifier.testTag("folder_selection_clear")
                ) {
                    Text(
                        text = "Clear",
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("folder_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to folders",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = bucket.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("folder_detail_sort")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort tracks",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropContext(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        DropContextItem(
                            text = "Title (A–Z)",
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            isSelected = trackSort == FolderTrackSort.TITLE_ASC,
                            onClick = {
                                trackSort = FolderTrackSort.TITLE_ASC
                                showSortMenu = false
                            }
                        )
                        DropContextItem(
                            text = "Artist",
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            isSelected = trackSort == FolderTrackSort.ARTIST,
                            onClick = {
                                trackSort = FolderTrackSort.ARTIST
                                showSortMenu = false
                            }
                        )
                        DropContextItem(
                            text = "Duration",
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            isSelected = trackSort == FolderTrackSort.DURATION,
                            onClick = {
                                trackSort = FolderTrackSort.DURATION
                                showSortMenu = false
                            }
                        )
                        DropContextItem(
                            text = "Recently Added",
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            isSelected = trackSort == FolderTrackSort.RECENTLY_ADDED,
                            onClick = {
                                trackSort = FolderTrackSort.RECENTLY_ADDED
                                showSortMenu = false
                            }
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("folder_detail_more")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More folder options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropContext(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        DropContextItem(
                            text = "Add All to Queue",
                            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            onClick = {
                                showMoreMenu = false
                                onAddAllToQueue()
                            }
                        )
                        DropContextItem(
                            text = "Hide Folder",
                            icon = Icons.Rounded.VisibilityOff,
                            onClick = {
                                showMoreMenu = false
                                onHideFolder()
                            }
                        )
                        DropContextItem(
                            text = "Folder Info",
                            icon = Icons.Rounded.Info,
                            onClick = {
                                showMoreMenu = false
                                onShowInfo()
                            }
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .scrollFade(listState),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            // Sleek compact Play All / Shuffle Action Strip
            item(
                key = "folder_action_strip",
                contentType = "folder_action_strip"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { onPlayAll(displayedSongs) },
                        enabled = displayedSongs.isNotEmpty(),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("folder_play_all_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play All",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp
                                )
                            )
                        }
                    }

                    Surface(
                        onClick = { onShufflePlay(displayedSongs) },
                        enabled = displayedSongs.isNotEmpty(),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("folder_shuffle_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Shuffle",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp
                                )
                            )
                        }
                    }
                }
            }

            // Optional slim in-folder filter bar for larger folders (10+ tracks)
            if (bucket.songs.size >= 10) {
                item(
                    key = "folder_search_bar",
                    contentType = "folder_search_bar"
                ) {
                    FolderInlineFilterBar(
                        query = localSearch,
                        placeholder = "Filter in ${bucket.name}…",
                        onQueryChange = { localSearch = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            if (displayedSongs.isEmpty()) {
                item(
                    key = "folder_no_filter_matches",
                    contentType = "folder_empty_state"
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No matching tracks",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "No tracks in ${bucket.name} match \"$activeQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(
                    items = displayedSongs,
                    key = { it.id },
                    contentType = { "folder_song_row" }
                ) { song ->
                    val isCurrentPlaying = song.id == uiState.currentSong?.id
                    val isMulti = selectedSongIds.contains(song.id)
                    val isFav = uiState.favoriteSongIds.contains(song.id)

                    SongItemRow(
                        song = song,
                        isSelected = isCurrentPlaying,
                        isPlaying = isCurrentPlaying && uiState.isPlaying,
                        isFavorite = isFav,
                        isMultiSelected = isMulti,
                        isMultiSelectMode = isMultiSelectMode,
                        savedPosition = uiState.playbackPositions[song.id] ?: 0L,
                        horizontalPadding = 12.dp,
                        verticalPadding = 3.dp,
                        highlightQuery = activeQuery,
                        onSongClick = {
                            if (isMultiSelectMode) {
                                viewModel?.toggleSongSelection(song.id)
                            } else {
                                onPlaySong(song, displayedSongs)
                            }
                        },
                        onSongLongClick = {
                            viewModel?.toggleSongSelection(song.id)
                        },
                        onToggleFavoriteSong = {
                            viewModel?.toggleFavorite(song.id)
                        },
                        onInsertNext = { onInsertNext(song) },
                        onAddToQueue = { onAddToQueue(song) },
                        onDeleteSongItem = {
                            viewModel?.deleteSong(song)
                            Toast.makeText(context, "Song deleted", Toast.LENGTH_SHORT).show()
                        },
                        onHideSongItem = {
                            onExcludeSong(song.id)
                            Toast.makeText(context, "Song hidden", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }

            item(
                key = "folder_detail_brand_footer",
                contentType = "brand_footer"
            ) {
                MadeInIndiaFooter()
            }
        }
    }
}

@Composable
private fun FolderInlineFilterBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folder_inline_filter_input")
            )
        }
        if (query.isNotEmpty()) {
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
                    .testTag("folder_inline_filter_clear"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear filter",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
