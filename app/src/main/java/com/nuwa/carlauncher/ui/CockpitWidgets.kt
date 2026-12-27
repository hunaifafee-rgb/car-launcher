package com.nuwa.carlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.SpeedAlert
import com.nuwa.carlauncher.update.RemoteRelease
import kotlin.math.cos
import kotlin.math.sin

/**
 * Live GPS Speedometer Arc Card in iOS Liquid Glass style.
 * Zero infinite animations — redraws only when GPS speed or alert limit changes.
 */
@Composable
fun SpeedometerArcCard(
    speedKmh: Int?,
    speedAlertLimitKmh: Int,
    hasLocationPermission: Boolean,
    isNightActive: Boolean,
    isCompact: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenCarSpot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOverLimit = SpeedAlert.isOverSpeedLimit(speedKmh, speedAlertLimitKmh)
    GlassCard(
        isNightActive = isNightActive,
        cornerRadius = if (isCompact) 22.dp else 26.dp,
        highlight = isOverLimit,
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                if (!hasLocationPermission) onRequestLocationPermission() else onOpenSettings()
            }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompact) 14.dp else 18.dp, vertical = 10.dp)
        ) {
        val gauge = minOf(maxHeight, maxWidth * 0.46f)
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 18.dp)
        ) {
            SpeedGauge(speedKmh, speedAlertLimitKmh, gauge)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "ความเร็ว GPS",
                    color = DashboardColors.TextSecondary,
                    fontSize = if (isCompact) 13.sp else 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )

                when {
                    !hasLocationPermission -> {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x3AE86F38))
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "แตะอนุญาต GPS",
                                color = Color(0xFFFFD8B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    isOverLimit -> {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x48FF4D4D))
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "เกิน $speedAlertLimitKmh กม./ชม.",
                                color = Color(0xFFFFB8B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    speedAlertLimitKmh > 0 -> {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x20FFFFFF))
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "เตือนเมื่อเกิน $speedAlertLimitKmh",
                                color = DashboardColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = if (speedKmh != null) "พร้อมขับขี่ • แตะตั้งเตือน" else "รอสัญญาณดาวเทียม",
                            color = DashboardColors.TextMuted,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardPill(CarIcons.Navigation, "โหมดขับ", onOpenDriveMode, Modifier.weight(1f))
                    CardPill(CarIcons.Pin, "ที่จอดรถ", onOpenCarSpot, Modifier.weight(1f))
                }
            }
        }
        }
    }
}

/** Round 240-degree speedometer, always a true circle whatever space it is given. */
@Composable
fun SpeedGauge(speedKmh: Int?, speedAlertLimitKmh: Int, diameter: Dp, modifier: Modifier = Modifier) {
    val isOverLimit = SpeedAlert.isOverSpeedLimit(speedKmh, speedAlertLimitKmh)
    val progress = (speedKmh ?: 0).coerceIn(0, 160) / 160f
    val brush = remember(isOverLimit) {
        Brush.linearGradient(
            if (isOverLimit) listOf(Color(0xFFFF6B5B), Color(0xFFFF3B4E))
            else listOf(Color(0xFFF39C38), Color(0xFFE86F38), Color(0xFFC94B5F))
        )
    }
    val numberSp = with(LocalDensity.current) { (diameter * 0.30f).toSp() }
    val unitSp = with(LocalDensity.current) { (diameter * 0.085f).coerceAtLeast(10.dp).toSp() }
    Box(modifier = modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = size.minDimension * 0.08f
            val inset = strokePx / 2f + 1.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            drawArc(Color(0x3DFFFFFF), 150f, 240f, false, Offset(inset, inset), arcSize, style = stroke)
            if (speedKmh != null) {
                drawArc(brush, 150f, (240f * progress).coerceAtLeast(2f), false, Offset(inset, inset), arcSize, style = stroke)
            }
            val outerR = size.minDimension / 2f - strokePx * 1.6f
            val innerR = outerR - size.minDimension * 0.04f
            for (step in 0..4) {
                val rad = Math.toRadians(150.0 + step * 60.0)
                val dir = Offset(cos(rad).toFloat(), sin(rad).toFloat())
                drawLine(Color(0x66FFFFFF), center + dir * innerR, center + dir * outerR, 2.dp.toPx(), StrokeCap.Round)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = speedKmh?.toString() ?: "—",
                color = if (isOverLimit) DashboardColors.WarningCoral else Color.White,
                fontSize = numberSp,
                lineHeight = numberSp * 1.1f,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text("กม./ชม.", color = DashboardColors.TextSecondary, fontSize = unitSp, lineHeight = unitSp * 1.4f, maxLines = 1)
        }
    }
}

