package com.kexora.soniclet.player

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.kexora.soniclet.database.Song
import com.kexora.soniclet.lyrics.TimeSyncedKaraokeView
import com.kexora.soniclet.ui.components.player.AudioFidelityInspectorBar
import com.kexora.soniclet.ui.components.player.FallbackAlbumArt
import com.kexora.soniclet.ui.theme.NowPlayingBackdropBase
import com.kexora.soniclet.utils.CompatBlurTransformation
import com.kexora.soniclet.utils.CustomArtworkManager
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 100% Opaque Ambient Blur Backdrop for Now Playing.
 * Renders a deep opaque #080A09 base, subtle album color wash, heavily blurred (56.dp)
 * full-bleed artwork, and a smooth dark vertical scrim (0.72f top -> 0.88f bottom)
 * so white typography and high-contrast controls remain razor-sharp on bright,
 * colorful, or pitch-black covers alike.
 */
@Composable
fun DhunArtBackdrop(
    song: Song,
    animatedDominant: Color,
    animatedVibrant: Color,
    bgScale: Float
) {
    val context = LocalContext.current
    val hasArtwork = song.albumArtUri != null

    // Layer 1: Deep opaque #080A09 base — guarantees zero bleed-through from underlying screens
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NowPlayingBackdropBase)
    )

    // Layer 2: Subtle ambient album color wash for instant frame-1 richness
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        animatedDominant.copy(alpha = 0.28f),
                        animatedVibrant.copy(alpha = 0.14f),
                        NowPlayingBackdropBase
                    )
                )
            )
    )

    // Layer 3: Full-bleed heavily blurred album artwork (strictly keyed per song)
    if (hasArtwork) {
        val artCacheKey = remember(song.id, song.dateAdded, song.albumArtUri, context) {
            CustomArtworkManager.buildSongArtCacheKey(context, song)
        }
        val backdropRequest = remember(song.albumArtUri, artCacheKey, context) {
            ImageRequest.Builder(context)
                .data(song.albumArtUri)
                .memoryCacheKey("${artCacheKey}_backdrop")
                .diskCacheKey(artCacheKey)
                .crossfade(220)
                .apply {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        transformations(CompatBlurTransformation(context, radius = 25, sampling = 6f))
                    }
                }
                .build()
        }
        AsyncImage(
            model = backdropRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier
                .fillMaxSize()
                .scale(bgScale)
                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(56.dp, 56.dp) else Modifier)
        )
    }

    // Layer 4: Smooth dark vertical scrim (0.72f top -> 0.88f bottom) for guaranteed legibility
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to NowPlayingBackdropBase.copy(alpha = 0.72f),
                        0.50f to NowPlayingBackdropBase.copy(alpha = 0.80f),
                        1.00f to NowPlayingBackdropBase.copy(alpha = 0.88f)
                    )
                )
            )
    )
}

/**
 * Responsive Portrait 1:1 Hero Cover Art Stage with soft shadow, hairline 0.5.dp glass rim,
 * horizontal swipe track skipping, and tap-to-toggle inline time-synced Karaoke Lyrics.
 */
