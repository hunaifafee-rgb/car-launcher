package com.nuwa.carlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuwa.carlauncher.data.AppRepository
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.NetworkState
import com.nuwa.carlauncher.data.SpeedAlert
import com.nuwa.carlauncher.data.WeatherDisplay
import com.nuwa.carlauncher.media.MediaUiState
import com.nuwa.carlauncher.media.ToneEqualizerController
import com.nuwa.carlauncher.media.TonePreset
import com.nuwa.carlauncher.update.RemoteRelease
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class ClockUiState(
    val clockText: String = "00:00",
    val dateText: String = ""
)

@Immutable
data class VolumeUiState(
    val volumePercent: Int? = 50,
    val isMuted: Boolean = false,
    val volumeViaMcu: Boolean = false,
    val volumeForcedToMcu: Boolean = false
)

/**
 * Supercar Liquid Glass x Titanium palette, tuned for 2GB RAM / API 28 head units:
 * pre-allocated static Brushes, zero real-time blur, zero infinite animations.
 */
internal object CockpitColors {
    val BgBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF060C16), Color(0xFF0A1424), Color(0xFF050911))
    )
    val GlassFillBrush = Brush.verticalGradient(
        colors = listOf(Color(0x28FFFFFF), Color(0xCC0D1626))
    )
    val GlassFillHighlightBrush = Brush.verticalGradient(
        colors = listOf(Color(0x36FFFFFF), Color(0xD6122036))
    )
    val GlassBorderBrush = Brush.verticalGradient(
        colors = listOf(Color(0x55A5F3FC), Color(0x22FFFFFF))
    )
    val CrimsonCardBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xD97F1D1D), Color(0xD9450A0A))
    )
    val CrimsonBorderBrush = Brush.verticalGradient(
        colors = listOf(Color(0x88FCA5A5), Color(0x22EF4444))
    )
    val AlbumFallbackBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFA855F7), Color(0xFF3B82F6))
    )
    val NotchFillBrush = Brush.verticalGradient(
        colors = listOf(Color(0xE60B1320), Color(0xCC162235))
    )
    val NotchBorderBrush = Brush.horizontalGradient(
        colors = listOf(Color(0x22FFFFFF), Color(0xA622D3EE), Color(0x22FFFFFF))
    )
    val DockFillBrush = Brush.verticalGradient(
        colors = listOf(Color(0xE6142033), Color(0xF5070E18))
    )
    val DockBorderBrush = Brush.horizontalGradient(
        colors = listOf(Color(0x18FFFFFF), Color(0x8022D3EE), Color(0x18FFFFFF))
    )
    val CyanGlow = Color(0xFF22D3EE)
    val BlueAccent = Color(0xFF38BDF8)
    val AmberLimit = Color(0xFFF59E0B)
    val RedAlert = Color(0xFFEF4444)
    val OnlineGreen = Color(0xFF34D399)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
}

@Composable
internal fun CockpitGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    highlight: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (highlight) CockpitColors.GlassFillHighlightBrush else CockpitColors.GlassFillBrush)
            .border(1.dp, CockpitColors.GlassBorderBrush, shape),
        content = content
    )
}

/**
 * Supercar Cockpit Home Screen adapted to real Car Launcher data & actions.
 * High-frequency state (clock, weather, network, speed, media, volume) is read via providers
 * inside each leaf section so unrelated cards never recompose.
 */
