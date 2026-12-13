package com.kexora.soniclet.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kexora.soniclet.database.Song
import com.kexora.soniclet.equalizer.*
import com.kexora.soniclet.library.ShuffleMode
import com.kexora.soniclet.settings.SettingsSubPage
import com.kexora.soniclet.tools.*
import com.kexora.soniclet.ui.components.common.SonicletSlimSlider
import com.kexora.soniclet.ui.components.player.*
import com.kexora.soniclet.ui.theme.NowPlayingHiResGold
import com.kexora.soniclet.ui.theme.NowPlayingPlayIconDark

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L)) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}

/**
 * Slim Precision Seekbar powered by SonicletSlimSlider:
 * 4.5.dp CircleShape track (Color.White @ 0.18f inactive, safeAccent active),
 * 14.dp circular thumb (expanding to 17.dp on drag), zero tick dots, and
 * crisp tabular timestamps directly underneath (4.dp gap).
 */
@Composable
fun SleekYouTubeMusicSeekBar(
    currentPosition: Long,
    totalDuration: Long,
    accentColor: Color,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableFloatStateOf(0f) }

    val safeDuration = totalDuration.coerceAtLeast(1L)
    val displayPositionMs = if (isDragging) dragPositionMs.toLong() else currentPosition.coerceIn(0L, safeDuration)
    val sliderValue = if (isDragging) {
        dragPositionMs.coerceIn(0f, safeDuration.toFloat())
    } else {
        currentPosition.coerceIn(0L, safeDuration).toFloat()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        SonicletSlimSlider(
            value = sliderValue,
            onValueChange = { nextMs ->
                dragPositionMs = nextMs
            },
            valueRange = 0f..safeDuration.toFloat(),
            enabled = totalDuration > 0L,
            onDraggingChange = { dragging ->
                isDragging = dragging
            },
            onValueChangeFinished = {
                onSeek(dragPositionMs.toLong().coerceIn(0L, totalDuration.coerceAtLeast(0L)))
            },
            activeTrackColor = accentColor,
            inactiveTrackColor = Color.White.copy(alpha = 0.18f),
            thumbColor = accentColor,
            thumbRingColor = null,
            trackHeight = 4.5.dp,
            thumbDiameter = 14.dp,
            draggingThumbDiameter = 17.dp,
            touchHeight = 32.dp,
            modifier = Modifier.testTag("now_playing_seekbar")
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatDuration(displayPositionMs),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = if (isDragging) FontWeight.SemiBold else FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isDragging) accentColor else Color.White.copy(alpha = 0.76f),
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = formatDuration(totalDuration),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White.copy(alpha = 0.76f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Compact Borderless Audio-Info & Queue Strip (30.dp height, zero borders):
 * Left: [Hi-Res / Audio Fidelity] tonal pill
 * Right: [Up Next] tonal pill
 */
@Composable
fun DhunAudioQueueStrip(
    song: Song,
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    safeAccent: Color,
    onOpenAudioInspector: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val specs = uiState.currentSongAudioSpecs ?: viewModel.getAudioSpecs(song)
    val isHiRes = specs.isHiRes || specs.bitDepth >= 24
    val pillSurface = Color.White.copy(alpha = 0.08f)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Borderless Audio Fidelity Pill
        Surface(
            shape = CircleShape,
            color = pillSurface,
            border = null,
            modifier = Modifier
                .weight(1f, fill = false)
                .height(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenAudioInspector)
                .testTag("now_playing_audio_spec_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Audio quality details",
                    tint = if (isHiRes) NowPlayingHiResGold else safeAccent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${specs.bitDepth}-BIT • ${specs.sampleRateFormatted}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Right: Borderless Up Next Pill
        Surface(
            shape = CircleShape,
            color = pillSurface,
            border = null,
            modifier = Modifier
                .height(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenQueue)
                .testTag("now_playing_up_next_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Up Next queue",
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Up Next",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Balanced Primary Transport Row:
 * Shuffle (38.dp borderless circle) • Previous (30.dp pure white) •
 * Play/Pause (66.dp morphing high-contrast button with #0A0C0B icon) •
 * Next (30.dp pure white) • Repeat (38.dp borderless circle).
 * Zero floating active dots.
 */
@Composable
fun DhunPlaybackButtonsRow(
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    isPlaying: Boolean,
    repeatMode: String,
    safeAccent: Color,
    playButtonSize: Dp = 66.dp,
    playIconSize: Dp = 32.dp,
    arrangement: Arrangement.Horizontal = Arrangement.SpaceBetween,
    modifier: Modifier = Modifier
) {
    val playCornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 22.dp else (playButtonSize / 2),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "play_button_corner_morph"
    )

    val isSmartShuffle = uiState.shuffleMode == ShuffleMode.SMART
    val isShuffleActive = isSmartShuffle || uiState.shuffleMode == ShuffleMode.STANDARD
    val isRepeatActive = repeatMode != "OFF"

    val shuffleBg by animateColorAsState(
        targetValue = if (isShuffleActive) safeAccent.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(180),
        label = "shuffle_bg"
    )
    val repeatBg by animateColorAsState(
        targetValue = if (isRepeatActive) safeAccent.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(180),
        label = "repeat_bg"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Shuffle — 38.dp borderless tonal circle inside 48.dp touch target (zero dot below)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable { viewModel.toggleShuffle() }
                .testTag("now_playing_shuffle_btn"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(shuffleBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSmartShuffle) Icons.Rounded.AutoAwesome else Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (isShuffleActive) safeAccent else Color.White.copy(alpha = 0.62f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Previous — 48.dp touch target, crisp pure Color.White 30.dp icon
        IconButton(
            onClick = { viewModel.playPrevious() },
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_prev_btn")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }

        // Tactile Morphing Play/Pause Button (Circle <-> 22.dp Squircle, guaranteed high contrast)
        Surface(
            onClick = { viewModel.togglePlayPause() },
            shape = RoundedCornerShape(playCornerRadius),
            color = safeAccent,
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(playButtonSize)
                .testTag("now_playing_play_pause_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(140)) + scaleIn(initialScale = 0.85f, animationSpec = tween(140))) togetherWith
                            (fadeOut(animationSpec = tween(140)) + scaleOut(targetScale = 0.85f, animationSpec = tween(140)))
                    },
                    label = "play_pause_icon"
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = NowPlayingPlayIconDark,
                        modifier = Modifier.size(playIconSize)
                    )
                }
            }
        }

        // Next — 48.dp touch target, crisp pure Color.White 30.dp icon
        IconButton(
            onClick = { viewModel.playNext() },
            modifier = Modifier
                .size(48.dp)
                .testTag("now_playing_next_btn")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }

        // Repeat — 38.dp borderless tonal circle inside 48.dp touch target (zero dot below)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable { viewModel.toggleRepeatMode() }
                .testTag("now_playing_repeat_btn"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(repeatBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (repeatMode == "ONE") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (isRepeatActive) safeAccent else Color.White.copy(alpha = 0.62f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Compact Borderless Bottom Action Dock:
 * Lyrics | Audio FX | Sleep | Drive | Share
 * Active tools highlight with a compact CircleShape tonal pill (safeAccent @ 0.18f)
 * behind the icon and safeAccent icon + label — zero floating dots or underlines.
 */
@Composable
fun DhunBottomUtilityBar(
    uiState: MusicUiState,
    safeAccent: Color,
    isInlineLyricsVisible: Boolean,
    onToggleLyrics: () -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFxActive = uiState.isEqEnabled || uiState.isBassBoostEnabled ||
        uiState.isVirtualizerEnabled || uiState.is8dAudioEnabled ||
        uiState.isDolbyEnabled || uiState.isReverbEnabled ||
        (uiState.isVolumeBoostEnabled && uiState.volumeBoostLevel > 100)

    val isSleepActive = uiState.sleepTimerOption != SleepTimerOption.OFF
    val sleepLabel = if (isSleepActive && uiState.sleepTimerRemainingMs > 0) {
        val mins = ((uiState.sleepTimerRemainingMs + 59999L) / 60000L).toInt()
        "${mins}m"
    } else {
        "Sleep"
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomUtilityItem(
            icon = Icons.Rounded.Lyrics,
            label = "Lyrics",
            isActive = isInlineLyricsVisible,
            safeAccent = safeAccent,
            onClick = onToggleLyrics,
            modifier = Modifier
                .weight(1f)
                .testTag("utility_lyrics_btn")
        )
        BottomUtilityItem(
            icon = Icons.Rounded.Equalizer,
            label = "Audio FX",
            isActive = isFxActive,
            safeAccent = safeAccent,
            onClick = onOpenAudioFx,
            modifier = Modifier
                .weight(1f)
                .testTag("utility_audio_fx_btn")
        )
        BottomUtilityItem(
            icon = Icons.Rounded.Bedtime,
            label = sleepLabel,
            isActive = isSleepActive,
            safeAccent = safeAccent,
            onClick = onOpenSleepTimer,
            modifier = Modifier
                .weight(1f)
                .testTag("utility_sleep_btn")
        )
        BottomUtilityItem(
            icon = Icons.Rounded.DirectionsCar,
            label = "Drive",
            isActive = false,
            safeAccent = safeAccent,
            onClick = onOpenDriveMode,
            modifier = Modifier
                .weight(1f)
                .testTag("utility_drive_btn")
        )
        BottomUtilityItem(
            icon = Icons.Rounded.Share,
            label = "Share",
            isActive = false,
            safeAccent = safeAccent,
            onClick = onShare,
            modifier = Modifier
                .weight(1f)
                .testTag("utility_share_btn")
        )
    }
}

@Composable
private fun BottomUtilityItem(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    safeAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillBg by animateColorAsState(
        targetValue = if (isActive) safeAccent.copy(alpha = 0.18f) else Color.Transparent,
        animationSpec = tween(180),
        label = "utility_pill_bg"
    )
    val tint = if (isActive) safeAccent else Color.White.copy(alpha = 0.72f)

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 28.dp)
                .clip(CircleShape)
                .background(pillBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Landscape 5-icon shortcut row using borderless tonal active pills (zero floating dots).
 */
@Composable
fun DhunLandscapeBottomShortcuts(
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    safeAccent: Color,
    sheetDragModifier: Modifier,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioFx: () -> Unit,
    onOpenSpeedDialog: () -> Unit
) {
    val isSleepActive = uiState.sleepTimerOption != SleepTimerOption.OFF
    val isFxActive = uiState.isEqEnabled || uiState.isBassBoostEnabled ||
        uiState.isVirtualizerEnabled || uiState.is8dAudioEnabled ||
        uiState.isDolbyEnabled || uiState.isReverbEnabled ||
        (uiState.isVolumeBoostEnabled && uiState.volumeBoostLevel > 100)
    val isSpeedActive = uiState.playbackSpeed != 1.0f || uiState.playbackPitch != 1.0f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(sheetDragModifier),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LandscapeUtilityCircleButton(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = "Queue",
            isActive = false,
            safeAccent = safeAccent,
            onClick = onOpenQueue
        )
        LandscapeUtilityCircleButton(
            icon = Icons.Rounded.Bedtime,
            contentDescription = "Sleep Timer",
            isActive = isSleepActive,
            safeAccent = safeAccent,
            onClick = onOpenSleepTimer
        )
        LandscapeUtilityCircleButton(
            icon = Icons.Rounded.Equalizer,
            contentDescription = "Audio FX & Equalizer",
            isActive = isFxActive,
            safeAccent = safeAccent,
            onClick = onOpenAudioFx
        )
        LandscapeUtilityCircleButton(
            icon = Icons.Rounded.Speed,
            contentDescription = "Playback Speed",
            isActive = isSpeedActive,
            safeAccent = safeAccent,
            onClick = onOpenSpeedDialog
        )
        LandscapeUtilityCircleButton(
            icon = Icons.Rounded.DirectionsCar,
            contentDescription = "Driving Mode",
            isActive = false,
            safeAccent = safeAccent,
            onClick = { viewModel.selectTab(NavigationTab.DRIVE_MODE) }
        )
    }
}

@Composable
private fun LandscapeUtilityCircleButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    safeAccent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isActive) safeAccent.copy(alpha = 0.18f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) safeAccent else Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * All popups, modals, and bottom sheets used by the Dhun Now Playing screen.
 */
@Composable
fun DhunDialogsAndSheets(
    song: Song,
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    totalDuration: Long,
    showMoreOptionsSheet: Boolean,
    onShowMoreOptionsChange: (Boolean) -> Unit,
    showTrackInfoDialog: Boolean,
    onShowTrackInfoChange: (Boolean) -> Unit,
    showSleepTimerDialog: Boolean,
    onShowSleepTimerChange: (Boolean) -> Unit,
    showSpeedDialog: Boolean,
    onShowSpeedDialogChange: (Boolean) -> Unit,
    showMoodDialog: Boolean,
    onShowMoodDialogChange: (Boolean) -> Unit,
    showAudioInspectorSheet: Boolean,
    onShowAudioInspectorChange: (Boolean) -> Unit,
    showQuickAudioFxSheet: Boolean,
    onShowQuickAudioFxChange: (Boolean) -> Unit,
    showMultipleArtistsSheet: Boolean,
    onShowMultipleArtistsChange: (Boolean) -> Unit,
    onDismissPlayer: () -> Unit
) {
    if (showMoreOptionsSheet) {
        PlayerMoreOptionsSheet(
            song = song,
            uiState = uiState,
            viewModel = viewModel,
            onDismiss = { onShowMoreOptionsChange(false) },
            onOpenAudioFx = { onShowQuickAudioFxChange(true) },
            onOpenTrackInfo = { onShowTrackInfoChange(true) },
            onOpenSleepTimer = { onShowSleepTimerChange(true) },
            onOpenSpeedPitch = { onShowSpeedDialogChange(true) },
            onOpenMoodDialog = { onShowMoodDialogChange(true) },
            onOpenAudioInspector = { onShowAudioInspectorChange(true) },
            onOpenMetadataEditor = { viewModel.openSongDetails(song) }
        )
    }

    if (showTrackInfoDialog) {
        TrackInfoDialog(
            song = song,
            specs = uiState.currentSongAudioSpecs ?: viewModel.getAudioSpecs(song),
            totalDuration = totalDuration,
            onOpenMetadataEditor = {
                onShowTrackInfoChange(false)
                viewModel.openSongDetails(song)
            },
            onDismiss = { onShowTrackInfoChange(false) }
        )
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            currentOption = uiState.sleepTimerOption,
            remainingMs = uiState.sleepTimerRemainingMs,
            finishTrackBeforeSleep = uiState.finishTrackBeforeSleep,
            onSelectOption = {
                viewModel.setSleepTimer(it)
                onShowSleepTimerChange(false)
            },
            onSetCustomTime = {
                viewModel.setCustomSleepTimer(it)
                onShowSleepTimerChange(false)
            },
            onToggleFinishTrackBeforeSleep = { viewModel.setFinishTrackBeforeSleep(it) },
            onDismiss = { onShowSleepTimerChange(false) }
        )
    }

    if (showSpeedDialog) {
        SpeedPitchDialog(
            currentSpeed = uiState.playbackSpeed,
            currentPitch = uiState.playbackPitch,
            onSetSpeed = { viewModel.setPlaybackSpeed(it) },
            onSetPitch = { viewModel.setPlaybackPitch(it) },
            onDismiss = { onShowSpeedDialogChange(false) }
        )
    }

    if (showMoodDialog) {
        SongMoodDialog(
            song = song,
            currentMood = uiState.songMoods[song.id],
            onSelectMood = { mood -> viewModel.setSongMood(song.id, mood) },
            onDismiss = { onShowMoodDialogChange(false) }
        )
    }

    if (showAudioInspectorSheet) {
        AudioInspectorBottomSheet(
            song = song,
            specs = uiState.currentSongAudioSpecs ?: viewModel.getAudioSpecs(song),
            onDismiss = { onShowAudioInspectorChange(false) },
            onOpenMetadataEditor = {
                onShowAudioInspectorChange(false)
                viewModel.openSongDetails(song)
            }
        )
    }

    if (showQuickAudioFxSheet) {
        QuickAudioFxBottomSheet(
            uiState = uiState,
            viewModel = viewModel,
            onOpenFullEqualizer = {
                onShowQuickAudioFxChange(false)
                viewModel.setSettingsSubPage(SettingsSubPage.EQUALIZER)
                viewModel.selectTab(NavigationTab.SETTINGS)
            },
            onDismiss = { onShowQuickAudioFxChange(false) }
        )
    }

    if (showMultipleArtistsSheet) {
        MultipleArtistsSheet(
            song = song,
            allSongs = uiState.songList,
            onDismissRequest = { onShowMultipleArtistsChange(false) },
            onSelectArtist = { selectedArtistName, songs ->
                onShowMultipleArtistsChange(false)
                viewModel.openCategory(selectedArtistName, "ARTIST", songs)
                onDismissPlayer()
            }
        )
    }
}
