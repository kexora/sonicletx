package com.kexora.soniclet.player

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.kexora.soniclet.database.Song
import com.kexora.soniclet.ui.components.common.FadingMarqueeText
import com.kexora.soniclet.ui.components.common.SonicletSlimSlider
import com.kexora.soniclet.ui.components.player.FallbackAlbumArt
import com.kexora.soniclet.ui.theme.NowPlayingBackdropBase
import com.kexora.soniclet.ui.theme.NowPlayingPlayIconDark
import com.kexora.soniclet.ui.theme.computeSafeNowPlayingAccent
import com.kexora.soniclet.utils.CompatBlurTransformation
import com.kexora.soniclet.utils.SmartTitleCleaner
import kotlinx.coroutines.delay
import java.util.Locale

private val DriveBackdropBase = NowPlayingBackdropBase

/**
 * Distraction-free modern Car Mode (Drive Mode) for Soniclet.
 * Designed for instant glanceability, oversized touch targets, and zero visual clutter.
 */
@Composable
fun DriveMode(
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    onDismiss: () -> Unit
) {
    val song = uiState.currentSong
    val isPlaying = uiState.isPlaying
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // Keep screen awake automatically while Drive Mode is active
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val currentPositionMs by viewModel.currentPosition.collectAsStateWithLifecycle()
    val totalDuration = if (uiState.totalDuration > 0L) uiState.totalDuration else (song?.duration ?: 0L)

    var swipeFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(swipeFeedback) {
        if (swipeFeedback != null) {
            delay(850)
            swipeFeedback = null
        }
    }

    val queueIndex = remember(song, uiState.activeQueue) {
        if (song != null) uiState.activeQueue.indexOfFirst { it.id == song.id } else -1
    }
    val queueCounter = remember(queueIndex, uiState.activeQueue.size) {
        if (queueIndex >= 0 && uiState.activeQueue.isNotEmpty()) {
            "${queueIndex + 1} / ${uiState.activeQueue.size}"
        } else {
            ""
        }
    }

    val rawAccentSource = if (uiState.isKariModeEnabled) {
        (uiState.kariVibrantColor ?: uiState.kariDominantColor)?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val safeAccentTarget = remember(rawAccentSource) {
        computeSafeNowPlayingAccent(rawAccentSource, fallbackAccent = Color.White)
    }
    val safeAccent by animateColorAsState(
        targetValue = safeAccentTarget,
        animationSpec = tween(360),
        label = "drive_safe_accent"
    )

    val isFavorite = song != null && uiState.favoriteSongIds.contains(song.id)
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    CompositionLocalProvider(LocalContentColor provides Color.White) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DriveBackdropBase)
            .pointerInput(song?.id) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onDragEnd = {
                        if (song != null) {
                            if (dragAccumulator > 75f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                swipeFeedback = "Previous Song"
                                viewModel.playPrevious()
                            } else if (dragAccumulator < -75f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                swipeFeedback = "Next Song"
                                viewModel.playNext()
                            }
                        }
                        dragAccumulator = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumulator += dragAmount
                    }
                )
            }
            .testTag("drive_mode_root")
    ) {
        // 1. Opaque Ambient Blurred Artwork Backdrop
        DriveAmbientBackdrop(song = song, isPlaying = isPlaying, safeAccent = safeAccent)

        // 2. Main Foreground Layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            DriveTopBar(
                queueCounter = queueCounter,
                safeAccent = safeAccent,
                onExit = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDismiss()
                }
            )

            if (song != null) {
                if (isLandscape) {
                    DriveLandscapeContent(
                        song = song,
                        isPlaying = isPlaying,
                        isFavorite = isFavorite,
                        isShuffle = uiState.isShuffleEnabled,
                        safeAccent = safeAccent,
                        currentPositionMs = currentPositionMs,
                        totalDuration = totalDuration,
                        onPlayPause = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.togglePlayPause()
                        },
                        onPrevious = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playPrevious()
                        },
                        onNext = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playNext()
                        },
                        onSeek = { targetMs ->
                            viewModel.seekTo(targetMs)
                        },
                        onToggleFavorite = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleFavorite(song.id)
                        },
                        onToggleShuffle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleShuffle()
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    DrivePortraitContent(
                        song = song,
                        isPlaying = isPlaying,
                        isFavorite = isFavorite,
                        isShuffle = uiState.isShuffleEnabled,
                        safeAccent = safeAccent,
                        currentPositionMs = currentPositionMs,
                        totalDuration = totalDuration,
                        onPlayPause = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.togglePlayPause()
                        },
                        onPrevious = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playPrevious()
                        },
                        onNext = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.playNext()
                        },
                        onSeek = { targetMs ->
                            viewModel.seekTo(targetMs)
                        },
                        onToggleFavorite = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleFavorite(song.id)
                        },
                        onToggleShuffle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleShuffle()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                DriveEmptyState(
                    safeAccent = safeAccent,
                    onBack = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Clean Swipe Feedback Pill
        AnimatedVisibility(
            visible = swipeFeedback != null,
            enter = fadeIn(tween(140)) + scaleIn(tween(140), initialScale = 0.88f),
            exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            Surface(
                color = Color(0xFF101312).copy(alpha = 0.94f),
                shape = CircleShape,
                border = null,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (swipeFeedback == "Previous Song") {
                            Icons.Rounded.SkipPrevious
                        } else {
                            Icons.Rounded.SkipNext
                        },
                        contentDescription = null,
                        tint = safeAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = swipeFeedback.orEmpty(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun DriveAmbientBackdrop(song: Song?, isPlaying: Boolean, safeAccent: Color) {
    val context = LocalContext.current
    val glowAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 0.20f else 0.10f,
        animationSpec = tween(500),
        label = "drive_glow_alpha"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (song?.albumArtUri != null) {
            val imageRequest = remember(song.albumArtUri, context) {
                ImageRequest.Builder(context)
                    .data(song.albumArtUri)
                    .crossfade(450)
                    .apply {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            transformations(CompatBlurTransformation(context, radius = 25, sampling = 6f))
                        }
                    }
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(56.dp)
                        } else {
                            Modifier
                        }
                    )
            )
        }

        // Smooth vertical dark contrast scrim (0.72f top -> 0.88f bottom)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to DriveBackdropBase.copy(alpha = 0.72f),
                            0.50f to DriveBackdropBase.copy(alpha = 0.80f),
                            1.00f to DriveBackdropBase.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        // Soft accent aura centered behind the artwork
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            safeAccent.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        radius = 850f
                    )
                )
        )
    }
}

