package com.nuwa.carlauncher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ultra-lightweight static gradient background cached with drawWithCache so gradients
 * are only computed once per screen size. Zero blur shaders, zero animated blobs,
 * zero heavy elevation layers — tuned for 2GB RAM / MT8163 Mali GPUs.
 */
@Composable
fun DashboardBackground(
    isNightActive: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (isNightActive) {
                // Dark Obsidian low-glare night driving theme
                val baseBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0A0D14),
                        Color(0xFF131826),
                        Color(0xFF0C1018)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
                val subtleWarmGlow = Brush.radialGradient(
                    colors = listOf(Color(0x283D2B56), Color.Transparent),
                    center = Offset(w * 0.15f, h * 0.15f),
                    radius = maxOf(w, h) * 0.65f
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    drawRect(brush = subtleWarmGlow)
                }
            } else {
                // Sunset Glass theme matching the reference mockup closely:
                // Warm orange top-left -> deep plum/purple bottom-left -> peach/rose-amber top-right -> dusky rose bottom-right
                val diagBase = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFF37D24),
                        Color(0xFFC05860),
                        Color(0xFF47276E)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.35f, h)
                )
                val topRightPeach = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE7AD78),
                        Color(0x88D98A6C),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.88f, h * 0.08f),
                    radius = maxOf(w, h) * 0.72f
                )
                val bottomLeftIndigo = Brush.radialGradient(
                    colors = listOf(
                        Color(0xEE352473),
                        Color(0x884F2A75),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.06f, h * 0.96f),
                    radius = maxOf(w, h) * 0.62f
                )
                val bottomRightRose = Brush.radialGradient(
                    colors = listOf(
                        Color(0xAA9A4D66),
                        Color(0x44683A5E),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.92f, h * 0.88f),
                    radius = maxOf(w, h) * 0.65f
                )
                onDrawBehind {
                    drawRect(brush = diagBase)
                    drawRect(brush = topRightPeach)
                    drawRect(brush = bottomLeftIndigo)
                    drawRect(brush = bottomRightRose)
                }
            }
        },
        content = content
    )
}

/**
 * Specular reflective frosted-glass surface with ZERO real-time blur and ZERO Modifier.shadow().
 * Uses translucent white vertical fill (0.20 -> 0.08) + crisp diagonal top-left specular border (0.45 -> 0.15).
 */
@Composable
fun GlassSurface(
    isNightActive: Boolean,
    cornerRadius: Dp = 24.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = remember(isNightActive) {
        if (isNightActive) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.11f),
                    Color.White.copy(alpha = 0.04f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.20f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        }
    }
    val borderBrush = remember(isNightActive) {
        if (isNightActive) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.09f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.15f)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

/**
 * Fast, lightweight press-squish clickable container (~0.93f scale, 100ms tween, no heavy ripple).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SquishClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(18.dp),
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "pressSquish"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        content = content
    )
}
