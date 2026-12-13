package com.kexora.soniclet.ui.components.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Sleek custom vertical EQ slider with a 5.dp rounded pill track, center-zero active fill,
 * subtle 0 dB hairline reference mark, and a crisp 14.dp circular thumb with a 2.dp surface ring.
 */
@Composable
fun VerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    centerOrigin: Boolean = valueRange.start < 0f && valueRange.endInclusive > 0f,
    snapZeroThreshold: Float = 0f,
    trackWidth: Dp = 5.dp,
    thumbDiameter: Dp = 14.dp,
    draggingThumbDiameter: Dp = 17.dp,
    thumbRingWidth: Dp = 2.dp,
    activeTrackColor: Color = MaterialTheme.colorScheme.primary,
    inactiveTrackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
    thumbColor: Color = activeTrackColor,
    thumbRingColor: Color = MaterialTheme.colorScheme.surface
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    var lastSnappedToZero by remember { mutableStateOf(false) }

    val currentRange by rememberUpdatedState(valueRange)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentSnapZero by rememberUpdatedState(snapZeroThreshold)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    val animatedThumbSize by animateDpAsState(
        targetValue = if (isDragging) draggingThumbDiameter else thumbDiameter,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "vertical_slider_thumb"
    )

    val animatedHaloRadius by animateDpAsState(
        targetValue = if (isDragging) (draggingThumbDiameter * 0.85f) else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vertical_slider_halo"
    )

    fun mapYToValue(yPx: Float, heightPx: Float, padPx: Float): Float {
        val usableHeight = (heightPx - padPx * 2f).coerceAtLeast(1f)
        val fractionFromBottom = 1f - ((yPx - padPx) / usableHeight).coerceIn(0f, 1f)
        val span = (currentRange.endInclusive - currentRange.start).coerceAtLeast(0.0001f)
        val raw = currentRange.start + fractionFromBottom * span
        val snapped = if (currentSnapZero > 0f && abs(raw) < currentSnapZero) 0f else raw
        val isZeroNow = currentSnapZero > 0f && snapped == 0f
        if (isZeroNow && !lastSnappedToZero) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastSnappedToZero = isZeroNow
        return snapped.coerceIn(currentRange.start, currentRange.endInclusive)
    }

    val effectiveAlpha = if (enabled) 1f else 0.42f
    val zeroMarkColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f * effectiveAlpha)

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (!currentEnabled) return@detectTapGestures
                    val padPx = (draggingThumbDiameter / 2 + thumbRingWidth).toPx()
                    val next = mapYToValue(offset.y, size.height.toFloat(), padPx)
                    currentOnValueChange(next)
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        if (!currentEnabled) return@detectVerticalDragGestures
                        isDragging = true
                        val padPx = (draggingThumbDiameter / 2 + thumbRingWidth).toPx()
                        val next = mapYToValue(offset.y, size.height.toFloat(), padPx)
                        currentOnValueChange(next)
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (!currentEnabled) return@detectVerticalDragGestures
                        if (abs(dragAmount) > 0f) {
                            change.consume()
                        }
                        val padPx = (draggingThumbDiameter / 2 + thumbRingWidth).toPx()
                        val next = mapYToValue(change.position.y, size.height.toFloat(), padPx)
                        currentOnValueChange(next)
                    },
                    onDragEnd = {
                        isDragging = false
                        lastSnappedToZero = false
                    },
                    onDragCancel = {
                        isDragging = false
                        lastSnappedToZero = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val trackWidthPx = trackWidth.toPx()
            val ringPx = thumbRingWidth.toPx()
            val padPx = (draggingThumbDiameter / 2).toPx() + ringPx
            val topY = padPx
            val bottomY = (size.height - padPx).coerceAtLeast(topY)
            val usableHeight = (bottomY - topY).coerceAtLeast(1f)

            val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
            val coercedFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
            val thumbY = bottomY - (coercedFraction * usableHeight)

            // 1. Inactive slim vertical pill track
            drawLine(
                color = inactiveTrackColor.copy(alpha = inactiveTrackColor.alpha * effectiveAlpha),
                start = Offset(centerX, topY),
                end = Offset(centerX, bottomY),
                strokeWidth = trackWidthPx,
                cap = StrokeCap.Round
            )

            // 2. Subtle 0 dB center hairline reference mark
            val originY = if (centerOrigin) {
                val zeroFraction = ((0f - valueRange.start) / span).coerceIn(0f, 1f)
                bottomY - (zeroFraction * usableHeight)
            } else {
                bottomY
            }

            if (centerOrigin) {
                val markHalf = 7.dp.toPx()
                drawLine(
                    color = zeroMarkColor,
                    start = Offset(centerX - markHalf, originY),
                    end = Offset(centerX + markHalf, originY),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 3. Active primary fill from 0 dB center (or bottom) toward thumb
            if (abs(thumbY - originY) > 0.5f) {
                drawLine(
                    color = activeTrackColor.copy(alpha = activeTrackColor.alpha * effectiveAlpha),
                    start = Offset(centerX, originY),
                    end = Offset(centerX, thumbY),
                    strokeWidth = trackWidthPx,
                    cap = StrokeCap.Round
                )
            }

            // 4. Subtle drag halo
            val haloPx = animatedHaloRadius.toPx()
            if (haloPx > 0.5f) {
                drawCircle(
                    color = thumbColor.copy(alpha = 0.22f * effectiveAlpha),
                    radius = haloPx,
                    center = Offset(centerX, thumbY)
                )
            }

            val thumbRadiusPx = (animatedThumbSize / 2).toPx()

            // 5. Crisp 2.dp surface ring around thumb
            if (ringPx > 0f) {
                drawCircle(
                    color = thumbRingColor,
                    radius = thumbRadiusPx + ringPx,
                    center = Offset(centerX, thumbY)
                )
            }

            // 6. Crisp circular primary thumb
            drawCircle(
                color = thumbColor.copy(alpha = thumbColor.alpha * effectiveAlpha),
                radius = thumbRadiusPx,
                center = Offset(centerX, thumbY)
            )
        }
    }
}