@Composable
internal fun SupercarCockpitHome(
    isCompact: Boolean,
    isNightActive: Boolean,
    hasLocationPermission: Boolean,
    speedAlertLimitKmh: Int,
    nightDimmerPercent: Int,
    bestYoutubeApp: InstalledApp?,
    favoriteSlots: List<String?>,
    appsByPkg: Map<String, InstalledApp>,
    autoUpdateRelease: RemoteRelease?,
    isAutoUpdateFileReady: Boolean,
    dockItems: List<DockItem>,
    appRepository: AppRepository,
    toneController: ToneEqualizerController,
    clockProvider: () -> ClockUiState,
    networkProvider: () -> NetworkState,
    weatherProvider: () -> WeatherDisplay?,
    speedProvider: () -> Int?,
    mediaProvider: () -> MediaUiState,
    volumeProvider: () -> VolumeUiState,
    onRequestLocationPermission: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenCarSpot: () -> Unit,
    onOpenMediaApp: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onLaunchNavigation: () -> Unit,
    onLongClickNavigation: () -> Unit,
    onOpenYoutube: () -> Unit,
    onChooseYoutube: () -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeToggleMute: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onOpenEq: () -> Unit,
    onOpenUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onClickFavoriteSlot: (slotIndex: Int, app: InstalledApp?) -> Unit,
    onLongClickFavoriteSlot: (slotIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyanAlpha = if (isNightActive) 0.13f else 0.22f
    val redAlpha = if (isNightActive) 0.09f else 0.16f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CockpitColors.BgBrush)
            .drawWithCache {
                val leftGlow = Brush.radialGradient(
                    colors = listOf(CockpitColors.CyanGlow.copy(alpha = cyanAlpha), Color.Transparent),
                    center = Offset(size.width * 0.24f, size.height * 0.36f),
                    radius = size.width * 0.34f
                )
                val rightGlow = Brush.radialGradient(
                    colors = listOf(CockpitColors.RedAlert.copy(alpha = redAlpha), Color.Transparent),
                    center = Offset(size.width * 0.78f, size.height * 0.18f),
                    radius = size.width * 0.28f
                )
                onDrawBehind {
                    drawRect(leftGlow)
                    drawRect(rightGlow)
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1) Top Cockpit Notch Bar (isolated clock/network/weather reads)
            CockpitTopNotchBar(
                isCompact = isCompact,
                isNightActive = isNightActive,
                hasLocationPermission = hasLocationPermission,
                clockProvider = clockProvider,
                networkProvider = networkProvider,
                weatherProvider = weatherProvider,
                onRequestLocationPermission = onRequestLocationPermission,
                onOpenPermissions = onOpenPermissions
            )

            // 2) Main 2-Column Cockpit Body (44% Left / 56% Right)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isCompact) 14.dp else 20.dp,
                        vertical = if (isCompact) 6.dp else 10.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 14.dp else 18.dp)
            ) {
                // LEFT COLUMN (~45%): Speedometer Cluster + Music Card + Real Navigation Launcher Card
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
                ) {
                    SupercarSpeedometerCluster(
                        speedProvider = speedProvider,
                        speedAlertLimitKmh = speedAlertLimitKmh,
                        hasLocationPermission = hasLocationPermission,
                        isCompact = isCompact,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenSettings = onOpenSettings,
                        onOpenDriveMode = onOpenDriveMode,
                        onOpenCarSpot = onOpenCarSpot,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.48f)
                    )

                    CockpitMusicCard(
                        mediaProvider = mediaProvider,
                        isCompact = isCompact,
                        onOpenMediaApp = onOpenMediaApp,
                        onPrev = onMediaPrev,
                        onPlayPause = onMediaPlayPause,
                        onNext = onMediaNext,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompact) 72.dp else 84.dp)
                    )

                    NavigationLauncherCard(
                        hasLocationPermission = hasLocationPermission,
                        isCompact = isCompact,
                        onOpenMaps = onLaunchNavigation,
                        onLongClick = onLongClickNavigation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.76f)
                    )
                }

                // RIGHT COLUMN (~55%): YouTube Hero + Audio/EQ Console + OTA Banner + 4x2 Real App Grid
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
                ) {
                    HeroAppBannerCard(
                        app = bestYoutubeApp,
                        appRepository = appRepository,
                        isCompact = isCompact,
                        onLaunch = onOpenYoutube,
                        onSwap = onChooseYoutube,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompact) 68.dp else 80.dp)
                    )

                    AudioConsoleCard(
                        volumeProvider = volumeProvider,
                        tone = toneController,
                        isCompact = isCompact,
                        onVolumeDown = onVolumeDown,
                        onVolumeUp = onVolumeUp,
                        onToggleMute = onVolumeToggleMute,
                        onSetVolume = onSetVolume,
                        onOpen13BandEq = onOpenEq,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (autoUpdateRelease != null) {
                        OtaUpdateBanner(
                            release = autoUpdateRelease,
                            isPreDownloaded = isAutoUpdateFileReady,
                            onInstall = onOpenUpdate,
                            onDismiss = onDismissUpdate
                        )
                    }

                    FavoriteAppsGlassCard(
                        favoriteSlots = favoriteSlots,
                        appsByPkg = appsByPkg,
                        appRepository = appRepository,
                        isCompact = isCompact,
                        onClickSlot = onClickFavoriteSlot,
                        onLongClickSlot = onLongClickFavoriteSlot,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }

            // 3) Bottom Sculpted Titanium Dock (7 real items)
            CockpitBottomDock(
                items = dockItems,
                isCompact = isCompact
            )
        }

        // Subtle Night-Mode veil when active (manual dimmer overlay is applied in LauncherScreen)
        if (isNightActive && nightDimmerPercent == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x33000000))
            )
        }
    }
}

// ============================================================================
// TOP COCKPIT NOTCH BAR
// ============================================================================

