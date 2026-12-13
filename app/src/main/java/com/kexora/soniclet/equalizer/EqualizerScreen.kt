package com.kexora.soniclet.equalizer

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kexora.soniclet.player.CustomEqPreset
import com.kexora.soniclet.settings.EdgeHairlineDivider
import com.kexora.soniclet.settings.EdgeInfoBanner
import com.kexora.soniclet.settings.EdgeSectionHeader
import com.kexora.soniclet.settings.EdgeSettingsBottomSpacer
import com.kexora.soniclet.ui.components.common.SonicletSlimSlider
import com.kexora.soniclet.ui.components.common.SonicletSlimSwitch
import com.kexora.soniclet.ui.components.common.VerticalSlider

private val REVERB_PRESETS_DATA = listOf(
    0.toShort() to "None",
    1.toShort() to "Small Room",
    2.toShort() to "Medium Room",
    3.toShort() to "Large Room",
    4.toShort() to "Hall",
    5.toShort() to "Large Hall",
    6.toShort() to "Plate"
)

private val BASS_VIBRATION_MODES = listOf("DJ Club Bass", "Beat Drop Subwoofer", "Extreme Rave")
private val DOLBY_PROFILES = listOf("Dolby Atmos Dynamic", "Cinema Surround", "Music Studio", "Night Clarity")
private val DEFAULT_COMPACT_BAND_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

private fun formatCompactEqFrequency(raw: String?, index: Int): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) {
        return DEFAULT_COMPACT_BAND_LABELS.getOrElse(index) { "${index + 1}" }
    }
    val lower = trimmed.lowercase()
    return when {
        lower.endsWith("khz") -> {
            val num = lower.removeSuffix("khz").trim()
            val clean = if (num.endsWith(".0")) num.removeSuffix(".0") else num
            "${clean}K"
        }
        lower.endsWith("hz") -> {
            val numStr = lower.removeSuffix("hz").trim()
            val hz = numStr.toDoubleOrNull()
            if (hz != null && hz >= 1000.0) {
                val khz = hz / 1000.0
                if (khz % 1.0 == 0.0) "${khz.toInt()}K" else String.format("%.1fK", khz)
            } else {
                numStr
            }
        }
        else -> trimmed.replace(" ", "").uppercase()
    }
}

/**
 * Box-free, edge-to-edge Studio Equalizer & Sound FX Screen.
 * Preserves 100% of DSP, EQ curve visualizer, slim vertical faders, bass haptics, 8D, Dolby, reverb, and loudness controls.
 */
