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
    // Small pre-blurred wallpaper: soft like iOS, and a fraction of the memory of a full-size image.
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
 * Quiet glass: one translucent fill and one light rim, both cached. No blur, shadow or animation,
 * so a card costs two draw calls on a 2GB head unit.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(26.dp),
    highlight: Boolean = false,
    /** Opaque base for sheets, so nothing behind them shows through the text. */
    solid: Boolean = false
): Modifier = this
    .clip(shape)
    .background(
        when {
            solid -> SheetColor
            highlight -> Color(0x8A2C2E3C)
            else -> Color(0x70242632)
        }
    )
    .border(1.dp, GlassRim, shape)

private val SheetColor = Color(0xFF1C1D24)
private val GlassRim = Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF)))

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
    val Accent = Color(0xFF0A84FF)
    val AccentEnd = Color(0xFF0A6EE8)
    val AccentGold = Color(0xFFFFD60A)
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