@Composable
private fun CockpitTopNotchBar(
    isCompact: Boolean,
    isNightActive: Boolean,
    hasLocationPermission: Boolean,
    clockProvider: () -> ClockUiState,
    networkProvider: () -> NetworkState,
    weatherProvider: () -> WeatherDisplay?,
    onRequestLocationPermission: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val clock = clockProvider()
    val net = networkProvider()
    val weather = weatherProvider()
    val barHeight = if (isCompact) 46.dp else 54.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(barHeight)
            .drawWithCache {
                val notchW = (if (isCompact) 176.dp else 220.dp).toPx()
                val slope = (if (isCompact) 22.dp else 28.dp).toPx()
                val baseH = size.height * 0.74f
                val notchH = size.height
                val cx = size.width / 2f
                val strokePx = 1.2.dp.toPx()

                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, baseH)
                    lineTo(cx + notchW / 2f + slope, baseH)
                    lineTo(cx + notchW / 2f, notchH)
                    lineTo(cx - notchW / 2f, notchH)
                    lineTo(cx - notchW / 2f - slope, baseH)
                    lineTo(0f, baseH)
                    close()
                }
                val borderStroke = Stroke(width = strokePx)
                onDrawBehind {
                    drawPath(path = path, brush = CockpitColors.NotchFillBrush)
                    drawPath(path = path, brush = CockpitColors.NotchBorderBrush, style = borderStroke)
                }
            }
    ) {
        // Left: Date & Real Network Status
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = if (isCompact) 14.dp else 20.dp, bottom = if (isCompact) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (net.isOnline) CockpitColors.OnlineGreen else CockpitColors.TextSecondary)
            )
            Text(
                text = "${clock.dateText} · ${net.labelThai}",
                color = CockpitColors.TextPrimary.copy(alpha = 0.92f),
                fontSize = if (isCompact) 12.sp else 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Center: Sculpted Clock
        Text(
            text = clock.clockText,
            color = Color.White,
            fontSize = if (isCompact) 26.sp else 30.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.5.sp,
            maxLines = 1,
            modifier = Modifier.align(Alignment.Center)
        )

        // Right: Real Weather Pill + Location Permission Indicator
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = if (isCompact) 14.dp else 20.dp, bottom = if (isCompact) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val weatherLabel = weather?.format()
                ?: if (hasLocationPermission) "รออากาศ" else "แตะเปิด GPS"
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x551E293B))
                    .border(1.dp, Color(0x33FFFFFF), CircleShape)
                    .clickable {
                        if (!hasLocationPermission) onRequestLocationPermission() else onOpenPermissions()
                    }
                    .padding(horizontal = 11.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isNightActive) CarIcons.WeatherNight else CarIcons.WeatherSun,
                    contentDescription = null,
                    tint = if (isNightActive) Color(0xFFBAE6FD) else Color(0xFFFDE047),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = weatherLabel,
                    color = Color.White,
                    fontSize = if (isCompact) 11.5.sp else 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenPermissions),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CarIcons.Pin,
                    contentDescription = "สถานะสิทธิ์",
                    tint = if (hasLocationPermission) CockpitColors.CyanGlow else CockpitColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

// ============================================================================
// 3D SCULPTED SUPERCAR GPS SPEEDOMETER CLUSTER (Isolated Recomposition)
// ============================================================================