@Composable
fun EqualizerSettingsSubPage(
    isEqEnabled: Boolean,
    isReverbEnabled: Boolean,
    isBassBoostEnabled: Boolean,
    isVirtualizerEnabled: Boolean,
    isVolumeBoostEnabled: Boolean,
    isDolbyEnabled: Boolean,
    isLosslessEnabled: Boolean,
    is8dAudioEnabled: Boolean,
    onToggleEq: (Boolean) -> Unit,
    onToggleReverb: (Boolean) -> Unit,
    onToggleBassBoost: (Boolean) -> Unit,
    onToggleVirtualizer: (Boolean) -> Unit,
    onToggleVolumeBoost: (Boolean) -> Unit,
    onToggleDolby: (Boolean) -> Unit,
    onToggleLossless: (Boolean) -> Unit,
    onToggle8dAudio: (Boolean) -> Unit,
    isBassVibrationEnabled: Boolean = false,
    bassVibrationStrength: Int = 80,
    bassVibrationMode: String = "DJ Club Bass",
    onToggleBassVibration: (Boolean) -> Unit = {},
    onSetBassVibrationStrength: (Int) -> Unit = {},
    onSetBassVibrationMode: (String) -> Unit = {},
    onTestBassVibration: () -> Unit = {},
    eqBandLevels: List<Int>,
    eqBandFrequencies: List<String>,
    selectedEqPresetName: String,
    customEqPresets: List<CustomEqPreset>,
    bassBoostLevel: Int,
    vocalBoostLevel: Int,
    trebleBoostLevel: Int,
    virtualizerLevel: Int,
    volumeBoostLevel: Int = 100,
    reverbPreset: Short,
    onSetEqualizerBandLevel: (Int, Int) -> Unit,
    onApplyPreset: (String, List<Int>, Int, Int, Int, Int) -> Unit,
    onResetEqualizer: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onSetBassBoostLevel: (Int) -> Unit,
    onSetVocalBoostLevel: (Int) -> Unit,
    onSetTrebleBoostLevel: (Int) -> Unit,
    onSetVirtualizerLevel: (Int) -> Unit,
    onSetVolumeBoostLevel: (Int) -> Unit = {},
    onSetReverbPreset: (Short) -> Unit,
    onResetAllAudioFx: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var showSavePresetDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var selectedDolbyProfile by remember { mutableStateOf("Dolby Atmos Dynamic") }

    val activeEffectsCount = remember(
        isEqEnabled,
        isBassBoostEnabled,
        bassBoostLevel,
        isBassVibrationEnabled,
        isVirtualizerEnabled,
        virtualizerLevel,
        is8dAudioEnabled,
        isDolbyEnabled,
        isLosslessEnabled,
        isReverbEnabled,
        reverbPreset,
        isVolumeBoostEnabled,
        volumeBoostLevel
    ) {
        listOf(
            isEqEnabled,
            isBassBoostEnabled && bassBoostLevel > 0,
            isBassVibrationEnabled,
            isVirtualizerEnabled && virtualizerLevel > 0,
            is8dAudioEnabled,
            isDolbyEnabled,
            isLosslessEnabled,
            isReverbEnabled && reverbPreset > 0,
            isVolumeBoostEnabled && volumeBoostLevel > 100
        ).count { it }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) {
        // ==========================================
        // COMPACT BORDERLESS STATUS STRIP
        // ==========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Equalizer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Studio Sound Engine",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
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
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (onResetAllAudioFx != null) {
                        onResetAllAudioFx()
                    } else {
                        onResetEqualizer()
                        onToggleBassBoost(false)
                        onSetBassBoostLevel(0)
                        onToggleVirtualizer(false)
                        onSetVirtualizerLevel(0)
                        onToggle8dAudio(false)
                        onToggleDolby(false)
                        onToggleReverb(false)
                        onSetReverbPreset(0.toShort())
                        onToggleVolumeBoost(false)
                        onSetVolumeBoostLevel(100)
                        onToggleBassVibration(false)
                    }
                    Toast.makeText(context, "Reset all audio effects to Flat", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .height(34.dp)
                    .testTag("equalizer_reset_all_button"),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset All Effects",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        // ==========================================
        // SECTION 1: GRAPHIC EQUALIZER & PROFILES
        // ==========================================
        EdgeSectionHeader(title = "GRAPHIC EQUALIZER")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleEq(!isEqEnabled)
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (isEqEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Equalizer DSP",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isEqEnabled) "Active • $selectedEqPresetName" else "Off • Pure unmodified signal",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = if (isEqEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isEqEnabled) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onResetEqualizer()
                        },
                        modifier = Modifier
                            .height(28.dp)
                            .testTag("equalizer_flat_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Flat",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                SonicletSlimSwitch(
                    checked = isEqEnabled,
                    onCheckedChange = { isChecked ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleEq(isChecked)
                    },
                    modifier = Modifier.testTag("equalizer_master_switch")
                )
            }
        }

        // Built-In Profiles Edge-to-Edge Borderless LazyRow
        Text(
            text = "Sound Profiles",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(PREBUILT_EQ_PRESETS) { preset ->
                val isSelected = isEqEnabled && selectedEqPresetName.equals(preset.name, ignoreCase = true)
                val isSignaturePreset = preset.name.contains("Punch", ignoreCase = true) ||
                    preset.name.contains("MUH", ignoreCase = true) ||
                    preset.name.contains("Harmonic", ignoreCase = true)

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!isEqEnabled) {
                            onToggleEq(true)
                        }
                        onApplyPreset(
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

        // Custom Profiles Header & Edge-to-Edge LazyRow
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Custom Profiles",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                onClick = { showSavePresetDialog = true },
                modifier = Modifier
                    .height(28.dp)
                    .testTag("equalizer_save_preset_button"),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Save Current",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (customEqPresets.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(customEqPresets) { customPreset ->
                    val isSelected = isEqEnabled && selectedEqPresetName.equals(customPreset.name, ignoreCase = true)
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!isEqEnabled) onToggleEq(true)
                            onApplyPreset(
                                customPreset.name,
                                customPreset.levels,
                                customPreset.bass,
                                customPreset.vocal,
                                customPreset.treble,
                                customPreset.virtualizer
                            )
                        },
                        modifier = Modifier.height(34.dp),
                        shape = CircleShape,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 13.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = customPreset.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 12.5.sp
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            IconButton(
                                onClick = { onDeleteCustomPreset(customPreset.name) },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Delete Preset",
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Borderless Real-Time Bezier EQ Curve Visualizer directly over canvas
        EqCurveVisualizer(
            levels = eqBandLevels,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        // Sleek Compact Vertical EQ Band Sliders (Adaptive evenly spaced or edge-to-edge scrollable)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            val bandCount = eqBandLevels.size.coerceAtLeast(1)
            val usableWidth = maxWidth - 32.dp
            val fitsWithoutScroll = (usableWidth / bandCount) >= 48.dp

            if (fitsWithoutScroll) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    eqBandLevels.forEachIndexed { index, level ->
                        EqBandFaderColumn(
                            level = level,
                            freqLabel = formatCompactEqFrequency(eqBandFrequencies.getOrNull(index), index),
                            isEqEnabled = isEqEnabled,
                            onLevelChange = { newLevel ->
                                if (!isEqEnabled) onToggleEq(true)
                                onSetEqualizerBandLevel(index, newLevel)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    eqBandLevels.forEachIndexed { index, level ->
                        EqBandFaderColumn(
                            level = level,
                            freqLabel = formatCompactEqFrequency(eqBandFrequencies.getOrNull(index), index),
                            isEqEnabled = isEqEnabled,
                            onLevelChange = { newLevel ->
                                if (!isEqEnabled) onToggleEq(true)
                                onSetEqualizerBandLevel(index, newLevel)
                            },
                            modifier = Modifier.width(46.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        // Vocal Presence & Treble Air Sliders
        SmartSliderRow(
            title = "Vocal Booster & Clarity",
            subtitle = "Enhance singer presence and dialogue clarity",
            icon = Icons.Rounded.RecordVoiceOver,
            enabled = isEqEnabled,
            value = vocalBoostLevel.toFloat(),
            valueRange = -1000f..1000f,
            displayValue = if (vocalBoostLevel > 0) "+${vocalBoostLevel / 10}%" else "${vocalBoostLevel / 10}%",
            onToggle = { isChecked ->
                if (isChecked && !isEqEnabled) onToggleEq(true)
                onSetVocalBoostLevel(if (isChecked) 400 else 0)
            },
            onValueChange = {
                if (!isEqEnabled) onToggleEq(true)
                onSetVocalBoostLevel(it.toInt())
            }
        )

        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        SmartSliderRow(
            title = "Treble Brightness & Air",
            subtitle = "Crisp cymbals, airiness, and high-end detail",
            icon = Icons.Rounded.Waves,
            enabled = isEqEnabled,
            value = trebleBoostLevel.toFloat(),
            valueRange = 0f..1000f,
            displayValue = "${trebleBoostLevel / 10}%",
            onToggle = { isChecked ->
                if (isChecked && !isEqEnabled) onToggleEq(true)
                onSetTrebleBoostLevel(if (isChecked) 500 else 0)
            },
            onValueChange = {
                if (!isEqEnabled) onToggleEq(true)
                onSetTrebleBoostLevel(it.toInt())
            }
        )

        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        // ==========================================
        // SECTION 2: POWER & LOW-END
        // ==========================================
        EdgeSectionHeader(title = "POWER & LOW-END")

        SmartSliderRow(
            title = "Hardware Bass Boost",
            subtitle = "Punchy sub-bass resonance, warmth & kick",
            icon = Icons.Rounded.Speaker,
            enabled = isBassBoostEnabled,
            value = bassBoostLevel.toFloat(),
            valueRange = 0f..1000f,
            displayValue = "${bassBoostLevel / 10}%",
            onToggle = { isChecked ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleBassBoost(isChecked)
                if (isChecked && bassBoostLevel == 0) {
                    onSetBassBoostLevel(500)
                }
            },
            onValueChange = { newVal ->
                if (newVal > 0 && !isBassBoostEnabled) {
                    onToggleBassBoost(true)
                }
                onSetBassBoostLevel(newVal.toInt())
            }
        )

        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        SmartSliderRow(
            title = "DJ Bass Vibration",
            subtitle = "Physical device haptic kick synced to low bass drops",
            icon = Icons.Rounded.Vibration,
            enabled = isBassVibrationEnabled,
            value = bassVibrationStrength.toFloat(),
            valueRange = 10f..100f,
            displayValue = "$bassVibrationStrength%",
            onToggle = { isChecked ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleBassVibration(isChecked)
            },
            onValueChange = { newVal ->
                if (!isBassVibrationEnabled) onToggleBassVibration(true)
                onSetBassVibrationStrength(newVal.toInt())
            }
        )

        AnimatedVisibility(
            visible = isBassVibrationEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vibration Rhythm Style",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTestBassVibration()
                        },
                        modifier = Modifier.height(28.dp),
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
                                text = "Test Kick",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BASS_VIBRATION_MODES) { mode ->
                        val isSelected = bassVibrationMode.equals(mode, ignoreCase = true)
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetBassVibrationMode(mode)
                            },
                            modifier = Modifier.height(32.dp),
                            shape = CircleShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 13.dp),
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
                }
            }
        }

        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        // ==========================================
        // SECTION 3: SPATIAL & SOUNDSTAGE
        // ==========================================
        EdgeSectionHeader(title = "SPATIAL & SOUNDSTAGE")

        SmartSliderRow(
            title = "3D Surround Virtualizer",
            subtitle = "Stereo expansion & room soundstage width",
            icon = Icons.Rounded.SurroundSound,
            enabled = isVirtualizerEnabled,
            value = virtualizerLevel.toFloat(),
            valueRange = 0f..1000f,
            displayValue = "${virtualizerLevel / 10}%",
            onToggle = { isChecked ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleVirtualizer(isChecked)
                if (isChecked && virtualizerLevel == 0) {
                    onSetVirtualizerLevel(600)
                }
            },
            onValueChange = { newVal ->
                if (newVal > 0 && !isVirtualizerEnabled) {
                    onToggleVirtualizer(true)
                }
                onSetVirtualizerLevel(newVal.toInt())
            }
        )

        // Borderless Segmented Pill Pair for 8D Audio & Dolby Spatial (Zero Truncation)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EqualizerSegmentPill(
                label = "8D Audio",
                icon = Icons.Rounded.Headphones,
                isActive = is8dAudioEnabled,
                onClick = {
                    val next = !is8dAudioEnabled
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle8dAudio(next)
                    if (next) {
                        Toast.makeText(context, "Best experienced with headphones", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("equalizer_8d_pill")
            )

            EqualizerSegmentPill(
                label = "Dolby Spatial",
                icon = Icons.Rounded.SpatialAudio,
                isActive = isDolbyEnabled,
                onClick = {
                    val next = !isDolbyEnabled
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleDolby(next)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("equalizer_dolby_pill")
            )
        }

        AnimatedVisibility(
            visible = isDolbyEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Dolby Audio Profile",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DOLBY_PROFILES) { profile ->
                        val isSelected = selectedDolbyProfile == profile
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedDolbyProfile = profile
                            },
                            modifier = Modifier.height(32.dp),
                            shape = CircleShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile,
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
                }
            }
        }

        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        // Acoustic Reverb Row + Edge-to-Edge Borderless Chip LazyRow
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val next = !isReverbEnabled
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleReverb(next)
                    if (next && reverbPreset == 0.toShort()) {
                        onSetReverbPreset(2.toShort())
                    }
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Waves,
                    contentDescription = null,
                    tint = if (isReverbEnabled && reverbPreset > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                        text = "Room & hall ambience simulator",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            SonicletSlimSwitch(
                checked = isReverbEnabled,
                onCheckedChange = { isChecked ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleReverb(isChecked)
                    if (isChecked && reverbPreset == 0.toShort()) {
                        onSetReverbPreset(2.toShort())
                    }
                },
                modifier = Modifier.testTag("equalizer_reverb_switch")
            )
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(REVERB_PRESETS_DATA) { (presetId, presetName) ->
                val isSelected = if (presetId == 0.toShort()) {
                    !isReverbEnabled || reverbPreset == 0.toShort()
                } else {
                    isReverbEnabled && reverbPreset == presetId
                }
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (presetId == 0.toShort()) {
                            onSetReverbPreset(0.toShort())
                            onToggleReverb(false)
                        } else {
                            if (!isReverbEnabled) onToggleReverb(true)
                            onSetReverbPreset(presetId)
                        }
                    },
                    modifier = Modifier.height(32.dp),
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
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
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        // ==========================================
        // SECTION 4: MASTER LOUDNESS & HI-RES ENGINE
        // ==========================================
        EdgeSectionHeader(title = "MASTER LOUDNESS & STUDIO FIDELITY")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleLossless(!isLosslessEnabled)
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = if (isLosslessEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Lossless Hi-Res Audio Engine",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isLosslessEnabled) "32-Bit Float Master • Zero compression" else "Standard playback format",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = if (isLosslessEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            SonicletSlimSwitch(
                checked = isLosslessEnabled,
                onCheckedChange = { isChecked ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleLossless(isChecked)
                },
                modifier = Modifier.testTag("equalizer_lossless_switch")
            )
        }

        EdgeHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

        SmartSliderRow(
            title = "Volume Booster",
            subtitle = "Extra loudness gain up to 300%",
            icon = Icons.Rounded.Hearing,
            enabled = isVolumeBoostEnabled && volumeBoostLevel > 100,
            value = volumeBoostLevel.toFloat(),
            valueRange = 100f..300f,
            displayValue = "$volumeBoostLevel%",
            onToggle = { isChecked ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleVolumeBoost(isChecked)
                if (isChecked && volumeBoostLevel == 100) {
                    onSetVolumeBoostLevel(130)
                } else if (!isChecked) {
                    onSetVolumeBoostLevel(100)
                }
            },
            onValueChange = { newVal ->
                if (newVal > 100 && !isVolumeBoostEnabled) {
                    onToggleVolumeBoost(true)
                }
                onSetVolumeBoostLevel(newVal.toInt())
            }
        )

        if (volumeBoostLevel > 180) {
            EdgeInfoBanner(
                icon = Icons.Rounded.Warning,
                message = "High gain above 180% may cause speaker distortion or hearing strain.",
                accentColor = MaterialTheme.colorScheme.error
            )
        }

        EdgeSettingsBottomSpacer()
    }

    // Dialog: Save Custom Preset
    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Save Custom Preset",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Save current band levels, bass boost, and soundstage settings:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = newPresetName,
                        onValueChange = { newPresetName = it },
                        label = { Text("Preset Name") },
                        placeholder = { Text("e.g. My Bass Punch") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPresetName.isNotBlank()) {
                            onSaveCustomPreset(newPresetName.trim())
                            showSavePresetDialog = false
                            newPresetName = ""
                        }
                    },
                    shape = CircleShape
                ) {
                    Text("Save Preset")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSavePresetDialog = false },
                    shape = CircleShape
                ) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EqBandFaderColumn(
    level: Int,
    freqLabel: String,
    isEqEnabled: Boolean,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dbValue = level / 100
    val dbText = if (dbValue > 0) "+$dbValue" else "$dbValue"
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = dbText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp
            ),
            color = if (dbValue != 0 && isEqEnabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.height(6.dp))

        VerticalSlider(
            value = level.toFloat(),
            onValueChange = { newVal -> onLevelChange(newVal.toInt()) },
            valueRange = -1500f..1500f,
            centerOrigin = true,
            snapZeroThreshold = 90f,
            modifier = Modifier
                .height(164.dp)
                .fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 10.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun EqualizerSegmentPill(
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
private fun SmartSliderRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onToggle: (Boolean) -> Unit,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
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
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        ),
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
                    onCheckedChange = onToggle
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
                    .padding(start = 32.dp)
            )
        }
    }
}