@Composable
private fun DriveTopBar(
    queueCounter: String,
    safeAccent: Color,
    onExit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Borderless Drive Mode status pill + queue counter
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.10f),
            border = null,
            modifier = Modifier.height(38.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DirectionsCar,
                    contentDescription = "Drive Mode active",
                    tint = safeAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Drive Mode",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    ),
                    color = Color.White
                )
                if (queueCounter.isNotEmpty()) {
                    Text(
                        text = "• $queueCounter",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White.copy(alpha = 0.76f)
                    )
                }
            }
        }

        // Right: Borderless Exit pill button
        Surface(
            onClick = onExit,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.14f),
            border = null,
            modifier = Modifier
                .height(38.dp)
                .testTag("drive_mode_exit_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Exit Drive Mode",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Exit",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    ),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun DrivePortraitContent(
    song: Song,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isShuffle: Boolean,
    safeAccent: Color,
    currentPositionMs: Long,
    totalDuration: Long,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanTitle = remember(song.title, song.filePath) {
        SmartTitleCleaner.cleanTitle(song.title, song.filePath)
    }
    val cleanArtist = remember(song.artist) {
        if (SmartTitleCleaner.isPlaceholderArtist(song.artist)) "Unknown Artist" else song.artist.trim()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Centered Artwork
        DriveArtworkCard(
            song = song,
            isPlaying = isPlaying,
            safeAccent = safeAccent,
            size = 196.dp
        )

        // 2-Line Track Info Only
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FadingMarqueeText(
                text = cleanTitle,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.3).sp
                ),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = cleanArtist,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = 0.76f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        // Sleek Slim Pill Seekbar (SonicletSlimSlider)
        DrivePillSeekbar(
            currentPositionMs = currentPositionMs,
            totalDurationMs = totalDuration,
            safeAccent = safeAccent,
            onSeek = onSeek
        )

        // Oversized Primary Transport Controls
        DrivePrimaryControls(
            isPlaying = isPlaying,
            safeAccent = safeAccent,
            onPrevious = onPrevious,
            onPlayPause = onPlayPause,
            onNext = onNext
        )

        // Secondary 2-Pill Quick Bar (Favorite + Shuffle)
        DriveSecondaryPillBar(
            isFavorite = isFavorite,
            isShuffle = isShuffle,
            safeAccent = safeAccent,
            onToggleFavorite = onToggleFavorite,
            onToggleShuffle = onToggleShuffle
        )

        // Minimal Footer Hint
        Text(
            text = "Swipe anywhere to change song",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp
            ),
            color = Color.White.copy(alpha = 0.56f),
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
        )
    }
}

