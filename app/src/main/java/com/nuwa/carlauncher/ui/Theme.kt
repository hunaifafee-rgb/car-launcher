package com.nuwa.carlauncher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.ImageBitmap
import com.nuwa.carlauncher.R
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
    // Pre-rendered 1280x800 aurora wallpaper: one static bitmap draw, zero runtime blur.
    val aurora = ImageBitmap.imageResource(R.drawable.bg_liquid_aurora)
    Box(modifier = modifier) {
        Image(
            bitmap = aurora,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (isNightActive) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0x73060914)))
        } else {
            // Calms the bright aurora so white text stays readable in daylight.
            Box(modifier = Modifier.fillMaxSize().background(Color(0x4D060914)))
        }
        content()
    }
}

/**
 * iOS Liquid Glass surface, cached with drawWithCache only.
 * No Modifier.blur(), no RenderEffect, no animated shimmer, no drop shadows.
 * Translucent dark-indigo fill with vertical sheen, 1.2dp multi-stop specular rim
 * (bright on the top-left and bottom-right corners), and a thin inner top reflection.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color = Color(0xFF161C34),
    topAlpha: Float = 0.46f,
    bottomAlpha: Float = 0.32f,
    borderWidth: Dp = 1.2.dp,
    highlight: Boolean = false,
    /** Opaque base for dialogs, so nothing behind them shows through the text. */
    solid: Boolean = false
): Modifier = this
    .clip(shape)
    .drawWithCache {
        val w = size.width
        val h = size.height
        val boost = if (highlight) 0.08f else 0f
        val fill = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.10f + boost),
                tint.copy(alpha = (topAlpha + boost).coerceAtMost(0.92f)),
                Color(0xFF1E2542).copy(alpha = (bottomAlpha + boost).coerceAtMost(0.92f))
            )
        )
        val sheen = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
            startY = 0f,
            endY = h * 0.45f
        )
        val rim = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.78f),
                0.22f to Color(0xFFDCEBFF).copy(alpha = 0.30f),
                0.50f to Color.White.copy(alpha = 0.10f),
                0.78f to Color(0xFFDCEBFF).copy(alpha = 0.26f),
                1.0f to Color.White.copy(alpha = 0.62f)
            ),
            start = Offset.Zero,
            end = Offset(w, h)
        )
        val topReflection = Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.05f),
                Color.White.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.08f)
            ),
            startX = w * 0.06f,
            endX = w * 0.94f
        )
        val cornerGlint = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(w * 0.08f, h * 0.06f),
            radius = (maxOf(w, h) * 0.35f).coerceAtLeast(1f)
        )
        val outline = shape.createOutline(size, layoutDirection, this)
        val stroke = Stroke(width = borderWidth.toPx())
        val inset = borderWidth.toPx() * 1.6f
        onDrawWithContent {
            if (solid) drawRect(color = Color(0xFF141A30))
            drawRect(brush = fill)
            drawRect(brush = sheen)
            drawRect(brush = cornerGlint)
            drawContent()
            val half = stroke.width / 2f
            when (outline) {
                is Outline.Rounded -> {
                    val rr = outline.roundRect
                    drawRoundRect(
                        brush = rim,
                        topLeft = Offset(rr.left + half, rr.top + half),
                        size = androidx.compose.ui.geometry.Size(rr.width - stroke.width, rr.height - stroke.width),
                        cornerRadius = CornerRadius(
                            (rr.topLeftCornerRadius.x - half).coerceAtLeast(0f),
                            (rr.topLeftCornerRadius.y - half).coerceAtLeast(0f)
                        ),
                        style = stroke
                    )
                }
                is Outline.Rectangle -> drawRect(
                    brush = rim,
                    topLeft = Offset(half, half),
                    size = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width),
                    style = stroke
                )
                is Outline.Generic -> drawPath(path = outline.path, brush = rim, style = stroke)
            }
            drawLine(
                brush = topReflection,
                start = Offset(w * 0.08f, inset),
                end = Offset(w * 0.92f, inset),
                strokeWidth = 1.dp.toPx()
            )
        }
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
    Box(
        modifier = modifier.liquidGlass(
            shape = shape,
            topAlpha = if (isNightActive) 0.64f else 0.62f,
            bottomAlpha = 0.54f,
            highlight = highlight
        ),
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
    val TextSecondary = Color(0xE6FFFFFF)
    val TextMuted = Color(0xC4FFFFFF)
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
