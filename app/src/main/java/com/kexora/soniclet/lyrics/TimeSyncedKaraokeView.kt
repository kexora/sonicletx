package com.kexora.soniclet.lyrics

import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kexora.soniclet.player.LyricLine
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeSyncedKaraokeView(
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    currentPosition: Long,
    syncOffsetMs: Long,
    isKaraokeModeEnabled: Boolean,
    lyricsSourceType: String,
    isLyricsLoading: Boolean,
    isKariModeEnabled: Boolean,
    dominantColor: Color,
    vibrantColor: Color,
    onSeekTo: (Long) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onToggleKaraokeMode: () -> Unit,
    onImportLyrics: (Uri) -> Unit,
    onClearCustomLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    onReturnToArt: (() -> Unit)? = null
) {
    val listState = rememberLazyListState()
    var showOffsetControls by remember { mutableStateOf(false) }

    // Pause auto-scroll for 3 seconds whenever the user manually scrolls
    var isUserScrolling by remember { mutableStateOf(false) }
    var lastUserScrollReleaseMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            isUserScrolling = true
        } else if (isUserScrolling) {
            val releasedAt = SystemClock.elapsedRealtime()
            lastUserScrollReleaseMs = releasedAt
            delay(3000L)
            if (lastUserScrollReleaseMs == releasedAt) {
                isUserScrolling = false
            }
        }
    }

    // 50ms high-frequency monotonic interpolation between Media3 position syncs
    var basePositionMs by remember { mutableLongStateOf(currentPosition) }
    var baseElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var smoothPositionMs by remember { mutableLongStateOf(currentPosition) }

    LaunchedEffect(currentPosition) {
        basePositionMs = currentPosition
        baseElapsedMs = SystemClock.elapsedRealtime()
        smoothPositionMs = currentPosition
    }

    LaunchedEffect(isPlaying, lyrics.isNotEmpty()) {
        if (isPlaying && lyrics.isNotEmpty()) {
            while (true) {
                val delta = (SystemClock.elapsedRealtime() - baseElapsedMs).coerceIn(0L, 180L)
                smoothPositionMs = basePositionMs + delta
                delay(50L)
            }
        } else {
            smoothPositionMs = currentPosition
        }
    }

    val effectivePositionMs = smoothPositionMs + syncOffsetMs
    val resolvedActiveIndex = remember(lyrics, effectivePositionMs, activeLyricIndex) {
        if (lyrics.isEmpty()) -1
        else LyricsUtil.findActiveLyricIndex(lyrics, effectivePositionMs)
    }

    // System File Picker to select local offline .lrc file
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportLyrics(uri)
        }
    }

    // Smooth center auto-scroll using live viewport height (respects 3s manual scroll pause)
    LaunchedEffect(resolvedActiveIndex, isUserScrolling) {
        if (!isUserScrolling && resolvedActiveIndex in lyrics.indices) {
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val centerOffset = if (viewportHeight > 0) -(viewportHeight / 2) + 48 else -180
            try {
                listState.animateScrollToItem(
                    index = resolvedActiveIndex,
                    scrollOffset = centerOffset
                )
            } catch (_: Exception) {
            }
        }
    }

    val isOverlayOnDarkArt = onReturnToArt != null
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val primaryAccent = MaterialTheme.colorScheme.primary
    val onPrimaryAccent = MaterialTheme.colorScheme.onPrimary
    val headlineColor = if (isOverlayOnDarkArt) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (isOverlayOnDarkArt) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
    val inactiveLyricColor = if (isOverlayOnDarkArt) Color.White.copy(alpha = 0.48f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val activeLyricColor = if (isOverlayOnDarkArt) Color.White else primaryAccent
    val pillFill = if (isOverlayOnDarkArt) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh
    val pillContent = if (isOverlayOnDarkArt) Color.White.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurface
    val karaokeInactiveFill = if (isOverlayOnDarkArt) Color.White.copy(alpha = 0.12f) else primaryAccent.copy(alpha = 0.12f)
    val karaokeInactiveContent = if (isOverlayOnDarkArt) Color.White.copy(alpha = 0.92f) else primaryAccent
    val offsetSecondsFormatted = remember(syncOffsetMs) {
        String.format(Locale.US, "%+.1fs", syncOffsetMs / 1000.0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // SINGLE CLEAN NON-COLLIDING TOP PILL ROW:
        // [Sync] [Karaoke] [Import]  <--- weight(1f) --->  [Art]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Sync Offset Pill
            val isOffsetActive = syncOffsetMs != 0L || showOffsetControls
            Surface(
                onClick = { showOffsetControls = !showOffsetControls },
                shape = CircleShape,
                color = if (isOffsetActive) primaryAccent else pillFill,
                contentColor = if (isOffsetActive) onPrimaryAccent else pillContent,
                modifier = Modifier
                    .height(32.dp)
                    .testTag("lyrics_sync_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Sync Offset",
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (syncOffsetMs == 0L) "Sync" else offsetSecondsFormatted,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 2. Karaoke Mode Toggle Pill
            Surface(
                onClick = onToggleKaraokeMode,
                shape = CircleShape,
                color = if (isKaraokeModeEnabled) primaryAccent else karaokeInactiveFill,
                contentColor = if (isKaraokeModeEnabled) onPrimaryAccent else karaokeInactiveContent,
                modifier = Modifier
                    .height(32.dp)
                    .testTag("lyrics_karaoke_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Karaoke Mode",
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isKaraokeModeEnabled) "Karaoke" else "Line",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 3. Import .LRC Circle Icon Pill
            Surface(
                onClick = { filePickerLauncher.launch("*/*") },
                shape = CircleShape,
                color = pillFill,
                contentColor = pillContent,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("lyrics_import_icon_pill")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "Import .LRC file",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // 4. Optional Return-to-Art Pill (anchored cleanly on far right with ZERO collision)
            if (onReturnToArt != null) {
                Surface(
                    onClick = { onReturnToArt() },
                    shape = CircleShape,
                    color = pillFill,
                    contentColor = Color.White,
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("inline_lyrics_close_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = "Show Cover Art",
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Art",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // COMPACT INLINE SYNC OFFSET PILL BAR
        AnimatedVisibility(
            visible = showOffsetControls,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SyncOffsetStepPill("-0.5s", pillFill = pillFill, pillContent = pillContent) { onAdjustOffset(-500L) }
                SyncOffsetStepPill("-0.1s", pillFill = pillFill, pillContent = pillContent) { onAdjustOffset(-100L) }

                Surface(
                    shape = CircleShape,
                    color = primaryAccent.copy(alpha = 0.14f),
                    modifier = Modifier.height(28.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = offsetSecondsFormatted,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = primaryAccent
                        )
                    }
                }

                SyncOffsetStepPill("+0.1s", pillFill = pillFill, pillContent = pillContent) { onAdjustOffset(100L) }
                SyncOffsetStepPill("+0.5s", pillFill = pillFill, pillContent = pillContent) { onAdjustOffset(500L) }
                SyncOffsetStepPill(
                    label = "Reset",
                    isAccent = syncOffsetMs != 0L,
                    accentColor = primaryAccent,
                    pillFill = pillFill,
                    pillContent = pillContent
                ) {
                    onResetOffset()
                }
            }
        }

        // MAIN LYRICS CONTENT (COMPLETELY BOX-FREE, FULL LIGHT & DARK MODE CONTRAST)
        if (isLyricsLoading) {
            com.kexora.soniclet.ui.components.common.SkeletonLyricsView()
        } else if (lyrics.isEmpty()) {
            // Box-Free Floating Empty State
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(primaryAccent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "No Lyrics Found",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = headlineColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Add a local .lrc file or embed synced lyrics in ID3 Studio.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    ),
                    color = secondaryColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = { filePickerLauncher.launch("*/*") },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = onPrimaryAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("lyrics_empty_import_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Import .LRC",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        } else {
            // Box-Free Apple Music / Spotify-Style Synced Lyrics List with Top & Bottom Edge Fade
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        if (size.height > 0f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.09f to Color.Black,
                                    0.89f to Color.Black,
                                    1.0f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(top = 48.dp, bottom = 72.dp, start = 8.dp, end = 8.dp)
            ) {
                itemsIndexed(
                    items = lyrics,
                    key = { idx, item -> "${item.timeMs}_$idx" }
                ) { idx, lyric ->
                    val isActive = idx == resolvedActiveIndex
                    val targetSeekMs = (lyric.timeMs - syncOffsetMs).coerceAtLeast(0L)
                    val scale by animateFloatAsState(
                        targetValue = if (isActive) 1.03f else 0.97f,
                        animationSpec = tween(220),
                        label = "lyric_line_scale"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                isUserScrolling = false
                                onSeekTo(targetSeekMs)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isActive) {
                            if (isKaraokeModeEnabled && lyric.words.isNotEmpty()) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    lyric.words.forEach { word ->
                                        val progress = when {
                                            effectivePositionMs <= word.startMs -> 0f
                                            effectivePositionMs >= word.endMs -> 1f
                                            else -> {
                                                val range = (word.endMs - word.startMs).coerceAtLeast(1L).toFloat()
                                                ((effectivePositionMs - word.startMs).toFloat() / range).coerceIn(0f, 1f)
                                            }
                                        }

                                        KaraokeWordText(
                                            word = word.text,
                                            progress = progress,
                                            activeColor = activeLyricColor,
                                            glowColor = primaryAccent,
                                            inactiveColor = inactiveLyricColor,
                                            showGlow = isOverlayOnDarkArt || isDarkSurface,
                                            fontSize = 21.sp
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = lyric.text,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 21.sp,
                                        lineHeight = 28.sp,
                                        fontWeight = FontWeight.Bold,
                                        shadow = if (isOverlayOnDarkArt || isDarkSurface) {
                                            Shadow(
                                                color = primaryAccent.copy(alpha = 0.42f),
                                                offset = Offset(0f, 0f),
                                                blurRadius = 16f
                                            )
                                        } else {
                                            null
                                        }
                                    ),
                                    color = activeLyricColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Text(
                                text = lyric.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 17.sp,
                                    lineHeight = 23.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = inactiveLyricColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncOffsetStepPill(
    label: String,
    isAccent: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    pillFill: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    pillContent: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isAccent) accentColor.copy(alpha = 0.14f) else pillFill,
        modifier = Modifier.height(28.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isAccent) accentColor else pillContent
            )
        }
    }
}

/**
 * Individual Word in Karaoke Mode with progressive left-to-right luminous sweep.
 */
@Composable
private fun KaraokeWordText(
    word: String,
    progress: Float,
    activeColor: Color,
    glowColor: Color,
    inactiveColor: Color,
    showGlow: Boolean,
    fontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val activeStyle = MaterialTheme.typography.titleLarge.copy(
        fontSize = fontSize,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        shadow = if (showGlow) {
            Shadow(
                color = glowColor.copy(alpha = 0.45f),
                offset = Offset(0f, 0f),
                blurRadius = 14f
            )
        } else {
            null
        }
    )
    val inactiveStyle = MaterialTheme.typography.titleLarge.copy(
        fontSize = fontSize,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    )

    if (progress <= 0f) {
        Text(
            text = word,
            style = inactiveStyle,
            color = inactiveColor,
            modifier = modifier.padding(horizontal = 2.5.dp)
        )
    } else if (progress >= 1f) {
        Text(
            text = word,
            style = activeStyle,
            color = activeColor,
            modifier = modifier.padding(horizontal = 2.5.dp)
        )
    } else {
        Box(modifier = modifier.padding(horizontal = 2.5.dp)) {
            Text(
                text = word,
                style = inactiveStyle,
                color = inactiveColor
            )
            Text(
                text = word,
                style = activeStyle,
                color = activeColor,
                modifier = Modifier.drawWithContent {
                    clipRect(
                        left = 0f,
                        top = 0f,
                        right = size.width * progress,
                        bottom = size.height
                    ) {
                        this@drawWithContent.drawContent()
                    }
                }
            )
        }
    }
}
