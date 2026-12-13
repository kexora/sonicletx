package com.kexora.soniclet.tools

import android.media.MediaPlayer
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kexora.soniclet.database.Song
import com.kexora.soniclet.ui.components.common.SonicletSlimSlider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RingtoneCutterDialog(
    song: Song,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val totalDurationMs = song.duration.coerceAtLeast(1000L)

    var startMs by remember { mutableFloatStateOf(0f) }
    var endMs by remember { mutableFloatStateOf(totalDurationMs.coerceAtMost(30000L).toFloat()) }
    var selectedTarget by remember { mutableStateOf(RingtoneTarget.PHONE_CALL) }
    var customTitle by remember { mutableStateOf("${song.title} (Trimmed)") }
    var isProcessing by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }

    var isPreviewPlaying by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPreview() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.stop()
            }
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Exception) {}
        isPreviewPlaying = false
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    fun togglePreview() {
        if (isPreviewPlaying) {
            stopPreview()
        } else {
            try {
                stopPreview()
                val player = MediaPlayer().apply {
                    setDataSource(context, song.contentUri)
                    prepare()
                    seekTo(startMs.toInt())
                    start()
                }
                mediaPlayer = player
                isPreviewPlaying = true

                scope.launch {
                    while (isPreviewPlaying) {
                        delay(100)
                        val curr = try { player.currentPosition } catch (_: Exception) { -1 }
                        if (curr < 0 || curr >= endMs.toInt()) {
                            stopPreview()
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Cannot preview audio: ${e.message}", Toast.LENGTH_SHORT).show()
                stopPreview()
            }
        }
    }

    fun formatMs(ms: Float): String {
        val totalSecs = (ms / 1000).toInt()
        val m = totalSecs / 60
        val s = totalSecs % 60
        val millis = (ms % 1000).toInt() / 100
        return String.format(Locale.US, "%02d:%02d.%d", m, s, millis)
    }

    fun proceedWithTrimAndSet(target: RingtoneTarget) {
        stopPreview()
        isProcessing = true
        RingtoneCutterUtil.trimAndSetRingtone(
            context = context,
            inputUri = song.contentUri,
            title = customTitle.ifBlank { song.title },
            startMs = startMs.toLong(),
            endMs = endMs.toLong(),
            target = target,
            onSuccess = { appliedTarget, _ ->
                isProcessing = false
                val msg = when (appliedTarget) {
                    RingtoneTarget.PHONE_CALL -> "Call ringtone set"
                    RingtoneTarget.NOTIFICATION -> "Notification sound set"
                    RingtoneTarget.ALARM -> "Alarm sound set"
                    RingtoneTarget.SAVE_ONLY -> "Saved to Ringtones"
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                onDismissRequest()
            },
            onError = { errMsg ->
                isProcessing = false
                Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
            }
        )
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    Icons.Rounded.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Permission Required",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "To set this clip as your default ringtone or notification sound, allow Soniclet to modify system settings. You can also save the trimmed clip to storage instead.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDialog = false
                        RingtoneCutterUtil.openWriteSettings(context)
                    },
                    shape = CircleShape
                ) {
                    Text("Allow Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPermissionDialog = false
                        proceedWithTrimAndSet(RingtoneTarget.SAVE_ONLY)
                    }
                ) {
                    Text("Save Only")
                }
            }
        )
    }

    val isDarkSheet = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    ModalBottomSheet(
        onDismissRequest = {
            if (!isProcessing) {
                stopPreview()
                onDismissRequest()
            }
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = onSurface,
        scrimColor = Color.Black.copy(alpha = if (isDarkSheet) 0.70f else 0.55f),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 20.dp)
                .testTag("ringtone_cutter_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Drag Handle
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(onSurfaceVariant.copy(alpha = 0.30f))
                )
            }

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCut,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ringtone Cutter",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Quick Clip Duration Badge
                val clipSec = ((endMs - startMs) / 1000f).coerceAtLeast(0f)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1fs", clipSec),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }

            // Target Type Pills (Borderless Tonal Capsules)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RingtoneTargetPill(
                    label = "Ringtone",
                    icon = Icons.Rounded.RingVolume,
                    selected = selectedTarget == RingtoneTarget.PHONE_CALL,
                    onClick = { selectedTarget = RingtoneTarget.PHONE_CALL },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ringtone_target_call")
                )
                RingtoneTargetPill(
                    label = "Notification",
                    icon = Icons.Rounded.Notifications,
                    selected = selectedTarget == RingtoneTarget.NOTIFICATION,
                    onClick = { selectedTarget = RingtoneTarget.NOTIFICATION },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ringtone_target_notification")
                )
                RingtoneTargetPill(
                    label = "Alarm",
                    icon = Icons.Rounded.Alarm,
                    selected = selectedTarget == RingtoneTarget.ALARM,
                    onClick = { selectedTarget = RingtoneTarget.ALARM },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ringtone_target_alarm")
                )
            }

            // Compact Time Readout + Preview Pill + Quick Length Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { togglePreview() },
                    shape = CircleShape,
                    color = if (isPreviewPlaying) primary else surfaceContainerHigh,
                    contentColor = if (isPreviewPlaying) onPrimary else onSurface,
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("ringtone_preview_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPreviewPlaying) "Pause preview" else "Play preview",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isPreviewPlaying) "Stop" else "Preview",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15f, 30f, 45f).forEach { sec ->
                        Surface(
                            onClick = {
                                val newEnd = (startMs + sec * 1000f).coerceAtMost(totalDurationMs.toFloat())
                                endMs = newEnd
                                if (isPreviewPlaying) stopPreview()
                            },
                            shape = CircleShape,
                            color = surfaceContainerHigh,
                            modifier = Modifier.height(32.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${sec.toInt()}s",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp
                                    ),
                                    color = onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Start Point Slim Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Start Point",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = onSurfaceVariant
                    )
                    Text(
                        text = formatMs(startMs),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = primary
                    )
                }
                SonicletSlimSlider(
                    value = startMs,
                    onValueChange = {
                        startMs = it.coerceAtMost((endMs - 1000f).coerceAtLeast(0f))
                        if (isPreviewPlaying) stopPreview()
                    },
                    valueRange = 0f..totalDurationMs.toFloat(),
                    modifier = Modifier.testTag("ringtone_start_slider")
                )
            }

            // End Point Slim Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "End Point",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = onSurfaceVariant
                    )
                    Text(
                        text = formatMs(endMs),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = primary
                    )
                }
                SonicletSlimSlider(
                    value = endMs,
                    onValueChange = {
                        endMs = it.coerceAtLeast((startMs + 1000f).coerceAtMost(totalDurationMs.toFloat()))
                        if (isPreviewPlaying) stopPreview()
                    },
                    valueRange = 0f..totalDurationMs.toFloat(),
                    modifier = Modifier.testTag("ringtone_end_slider")
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Sound Name Input
            OutlinedTextField(
                value = customTitle,
                onValueChange = { customTitle = it },
                label = { Text("Sound Name", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedTextColor = onSurface,
                    unfocusedTextColor = onSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ringtone_name_input")
            )

            if (isProcessing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Trimming and saving sound...",
                        style = MaterialTheme.typography.bodySmall,
                        color = primary
                    )
                }
            }

            // Full-Pill Primary CTA
            Button(
                enabled = !isProcessing,
                onClick = {
                    if (selectedTarget != RingtoneTarget.SAVE_ONLY && !RingtoneCutterUtil.hasWriteSettingsPermission(context)) {
                        showPermissionDialog = true
                    } else {
                        proceedWithTrimAndSet(selectedTarget)
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = primary,
                    contentColor = onPrimary
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ringtone_confirm_cta")
            ) {
                Text(
                    text = when (selectedTarget) {
                        RingtoneTarget.PHONE_CALL -> "Set Call Ringtone"
                        RingtoneTarget.NOTIFICATION -> "Set Notification Sound"
                        RingtoneTarget.ALARM -> "Set Alarm Sound"
                        RingtoneTarget.SAVE_ONLY -> "Save Sound"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
private fun RingtoneTargetPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
