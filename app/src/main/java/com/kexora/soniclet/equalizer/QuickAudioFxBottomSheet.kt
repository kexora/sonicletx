package com.kexora.soniclet.equalizer

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.kexora.soniclet.player.MusicUiState
import com.kexora.soniclet.player.MusicViewModel
import com.kexora.soniclet.ui.components.common.SonicletSlimSlider
import com.kexora.soniclet.ui.components.common.SonicletSlimSwitch

private val QUICK_REVERB_PRESETS = listOf(
    0.toShort() to "None",
    1.toShort() to "Small Room",
    2.toShort() to "Medium Room",
    3.toShort() to "Large Room",
    4.toShort() to "Hall",
    5.toShort() to "Large Hall",
    6.toShort() to "Plate"
)

private val BASS_VIBRATION_MODES = listOf("Dynamic", "Sub-Bass", "Punchy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAudioFxBottomSheet(
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    onOpenFullEqualizer: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val activeEffectsCount = remember(
        uiState.isEqEnabled,
        uiState.isBassBoostEnabled,
        uiState.bassBoostLevel,
        uiState.isBassVibrationEnabled,
        uiState.isVirtualizerEnabled,
        uiState.virtualizerLevel,
        uiState.is8dAudioEnabled,
        uiState.isDolbyEnabled,
        uiState.isReverbEnabled,
        uiState.reverbPreset,
        uiState.isVolumeBoostEnabled,
        uiState.volumeBoostLevel
    ) {
        listOf(
            uiState.isEqEnabled,
            uiState.isBassBoostEnabled && uiState.bassBoostLevel > 0,
            uiState.isBassVibrationEnabled,
            uiState.isVirtualizerEnabled && uiState.virtualizerLevel > 0,
            uiState.is8dAudioEnabled,
            uiState.isDolbyEnabled,
            uiState.isReverbEnabled && uiState.reverbPreset > 0,
            uiState.isVolumeBoostEnabled && uiState.volumeBoostLevel > 100
        ).count { it }
    }

    val isDarkSheet = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val sheetMaxHeight = (maxHeight * 0.86f).coerceAtLeast(360.dp)

        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            modifier = Modifier.statusBarsPadding(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            scrimColor = Color.Black.copy(alpha = 0.60f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            dragHandle = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }
        ) {
            // Ensure system navigation bar icons stay dark & visible on Light Mode sheet surface
            val sheetView = LocalView.current
            SideEffect {
                val dialogWindow = (sheetView.parent as? DialogWindowProvider)?.window
                if (dialogWindow != null) {
                    val controller = WindowCompat.getInsetsController(dialogWindow, sheetView)
                    controller.isAppearanceLightNavigationBars = !isDarkSheet
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .heightIn(max = sheetMaxHeight)
                    .align(Alignment.CenterHorizontally)
            ) {
                // ==========================================
                // COMPACT SINGLE-LINE HEADER
                // ==========================================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Audio FX",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (activeEffectsCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                                Text(
                                    text = when (activeEffectsCount) {
                                        0 -> "No effects active"
                                        1 -> "1 effect active"
                                        else -> "$activeEffectsCount effects active"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Borderless 34dp Circular Reset Button
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.resetAllAudioFx()
                                Toast.makeText(context, "Reset all audio effects to Flat", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("audio_fx_reset_button"),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset all audio effects",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Single-Line 34dp Full EQ Pill
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenFullEqualizer()
                            },
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("audio_fx_full_eq_button"),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Full EQ",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                // ==========================================
                // SCROLLABLE BOX-FREE EDGE-TO-EDGE CONTENT
                // ==========================================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(top = 6.dp, bottom = 16.dp)
                ) {
                    // ------------------------------------------
                    // 1. SOUND PROFILES (EDGE-TO-EDGE LAZYROW)
                    // ------------------------------------------
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "SOUND PROFILES",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = if (uiState.isEqEnabled) uiState.selectedEqPresetName else "Off",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        SonicletSlimSwitch(
                            checked = uiState.isEqEnabled,
                            onCheckedChange = { isChecked ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.setEqEnabled(isChecked)
                            },
                            modifier = Modifier.testTag("audio_fx_eq_switch")
                        )
                    }

                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 10.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(PREBUILT_EQ_PRESETS) { preset ->
                            val isSelected = uiState.isEqEnabled &&
                                uiState.selectedEqPresetName.equals(preset.name, ignoreCase = true)
                            val isSignaturePreset = preset.name.contains("Punch", ignoreCase = true) ||
                                preset.name.contains("MUH", ignoreCase = true) ||
                                preset.name.contains("Bhais", ignoreCase = true) ||
                                preset.name.contains("Harmonic", ignoreCase = true)

                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.applyPreset(
                                        preset.name,
                                        preset.levels,
                                        preset.bass,
                                        preset.vocal,
                                        preset.treble,
                                        preset.virtualizer
                                    )
                                },
                                modifier = Modifier.height(34.dp),
                                shape = CircleShape,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isSignaturePreset -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (isSignaturePreset) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected || isSignaturePreset) FontWeight.SemiBold else FontWeight.Medium,
                                            fontSize = 12.5.sp
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    QuickFxDivider()

                    // ------------------------------------------
                    // 2. POWER & LOW-END (FLAT ROWS + INLINE SLIM SLIDERS)
                    // ------------------------------------------
                    QuickFxSectionLabel("POWER & LOW-END")

                    QuickFxSliderRow(
                        title = "Hardware Bass Boost",
                        subtitle = "Punchy sub-frequency depth",
                        icon = Icons.Rounded.Speaker,
                        enabled = uiState.isBassBoostEnabled,
                        value = uiState.bassBoostLevel.toFloat(),
                        valueRange = 0f..1000f,
                        displayValue = "${uiState.bassBoostLevel / 10}%",
                        switchTag = "audio_fx_bass_switch",
                        onToggle = { isChecked ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setBassBoostEnabled(isChecked)
                            if (isChecked && uiState.bassBoostLevel == 0) {
                                viewModel.setBassBoostLevel(500)
                            }
                        },
                        onValueChange = { newVal ->
                            viewModel.setBassBoostLevel(newVal.toInt())
                        }
                    )

                    QuickFxSliderRow(
                        title = "DJ Bass Vibration",
                        subtitle = "Haptic pulse synced to low drops",
                        icon = Icons.Rounded.Vibration,
                        enabled = uiState.isBassVibrationEnabled,
                        value = uiState.bassVibrationStrength.toFloat(),
                        valueRange = 10f..100f,
                        displayValue = "${uiState.bassVibrationStrength}%",
                        switchTag = "audio_fx_vibration_switch",
                        onToggle = { isChecked ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setBassVibrationEnabled(isChecked)
                        },
                        onValueChange = { newVal ->
                            viewModel.setBassVibrationStrength(newVal.toInt())
                        }
                    )

                    AnimatedVisibility(
                        visible = uiState.isBassVibrationEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(BASS_VIBRATION_MODES) { mode ->
                                val isSelected = uiState.bassVibrationMode.equals(mode, ignoreCase = true)
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setBassVibrationMode(mode)
                                    },
                                    modifier = Modifier.height(30.dp),
                                    shape = CircleShape,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                fontSize = 12.sp
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            item {
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.testBassVibration()
                                    },
                                    modifier = Modifier.height(30.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Vibration,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Test",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    QuickFxSliderRow(
                        title = "Volume Booster",
                        subtitle = "Extra loudness gain up to 300%",
                        icon = Icons.Rounded.Hearing,
                        enabled = uiState.isVolumeBoostEnabled && uiState.volumeBoostLevel > 100,
                        value = uiState.volumeBoostLevel.toFloat(),
                        valueRange = 100f..300f,
                        displayValue = "${uiState.volumeBoostLevel}%",
                        switchTag = "audio_fx_loudness_switch",
                        onToggle = { isChecked ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setVolumeBoostEnabled(isChecked)
                            if (isChecked && uiState.volumeBoostLevel == 100) {
                                viewModel.setVolumeBoostLevel(130)
                            } else if (!isChecked) {
                                viewModel.setVolumeBoostLevel(100)
                            }
                        },
                        onValueChange = { newVal ->
                            viewModel.setVolumeBoostLevel(newVal.toInt())
                        }
                    )

                    AnimatedVisibility(
                        visible = uiState.isVolumeBoostEnabled && uiState.volumeBoostLevel > 180,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "High gain above 180% may distort speakers",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    QuickFxDivider()

                    // ------------------------------------------
                    // 3. SPATIAL & SOUNDSTAGE
                    // ------------------------------------------
                    QuickFxSectionLabel("SPATIAL & SOUNDSTAGE")

                    QuickFxSliderRow(
                        title = "3D Surround Virtualizer",
                        subtitle = "Wider stereo depth & room presence",
                        icon = Icons.Rounded.SurroundSound,
                        enabled = uiState.isVirtualizerEnabled,
                        value = uiState.virtualizerLevel.toFloat(),
                        valueRange = 0f..1000f,
                        displayValue = "${uiState.virtualizerLevel / 10}%",
                        switchTag = "audio_fx_virtualizer_switch",
                        onToggle = { isChecked ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setVirtualizerEnabled(isChecked)
                            if (isChecked && uiState.virtualizerLevel == 0) {
                                viewModel.setVirtualizerLevel(600)
                            }
                        },
                        onValueChange = { newVal ->
                            viewModel.setVirtualizerLevel(newVal.toInt())
                        }
                    )

                    // Single-row borderless segmented pill toggle pair (zero truncation)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SpatialSegmentPill(
                            label = "8D Audio",
                            icon = Icons.Rounded.Headphones,
                            isActive = uiState.is8dAudioEnabled,
                            onClick = {
                                val next = !uiState.is8dAudioEnabled
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.set8dAudioEnabled(next)
                                if (next) {
                                    Toast.makeText(context, "Best experienced with headphones", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audio_fx_8d_pill")
                        )

                        SpatialSegmentPill(
                            label = "Dolby Spatial",
                            icon = Icons.Rounded.SpatialAudio,
                            isActive = uiState.isDolbyEnabled,
                            onClick = {
                                val next = !uiState.isDolbyEnabled
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.setDolbyEnabled(next)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audio_fx_dolby_pill")
                        )
                    }

                    // Acoustic Reverb row + edge-to-edge borderless chip LazyRow
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !uiState.isReverbEnabled
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.setReverbEnabled(next)
                                if (next && uiState.reverbPreset == 0.toShort()) {
                                    viewModel.setReverbPreset(2.toShort())
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Waves,
                                contentDescription = null,
                                tint = if (uiState.isReverbEnabled && uiState.reverbPreset > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Acoustic Reverb",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Room & hall ambience",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        SonicletSlimSwitch(
                            checked = uiState.isReverbEnabled,
                            onCheckedChange = { isChecked ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.setReverbEnabled(isChecked)
                                if (isChecked && uiState.reverbPreset == 0.toShort()) {
                                    viewModel.setReverbPreset(2.toShort())
                                }
                            },
                            modifier = Modifier.testTag("audio_fx_reverb_switch")
                        )
                    }

                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 6.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(QUICK_REVERB_PRESETS) { (presetId, presetName) ->
                            val isSelected = if (presetId == 0.toShort()) {
                                !uiState.isReverbEnabled || uiState.reverbPreset == 0.toShort()
                            } else {
                                uiState.isReverbEnabled && uiState.reverbPreset == presetId
                            }
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setReverbPreset(presetId)
                                },
                                modifier = Modifier.height(32.dp),
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 13.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = presetName,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            fontSize = 12.sp
                                        ),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickFxSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            letterSpacing = 0.8.sp
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
    )
}

@Composable
private fun QuickFxDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun SpatialSegmentPill(
    label: String,
    icon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = CircleShape,
        color = if (isActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (isActive) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                ),
                color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickFxSliderRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    switchTag: String,
    onToggle: (Boolean) -> Unit,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (enabled) displayValue else "Off",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                SonicletSlimSwitch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag(switchTag)
                )
            }
        }

        AnimatedVisibility(
            visible = enabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            SonicletSlimSlider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp, top = 2.dp)
            )
        }
    }
}
