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
 * Cockpit v2.0 iOS Liquid Glass-inspired static ambient background cached via drawWithCache.
 * Zero blur shaders, zero RenderEffect, zero animated blobs, zero Modifier.shadow().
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
                // Deep obsidian-midnight gradient (#080B14 -> #121528) with diffused indigo & soft sunset-amber horizon bloom
                val baseBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF080B14),
                        Color(0xFF121528),
                        Color(0xFF0B0E1A)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
                val ambientIndigo = Brush.radialGradient(
                    colors = listOf(
                        Color(0x402D3E78),
                        Color(0x1C1D2A54),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.84f, h * 0.14f),
                    radius = maxOf(w, h) * 0.62f
                )
                val sunsetAmberBloom = Brush.radialGradient(
                    colors = listOf(
                        Color(0x36A84C2C),
                        Color(0x1C6A2E4E),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.16f, h * 0.86f),
                    radius = maxOf(w, h) * 0.58f
                )
                val topWarmHint = Brush.radialGradient(
                    colors = listOf(
                        Color(0x227D3B5E),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.24f, h * 0.12f),
                    radius = maxOf(w, h) * 0.45f
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    drawRect(brush = ambientIndigo)
                    drawRect(brush = sunsetAmberBloom)
                    drawRect(brush = topWarmHint)
                }
            } else {
                // Refined Sunset Glass Day: deep twilight indigo-violet + luminous sunset coral/amber horizon
                val diagBase = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1E183A),
                        Color(0xFF301C48),
                        Color(0xFF18142E)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
                val topLeftSunset = Brush.radialGradient(
                    colors = listOf(
                        Color(0xD8EA733A),
                        Color(0x7CC84D5C),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.12f, h * 0.08f),
                    radius = maxOf(w, h) * 0.66f
                )
                val topRightPeach = Brush.radialGradient(
                    colors = listOf(
                        Color(0x90E29A6D),
                        Color(0x3CA85B6E),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.88f, h * 0.14f),
                    radius = maxOf(w, h) * 0.56f
                )
                val bottomLeftPlum = Brush.radialGradient(
                    colors = listOf(
                        Color(0xC8281D5A),
                        Color(0x5843246A),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.08f, h * 0.94f),
                    radius = maxOf(w, h) * 0.60f
                )
                onDrawBehind {
                    drawRect(brush = diagBase)
                    drawRect(brush = topLeftSunset)
                    drawRect(brush = topRightPeach)
                    drawRect(brush = bottomLeftPlum)
                }
            }
        },
        content = content
    )
}

/**
 * Faux iOS Liquid Glass card (zero blur cost):
 * Smooth squircle radius (26dp default), multi-stop vertical frosted dark gradient,
 * and a delicate 0.75dp top-lit specular border gradient (0.18f top -> 0.04f bottom).
 */
@Composable
fun GlassCard(
    isNightActive: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    highlight: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = remember(isNightActive, highlight) {
        if (isNightActive) {
            Brush.verticalGradient(
                colors = if (highlight) {
                    listOf(Color(0xDE222844), Color(0xD215192E), Color(0xDA111426))
                } else {
                    listOf(Color(0xD81B2038), Color(0xCE14182C), Color(0xD6101324))
                }
            )
        } else {
            Brush.verticalGradient(
                colors = if (highlight) {
                    listOf(Color(0xBC322652), Color(0xA6231B3E), Color(0xB21C1634))
                } else {
                    listOf(Color(0xAA292046), Color(0x981E1838), Color(0xA218132E))
                }
            )
        }
    }
    val specularBorder = remember(isNightActive, highlight) {
        val topAlpha = if (highlight) 0.28f else if (isNightActive) 0.18f else 0.24f
        val midAlpha = if (isNightActive) 0.08f else 0.11f
        val botAlpha = 0.04f
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = topAlpha),
                Color.White.copy(alpha = midAlpha),
                Color.White.copy(alpha = botAlpha)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 0.75.dp, brush = specularBorder, shape = shape),
        content = content
    )
}

/**
 * Reusable delicate 0.75dp iOS Liquid Glass specular border brush for pills/tiles.
 */
@Composable
fun rememberLiquidGlassBorder(alphaTop: Float = 0.18f, alphaBottom: Float = 0.04f): Brush =
    remember(alphaTop, alphaBottom) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = alphaTop),
                Color.White.copy(alpha = alphaBottom)
            )
        )
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PressableScale(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "press_scale"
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

object DashboardColors {
    val TextPrimary = Color.White
    val TextSecondary = Color(0xCCFFFFFF)
    val TextMuted = Color(0x8EFFFFFF)
    val SunsetStart = Color(0xFFE86F38)
    val SunsetEnd = Color(0xFFC94B5F)
    val AccentGold = Color(0xFFF4C15D)
    val WarningCoral = Color(0xFFFF5D5D)
    val OnlineGreen = Color(0xFF4ADE80)
    val OfflineMuted = Color(0x88FFFFFF)
    val ReadyTeal = Color(0xFF2DD4BF)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SquishClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(18.dp),
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    PressableScale(
        onClick = onClick,
        onLongClick = onLongClick,
        shape = shape,
        modifier = modifier,
        content = content
    )
}