// -------------------------------------------------------------
// STUDIO MIXING COMPONENTS
// -------------------------------------------------------------

@Composable
fun EqCurveVisualizer(levels: List<Int>, modifier: Modifier = Modifier) {
    if (levels.isEmpty()) return

    val primaryColor = MaterialTheme.colorScheme.primary
    val baselineColor = MaterialTheme.colorScheme.outlineVariant
    val nodeHaloColor = MaterialTheme.colorScheme.surface

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val maxLevel = 1500f
        val minLevel = -1500f
        val range = maxLevel - minLevel

        val zeroY = height / 2f
        drawLine(
            color = baselineColor,
            start = Offset(0f, zeroY),
            end = Offset(width, zeroY),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        )

        val stepX = width / (levels.size.coerceAtLeast(2) - 1).toFloat()
        val points = levels.mapIndexed { index, level ->
            val x = index * stepX
            val normalized = (level - minLevel) / range
            val y = height - (normalized * height)
            Offset(x, y)
        }

        val path = Path()
        path.moveTo(points.first().x, points.first().y)

        for (i in 0 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val cx1 = p0.x + (p1.x - p0.x) / 2f
            val cy1 = p0.y
            val cx2 = p0.x + (p1.x - p0.x) / 2f
            val cy2 = p1.y
            path.cubicTo(cx1, cy1, cx2, cy2, p1.x, p1.y)
        }

        drawPath(
            path = path,
            color = primaryColor.copy(alpha = 0.14f),
            style = Stroke(width = 22f, cap = StrokeCap.Round)
        )
        drawPath(
            path = path,
            color = primaryColor.copy(alpha = 0.34f),
            style = Stroke(width = 9f, cap = StrokeCap.Round)
        )
        drawPath(
            path = path,
            color = primaryColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(
                color = nodeHaloColor,
                radius = 6f,
                center = pt
            )
            drawCircle(
                color = primaryColor,
                radius = 4f,
                center = pt
            )
        }
    }
}