/**
 * Sleek non-intrusive auto-update pill shown when a newer version is available or pre-downloaded.
 */
@Composable
fun AutoUpdateBanner(
    release: RemoteRelease,
    isPreDownloaded: Boolean,
    onOpenUpdate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentBg = if (isPreDownloaded) Color(0x362DD4BF) else Color(0x3CE86F38)
    val accentText = if (isPreDownloaded) Color(0xFFA7F3D0) else Color(0xFFFFD8B5)
    val border = rememberLiquidGlassBorder(0.22f, 0.05f)

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(accentBg)
            .border(0.75.dp, border, CircleShape)
            .clickable(onClick = onOpenUpdate)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = CarIcons.Download,
            contentDescription = null,
            tint = accentText,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = if (isPreDownloaded) {
                "อัปเดต v${release.versionName} พร้อมแล้ว — แตะติดตั้ง"
            } else {
                "มีอัปเดต v${release.versionName} — แตะดู"
            },
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(0x28FFFFFF))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CarIcons.Close,
                contentDescription = "ปิดแจ้งเตือน",
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

/**
 * Driving-safe on-screen Volume (− / Mute% / +) + Essential Car Controls Dock
 * for car head units with NO physical side buttons!
 * Touch targets >= 44-48dp, iOS Liquid Glass styling.
 */
@Composable
fun FeaturedMediaActions(
    youtubeApp: InstalledApp?,
    eqApps: List<InstalledApp>,
    isMuted: Boolean,
    toneLabel: String?,
    isNightActive: Boolean,
    isCompact: Boolean,
    onYoutubeClick: () -> Unit,
    onYoutubeLongClick: () -> Unit,
    onAudioEqClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp)
    ) {
        FeaturedMediaButton(
            title = "YouTube ไม่มีโฆษณา",
            subtitle = youtubeApp?.let { it.label + " • กดค้างเพื่อเปลี่ยน" } ?: "แตะติดตั้งหรือเลือกแอป",
            icon = CarIcons.Play,
            accent = if (isNightActive) Color(0xFFE97870) else Color(0xFFFF806F),
            base = if (isNightActive) Color(0xFF432A3B) else Color(0xFF713544),
            isCompact = isCompact,
            onClick = onYoutubeClick,
            onLongClick = onYoutubeLongClick,
            modifier = Modifier.weight(1f)
        )
        FeaturedMediaButton(
            title = "ปรับโทนเสียง / EQ",
            subtitle = toneLabel
                ?: if (eqApps.isNotEmpty()) eqApps.take(2).joinToString(" • ") { it.label }
                else if (isMuted) "ปิดเสียงอยู่ • แตะเพื่อปรับ"
                else "แตะเพื่อปรับโทนเสียง",
            icon = CarIcons.Equalizer,
            accent = if (isNightActive) Color(0xFFE5BC70) else Color(0xFFF5C76E),
            base = if (isNightActive) Color(0xFF443A2D) else Color(0xFF65502F),
            isCompact = isCompact,
            onClick = onAudioEqClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FeaturedMediaButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    base: Color,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(22.dp)
    PressableScale(
        onClick = onClick,
        onLongClick = onLongClick,
        shape = shape,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 62.dp else 68.dp)
                .liquidGlass(shape = shape, topAlpha = 0.62f, bottomAlpha = 0.52f)
                .padding(horizontal = if (isCompact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 9.dp else 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isCompact) 40.dp else 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.48f), accent.copy(alpha = 0.22f))))
                    .border(0.75.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isCompact) 24.dp else 26.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = if (isCompact) 15.sp else 17.sp,
                    lineHeight = if (isCompact) 20.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = if (isCompact) 11.sp else 12.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Full-width, non-scrolling dock: every essential control is visible and one tap away. */