@Composable
private fun SupercarSpeedometerCluster(
    speedProvider: () -> Int?,
    speedAlertLimitKmh: Int,
    hasLocationPermission: Boolean,
    isCompact: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenCarSpot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speedKmh = speedProvider()
    val isOverspeed = SpeedAlert.isOverSpeedLimit(speedKmh, speedAlertLimitKmh)
    val accentColor = if (isOverspeed) CockpitColors.RedAlert else CockpitColors.CyanGlow

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val gaugeSize = minOf(maxHeight - 8.dp, maxWidth * 0.56f).coerceIn(156.dp, 246.dp)

        // Wing Buttons (โหมดขับ / ที่จอดรถ) flanking bottom-left & bottom-right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CockpitWingButton(
                label = "โหมดขับ",
                icon = CarIcons.Car,
                isCompact = isCompact,
                onClick = onOpenDriveMode
            )
            CockpitWingButton(
                label = "ที่จอดรถ",
                icon = CarIcons.Pin,
                isCompact = isCompact,
                onClick = onOpenCarSpot
            )
        }

        // 3D Titanium Gauge (static bezel + dial + 33 ticks cached in drawWithCache; zero 60fps animation)
        Box(
            modifier = Modifier
                .size(gaugeSize)
                .clip(CircleShape)
                .clickable {
                    if (!hasLocationPermission) onRequestLocationPermission() else onOpenSettings()
                },
            contentAlignment = Alignment.Center
        ) {
            val speedFraction = ((speedKmh ?: 0).coerceIn(0, 160)) / 160f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = size.minDimension / 2f - 5.dp.toPx()
                        val bezelStroke = Stroke(width = (size.minDimension * 0.042f).coerceAtLeast(6.dp.toPx()))
                        val bezelBrush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFFE2E8F0),
                                Color(0xFF334155), Color(0xFF94A3B8)
                            ),
                            center = Offset(cx, cy)
                        )
                        val dialBrush = Brush.radialGradient(
                            colors = listOf(Color(0xFF0E2036), Color(0xFF060C16)),
                            center = Offset(cx, cy),
                            radius = (outerR - 6.dp.toPx()).coerceAtLeast(1f)
                        )
                        val startDeg = 135f
                        val sweepTotal = 270f
                        val tickOuter = outerR - (size.minDimension * 0.072f)
                        val majorLen = size.minDimension * 0.046f
                        val minorLen = size.minDimension * 0.025f
                        val majorStroke = 2.1.dp.toPx()
                        val minorStroke = 1.1.dp.toPx()
                        // Precompute 33 tick endpoints once per size
                        val tickStarts = Array(33) { Offset.Zero }
                        val tickEnds = Array(33) { Offset.Zero }
                        for (i in 0..32) {
                            val rad = (startDeg + (i / 32f) * sweepTotal) * PI / 180.0
                            val cosR = cos(rad).toFloat()
                            val sinR = sin(rad).toFloat()
                            val len = if (i % 4 == 0) majorLen else minorLen
                            tickStarts[i] = Offset(cx + (tickOuter - len) * cosR, cy + (tickOuter - len) * sinR)
                            tickEnds[i] = Offset(cx + tickOuter * cosR, cy + tickOuter * sinR)
                        }
                        val arcRadius = outerR - (size.minDimension * 0.09f)
                        val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
                        val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                        val glowStroke = Stroke(width = (size.minDimension * 0.056f), cap = StrokeCap.Round)
                        val coreStroke = Stroke(width = (size.minDimension * 0.022f), cap = StrokeCap.Round)
                        val redTickColor = CockpitColors.RedAlert.copy(alpha = 0.85f)
                        val majorTickColor = Color.White.copy(alpha = 0.72f)
                        val minorTickColor = Color.White.copy(alpha = 0.30f)

                        onDrawBehind {
                            drawCircle(brush = bezelBrush, radius = outerR, style = bezelStroke)
                            drawCircle(brush = dialBrush, radius = outerR - 5.dp.toPx())
                            for (i in 0..32) {
                                val isMajor = i % 4 == 0
                                drawLine(
                                    color = if (i >= 24) redTickColor else if (isMajor) majorTickColor else minorTickColor,
                                    start = tickStarts[i],
                                    end = tickEnds[i],
                                    strokeWidth = if (isMajor) majorStroke else minorStroke,
                                    cap = StrokeCap.Round
                                )
                            }
                            if (speedKmh != null) {
                                val sweep = (speedFraction * sweepTotal).coerceAtLeast(2f)
                                drawArc(
                                    color = accentColor.copy(alpha = 0.25f),
                                    startAngle = startDeg,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = glowStroke
                                )
                                drawArc(
                                    color = accentColor,
                                    startAngle = startDeg,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = coreStroke
                                )
                            }
                        }
                    }
            )

            // Center Digital Readout
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = speedKmh?.toString() ?: "—",
                    color = if (isOverspeed) Color(0xFFFCA5A5) else Color.White,
                    fontSize = if (isCompact) 42.sp else 54.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = if (isCompact) 44.sp else 56.sp,
                    maxLines = 1
                )
                Text(
                    text = "กม./ชม.",
                    color = Color(0xFFCBD5E1),
                    fontSize = if (isCompact) 12.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 8.dp))
                Text(
                    text = "ความเร็ว GPS",
                    color = CockpitColors.TextSecondary,
                    fontSize = if (isCompact) 10.5.sp else 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        // Top-Right Speed Limit / GPS Alert Pill
        val badgeColor = when {
            !hasLocationPermission -> CockpitColors.AmberLimit
            isOverspeed -> CockpitColors.RedAlert
            speedAlertLimitKmh > 0 -> CockpitColors.AmberLimit
            else -> CockpitColors.CyanGlow
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-2).dp, y = 4.dp)
                .clip(CircleShape)
                .background(Color(0xCC1E150A))
                .border(1.2.dp, badgeColor.copy(alpha = 0.85f), CircleShape)
                .clickable {
                    if (!hasLocationPermission) onRequestLocationPermission() else onOpenSettings()
                }
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hasLocationPermission && speedAlertLimitKmh > 0) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.25f))
                        .border(1.5.dp, badgeColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = speedAlertLimitKmh.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = when {
                    !hasLocationPermission -> "แตะอนุญาต GPS"
                    isOverspeed -> "เกิน $speedAlertLimitKmh กม./ชม."
                    speedAlertLimitKmh > 0 -> "เตือนเมื่อเกิน $speedAlertLimitKmh"
                    else -> "แตะตั้งเตือน"
                },
                color = Color(0xFFFEF3C7),
                fontSize = if (isCompact) 11.sp else 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CockpitWingButton(
    label: String,
    icon: ImageVector,
    isCompact: Boolean,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    PressableScale(onClick = onClick, shape = shape) {
        Row(
            modifier = Modifier
                .background(Color(0xB8111D2E))
                .border(1.dp, Color(0x4494A3B8), shape)
                .padding(
                    horizontal = if (isCompact) 10.dp else 14.dp,
                    vertical = if (isCompact) 7.dp else 9.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(if (isCompact) 15.dp else 17.dp))
            Text(label, color = Color.White, fontSize = if (isCompact) 12.sp else 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

// ============================================================================
// MUSIC PLAYER CARD (Static Low-RAM Waveform + Isolated Media Read)
// ============================================================================

private val STATIC_WAVE_RATIOS = floatArrayOf(
    0.34f, 0.72f, 0.52f, 0.92f, 0.64f, 0.85f, 0.44f, 0.78f, 0.58f, 0.36f
)

@Composable
private fun CockpitMusicCard(
    mediaProvider: () -> MediaUiState,
    isCompact: Boolean,
    onOpenMediaApp: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val media = mediaProvider()
    val displayTitle = when {
        media.title.isNotBlank() -> media.title
        media.isPlaying -> "กำลังเล่นเพลง"
        else -> "พร้อมเล่นเพลง"
    }
    val rawArtist = media.artist.trim()
    val rawSource = media.sourceAppName.trim()
    val displaySubtitle = when {
        rawArtist.isNotBlank() && rawSource.isNotBlank() &&
            !rawArtist.equals(rawSource, ignoreCase = true) -> "$rawArtist · $rawSource"
        rawArtist.isNotBlank() -> rawArtist
        rawSource.isNotBlank() -> rawSource
        else -> "แตะเพื่อเปิดแอปเพลง"
    }

    CockpitGlassCard(modifier = modifier, cornerRadius = 18.dp, highlight = media.isPlaying) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 9.dp else 12.dp)
        ) {
            // Album Art + Track Info (tapping opens media app)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenMediaApp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val artShape = remember { RoundedCornerShape(14.dp) }
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 46.dp else 54.dp)
                        .clip(artShape)
                        .background(CockpitColors.AlbumFallbackBrush)
                        .border(1.dp, Color(0x55FFFFFF), artShape),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = media.albumArt
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "ปกอัลบั้ม",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(CarIcons.MusicNote, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        color = Color.White,
                        fontSize = if (isCompact) 13.5.sp else 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = displaySubtitle,
                        color = CockpitColors.TextSecondary,
                        fontSize = if (isCompact) 11.5.sp else 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Static stylized neon equalizer bars (0 fps idle/playing cost on 2GB head unit)
            Box(
                modifier = Modifier
                    .width(if (isCompact) 52.dp else 68.dp)
                    .height(28.dp)
                    .drawWithCache {
                        val count = STATIC_WAVE_RATIOS.size
                        val barW = size.width / (count * 1.85f)
                        val gap = (size.width - barW * count) / (count - 1).coerceAtLeast(1)
                        val corner = CornerRadius(barW, barW)
                        val activeBrush = Brush.verticalGradient(listOf(CockpitColors.CyanGlow, Color(0xFF3B82F6)))
                        val idleColor = Color(0x4494A3B8)
                        onDrawBehind {
                            for (i in 0 until count) {
                                val ratio = if (media.isPlaying) STATIC_WAVE_RATIOS[i] else 0.24f
                                val h = (size.height * ratio).coerceAtLeast(4f)
                                val x = i * (barW + gap)
                                val y = (size.height - h) / 2f
                                if (media.isPlaying) {
                                    drawRoundRect(
                                        brush = activeBrush,
                                        topLeft = Offset(x, y),
                                        size = Size(barW, h),
                                        cornerRadius = corner
                                    )
                                } else {
                                    drawRoundRect(
                                        color = idleColor,
                                        topLeft = Offset(x, y),
                                        size = Size(barW, h),
                                        cornerRadius = corner
                                    )
                                }
                            }
                        }
                    }
            )

            // Transport Controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CockpitCircleControlBtn(CarIcons.SkipPrevious, "เพลงก่อนหน้า", if (isCompact) 32.dp else 36.dp, onPrev)
                CockpitCircleControlBtn(
                    icon = if (media.isPlaying) CarIcons.Pause else CarIcons.Play,
                    contentDescription = if (media.isPlaying) "พักเพลง" else "เล่นเพลง",
                    size = if (isCompact) 38.dp else 44.dp,
                    onClick = onPlayPause,
                    highlighted = true
                )
                CockpitCircleControlBtn(CarIcons.SkipNext, "เพลงถัดไป", if (isCompact) 32.dp else 36.dp, onNext)
            }
        }
    }
}

@Composable
private fun CockpitCircleControlBtn(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    PressableScale(onClick = onClick, shape = CircleShape) {
        Box(
            modifier = Modifier
                .size(size)
                .background(if (highlighted) Color(0x3838BDF8) else Color(0x22FFFFFF))
                .border(1.dp, if (highlighted) CockpitColors.CyanGlow else Color(0x33FFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(size * 0.54f))
        }
    }
}

// ============================================================================
// REAL NAVIGATION LAUNCHER CARD (Zero fake map or invented route data)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NavigationLauncherCard(
    hasLocationPermission: Boolean,
    isCompact: Boolean,
    onOpenMaps: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CockpitGlassCard(
        modifier = modifier.combinedClickable(
            onClick = onOpenMaps,
            onLongClick = onLongClick
        ),
        cornerRadius = 18.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    // Subtle geometric cockpit accent lines (clearly decorative, not a fake map)
                    val lineColor = Color(0x1C38BDF8)
                    val accentGlow = Brush.radialGradient(
                        colors = listOf(Color(0x2422D3EE), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.5f),
                        radius = size.height * 1.15f
                    )
                    onDrawBehind {
                        drawRect(accentGlow)
                        for (i in 1..4) {
                            val x = size.width * (i / 5f)
                            drawLine(lineColor, Offset(x, 0f), Offset(x + 28f, size.height), strokeWidth = 1.2f)
                        }
                    }
                }
                .padding(horizontal = if (isCompact) 14.dp else 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isCompact) 40.dp else 46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x2622D3EE))
                            .border(1.dp, Color(0x5522D3EE), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CarIcons.Navigation,
                            contentDescription = null,
                            tint = CockpitColors.CyanGlow,
                            modifier = Modifier.size(if (isCompact) 20.dp else 24.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "นำทางด้วยแผนที่",
                            color = Color.White,
                            fontSize = if (isCompact) 14.sp else 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = if (hasLocationPermission) "กดค้างเพื่อเลือกแอปนำทาง" else "แตะเปิดแผนที่ • กดค้างเลือกแอป",
                            color = CockpitColors.TextSecondary,
                            fontSize = if (isCompact) 11.sp else 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xCC1E293B))
                        .border(1.dp, Color(0x667DD3FC), CircleShape)
                        .padding(
                            horizontal = if (isCompact) 13.dp else 16.dp,
                            vertical = if (isCompact) 8.dp else 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(CarIcons.Navigation, null, tint = CockpitColors.CyanGlow, modifier = Modifier.size(16.dp))
                    Text(
                        text = "เปิดแผนที่นำทาง",
                        color = Color.White,
                        fontSize = if (isCompact) 12.5.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ============================================================================
// YOUTUBE AD-FREE HERO BANNER (Real User-Selectable YouTube App)
// ============================================================================

@Composable
private fun HeroAppBannerCard(
    app: InstalledApp?,
    appRepository: AppRepository,
    isCompact: Boolean,
    onLaunch: () -> Unit,
    onSwap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(20.dp) }
    val iconSize = if (isCompact) 46.dp else 54.dp

    PressableScale(onClick = onLaunch, onLongClick = onSwap, shape = shape, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(CockpitColors.CrimsonCardBrush)
                .border(1.dp, CockpitColors.CrimsonBorderBrush, shape)
                .padding(horizontal = if (isCompact) 14.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (app != null) {
                    AppIconView(app.componentKey, appRepository, iconSize, RoundedCornerShape(14.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(iconSize)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFDC2626))
                            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(CarIcons.Play, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YouTube ไม่มีโฆษณา",
                        color = Color.White,
                        fontSize = if (isCompact) 16.5.sp else 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (app != null) "แตะเพื่อเปิด ${app.label}" else "แตะเพื่อติดตั้งหรือเลือกแอป",
                        color = Color(0xFFE2E8F0),
                        fontSize = if (isCompact) 11.5.sp else 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            PressableScale(onClick = onSwap, shape = CircleShape) {
                Box(
                    modifier = Modifier
                        .background(Color(0x33FFFFFF))
                        .border(1.dp, Color(0x55FFFFFF), CircleShape)
                        .padding(horizontal = if (isCompact) 12.dp else 16.dp, vertical = if (isCompact) 7.dp else 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "เปลี่ยนแอป",
                        color = Color.White,
                        fontSize = if (isCompact) 12.sp else 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ============================================================================
// AUDIO & EQ CONSOLE CARD (Isolated Volume Read + Relative Safe Drag Slider)
// ============================================================================

@Composable
private fun AudioConsoleCard(
    volumeProvider: () -> VolumeUiState,
    tone: ToneEqualizerController,
    isCompact: Boolean,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onToggleMute: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onOpen13BandEq: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vol = volumeProvider()
    val btnSize = if (isCompact) 34.dp else 38.dp

    CockpitGlassCard(modifier = modifier, cornerRadius = 20.dp) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (isCompact) 12.dp else 16.dp,
                vertical = if (isCompact) 10.dp else 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp)
        ) {
            // Volume Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PressableScale(onClick = onToggleMute, shape = CircleShape) {
                    Box(
                        modifier = Modifier
                            .size(btnSize)
                            .background(if (vol.isMuted) Color(0x38EF4444) else Color(0x22FFFFFF))
                            .border(1.dp, if (vol.isMuted) CockpitColors.RedAlert else Color(0x33FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (vol.isMuted || vol.volumePercent == 0) CarIcons.VolumeOff else CarIcons.VolumeUp,
                            contentDescription = if (vol.isMuted) "เปิดเสียง" else "ปิดเสียง",
                            tint = if (vol.isMuted) CockpitColors.RedAlert else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (vol.volumeViaMcu) {
                    Text(
                        text = vol.volumePercent?.let { "ระดับเสียงของจอ $it%" } ?: "ปรับเสียงผ่านชิปของจอ",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    CockpitVolumeSlider(
                        fraction = if (vol.isMuted) 0f else (vol.volumePercent ?: 0) / 100f,
                        onChange = onSetVolume,
                        modifier = Modifier.weight(1f).height(btnSize)
                    )
                    Text(
                        text = if (vol.isMuted) "0%" else "${vol.volumePercent ?: 0}%",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.width(38.dp),
                        textAlign = TextAlign.End
                    )
                }

                CockpitCircleTextBtn("−", "ลดเสียง", btnSize, onVolumeDown)
                CockpitCircleTextBtn("+", "เพิ่มเสียง", btnSize, onVolumeUp)
            }

            // EQ Presets Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
            ) {
                TonePreset.entries.forEach { preset ->
                    val active = tone.selectedPreset == preset
                    PressableScale(
                        onClick = { tone.apply(preset) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) Color.White else Color(0x1FFFFFFF))
                                .border(1.dp, if (active) Color.White else Color(0x28FFFFFF), CircleShape)
                                .padding(vertical = if (isCompact) 7.dp else 9.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.shortLabel,
                                color = if (active) Color(0xFF0F172A) else Color.White,
                                fontSize = if (isCompact) 11.5.sp else 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val customSelected = tone.selectedPreset == null && tone.activeLabel != null
                PressableScale(
                    onClick = onOpen13BandEq,
                    shape = CircleShape,
                    modifier = Modifier.weight(1.25f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (customSelected) Color(0x4438BDF8) else Color(0x2238BDF8))
                            .border(1.dp, if (customSelected) CockpitColors.CyanGlow else Color(0x5538BDF8), CircleShape)
                            .padding(vertical = if (isCompact) 7.dp else 9.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (customSelected) tone.activeLabel ?: "EQ 13 แบนด์" else "EQ 13 แบนด์",
                            color = Color(0xFFBAE6FD),
                            fontSize = if (isCompact) 11.5.sp else 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (tone.failed) {
                Text(
                    text = "จอนี้ไม่ให้แอปปรับโทนเสียง แตะ EQ 13 แบนด์ เพื่อเปิด EQ ของเครื่องแทน",
                    color = DashboardColors.WarningCoral,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Relative-drag volume slider in cyan Supercar style: never jumps to 100% on a stray bump tap,
 * and avoids Material3 Slider overhead.
 */
@Composable
private fun CockpitVolumeSlider(
    fraction: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val current by rememberUpdatedState(fraction.coerceIn(0f, 1f))
    val change by rememberUpdatedState(onChange)
    Box(
        modifier = modifier
            .semantics {
                contentDescription = "ระดับเสียง"
                progressBarRangeInfo = ProgressBarRangeInfo(current, 0f..1f)
                setProgress { change(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var value = current
                    val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                        ?: return@awaitEachGesture
                    horizontalDrag(slop.id) {
                        value = (value + it.positionChange().x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        it.consume()
                        change(value)
                    }
                }
            }
            .drawWithCache {
                val trackH = 6.dp.toPx()
                val thumbR = 9.dp.toPx()
                val corner = CornerRadius(trackH, trackH)
                val activeBrush = Brush.horizontalGradient(listOf(CockpitColors.BlueAccent, CockpitColors.CyanGlow))
                val trackBg = Color(0x33FFFFFF)
                onDrawBehind {
                    val cy = size.height / 2f
                    val left = thumbR
                    val trackW = (size.width - thumbR * 2f).coerceAtLeast(1f)
                    drawRoundRect(
                        color = trackBg,
                        topLeft = Offset(left, cy - trackH / 2f),
                        size = Size(trackW, trackH),
                        cornerRadius = corner
                    )
                    val activeW = trackW * current
                    if (activeW > 0f) {
                        drawRoundRect(
                            brush = activeBrush,
                            topLeft = Offset(left, cy - trackH / 2f),
                            size = Size(activeW, trackH),
                            cornerRadius = corner
                        )
                    }
                    val thumbX = left + activeW
                    drawCircle(color = CockpitColors.CyanGlow.copy(alpha = 0.28f), radius = thumbR + 4.dp.toPx(), center = Offset(thumbX, cy))
                    drawCircle(color = Color.White, radius = thumbR, center = Offset(thumbX, cy))
                }
            }
    )
}

@Composable
private fun CockpitCircleTextBtn(symbol: String, description: String, size: Dp, onClick: () -> Unit) {
    PressableScale(onClick = onClick, shape = CircleShape) {
        Box(
            modifier = Modifier
                .size(size)
                .background(Color(0x22FFFFFF))
                .border(1.dp, Color(0x33FFFFFF), CircleShape)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center
        ) {
            Text(symbol, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================================
// OTA UPDATE BANNER
// ============================================================================

@Composable
private fun OtaUpdateBanner(
    release: RemoteRelease,
    isPreDownloaded: Boolean,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0x3310B981))
            .border(1.dp, Color(0x6634D399), shape)
            .clickable(onClick = onInstall)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(CarIcons.Download, null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(16.dp))
            Text(
                text = if (isPreDownloaded) {
                    "อัปเดต v${release.versionName} พร้อมแล้ว — แตะติดตั้ง"
                } else {
                    "มีอัปเดต v${release.versionName} — แตะดู"
                },
                color = Color(0xFFD1FAE5),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0x28FFFFFF))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(CarIcons.Close, contentDescription = "ปิดแจ้งเตือน", tint = Color.White, modifier = Modifier.size(13.dp))
        }
    }
}

// ============================================================================
// 4x2 REAL FAVORITE APPS GLASS CARD
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteAppsGlassCard(
    favoriteSlots: List<String?>,
    appsByPkg: Map<String, InstalledApp>,
    appRepository: AppRepository,
    isCompact: Boolean,
    onClickSlot: (slotIndex: Int, app: InstalledApp?) -> Unit,
    onLongClickSlot: (slotIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val iconSize = if (isCompact) 50.dp else 64.dp
    val iconRadius = if (isCompact) 14.dp else 16.dp
    val iconShape = remember(iconRadius) { RoundedCornerShape(iconRadius) }

    CockpitGlassCard(modifier = modifier, cornerRadius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompact) 10.dp else 16.dp, vertical = if (isCompact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            for (row in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (col in 0 until 4) {
                        val slotIndex = row * 4 + col
                        val pkg = favoriteSlots.getOrNull(slotIndex)
                        val app = pkg?.let { appsByPkg[it] }
                        PressableScale(
                            onClick = { onClickSlot(slotIndex, app) },
                            onLongClick = { onLongClickSlot(slotIndex) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp, Alignment.CenterVertically)
                            ) {
                                if (app != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(iconSize)
                                            .clip(iconShape)
                                            .border(1.dp, Color(0x44FFFFFF), iconShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AppIconView(app.componentKey, appRepository, iconSize, iconShape)
                                    }
                                    Text(
                                        text = app.label,
                                        color = CockpitColors.TextPrimary,
                                        fontSize = if (isCompact) 11.5.sp else 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(iconSize)
                                            .clip(iconShape)
                                            .background(Color(0x1EFFFFFF))
                                            .border(1.dp, Color(0x33FFFFFF), iconShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(CarIcons.Plus, contentDescription = "เพิ่มแอปโปรด", tint = CockpitColors.TextSecondary, modifier = Modifier.size(22.dp))
                                    }
                                    Text(
                                        text = "เพิ่มแอป",
                                        color = CockpitColors.TextSecondary,
                                        fontSize = if (isCompact) 11.5.sp else 13.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCULPTED TITANIUM BOTTOM DOCK (7 Real Items, Responsive Inset)
// ============================================================================

@Composable
private fun CockpitBottomDock(
    items: List<DockItem>,
    isCompact: Boolean
) {
    val dockHeight = if (isCompact) 54.dp else 64.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(dockHeight)
            .drawWithCache {
                val inset = minOf(120.dp.toPx(), size.width * 0.08f)
                val slope = minOf(40.dp.toPx(), size.width * 0.035f)
                val path = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(inset, size.height)
                    lineTo(inset + slope, 0f)
                    lineTo(size.width - inset - slope, 0f)
                    lineTo(size.width - inset, size.height)
                    lineTo(size.width, size.height)
                    close()
                }
                val borderStroke = Stroke(width = 1.2.dp.toPx())
                onDrawBehind {
                    drawPath(path = path, brush = CockpitColors.DockFillBrush)
                    drawPath(path = path, brush = CockpitColors.DockBorderBrush, style = borderStroke)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isCompact) 36.dp else 148.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val tint = when {
                    item.active -> CockpitColors.CyanGlow
                    item.enabled -> Color(0xFFE2E8F0)
                    else -> Color(0x66CBD5E1)
                }
                PressableScale(
                    onClick = item.onClick,
                    onLongClick = item.onLongClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(if (isCompact) 19.dp else 21.dp)
                        )
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = if (isCompact) 10.5.sp else 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