@Composable
fun StudioFader(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier
) {
    VerticalSlider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        centerOrigin = valueRange.start < 0f && valueRange.endInclusive > 0f,
        snapZeroThreshold = 90f,
        modifier = modifier
    )
}

// -------------------------------------------------------------
// DATA MODELS & PRESETS
// -------------------------------------------------------------

data class BuiltInEqPreset(
    val name: String,
    val levels: List<Int>,
    val bass: Int = 0,
    val vocal: Int = 0,
    val treble: Int = 0,
    val virtualizer: Int = 0
)

val PREBUILT_EQ_PRESETS = listOf(
    BuiltInEqPreset("MUH Harmonic Punch ✨", listOf(1400, 950, 200, 100, -200), 1000, 250, 150, 450),
    BuiltInEqPreset("Flat / Normal", listOf(0, 0, 0, 0, 0), 0, 0, 0, 0),
    BuiltInEqPreset("Bass Heavy", listOf(900, 600, 100, -200, -400), 800, 0, 0, 300),
    BuiltInEqPreset("Deep Sub-Bass", listOf(1200, 800, -100, -300, -500), 1000, 0, 0, 200),
    BuiltInEqPreset("Vocal Booster", listOf(-300, 100, 1000, 700, 200), 0, 800, 300, 100),
    BuiltInEqPreset("Treble Clarity", listOf(-400, -200, 200, 800, 1100), 0, 200, 850, 300),
    BuiltInEqPreset("Rock", listOf(700, 400, -200, 400, 800), 500, 0, 500, 400),
    BuiltInEqPreset("Pop", listOf(-200, 400, 700, 500, -100), 300, 400, 300, 300),
    BuiltInEqPreset("Electronic / EDM", listOf(900, 500, 0, 400, 900), 750, 0, 700, 600),
    BuiltInEqPreset("Hip-Hop", listOf(1000, 700, 100, 200, 400), 900, 100, 200, 400),
    BuiltInEqPreset("Acoustic", listOf(500, 300, 200, 500, 600), 200, 300, 500, 400),
    BuiltInEqPreset("Jazz", listOf(400, 200, 100, 300, 500), 300, 200, 400, 500),
    BuiltInEqPreset("Classical", listOf(500, 300, -200, 400, 600), 200, 0, 500, 600),
    BuiltInEqPreset("Heavy Metal", listOf(800, 500, -400, 600, 900), 700, -200, 800, 500),
    BuiltInEqPreset("Dance & Club", listOf(800, 600, 200, 500, 700), 800, 0, 600, 500),
    BuiltInEqPreset("Soft & Late Night", listOf(300, 100, -100, -200, -400), 200, 0, 0, 200),
    BuiltInEqPreset("Party & Loudness", listOf(1000, 700, 300, 600, 1000), 850, 200, 850, 700)
)
