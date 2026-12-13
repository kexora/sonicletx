package com.kexora.soniclet.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kexora.soniclet.player.MusicViewModel
import com.kexora.soniclet.player.NavigationTab
import com.kexora.soniclet.ui.components.common.MadeInIndiaFooter
import com.kexora.soniclet.ui.components.common.SonicletSlimSwitch

private data class TabPreset(
    val id: String,
    val name: String,
    val icon: ImageVector,
    val tabs: List<NavigationTab>
)

@Composable
fun HomeTabsCustomizerSubPage(
    viewModel: MusicViewModel,
    onBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val allAvailableTabs = viewModel.defaultMainTabs
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var currentOrderedTabs by remember {
        val active = uiState.activeMainTabs.ifEmpty { viewModel.defaultMainTabs }
        val remaining = allAvailableTabs.filter { it !in active }
        mutableStateOf(active + remaining)
    }

    var activeTabs by remember {
        mutableStateOf(uiState.activeMainTabs.ifEmpty { viewModel.defaultMainTabs }.toSet())
    }

    var draggingTab by remember { mutableStateOf<NavigationTab?>(null) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(uiState.activeMainTabs) {
        if (draggingTab == null) {
            val active = uiState.activeMainTabs.ifEmpty { viewModel.defaultMainTabs }
            val existingRemaining = currentOrderedTabs.filter { it !in active }
            val missing = allAvailableTabs.filter { it !in active && it !in existingRemaining }
            currentOrderedTabs = active + existingRemaining + missing
            activeTabs = active.toSet()
        }
    }

    val activeList = remember(currentOrderedTabs, activeTabs) {
        currentOrderedTabs.filter { it in activeTabs }
    }
    val hiddenList = remember(currentOrderedTabs, activeTabs) {
        currentOrderedTabs.filter { it !in activeTabs }
    }

    fun toggleTabActive(tab: NavigationTab) {
        val newActive = if (tab in activeTabs) {
            if (activeTabs.size <= 1) return
            activeTabs - tab
        } else {
            activeTabs + tab
        }
        activeTabs = newActive
        val finalized = currentOrderedTabs.filter { it in newActive }
        viewModel.updateActiveMainTabs(finalized)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val onDragStartForTab: (NavigationTab) -> Unit = { tab ->
        draggingTab = tab
        dragAccumulatedY = 0f
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val onDragDeltaForTab: (NavigationTab, Float) -> Unit = { tab, deltaY ->
        dragAccumulatedY += deltaY
        val slotHeight = if (itemHeightPx > 0f) itemHeightPx else with(density) { 58.dp.toPx() }
        val threshold = slotHeight * 0.60f

        val currentActiveIdx = activeList.indexOf(tab)
        if (currentActiveIdx != -1) {
            if (dragAccumulatedY > threshold && currentActiveIdx < activeList.size - 1) {
                val nextTab = activeList[currentActiveIdx + 1]
                val fullIdx = currentOrderedTabs.indexOf(tab)
                val nextIdx = currentOrderedTabs.indexOf(nextTab)
                if (fullIdx != -1 && nextIdx != -1) {
                    val list = currentOrderedTabs.toMutableList()
                    list[fullIdx] = nextTab
                    list[nextIdx] = tab
                    currentOrderedTabs = list
                    dragAccumulatedY = 0f
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            } else if (dragAccumulatedY < -threshold && currentActiveIdx > 0) {
                val prevTab = activeList[currentActiveIdx - 1]
                val fullIdx = currentOrderedTabs.indexOf(tab)
                val prevIdx = currentOrderedTabs.indexOf(prevTab)
                if (fullIdx != -1 && prevIdx != -1) {
                    val list = currentOrderedTabs.toMutableList()
                    list[fullIdx] = prevTab
                    list[prevIdx] = tab
                    currentOrderedTabs = list
                    dragAccumulatedY = 0f
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }

    val onDragEndForTab: () -> Unit = {
        draggingTab = null
        dragAccumulatedY = 0f
        val finalized = currentOrderedTabs.filter { it in activeTabs }
        if (finalized.isNotEmpty()) {
            viewModel.updateActiveMainTabs(finalized)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val presets = remember(allAvailableTabs) {
        listOf(
            TabPreset(
                id = "default",
                name = "Default (5)",
                icon = Icons.Rounded.Tune,
                tabs = listOf(NavigationTab.HOME, NavigationTab.PLAYER, NavigationTab.RADIO, NavigationTab.PLAYLISTS, NavigationTab.FOLDERS)
            ),
            TabPreset(
                id = "minimal",
                name = "Minimal (2)",
                icon = Icons.Rounded.Speed,
                tabs = listOf(NavigationTab.HOME, NavigationTab.PLAYER)
            ),
            TabPreset(
                id = "library",
                name = "Library (5)",
                icon = Icons.Rounded.LibraryMusic,
                tabs = listOf(NavigationTab.HOME, NavigationTab.PLAYER, NavigationTab.ALBUMS, NavigationTab.ARTISTS, NavigationTab.FOLDERS)
            ),
            TabPreset(
                id = "vibe",
                name = "Vibe & Mood (4)",
                icon = Icons.Rounded.AutoAwesome,
                tabs = listOf(NavigationTab.HOME, NavigationTab.PLAYLISTS, NavigationTab.MOODS, NavigationTab.GENRES)
            ),
            TabPreset(
                id = "studio",
                name = "Studio / DJ (5)",
                icon = Icons.Rounded.Equalizer,
                tabs = listOf(NavigationTab.HOME, NavigationTab.PLAYER, NavigationTab.FOLDERS, NavigationTab.QUEUE, NavigationTab.STATS)
            ),
            TabPreset(
                id = "all",
                name = "All Tabs (${allAvailableTabs.size})",
                icon = Icons.Rounded.CheckCircle,
                tabs = allAvailableTabs
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // 1. LIVE TAB BAR PREVIEW (True edge-to-edge LazyRow)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "LIVE TAB BAR PREVIEW",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${activeList.size} visible",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(activeList, key = { "preview_${it.name}" }) { tab ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = getTabIcon(tab),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = getTabTitle(tab),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        // 2. QUICK PRESETS (True edge-to-edge LazyRow)
        EdgeSectionHeader(title = "QUICK PRESETS")

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(presets, key = { it.id }) { preset ->
                val isSelected = activeTabs == preset.tabs.toSet() && activeList == preset.tabs
                Surface(
                    onClick = {
                        val newOrder = preset.tabs + allAvailableTabs.filter { it !in preset.tabs }
                        currentOrderedTabs = newOrder
                        activeTabs = preset.tabs.toSet()
                        viewModel.updateActiveMainTabs(preset.tabs)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("home_tabs_preset_${preset.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = preset.icon,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        // 3. ACTIVE TABS (Box-free flat rows with drag handle + slim switch)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ACTIVE TABS (${activeList.size})",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Drag handle to reorder",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        activeList.forEachIndexed { activeIdx, tab ->
            key(tab) {
                val isDragging = draggingTab == tab
                val translationY = if (isDragging) dragAccumulatedY else 0f

                ActiveTabRowItem(
                    tab = tab,
                    canDisable = activeTabs.size > 1,
                    isDragging = isDragging,
                    translationY = translationY,
                    onMeasuredHeight = { h ->
                        if (itemHeightPx == 0f) itemHeightPx = h
                    },
                    onDragStart = { onDragStartForTab(tab) },
                    onDragDelta = { deltaY -> onDragDeltaForTab(tab, deltaY) },
                    onDragEnd = onDragEndForTab,
                    onToggle = { toggleTabActive(tab) }
                )

                if (activeIdx < activeList.lastIndex) {
                    EdgeHairlineDivider()
                }
            }
        }

        // 4. HIDDEN TABS (Box-free flat rows)
        if (hiddenList.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

            EdgeSectionHeader(
                title = "HIDDEN TABS (${hiddenList.size})",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            hiddenList.forEachIndexed { idx, tab ->
                key(tab) {
                    HiddenTabRowItem(
                        tab = tab,
                        onToggle = { toggleTabActive(tab) }
                    )
                    if (idx < hiddenList.lastIndex) {
                        EdgeHairlineDivider()
                    }
                }
            }
        }

        MadeInIndiaFooter()
        EdgeSettingsBottomSpacer()
    }
}

@Composable
private fun ActiveTabRowItem(
    tab: NavigationTab,
    canDisable: Boolean,
    isDragging: Boolean,
    translationY: Float,
    onMeasuredHeight: (Float) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggle: () -> Unit
) {
    val animatedScale by animateFloatAsState(
        targetValue = if (isDragging) 1.02f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "tab_row_scale"
    )

    val animatedElevation by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tab_row_elevation"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 1f)
            .graphicsLayer {
                this.translationY = translationY
                scaleX = animatedScale
                scaleY = animatedScale
                shadowElevation = animatedElevation.toPx()
            }
            .clip(if (isDragging) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp))
            .background(if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .onGloballyPositioned { coordinates ->
                onMeasuredHeight(coordinates.size.height.toFloat())
            }
            .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .pointerInput(tab) {
                    detectVerticalDragGestures(
                        onDragStart = { onDragStart() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            onDragDelta(dragAmount)
                        },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = "Drag to reorder ${getTabTitle(tab)}",
                tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Icon(
            imageVector = getTabIcon(tab),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = getTabTitle(tab),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = getTabSubtitle(tab),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        SonicletSlimSwitch(
            checked = true,
            onCheckedChange = { onToggle() },
            enabled = canDisable
        )
    }
}

@Composable
private fun HiddenTabRowItem(
    tab: NavigationTab,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = getTabIcon(tab),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = getTabTitle(tab),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = getTabSubtitle(tab),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        SonicletSlimSwitch(
            checked = false,
            onCheckedChange = { onToggle() }
        )
    }
}

private fun getTabTitle(tab: NavigationTab): String {
    return when (tab) {
        NavigationTab.HOME -> "Home"
        NavigationTab.PLAYER -> "Songs"
        NavigationTab.RADIO -> "Radio"
        NavigationTab.PLAYLISTS -> "Playlists"
        NavigationTab.FOLDERS -> "Folders"
        NavigationTab.ARTISTS -> "Artists"
        NavigationTab.ALBUMS -> "Albums"
        NavigationTab.GENRES -> "Genres"
        NavigationTab.MOODS -> "Moods"
        NavigationTab.QUEUE -> "Queue"
        NavigationTab.STATS -> "Wrapped"
        else -> tab.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
    }
}

private fun getTabSubtitle(tab: NavigationTab): String {
    return when (tab) {
        NavigationTab.HOME -> "Dashboard, mix & quick access"
        NavigationTab.PLAYER -> "All audio tracks & sorting"
        NavigationTab.RADIO -> "Live stations & offline saved tracks"
        NavigationTab.PLAYLISTS -> "Smart & custom mixes"
        NavigationTab.FOLDERS -> "Storage file directory browser"
        NavigationTab.ARTISTS -> "Solo & collaboration artists"
        NavigationTab.ALBUMS -> "Album collections & discs"
        NavigationTab.GENRES -> "Music style categories"
        NavigationTab.MOODS -> "Chill, energetic & emotional"
        NavigationTab.QUEUE -> "Now playing order"
        NavigationTab.STATS -> "Listening habits & analytics"
        else -> "Custom category"
    }
}

private fun getTabIcon(tab: NavigationTab): ImageVector {
    return when (tab) {
        NavigationTab.HOME -> Icons.Rounded.Home
        NavigationTab.PLAYER -> Icons.Rounded.MusicNote
        NavigationTab.RADIO -> Icons.Rounded.Radio
        NavigationTab.PLAYLISTS -> Icons.AutoMirrored.Filled.QueueMusic
        NavigationTab.FOLDERS -> Icons.Rounded.Folder
        NavigationTab.ARTISTS -> Icons.Rounded.Person
        NavigationTab.ALBUMS -> Icons.Rounded.Album
        NavigationTab.GENRES -> Icons.Rounded.Category
        NavigationTab.MOODS -> Icons.Rounded.Mood
        NavigationTab.QUEUE -> Icons.AutoMirrored.Rounded.PlaylistPlay
        NavigationTab.STATS -> Icons.Default.BarChart
        else -> Icons.Rounded.Tab
    }
}
