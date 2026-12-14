package com.kexora.soniclet.ui.components.common

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

@Composable
fun DropContext(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.(() -> Unit) -> Unit
) {
    val transitionState = remember { MutableTransitionState(expanded) }
    transitionState.targetState = expanded

    if (transitionState.currentState || transitionState.targetState) {
        Popup(
            alignment = Alignment.TopEnd,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true)
        ) {
            AnimatedVisibility(
                visibleState = transitionState,
                enter = fadeIn(tween(150, easing = LinearOutSlowInEasing)) +
                    slideInVertically(tween(180, easing = FastOutSlowInEasing)) { -18 } +
                    scaleIn(
                        tween(180, easing = FastOutSlowInEasing),
                        initialScale = 0.92f,
                        transformOrigin = TransformOrigin(1f, 0f)
                    ),
                exit = fadeOut(tween(120, easing = FastOutLinearInEasing)) +
                    scaleOut(
                        tween(120, easing = FastOutLinearInEasing),
                        targetScale = 0.92f,
                        transformOrigin = TransformOrigin(1f, 0f)
                    )
            ) {
                val configuration = LocalConfiguration.current
                val maxMenuHeight = (configuration.screenHeightDp * 0.75).dp
                val maxMenuWidth = (configuration.screenWidthDp * 0.80).dp

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 10.dp,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .padding(6.dp)
                        .width(IntrinsicSize.Max)
                        .widthIn(min = 172.dp, max = maxMenuWidth)
                ) {
                    Column(
                        modifier = Modifier
                            .heightIn(max = maxMenuHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 5.dp, horizontal = 5.dp)
                            .fillMaxWidth()
                    ) {
                        content {
                            onDismissRequest()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DropContextItem(
    text: String,
    icon: ImageVector,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    index: Int = 0,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    val isDestructive = iconTint == MaterialTheme.colorScheme.error ||
        text.contains("Delete", ignoreCase = true) ||
        text.contains("Remove", ignoreCase = true)

    val badgeBg = when {
        isDestructive -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
        else -> iconTint.copy(alpha = 0.13f)
    }

    val badgeTint = when {
        isDestructive -> MaterialTheme.colorScheme.error
        isSelected -> MaterialTheme.colorScheme.primary
        else -> iconTint
    }

    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeTint,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 13.5.sp
            ),
            color = when {
                isDestructive -> MaterialTheme.colorScheme.error
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
