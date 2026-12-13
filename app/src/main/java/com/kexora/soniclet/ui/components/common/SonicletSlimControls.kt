package com.kexora.soniclet.ui.components.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.kexora.soniclet.ui.theme.ContrastLightModeInk
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Reusable razor-slim pill slider with smooth circular thumb, tap-to-jump,
 * horizontal scrubbing, subtle boundary/snap haptics, and zero tick dots or gap breaks.
 */
@Composable
fun SonicletSlimSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    snapStep: Float? = null,
    onValueChangeFinished: (() -> Unit)? = null,
    onDraggingChange: ((Boolean) -> Unit)? = null,
    activeTrackColor: Color = MaterialTheme.colorScheme.primary,
    inactiveTrackColor: Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Color.White.copy(alpha = 0.18f)
    } else {
        ContrastLightModeInk.copy(alpha = 0.16f)
    },
    thumbColor: Color = activeTrackColor,
    thumbRingColor: Color? = MaterialTheme.colorScheme.surface,
    thumbRingWidth: Dp = 2.dp,
    trackHeight: Dp = 5.dp,
    thumbDiameter: Dp = 16.dp,
    draggingThumbDiameter: Dp = 19.dp,
    touchHeight: Dp = 36.dp,
    showDragHalo: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    var lastHapticEdge by remember { mutableStateOf<Int?>(null) }
    var lastSnappedStep by remember { mutableStateOf<Int?>(null) }

    val currentRange by rememberUpdatedState(valueRange)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentSnapStep by rememberUpdatedState(snapStep)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentOnDraggingChange by rememberUpdatedState(onDraggingChange)

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val coercedFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val animatedThumbSize by animateDpAsState(
        targetValue = if (isDragging) draggingThumbDiameter else thumbDiameter,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "slim_slider_thumb_size"
    )

    val animatedHaloRadius by animateDpAsState(
        targetValue = if (isDragging && showDragHalo) (draggingThumbDiameter * 0.85f) else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "slim_slider_halo"
    )

    fun mapOffsetToValue(xPx: Float, widthPx: Float, thumbRadiusPx: Float): Float {
        val usableWidth = (widthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
        val fraction = ((xPx - thumbRadiusPx) / usableWidth).coerceIn(0f, 1f)
        val rangeSpan = (currentRange.endInclusive - currentRange.start).coerceAtLeast(0.0001f)
        var raw = currentRange.start + fraction * rangeSpan
        val step = currentSnapStep
        if (step != null && step > 0f) {
            val stepIndex = ((raw - currentRange.start) / step).roundToInt()
            raw = (currentRange.start + stepIndex * step).coerceIn(currentRange.start, currentRange.endInclusive)
            if (lastSnappedStep != stepIndex) {
                lastSnappedStep = stepIndex
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } else {
            val edge = when {
                fraction <= 0.001f -> -1
                fraction >= 0.999f -> 1
                else -> 0
            }
            if (edge != 0 && lastHapticEdge != edge) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            lastHapticEdge = edge
        }
        return raw.coerceIn(currentRange.start, currentRange.endInclusive)
    }

    val effectiveAlpha = if (enabled) 1f else 0.42f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(touchHeight)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (!currentEnabled) return@detectTapGestures
                    val thumbRadiusPx = (draggingThumbDiameter / 2).toPx()
                    val nextValue = mapOffsetToValue(offset.x, size.width.toFloat(), thumbRadiusPx)
                    currentOnValueChange(nextValue)
                    currentOnFinished?.invoke()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        isDragging = true
                        currentOnDraggingChange?.invoke(true)
                        val thumbRadiusPx = (draggingThumbDiameter / 2).toPx()
                        val nextValue = mapOffsetToValue(offset.x, size.width.toFloat(), thumbRadiusPx)
                        currentOnValueChange(nextValue)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        if (abs(dragAmount) > 0f) {
                            change.consume()
                        }
                        val thumbRadiusPx = (draggingThumbDiameter / 2).toPx()
                        val nextValue = mapOffsetToValue(change.position.x, size.width.toFloat(), thumbRadiusPx)
                        currentOnValueChange(nextValue)
                    },
                    onDragEnd = {
                        if (isDragging) {
                            isDragging = false
                            lastHapticEdge = null
                            lastSnappedStep = null
                            currentOnDraggingChange?.invoke(false)
                            currentOnFinished?.invoke()
                        }
                    },
                    onDragCancel = {
                        if (isDragging) {
                            isDragging = false
                            lastHapticEdge = null
                            lastSnappedStep = null
                            currentOnDraggingChange?.invoke(false)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(touchHeight)
        ) {
            val centerY = size.height / 2f
            val trackHeightPx = trackHeight.toPx()
            val maxThumbRadiusPx = (draggingThumbDiameter / 2).toPx()
            val thumbRadiusPx = (animatedThumbSize / 2).toPx()
            val startX = maxThumbRadiusPx
            val endX = (size.width - maxThumbRadiusPx).coerceAtLeast(startX)
            val thumbX = startX + (endX - startX) * coercedFraction

            // 1. Inactive rounded pill track
            drawLine(
                color = inactiveTrackColor.copy(alpha = inactiveTrackColor.alpha * effectiveAlpha),
                start = Offset(startX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = trackHeightPx,
                cap = StrokeCap.Round
            )

            // 2. Active rounded pill track
            if (thumbX > startX) {
                drawLine(
                    color = activeTrackColor.copy(alpha = activeTrackColor.alpha * effectiveAlpha),
                    start = Offset(startX, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackHeightPx,
                    cap = StrokeCap.Round
                )
            }

            // 3. Soft drag halo
            val haloPx = animatedHaloRadius.toPx()
            if (haloPx > 0.5f) {
                drawCircle(
                    color = thumbColor.copy(alpha = 0.22f * effectiveAlpha),
                    radius = haloPx,
                    center = Offset(thumbX, centerY)
                )
            }

            // 4. Optional crisp surface ring around thumb
            if (thumbRingColor != null && thumbRingWidth > 0.dp) {
                drawCircle(
                    color = thumbRingColor.copy(alpha = thumbRingColor.alpha * effectiveAlpha),
                    radius = thumbRadiusPx + thumbRingWidth.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }

            // 5. Circular thumb
            drawCircle(
                color = thumbColor.copy(alpha = thumbColor.alpha * effectiveAlpha),
                radius = thumbRadiusPx,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

/**
 * Compact 42.dp × 24.dp pill switch with smooth spring glide and tactile haptic feedback.
 */
@Composable
fun SonicletSlimSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val trackWidth = 42.dp
    val trackHeight = 24.dp
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 18.dp else 16.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "slim_switch_thumb_size"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) (trackWidth - 18.dp - 3.dp) else 4.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "slim_switch_thumb_offset"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "slim_switch_track_color"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "slim_switch_thumb_color"
    )

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 48.dp)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = trackWidth, height = trackHeight)
                .clip(CircleShape)
                .background(if (enabled) trackColor else trackColor.copy(alpha = 0.45f)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(if (enabled) thumbColor else thumbColor.copy(alpha = 0.5f))
            )
        }
    }
}