@Composable
fun DhunPortraitArtCard(
    song: Song,
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    currentPosition: Long,
    artSize: Dp,
    artScale: Float,
    auraGlowScale: Float,
    auraGlowAlpha: Float,
    animatedDominant: Color,
    safeAccent: Color,
    isInlineLyricsVisible: Boolean,
    onToggleInlineLyrics: () -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    sheetDragModifier: Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val horizontalOffsetX = remember { Animatable(0f) }
    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val maxDragPx = with(density) { 92.dp.toPx() }
    val cardShape = RoundedCornerShape(22.dp)

    LaunchedEffect(song.id) {
        horizontalOffsetX.snapTo(0f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isInlineLyricsVisible) sheetDragModifier else Modifier)
    ) {
        AnimatedContent(
            targetState = isInlineLyricsVisible,
            transitionSpec = {
                fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
            },
            label = "artwork_lyrics_flip",
            modifier = Modifier.fillMaxSize()
        ) { showLyrics ->
            if (showLyrics) {
                // Box-Free, Transparent Inline Lyrics directly over the blurred album backdrop
                TimeSyncedKaraokeView(
                    lyrics = uiState.currentLyrics,
                    activeLyricIndex = uiState.activeLyricIndex,
                    currentPosition = currentPosition,
                    syncOffsetMs = uiState.lyricsSyncOffsetMs,
                    isKaraokeModeEnabled = uiState.isKaraokeModeEnabled,
                    lyricsSourceType = uiState.lyricsSourceType,
                    isLyricsLoading = uiState.isLyricsLoading,
                    isKariModeEnabled = uiState.isKariModeEnabled,
                    dominantColor = animatedDominant,
                    vibrantColor = safeAccent,
                    onSeekTo = { pos -> viewModel.seekTo(pos) },
                    onAdjustOffset = { delta -> viewModel.adjustLyricsOffset(delta) },
                    onResetOffset = { viewModel.resetLyricsOffset() },
                    onToggleKaraokeMode = { viewModel.toggleKaraokeMode() },
                    onImportLyrics = { uri -> viewModel.importLyricsFromUri(song, uri) },
                    onClearCustomLyrics = { viewModel.clearImportedLyrics(song) },
                    isPlaying = uiState.isPlaying,
                    onReturnToArt = { onToggleInlineLyrics() },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Subtle ambient radial glow behind artwork
                    Box(
                        modifier = Modifier
                            .size(artSize)
                            .scale(auraGlowScale)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        listOf(
                                            animatedDominant.copy(alpha = auraGlowAlpha * 0.65f),
                                            safeAccent.copy(alpha = auraGlowAlpha * 0.25f),
                                            Color.Transparent
                                        )
                                    } else {
                                        listOf(
                                            animatedDominant.copy(alpha = auraGlowAlpha * 0.45f),
                                            safeAccent.copy(alpha = auraGlowAlpha * 0.20f),
                                            Color.Transparent
                                        )
                                    }
                                )
                            )
                            .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(36.dp) else Modifier)
                    )

                    // Crisp 1:1 Hero Artwork Card (22.dp corners, 18.dp shadow, 0.5.dp glass rim)
                    Box(
                        modifier = Modifier
                            .size(artSize)
                            .offset { IntOffset(horizontalOffsetX.value.roundToInt(), 0) }
                            .scale(artScale)
                            .shadow(
                                elevation = 18.dp,
                                shape = cardShape,
                                spotColor = Color.Black.copy(alpha = 0.65f),
                                ambientColor = Color.Black.copy(alpha = 0.55f)
                            )
                            .clip(cardShape)
                            .border(
                                width = 0.5.dp,
                                color = Color.White.copy(alpha = 0.10f),
                                shape = cardShape
                            )
                            .pointerInput(song.id) {
                                detectTapGestures(
                                    onTap = { onToggleInlineLyrics() }
                                )
                            }
                            .pointerInput(song.id) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        val currentX = horizontalOffsetX.value
                                        scope.launch {
                                            when {
                                                currentX < -swipeThresholdPx -> {
                                                    horizontalOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                                    onSwipeNext()
                                                }
                                                currentX > swipeThresholdPx -> {
                                                    horizontalOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                                    onSwipePrevious()
                                                }
                                                else -> {
                                                    horizontalOffsetX.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                            stiffness = Spring.StiffnessMedium
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        scope.launch {
                                            horizontalOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                        }
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        if (abs(dragAmount) > 0f) {
                                            change.consume()
                                            scope.launch {
                                                val next = (horizontalOffsetX.value + dragAmount * 0.72f)
                                                    .coerceIn(-maxDragPx, maxDragPx)
                                                horizontalOffsetX.snapTo(next)
                                            }
                                        }
                                    }
                                )
                            }
                            .testTag("dhun_large_cover_art"),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = song,
                            contentKey = { it.id },
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(220)) +
                                    slideInHorizontally(animationSpec = tween(220)) { it / 10 }) togetherWith
                                    (fadeOut(animationSpec = tween(180)) +
                                        slideOutHorizontally(animationSpec = tween(180)) { -it / 10 })
                            },
                            label = "artwork_track_transition",
                            modifier = Modifier.fillMaxSize()
                        ) { targetSong ->
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (targetSong.albumArtUri != null) {
                                    val portraitArtKey = remember(targetSong.id, targetSong.dateAdded, targetSong.albumArtUri, context) {
                                        CustomArtworkManager.buildSongArtCacheKey(context, targetSong)
                                    }
                                    SubcomposeAsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(targetSong.albumArtUri)
                                            .memoryCacheKey(portraitArtKey)
                                            .diskCacheKey(portraitArtKey)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Album Art — tap for lyrics or swipe to skip",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        error = {
                                            FallbackAlbumArt(targetSong.title, modifier = Modifier.fillMaxSize())
                                        }
                                    )
                                } else {
                                    FallbackAlbumArt(targetSong.title, modifier = Modifier.fillMaxSize())
                                }

                                // Subtle top glass sheen
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .align(Alignment.TopCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.08f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Landscape Cover Art card with ambient aura glow and audio fidelity codec badge.
 */
@Composable
fun DhunLandscapeArtCard(
    song: Song,
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    totalWidth: Dp,
    totalHeight: Dp,
    artScale: Float,
    auraGlowScale: Float,
    auraGlowAlpha: Float,
    animatedDominant: Color,
    safeAccent: Color,
    onOpenInspector: () -> Unit
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(22.dp)
    val artSize = minOf(totalWidth * 0.38f, totalHeight * 0.66f, 260.dp).coerceAtLeast(140.dp)

    Column(
        modifier = Modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(artSize * auraGlowScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                animatedDominant.copy(alpha = auraGlowAlpha * 0.65f),
                                safeAccent.copy(alpha = auraGlowAlpha * 0.25f),
                                Color.Transparent
                            )
                        )
                    )
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(32.dp) else Modifier)
            )

            Box(
                modifier = Modifier
                    .size(artSize)
                    .scale(artScale)
                    .shadow(
                        elevation = 16.dp,
                        shape = cardShape,
                        spotColor = Color.Black.copy(alpha = 0.65f),
                        ambientColor = Color.Black.copy(alpha = 0.55f)
                    )
                    .clip(cardShape)
                    .border(0.5.dp, Color.White.copy(alpha = 0.10f), cardShape)
                    .testTag("dhun_large_cover_art"),
                contentAlignment = Alignment.Center
            ) {
                if (song.albumArtUri != null) {
                    val landscapeArtKey = remember(song.id, song.dateAdded, song.albumArtUri, context) {
                        CustomArtworkManager.buildSongArtCacheKey(context, song)
                    }
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(song.albumArtUri)
                            .memoryCacheKey(landscapeArtKey)
                            .diskCacheKey(landscapeArtKey)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Album Art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = {
                            FallbackAlbumArt(song.title, modifier = Modifier.fillMaxSize())
                        }
                    )
                } else {
                    FallbackAlbumArt(song.title, modifier = Modifier.fillMaxSize())
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        AudioFidelityInspectorBar(
            specs = uiState.currentSongAudioSpecs ?: viewModel.getAudioSpecs(song),
            onOpenInspector = onOpenInspector
        )
    }
}
