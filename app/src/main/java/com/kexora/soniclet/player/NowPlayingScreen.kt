package com.kexora.soniclet.player

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kexora.soniclet.database.Song
import com.kexora.soniclet.equalizer.*
import com.kexora.soniclet.lyrics.*
import com.kexora.soniclet.tools.*
import com.kexora.soniclet.ui.components.common.FadingMarqueeText
import com.kexora.soniclet.ui.components.player.*
import com.kexora.soniclet.ui.theme.NowPlayingBackdropBase
import com.kexora.soniclet.ui.theme.computeSafeNowPlayingAccent
import com.kexora.soniclet.utils.ArtistParserUtil
import com.kexora.soniclet.utils.SmartTitleCleaner
import com.kexora.soniclet.utils.StoryShareCardGenerator
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Main Now Playing screen layout (NowPlayingScreen / Dhun).
 * Delegates album art & aura visuals to PlayerArtwork.kt and controls/sheets to PlayerControls.kt.
 */
@Composable
fun NowPlayingScreen(
    song: Song,
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    onDismiss: () -> Unit
) {
    Dhun(song = song, uiState = uiState, viewModel = viewModel, onDismiss = onDismiss)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dhun(
    song: Song,
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentPositionState = viewModel.currentPosition.collectAsState()
    val isPlaying = uiState.isPlaying
    val currentPosition = currentPositionState.value
    val totalDuration = uiState.totalDuration
    val repeatMode = uiState.repeatMode.name
    val isFavorite = uiState.favoriteSongIds.contains(song.id)
    val currentLyrics = uiState.currentLyrics
    val activeLyricIndex = uiState.activeLyricIndex
    val isKariModeEnabled = uiState.isKariModeEnabled

    // Raw palette colors from track (for subtle ambient glow)
    val rawDominantColor = uiState.kariDominantColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val rawAccentSource = if (isKariModeEnabled) {
        (uiState.kariVibrantColor ?: uiState.kariDominantColor)?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }

    // Guaranteed High-Contrast Palette Guard (luminance >= 0.42 or crisp Color.White on dark/monochrome art)
    val targetSafeAccent = remember(rawAccentSource) {
        computeSafeNowPlayingAccent(rawAccentSource, fallbackAccent = Color.White)
    }

    val animatedDominant by animateColorAsState(
        targetValue = rawDominantColor,
        animationSpec = tween(400),
        label = "dominant_color"
    )
    val safeAccent by animateColorAsState(
        targetValue = targetSafeAccent,
        animationSpec = tween(360),
        label = "safe_now_playing_accent"
    )

    var showTrackInfoDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var isQueueDrawerExpanded by remember { mutableStateOf(false) }
    var queueDrawerTab by remember { mutableIntStateOf(0) } // 0: Up Next, 1: Lyrics
    var showLyricsInLandscape by remember { mutableStateOf(false) }
    var isInlineLyricsVisible by remember(song.id) { mutableStateOf(false) }
    var showMoreOptionsSheet by remember { mutableStateOf(false) }
    var showAudioInspectorSheet by remember { mutableStateOf(false) }
    var showMoodDialog by remember { mutableStateOf(false) }
    var showQuickAudioFxSheet by remember { mutableStateOf(false) }
    var showMultipleArtistsSheet by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val sheetOffsetY = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        sheetOffsetY.snapTo(0f)
    }

    LaunchedEffect(song.id, isInlineLyricsVisible) {
        if (isInlineLyricsVisible && currentLyrics.isEmpty()) {
            viewModel.loadLyricsForSong(song)
        }
    }

    val dismissSheet: () -> Unit = { onDismiss() }

    BackHandler {
        when {
            isQueueDrawerExpanded -> isQueueDrawerExpanded = false
            isInlineLyricsVisible -> isInlineLyricsVisible = false
            else -> dismissSheet()
        }
    }

    val sheetDragModifier = Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragStart = { },
            onVerticalDrag = { change, dragAmount ->
                if (dragAmount > 0 || sheetOffsetY.value > 0) {
                    change.consume()
                    coroutineScope.launch {
                        val next = (sheetOffsetY.value + dragAmount).coerceAtLeast(0f)
                        sheetOffsetY.snapTo(next)
                    }
                }
            },
            onDragEnd = {
                if (sheetOffsetY.value > 80.dp.toPx()) {
                    coroutineScope.launch {
                        sheetOffsetY.animateTo(
                            targetValue = 600.dp.toPx(),
                            animationSpec = tween(durationMillis = 200, easing = FastOutLinearInEasing)
                        )
                        onDismiss()
                    }
                } else {
                    coroutineScope.launch {
                        sheetOffsetY.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
            },
            onDragCancel = {
                coroutineScope.launch { sheetOffsetY.animateTo(0f) }
            }
        )
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Tactile pause scale-down (0.94f) & spring back to 1.0f when playing
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artwork_play_scale"
    )

    LaunchedEffect(song.id) {
        viewModel.inspectAudioSpecsForSong(song)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "breathing")
    val bgScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isPlaying) 1.06f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "bg_scale"
    )

    val auraGlowScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (isPlaying) 1.06f else 0.96f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "aura_glow_scale"
    )

    val auraGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = if (isPlaying) 0.44f else 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "aura_glow_alpha"
    )

    val favoriteScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "favorite_scale"
    )

    val cleanedTitle = remember(song.title, song.filePath) {
        SmartTitleCleaner.cleanTitle(song.title, song.filePath)
    }
    val cleanedArtist = remember(song.artist) {
        SmartTitleCleaner.cleanArtist(song.artist).ifBlank { "Unknown Artist" }
    }
    val parsedArtists = remember(song.artist, song.title) {
        ArtistParserUtil.splitArtists(song.artist, song.title)
    }
    val playingFromLabel = remember(uiState.queueSourceTitle, song.folderName) {
        uiState.queueSourceTitle.ifBlank { song.folderName.ifBlank { "All Tracks" } }
    }

    val onArtistClick: () -> Unit = {
        if (parsedArtists.size > 1) {
            showMultipleArtistsSheet = true
        } else {
            val targetArtist = parsedArtists.firstOrNull() ?: cleanedArtist
            val allSongs = uiState.allSongsList.ifEmpty { uiState.songList }
            val matchingSongs = allSongs.filter { s ->
                ArtistParserUtil.splitArtists(s.artist, s.title)
                    .any { it.equals(targetArtist, ignoreCase = true) } ||
                    s.artist.equals(targetArtist, ignoreCase = true)
            }
            viewModel.openCategoryAndClosePlayer(targetArtist, "ARTIST", matchingSongs)
        }
    }

    // Clamp extreme system font scaling slightly inside fixed-height player chrome
    val baseDensity = LocalDensity.current
    val playerDensity = remember(baseDensity) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale.coerceIn(0.92f, 1.06f)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, sheetOffsetY.value.roundToInt()) }
            .background(NowPlayingBackdropBase)
            .pointerInput(Unit) {}
    ) {
        DhunArtBackdrop(
            song = song,
            animatedDominant = animatedDominant,
            animatedVibrant = safeAccent,
            bgScale = bgScale
        )

        CompositionLocalProvider(
            LocalDensity provides playerDensity,
            LocalContentColor provides Color.White
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val totalWidth = maxWidth
                val totalHeight = maxHeight

                val isWideOrTablet = totalWidth >= 580.dp && (totalWidth / totalHeight) > 0.72f
                val isLandscapeLayout = isLandscape || isWideOrTablet || (totalWidth > totalHeight * 1.15f)
                val gap = if (totalHeight < 700.dp) 10.dp else 14.dp

                if (isLandscapeLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (showLyricsInLandscape) {
                                LaunchedEffect(song.id, showLyricsInLandscape) {
                                    if (currentLyrics.isEmpty()) {
                                        viewModel.loadLyricsForSong(song)
                                    }
                                }
                                TimeSyncedKaraokeView(
                                    lyrics = currentLyrics,
                                    activeLyricIndex = activeLyricIndex,
                                    currentPosition = currentPosition,
                                    syncOffsetMs = uiState.lyricsSyncOffsetMs,
                                    isKaraokeModeEnabled = uiState.isKaraokeModeEnabled,
                                    lyricsSourceType = uiState.lyricsSourceType,
                                    isLyricsLoading = uiState.isLyricsLoading,
                                    isKariModeEnabled = isKariModeEnabled,
                                    dominantColor = animatedDominant,
                                    vibrantColor = safeAccent,
                                    onSeekTo = { pos -> viewModel.seekTo(pos) },
                                    onAdjustOffset = { delta -> viewModel.adjustLyricsOffset(delta) },
                                    onResetOffset = { viewModel.resetLyricsOffset() },
                                    onToggleKaraokeMode = { viewModel.toggleKaraokeMode() },
                                    onImportLyrics = { uri -> viewModel.importLyricsFromUri(song, uri) },
                                    onClearCustomLyrics = { viewModel.clearImportedLyrics(song) },
                                    isPlaying = isPlaying
                                )
                            } else {
                                DhunLandscapeArtCard(
                                    song = song,
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    totalWidth = totalWidth,
                                    totalHeight = totalHeight,
                                    artScale = artScale,
                                    auraGlowScale = auraGlowScale,
                                    auraGlowAlpha = auraGlowAlpha,
                                    animatedDominant = animatedDominant,
                                    safeAccent = safeAccent,
                                    onOpenInspector = { showAudioInspectorSheet = true }
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1.25f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    FadingMarqueeText(
                                        text = cleanedTitle,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                            lineHeight = 25.sp,
                                            platformStyle = PlatformTextStyle(includeFontPadding = true)
                                        ),
                                        color = Color.White,
                                        delayMillis = 2000L,
                                        enableFade = true,
                                        edgeGradientWidth = 12.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = cleanedArtist,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = Color.White.copy(alpha = 0.76f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(onClick = onArtistClick)
                                    )
                                }

                                NowPlayingFavoriteButton(
                                    isFavorite = isFavorite,
                                    safeAccent = safeAccent,
                                    favoriteScale = favoriteScale,
                                    onClick = { viewModel.toggleFavorite(song.id) }
                                )
                            }

                            SleekYouTubeMusicSeekBar(
                                currentPosition = currentPosition,
                                totalDuration = totalDuration,
                                accentColor = safeAccent,
                                onSeek = { viewModel.seekTo(it) }
                            )

                            DhunPlaybackButtonsRow(
                                uiState = uiState,
                                viewModel = viewModel,
                                isPlaying = isPlaying,
                                repeatMode = repeatMode,
                                safeAccent = safeAccent,
                                playButtonSize = 60.dp,
                                playIconSize = 30.dp,
                                arrangement = Arrangement.SpaceEvenly
                            )

                            DhunLandscapeBottomShortcuts(
                                uiState = uiState,
                                viewModel = viewModel,
                                safeAccent = safeAccent,
                                sheetDragModifier = sheetDragModifier,
                                onOpenQueue = {
                                    queueDrawerTab = 0
                                    isQueueDrawerExpanded = true
                                },
                                onOpenSleepTimer = { showSleepTimerDialog = true },
                                onOpenAudioFx = { showQuickAudioFxSheet = true },
                                onOpenSpeedDialog = { showSpeedDialog = true }
                            )
                        }
                    }
                } else {
                    // ULTRA-CLEAN, COMPACT, BOX-FREE RESPONSIVE PORTRAIT NOW PLAYING
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { change, dragAmount ->
                                    if (dragAmount < -22f) {
                                        change.consume()
                                        queueDrawerTab = 0
                                        isQueueDrawerExpanded = true
                                    }
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // 1. Slim Top Bar (44.dp height, borderless, 20.dp horizontal padding)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .then(sheetDragModifier)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = dismissSheet)
                                    .testTag("now_playing_collapse_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Collapse player",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "PLAYING FROM",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.2.sp,
                                        lineHeight = 12.sp
                                    ),
                                    color = Color.White.copy(alpha = 0.55f),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = playingFromLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 16.sp
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showMoreOptionsSheet = true }
                                    .testTag("now_playing_more_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options",
                                    tint = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // 2. Fluid Hero Album Artwork Stage (dynamically sized to fit every phone screen)
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = true),
                            contentAlignment = Alignment.Center
                        ) {
                            val artSize = minOf(maxWidth - 40.dp, maxHeight - 16.dp, 328.dp)
                                .coerceAtLeast(160.dp)

                            DhunPortraitArtCard(
                                song = song,
                                uiState = uiState,
                                viewModel = viewModel,
                                currentPosition = currentPosition,
                                artSize = artSize,
                                artScale = artScale,
                                auraGlowScale = auraGlowScale,
                                auraGlowAlpha = auraGlowAlpha,
                                animatedDominant = animatedDominant,
                                safeAccent = safeAccent,
                                isInlineLyricsVisible = isInlineLyricsVisible,
                                onToggleInlineLyrics = { isInlineLyricsVisible = !isInlineLyricsVisible },
                                onSwipeNext = { viewModel.playNext() },
                                onSwipePrevious = { viewModel.playPrevious() },
                                sheetDragModifier = sheetDragModifier
                            )
                        }

                        Spacer(modifier = Modifier.height(gap))

                        // 3. Clean Box-Free Track Info + Inline Heart Row (20.dp horizontal padding)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                FadingMarqueeText(
                                    text = cleanedTitle,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 21.sp,
                                        lineHeight = 26.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                                    ),
                                    color = Color.White,
                                    delayMillis = 2000L,
                                    enableFade = true,
                                    edgeGradientWidth = 14.dp,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = cleanedArtist,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 19.sp
                                    ),
                                    color = Color.White.copy(alpha = 0.76f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(onClick = onArtistClick)
                                        .testTag("now_playing_artist_btn")
                                )
                            }

                            NowPlayingFavoriteButton(
                                isFavorite = isFavorite,
                                safeAccent = safeAccent,
                                favoriteScale = favoriteScale,
                                onClick = { viewModel.toggleFavorite(song.id) }
                            )
                        }

                        Spacer(modifier = Modifier.height(gap))

                        // 4. Compact Borderless Audio-Info & Queue Strip (30.dp height)
                        DhunAudioQueueStrip(
                            song = song,
                            uiState = uiState,
                            viewModel = viewModel,
                            safeAccent = safeAccent,
                            onOpenAudioInspector = { showAudioInspectorSheet = true },
                            onOpenQueue = {
                                queueDrawerTab = 0
                                isQueueDrawerExpanded = true
                            },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )

                        Spacer(modifier = Modifier.height(gap))

                        // 5. Slim Precision Seekbar (SonicletSlimSlider)
                        SleekYouTubeMusicSeekBar(
                            currentPosition = currentPosition,
                            totalDuration = totalDuration,
                            accentColor = safeAccent,
                            onSeek = { viewModel.seekTo(it) },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )

                        Spacer(modifier = Modifier.height(gap))

                        // 6. Balanced Primary Transport Row
                        DhunPlaybackButtonsRow(
                            uiState = uiState,
                            viewModel = viewModel,
                            isPlaying = isPlaying,
                            repeatMode = repeatMode,
                            safeAccent = safeAccent,
                            playButtonSize = 66.dp,
                            playIconSize = 32.dp,
                            arrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )

                        Spacer(modifier = Modifier.height(gap))

                        // 7. Compact Borderless Bottom Action Dock
                        DhunBottomUtilityBar(
                            uiState = uiState,
                            safeAccent = safeAccent,
                            isInlineLyricsVisible = isInlineLyricsVisible,
                            onToggleLyrics = { isInlineLyricsVisible = !isInlineLyricsVisible },
                            onOpenAudioFx = { showQuickAudioFxSheet = true },
                            onOpenSleepTimer = { showSleepTimerDialog = true },
                            onOpenDriveMode = { viewModel.selectTab(NavigationTab.DRIVE_MODE) },
                            onShare = {
                                val currentLine = if (activeLyricIndex in currentLyrics.indices) {
                                    currentLyrics[activeLyricIndex].text
                                } else null
                                StoryShareCardGenerator.generateAndShare(context, song, currentLine)
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Partial-Height Slide-Up Up Next & Lyrics Sheet (max 74% height, opaque frosted surface)
        PlayerQueueLyricsSheet(
            visible = isQueueDrawerExpanded,
            selectedTab = queueDrawerTab,
            onSelectTab = { queueDrawerTab = it },
            song = song,
            uiState = uiState,
            viewModel = viewModel,
            currentPosition = currentPosition,
            animatedDominant = animatedDominant,
            animatedVibrant = safeAccent,
            onDismissSheet = { isQueueDrawerExpanded = false },
            onDismissPlayer = dismissSheet,
            modifier = Modifier.zIndex(10f)
        )
    }

    DhunDialogsAndSheets(
        song = song,
        uiState = uiState,
        viewModel = viewModel,
        totalDuration = totalDuration,
        showMoreOptionsSheet = showMoreOptionsSheet,
        onShowMoreOptionsChange = { showMoreOptionsSheet = it },
        showTrackInfoDialog = showTrackInfoDialog,
        onShowTrackInfoChange = { showTrackInfoDialog = it },
        showSleepTimerDialog = showSleepTimerDialog,
        onShowSleepTimerChange = { showSleepTimerDialog = it },
        showSpeedDialog = showSpeedDialog,
        onShowSpeedDialogChange = { showSpeedDialog = it },
        showMoodDialog = showMoodDialog,
        onShowMoodDialogChange = { showMoodDialog = it },
        showAudioInspectorSheet = showAudioInspectorSheet,
        onShowAudioInspectorChange = { showAudioInspectorSheet = it },
        showQuickAudioFxSheet = showQuickAudioFxSheet,
        onShowQuickAudioFxChange = { showQuickAudioFxSheet = it },
        showMultipleArtistsSheet = showMultipleArtistsSheet,
        onShowMultipleArtistsChange = { showMultipleArtistsSheet = it },
        onDismissPlayer = dismissSheet
    )
}

/**
 * Tactile 40.dp borderless CircleShape Favorite button inside a 48.dp touch target.
 */
@Composable
private fun NowPlayingFavoriteButton(
    isFavorite: Boolean,
    safeAccent: Color,
    favoriteScale: Float,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (isFavorite) safeAccent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(180),
        label = "favorite_bg"
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("now_playing_like_pill"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                tint = if (isFavorite) safeAccent else Color.White,
                modifier = Modifier
                    .size(20.dp)
                    .scale(favoriteScale)
            )
        }
    }
}