@Composable
private fun DriveLandscapeContent(
    song: Song,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isShuffle: Boolean,
    safeAccent: Color,
    currentPositionMs: Long,
    totalDuration: Long,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanTitle = remember(song.title, song.filePath) {
        SmartTitleCleaner.cleanTitle(song.title, song.filePath)
    }
    val cleanArtist = remember(song.artist) {
        if (SmartTitleCleaner.isPlaceholderArtist(song.artist)) "Unknown Artist" else song.artist.trim()
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        // Left: Artwork + Swipe hint
        Column(
            modifier = Modifier
                .weight(0.38f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            DriveArtworkCard(
                song = song,
                isPlaying = isPlaying,
                safeAccent = safeAccent,
                size = 172.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Swipe anywhere to change song",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                color = Color.White.copy(alpha = 0.56f),
                textAlign = TextAlign.Center
            )
        }

        // Right: Title, Artist, Seekbar, Primary + Secondary Controls
        Column(
            modifier = Modifier
                .weight(0.62f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                FadingMarqueeText(
                    text = cleanTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = cleanArtist,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            DrivePillSeekbar(
                currentPositionMs = currentPositionMs,
                totalDurationMs = totalDuration,
                safeAccent = safeAccent,
                onSeek = onSeek
            )

            DrivePrimaryControls(
                isPlaying = isPlaying,
                safeAccent = safeAccent,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext
            )

            DriveSecondaryPillBar(
                isFavorite = isFavorite,
                isShuffle = isShuffle,
                safeAccent = safeAccent,
                onToggleFavorite = onToggleFavorite,
                onToggleShuffle = onToggleShuffle
            )
        }
    }
}

@Composable
private fun DriveArtworkCard(
    song: Song,
    isPlaying: Boolean,
    safeAccent: Color,
    size: Dp
) {
    val context = LocalContext.current
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "drive_art_scale"
    )

    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = Modifier
            .size(size)
            .scale(artScale)
            .shadow(
                elevation = if (isPlaying) 20.dp else 10.dp,
                shape = shape,
                ambientColor = Color.Black,
                spotColor = safeAccent.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(Color(0xFF141817))
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), shape),
        contentAlignment = Alignment.Center
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(song.albumArtUri)
                .crossfade(300)
                .build(),
            contentDescription = "Album cover for ${song.title}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            error = { FallbackAlbumArt() },
            loading = { FallbackAlbumArt() }
        )
    }
}

