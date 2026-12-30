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
    speedProvider: () -> Int?,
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
    val speedKmh = speedProvider()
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
            else listOf(Color(0xFF64D2FF), Color(0xFF0A84FF))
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
    val accentBg = if (isPreDownloaded) Color(0x362DD4BF) else Color(0x3C0A84FF)
    val accentText = if (isPreDownloaded) Color(0xFFA7F3D0) else Color(0xFF7CC4FF)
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