@Composable
fun QuickCarDockStrip(
    volumePercent: Int?,
    isMuted: Boolean,
    nightDimmerPercent: Int,
    zlinkApp: InstalledApp?,
    radioApp: InstalledApp?,
    avInApp: InstalledApp?,
    isNightActive: Boolean,
    dockHeight: Dp,
    labelSp: TextUnit,
    onVolumeDown: () -> Unit,
    onVolumeToggleMute: () -> Unit,
    onVolumeUp: () -> Unit,
    onToggleNightDimmerQuick: () -> Unit,
    onOpenCockpitSettings: () -> Unit,
    onAudioEqClick: () -> Unit,
    onZlinkClick: () -> Unit,
    onRadioClick: () -> Unit,
    onAvInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillFill = remember(isNightActive) {
        if (isNightActive) {
            Brush.verticalGradient(listOf(Color(0xDE1D233D), Color(0xD213172B)))
        } else {
            Brush.verticalGradient(listOf(Color(0xB22B214A), Color(0xA01C1636)))
        }
    }
    val glassBorder = rememberLiquidGlassBorder(
        alphaTop = if (isNightActive) 0.18f else 0.24f,
        alphaBottom = 0.04f
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1.8f)
                .height(dockHeight)
                .liquidGlass(shape = CircleShape, topAlpha = 0.62f, bottomAlpha = 0.52f)
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            VolumeStepButton(symbol = "−", size = (dockHeight - 6.dp).coerceAtLeast(44.dp), onClick = onVolumeDown)
            PressableScale(
                onClick = onVolumeToggleMute,
                onLongClick = onAudioEqClick,
                shape = CircleShape,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((dockHeight - 10.dp).coerceAtLeast(40.dp))
                        .background(if (isMuted) Color(0x38FF5D5D) else Color(0x16FFFFFF)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = if (isMuted || volumePercent == 0) CarIcons.VolumeOff else CarIcons.VolumeUp,
                        contentDescription = "ปิด/เปิดเสียง",
                        tint = if (isMuted || volumePercent == 0) DashboardColors.WarningCoral else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isMuted) "ปิดเสียง" else volumePercent?.let { "$it%" } ?: "เสียง",
                        color = if (isMuted) Color(0xFFFFB4B4) else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            VolumeStepButton(symbol = "+", size = (dockHeight - 6.dp).coerceAtLeast(44.dp), onClick = onVolumeUp)
        }

        CarDockButton(
            title = "หรี่แสง",
            subtitle = if (nightDimmerPercent > 0) "$nightDimmerPercent%" else "ปิด",
            icon = CarIcons.VisibilityOff,
            iconTint = if (nightDimmerPercent > 0) Color(0xFFF59E0B) else Color(0xCCFFFFFF),
            backgroundBrush = pillFill, borderBrush = glassBorder, enabledLook = true,
            height = dockHeight, labelSp = labelSp,
            onClick = onToggleNightDimmerQuick, onLongClick = onOpenCockpitSettings,
            modifier = Modifier.weight(1f)
        )
        CarDockButton(
            title = "ZLINK5",
            subtitle = if (zlinkApp != null) "CarPlay/AA" else "ไม่พบแอป",
            icon = CarIcons.PhoneLink,
            iconTint = if (zlinkApp != null) Color(0xFF60A5FA) else Color(0x66FFFFFF),
            backgroundBrush = pillFill, borderBrush = glassBorder, enabledLook = zlinkApp != null,
            height = dockHeight, labelSp = labelSp,
            onClick = onZlinkClick, modifier = Modifier.weight(1f)
        )
        CarDockButton(
            title = "วิทยุ",
            subtitle = if (radioApp != null) "FM Radio" else "ไม่พบแอป",
            icon = CarIcons.Radio,
            iconTint = if (radioApp != null) Color(0xFF34D399) else Color(0x66FFFFFF),
            backgroundBrush = pillFill, borderBrush = glassBorder, enabledLook = radioApp != null,
            height = dockHeight, labelSp = labelSp,
            onClick = onRadioClick, modifier = Modifier.weight(1f)
        )
        CarDockButton(
            title = "Av In",
            subtitle = if (avInApp != null) "สัญญาณภาพ" else "ไม่พบแอป",
            icon = CarIcons.VideoInput,
            iconTint = if (avInApp != null) Color(0xFFC084FC) else Color(0x66FFFFFF),
            backgroundBrush = pillFill, borderBrush = glassBorder, enabledLook = avInApp != null,
            height = dockHeight, labelSp = labelSp,
            onClick = onAvInClick, modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun VolumeStepButton(
    symbol: String,
    size: Dp,
    onClick: () -> Unit
) {
    PressableScale(
        onClick = onClick,
        shape = CircleShape
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .background(Color(0x20FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun CarDockButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    backgroundBrush: Brush,
    borderBrush: Brush,
    enabledLook: Boolean,
    height: Dp,
    labelSp: TextUnit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    PressableScale(
        onClick = onClick,
        onLongClick = onLongClick,
        shape = shape,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .liquidGlass(shape = shape, topAlpha = 0.62f, bottomAlpha = 0.52f)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconTint.copy(alpha = if (enabledLook) 0.20f else 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = title,
                    color = if (enabledLook) Color.White else Color(0x88FFFFFF),
                    fontSize = labelSp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = if (enabledLook) DashboardColors.TextMuted else Color(0x55FFFFFF),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