@Composable
private fun DrivePillSeekbar(
    currentPositionMs: Long,
    totalDurationMs: Long,
    safeAccent: Color,
    onSeek: (Long) -> Unit
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableFloatStateOf(0f) }

    val safeDuration = totalDurationMs.coerceAtLeast(1L)
    val displayPositionMs = if (isDragging) {
        dragPositionMs.toLong().coerceIn(0L, safeDuration)
    } else {
        currentPositionMs.coerceIn(0L, safeDuration)
    }
    val sliderValue = if (isDragging) {
        dragPositionMs.coerceIn(0f, safeDuration.toFloat())
    } else {
        currentPositionMs.coerceIn(0L, safeDuration).toFloat()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drive_mode_seekbar")
    ) {
        SonicletSlimSlider(
            value = sliderValue,
            onValueChange = { nextMs -> dragPositionMs = nextMs },
            valueRange = 0f..safeDuration.toFloat(),
            enabled = totalDurationMs > 0L,
            onDraggingChange = { isDragging = it },
            onValueChangeFinished = {
                onSeek(dragPositionMs.toLong().coerceIn(0L, totalDurationMs.coerceAtLeast(0L)))
            },
            activeTrackColor = safeAccent,
            inactiveTrackColor = Color.White.copy(alpha = 0.18f),
            thumbColor = safeAccent,
            thumbRingColor = null,
            trackHeight = 6.dp,
            thumbDiameter = 17.dp,
            draggingThumbDiameter = 21.dp,
            touchHeight = 38.dp
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDriveTime(displayPositionMs),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = if (isDragging) FontWeight.Bold else FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isDragging) safeAccent else Color.White.copy(alpha = 0.76f)
            )
            Text(
                text = formatDriveTime(totalDurationMs),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White.copy(alpha = 0.76f)
            )
        }
    }
}

@Composable
private fun DrivePrimaryControls(
    isPlaying: Boolean,
    safeAccent: Color,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val playCornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 28.dp else 46.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "drive_play_corner"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 76.dp Borderless Circular Previous
        Surface(
            onClick = onPrevious,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.10f),
            border = null,
            modifier = Modifier
                .size(76.dp)
                .testTag("drive_mode_prev_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous song",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // Giant 92.dp High-Contrast Morphing Play/Pause
        Surface(
            onClick = onPlayPause,
            shape = RoundedCornerShape(playCornerRadius),
            color = safeAccent,
            modifier = Modifier
                .size(92.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(playCornerRadius),
                    spotColor = safeAccent.copy(alpha = 0.45f)
                )
                .testTag("drive_mode_play_pause_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = NowPlayingPlayIconDark,
                    modifier = Modifier
                        .size(44.dp)
                        .then(if (!isPlaying) Modifier.padding(start = 3.dp) else Modifier)
                )
            }
        }

        // 76.dp Borderless Circular Next
        Surface(
            onClick = onNext,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.10f),
            border = null,
            modifier = Modifier
                .size(76.dp)
                .testTag("drive_mode_next_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next song",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
private fun DriveSecondaryPillBar(
    isFavorite: Boolean,
    isShuffle: Boolean,
    safeAccent: Color,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit
) {
    val favBg by animateColorAsState(
        targetValue = if (isFavorite) safeAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
        animationSpec = tween(200),
        label = "drive_fav_bg"
    )
    val favScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "drive_fav_scale"
    )
    val shuffleBg by animateColorAsState(
        targetValue = if (isShuffle) safeAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
        animationSpec = tween(200),
        label = "drive_shuffle_bg"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Borderless Favorite Pill
        Surface(
            onClick = onToggleFavorite,
            shape = CircleShape,
            color = favBg,
            border = null,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("drive_mode_favorite_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = if (isFavorite) safeAccent else Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .scale(favScale)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isFavorite) "Liked" else "Favorite",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    ),
                    color = if (isFavorite) safeAccent else Color.White
                )
            }
        }

        // Borderless Shuffle Pill
        Surface(
            onClick = onToggleShuffle,
            shape = CircleShape,
            color = shuffleBg,
            border = null,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("drive_mode_shuffle_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = if (isShuffle) "Turn off shuffle" else "Turn on shuffle",
                    tint = if (isShuffle) safeAccent else Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isShuffle) "Shuffle On" else "Shuffle",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    ),
                    color = if (isShuffle) safeAccent else Color.White
                )
            }
        }
    }
}

@Composable
private fun DriveEmptyState(
    safeAccent: Color,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(safeAccent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = safeAccent,
                modifier = Modifier.size(40.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "No song playing",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp
            ),
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Pick a song from your library to use Drive Mode",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
            color = Color.White.copy(alpha = 0.76f),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onBack,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = safeAccent,
                contentColor = NowPlayingPlayIconDark
            ),
            modifier = Modifier
                .height(48.dp)
                .testTag("drive_mode_back_to_songs")
        ) {
            Text(
                text = "Back to Songs",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

private fun formatDriveTime(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}
