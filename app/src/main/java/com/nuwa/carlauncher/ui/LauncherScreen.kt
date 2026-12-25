package com.nuwa.carlauncher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuwa.carlauncher.BuildConfig
import com.nuwa.carlauncher.data.AppRepository
import com.nuwa.carlauncher.data.FavoriteSlotsCodec
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.LauncherThemeMode
import com.nuwa.carlauncher.data.NetworkState
import com.nuwa.carlauncher.data.WeatherDisplay
import com.nuwa.carlauncher.media.MediaUiState

@Immutable
data class LauncherUiState(
    val clockText: String = "00:00",
    val dateText: String = "",
    val networkState: NetworkState = NetworkState.OFFLINE,
    val speedText: String = "— กม./ชม.",
    val hasLocationPermission: Boolean = false,
    val weather: WeatherDisplay? = null,
    val media: MediaUiState = MediaUiState(),
    val favoriteSlots: List<String?> = List(FavoriteSlotsCodec.SLOT_COUNT) { null },
    val installedApps: List<InstalledApp> = emptyList(),
    val autoPlayMusic: Boolean = false,
    val themeMode: LauncherThemeMode = LauncherThemeMode.AUTO,
    val isNightActive: Boolean = false,
    val navPackage: String? = null,
    val isDefaultHome: Boolean = false
)

@Immutable
private data class LayoutMetrics(
    val outerPadH: Dp,
    val outerPadV: Dp,
    val colGap: Dp,
    val clockSp: TextUnit,
    val dateSp: TextUnit,
    val speedSp: TextUnit,
    val sectionTitleSp: TextUnit,
    val chipTextSp: TextUnit,
    val chipPadH: Dp,
    val chipPadV: Dp,
    val cardRadius: Dp,
    val cardPad: Dp,
    val artSize: Dp,
    val trackTitleSp: TextUnit,
    val trackArtistSp: TextUnit,
    val mediaBtnSize: Dp,
    val mediaIconSize: Dp,
    val ctaHeight: Dp,
    val ctaSp: TextUnit,
    val favIconSize: Dp,
    val favIconRadius: Dp,
    val favLabelSp: TextUnit,
    val favRowGap: Dp
)

@Composable
fun LauncherScreen(
    state: LauncherUiState,
    appRepository: AppRepository,
    showDrawer: Boolean,
    onSetShowDrawer: (Boolean) -> Unit,
    onLaunchApp: (String) -> Unit,
    onLaunchNavigation: () -> Unit,
    onToggleAutoPlay: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenMediaApp: () -> Unit,
    onSetFavoriteSlot: (slotIndex: Int, packageName: String?) -> Unit,
    onMoveFavoriteToFront: (slotIndex: Int) -> Unit,
    onTogglePinFavorite: (packageName: String) -> Unit,
    onSetNavigationApp: (packageName: String) -> Unit
) {
    // Dialog states managed cleanly in UI
    var quickActionSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pickingForSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pickingNavApp by remember { mutableStateOf(false) }
    var showPermissionsSheet by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    val appsByPkg = remember(state.installedApps) {
        state.installedApps.associateBy { it.packageName }
    }

    DashboardBackground(
        isNightActive = state.isNightActive,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            val isVeryCompact = maxHeight < 460.dp || maxWidth < 760.dp
            val isCompact = !isVeryCompact && (maxHeight < 640.dp || maxWidth < 1060.dp)

            val m = remember(isVeryCompact, isCompact) {
                when {
                    isVeryCompact -> LayoutMetrics(
                        outerPadH = 16.dp,
                        outerPadV = 10.dp,
                        colGap = 16.dp,
                        clockSp = 50.sp,
                        dateSp = 12.sp,
                        speedSp = 12.sp,
                        sectionTitleSp = 16.sp,
                        chipTextSp = 11.sp,
                        chipPadH = 12.dp,
                        chipPadV = 6.dp,
                        cardRadius = 18.dp,
                        cardPad = 12.dp,
                        artSize = 40.dp,
                        trackTitleSp = 13.sp,
                        trackArtistSp = 11.sp,
                        mediaBtnSize = 36.dp,
                        mediaIconSize = 18.dp,
                        ctaHeight = 40.dp,
                        ctaSp = 13.sp,
                        favIconSize = 46.dp,
                        favIconRadius = 13.dp,
                        favLabelSp = 11.sp,
                        favRowGap = 12.dp
                    )

                    isCompact -> LayoutMetrics(
                        outerPadH = 24.dp,
                        outerPadV = 18.dp,
                        colGap = 24.dp,
                        clockSp = 70.sp,
                        dateSp = 15.sp,
                        speedSp = 14.sp,
                        sectionTitleSp = 19.sp,
                        chipTextSp = 13.sp,
                        chipPadH = 15.dp,
                        chipPadV = 8.dp,
                        cardRadius = 22.dp,
                        cardPad = 16.dp,
                        artSize = 52.dp,
                        trackTitleSp = 16.sp,
                        trackArtistSp = 13.sp,
                        mediaBtnSize = 46.dp,
                        mediaIconSize = 22.dp,
                        ctaHeight = 50.dp,
                        ctaSp = 15.sp,
                        favIconSize = 62.dp,
                        favIconRadius = 16.dp,
                        favLabelSp = 13.sp,
                        favRowGap = 18.dp
                    )

                    else -> LayoutMetrics(
                        outerPadH = 34.dp,
                        outerPadV = 26.dp,
                        colGap = 34.dp,
                        clockSp = 94.sp,
                        dateSp = 18.sp,
                        speedSp = 17.sp,
                        sectionTitleSp = 23.sp,
                        chipTextSp = 14.sp,
                        chipPadH = 18.dp,
                        chipPadV = 9.dp,
                        cardRadius = 26.dp,
                        cardPad = 20.dp,
                        artSize = 62.dp,
                        trackTitleSp = 19.sp,
                        trackArtistSp = 14.sp,
                        mediaBtnSize = 56.dp,
                        mediaIconSize = 26.dp,
                        ctaHeight = 60.dp,
                        ctaSp = 18.sp,
                        favIconSize = 76.dp,
                        favIconRadius = 20.dp,
                        favLabelSp = 14.sp,
                        favRowGap = 26.dp
                    )
                }
            }

            // Main 2-column landscape dashboard
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = m.outerPadH, vertical = m.outerPadV),
                horizontalArrangement = Arrangement.spacedBy(m.colGap)
            ) {
                // LEFT COLUMN (~41%): Clock, Date/Net, Speed/Weather, Music Widget, Navigation CTA
                Column(
                    modifier = Modifier
                        .weight(0.41f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        // Bold tabular clock with subtle vertical white gradient (100% -> 65%)
                        val clockBrush = remember {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White,
                                    Color.White.copy(alpha = 0.65f)
                                )
                            )
                        }
                        Text(
                            text = state.clockText,
                            style = TextStyle(
                                brush = clockBrush,
                                fontSize = m.clockSp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                letterSpacing = (-2).sp,
                                lineHeight = m.clockSp * 1.02f
                            ),
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(if (isVeryCompact) 2.dp else 6.dp))

                        Text(
                            text = "${state.dateText} · ${state.networkState.labelThai}",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = m.dateSp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(if (isVeryCompact) 2.dp else 4.dp))

                        // Speed & Weather line (100% real data; tap to request location permission if not granted)
                        val weatherStr = state.weather?.format()
                        val speedWeatherText = when {
                            !state.hasLocationPermission -> "— กม./ชม.  ·  แตะเปิดพิกัด"
                            weatherStr != null -> "${state.speedText}   $weatherStr"
                            else -> state.speedText
                        }
                        Text(
                            text = speedWeatherText,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = m.speedSp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (!state.hasLocationPermission) {
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onRequestLocationPermission() }
                                    .padding(vertical = 2.dp)
                            } else {
                                Modifier
                            }
                        )
                    }

                    // Frosted Glass Music Widget Card
                    MusicWidgetCard(
                        media = state.media,
                        isNightActive = state.isNightActive,
                        m = m,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onPrev = onMediaPrev,
                        onPlayPause = onMediaPlayPause,
                        onNext = onMediaNext,
                        onOpenMediaApp = onOpenMediaApp
                    )

                    // White Pill CTA: เปิดแผนที่นำทาง
                    SquishClickable(
                        onClick = onLaunchNavigation,
                        onLongClick = { pickingNavApp = true },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(m.ctaHeight)
                            .background(
                                color = if (state.isNightActive) Color(0xFFE6EBF3) else Color.White,
                                shape = CircleShape
                            )
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "เปิดแผนที่นำทาง",
                                color = Color(0xFF14171F),
                                fontSize = m.ctaSp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // RIGHT COLUMN (~59%): Header, Chips, 4x2 Frosted Glass Favorites Container
                Column(
                    modifier = Modifier
                        .weight(0.59f)
                        .fillMaxHeight()
                ) {
                    // Header row: แอปโปรด + ดูทั้งหมด
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "แอปโปรด",
                            color = Color.White,
                            fontSize = m.sectionTitleSp,
                            fontWeight = FontWeight.SemiBold
                        )

                        SquishClickable(
                            onClick = { onSetShowDrawer(true) },
                            shape = CircleShape
                        ) {
                            GlassSurface(
                                isNightActive = state.isNightActive,
                                cornerRadius = 50.dp
                            ) {
                                Text(
                                    text = "ดูทั้งหมด",
                                    color = Color.White,
                                    fontSize = m.chipTextSp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(
                                        horizontal = m.chipPadH,
                                        vertical = m.chipPadV
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isVeryCompact) 6.dp else 10.dp))

                    // Chips row: เพลงอัตโนมัติ + หน้าหลักเริ่มต้น
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SquishClickable(
                            onClick = onToggleAutoPlay,
                            shape = CircleShape
                        ) {
                            val activeBg = if (state.autoPlayMusic) {
                                Color.White.copy(alpha = if (state.isNightActive) 0.22f else 0.32f)
                            } else {
                                Color.White.copy(alpha = if (state.isNightActive) 0.09f else 0.16f)
                            }
                            Box(
                                modifier = Modifier
                                    .background(activeBg, CircleShape)
                                    .border(
                                        1.dp,
                                        Color.White.copy(alpha = if (state.autoPlayMusic) 0.55f else 0.24f),
                                        CircleShape
                                    )
                                    .padding(horizontal = m.chipPadH, vertical = m.chipPadV)
                            ) {
                                Text(
                                    text = if (state.autoPlayMusic) "เพลงอัตโนมัติ: เปิด" else "เพลงอัตโนมัติ: ปิด",
                                    color = Color.White,
                                    fontSize = m.chipTextSp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }

                        SquishClickable(
                            onClick = onOpenHomeSettings,
                            shape = CircleShape
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        Color.White.copy(alpha = if (state.isNightActive) 0.09f else 0.16f),
                                        CircleShape
                                    )
                                    .border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.24f),
                                        CircleShape
                                    )
                                    .padding(horizontal = m.chipPadH, vertical = m.chipPadV)
                            ) {
                                Text(
                                    text = "หน้าหลักเริ่มต้น",
                                    color = Color.White,
                                    fontSize = m.chipTextSp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isVeryCompact) 8.dp else 14.dp))

                    // Large Frosted Glass Favorites Container (4 cols x 2 rows = 8 slots)
                    GlassSurface(
                        isNightActive = state.isNightActive,
                        cornerRadius = m.cardRadius + 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = m.cardPad, vertical = m.cardPad),
                            verticalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (rowIndex in 0..1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    for (colIndex in 0..3) {
                                        val slotIdx = rowIndex * 4 + colIndex
                                        val pkg = state.favoriteSlots.getOrNull(slotIdx)
                                        val app = pkg?.let { appsByPkg[it] }
                                        FavoriteSlotTile(
                                            app = app,
                                            appRepository = appRepository,
                                            isNightActive = state.isNightActive,
                                            iconSize = m.favIconSize,
                                            iconRadius = m.favIconRadius,
                                            labelSp = m.favLabelSp,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                if (app != null) {
                                                    onLaunchApp(app.packageName)
                                                } else {
                                                    pickingForSlotIndex = slotIdx
                                                }
                                            },
                                            onLongClick = {
                                                if (app != null) {
                                                    quickActionSlotIndex = slotIdx
                                                } else {
                                                    pickingForSlotIndex = slotIdx
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // FULL APP DRAWER OVERLAY ("ดูทั้งหมด")
            AnimatedVisibility(
                visible = showDrawer,
                enter = fadeIn(animationSpec = tween(120)),
                exit = fadeOut(animationSpec = tween(120)),
                modifier = Modifier.fillMaxSize()
            ) {
                AppDrawerOverlay(
                    state = state,
                    appRepository = appRepository,
                    isCompact = isVeryCompact || isCompact,
                    onClose = { onSetShowDrawer(false) },
                    onLaunchApp = { pkg ->
                        onSetShowDrawer(false)
                        onLaunchApp(pkg)
                    },
                    onTogglePinFavorite = onTogglePinFavorite,
                    onCycleThemeMode = onCycleThemeMode,
                    onOpenPermissions = { showPermissionsSheet = true },
                    onOpenUpdate = { showUpdateDialog = true }
                )
            }

            // FAVORITE SLOT QUICK ACTION SHEET (ย้ายมาหน้าสุด / เปลี่ยนแอป / นำออก)
            quickActionSlotIndex?.let { slotIdx ->
                val pkg = state.favoriteSlots.getOrNull(slotIdx)
                val app = pkg?.let { appsByPkg[it] }
                FavoriteQuickActionDialog(
                    slotIndex = slotIdx,
                    appLabel = app?.label ?: "ช่องว่าง",
                    onDismiss = { quickActionSlotIndex = null },
                    onMoveToFront = {
                        onMoveFavoriteToFront(slotIdx)
                        quickActionSlotIndex = null
                    },
                    onChangeApp = {
                        quickActionSlotIndex = null
                        pickingForSlotIndex = slotIdx
                    },
                    onRemove = {
                        onSetFavoriteSlot(slotIdx, null)
                        quickActionSlotIndex = null
                    }
                )
            }

            // APP PICKER DIALOG (for favorite slot OR navigation button)
            if (pickingForSlotIndex != null || pickingNavApp) {
                val title = if (pickingNavApp) {
                    "เลือกแอปนำทางหลัก"
                } else {
                    "เลือกแอปสำหรับช่องโปรด #${(pickingForSlotIndex ?: 0) + 1}"
                }
                AppPickerDialog(
                    title = title,
                    apps = state.installedApps,
                    appRepository = appRepository,
                    onSelect = { pkg ->
                        if (pickingNavApp) {
                            onSetNavigationApp(pkg)
                            pickingNavApp = false
                        } else {
                            pickingForSlotIndex?.let { onSetFavoriteSlot(it, pkg) }
                            pickingForSlotIndex = null
                        }
                    },
                    onDismiss = {
                        pickingForSlotIndex = null
                        pickingNavApp = false
                    }
                )
            }

            // PERMISSIONS & SETUP STATUS SHEET
            if (showPermissionsSheet) {
                PermissionsStatusDialog(
                    hasNotificationAccess = state.media.hasPermission,
                    hasLocationPermission = state.hasLocationPermission,
                    isDefaultHome = state.isDefaultHome,
                    onOpenNotificationSettings = {
                        showPermissionsSheet = false
                        onOpenNotificationSettings()
                    },
                    onRequestLocation = {
                        showPermissionsSheet = false
                        onRequestLocationPermission()
                    },
                    onOpenHomeSettings = {
                        showPermissionsSheet = false
                        onOpenHomeSettings()
                    },
                    onOpenUpdate = {
                        showPermissionsSheet = false
                        showUpdateDialog = true
                    },
                    onDismiss = { showPermissionsSheet = false }
                )
            }

            // MANUAL IN-APP UPDATER (ตรวจอัปเดต)
            if (showUpdateDialog) {
                UpdateDialog(onDismiss = { showUpdateDialog = false })
            }
        }
    }
}

@Composable
private fun MusicWidgetCard(
    media: MediaUiState,
    isNightActive: Boolean,
    m: LayoutMetrics,
    onOpenNotificationSettings: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenMediaApp: () -> Unit
) {
    GlassSurface(
        isNightActive = isNightActive,
        cornerRadius = m.cardRadius,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (BuildConfig.HAS_MEDIA_LISTENER && !media.hasPermission) {
            // Crisp permission-needed empty state with direct button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenNotificationSettings() }
                    .padding(m.cardPad),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AlbumArtBox(
                        albumArt = null,
                        size = m.artSize
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "เปิดสิทธิ์คุมเพลง",
                            color = Color.White,
                            fontSize = m.trackTitleSp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "อนุญาตการเข้าถึงการแจ้งเตือนเพื่อแสดงชื่อเพลง",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = m.trackArtistSp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "แตะเพื่อเปิดตั้งค่าสิทธิ์",
                        color = Color.White,
                        fontSize = m.chipTextSp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(m.cardPad),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMediaApp() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AlbumArtBox(
                        albumArt = media.albumArt,
                        size = m.artSize
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        if (media.hasActiveSession && media.sourceAppName.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.16f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = media.sourceAppName,
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                        }
                        val easyMode = !BuildConfig.HAS_MEDIA_LISTENER
                        Text(
                            text = when {
                                easyMode && media.title.isNotBlank() -> media.title
                                easyMode -> if (media.isPlaying) "กำลังเล่นเพลง" else "พร้อมคุมเพลง"
                                media.hasActiveSession -> media.title
                                else -> "ยังไม่มีเพลงที่เล่น"
                            },
                            color = Color.White,
                            fontSize = m.trackTitleSp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when {
                            easyMode -> "แตะเพื่อเปิดแอปเพลง"
                            media.hasActiveSession && media.artist.isNotBlank() -> media.artist
                            media.hasActiveSession -> if (media.isPlaying) "กำลังเล่น" else "หยุดชั่วคราว"
                            else -> "เปิดแอปเพลงแล้วกดเล่นได้เลย"
                        }
                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = m.trackArtistSp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 3 circular translucent glass controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MediaCircleButton(
                        icon = CarIcons.SkipPrevious,
                        contentDescription = "เพลงก่อนหน้า",
                        size = m.mediaBtnSize,
                        iconSize = m.mediaIconSize,
                        onClick = onPrev
                    )
                    MediaCircleButton(
                        icon = if (media.isPlaying) CarIcons.Pause else CarIcons.Play,
                        contentDescription = if (media.isPlaying) "หยุดชั่วคราว" else "เล่น",
                        size = m.mediaBtnSize,
                        iconSize = m.mediaIconSize,
                        highlighted = true,
                        onClick = onPlayPause
                    )
                    MediaCircleButton(
                        icon = CarIcons.SkipNext,
                        contentDescription = "เพลงถัดไป",
                        size = m.mediaBtnSize,
                        iconSize = m.mediaIconSize,
                        onClick = onNext
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumArtBox(
    albumArt: ImageBitmap?,
    size: Dp
) {
    val shape = RoundedCornerShape(14.dp)
    if (albumArt != null) {
        Image(
            bitmap = albumArt,
            contentDescription = "ปกอัลบั้ม",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape)
                .border(1.dp, Color.White.copy(alpha = 0.3f), shape)
        )
    } else {
        val artBrush = remember {
            Brush.linearGradient(
                colors = listOf(Color(0xFFF39C6B), Color(0xFFD9647A))
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(artBrush)
                .border(1.dp, Color.White.copy(alpha = 0.25f), shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CarIcons.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(size * 0.45f)
            )
        }
    }
}

@Composable
private fun MediaCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    SquishClickable(
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier
            .size(size)
            .background(
                Color.White.copy(alpha = if (highlighted) 0.28f else 0.18f),
                CircleShape
            )
            .border(
                1.dp,
                Color.White.copy(alpha = if (highlighted) 0.50f else 0.32f),
                CircleShape
            )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun FavoriteSlotTile(
    app: InstalledApp?,
    appRepository: AppRepository,
    isNightActive: Boolean,
    iconSize: Dp,
    iconRadius: Dp,
    labelSp: TextUnit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    SquishClickable(
        onClick = onClick,
        onLongClick = onLongClick,
        shape = RoundedCornerShape(iconRadius + 4.dp),
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val shape = RoundedCornerShape(iconRadius)
            if (app != null) {
                AppIconView(
                    packageName = app.packageName,
                    appRepository = appRepository,
                    size = iconSize,
                    shape = shape
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = app.label,
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = labelSp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(shape)
                        .background(Color.White.copy(alpha = if (isNightActive) 0.08f else 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), shape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CarIcons.Plus,
                        contentDescription = "เพิ่มแอป",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(iconSize * 0.4f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "เพิ่มแอป",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = labelSp,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AppIconView(
    packageName: String,
    appRepository: AppRepository,
    size: Dp,
    shape: RoundedCornerShape
) {
    var icon by remember(packageName) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(packageName) {
        icon = appRepository.loadIcon(packageName)
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.24f), shape),
        contentAlignment = Alignment.Center
    ) {
        val bmp = icon
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.10f)
                    .clip(RoundedCornerShape(10.dp))
            )
        }
    }
}

@Composable
private fun AppDrawerOverlay(
    state: LauncherUiState,
    appRepository: AppRepository,
    isCompact: Boolean,
    onClose: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onTogglePinFavorite: (String) -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenUpdate: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val pinnedSet = remember(state.favoriteSlots) {
        state.favoriteSlots.filterNotNull().toSet()
    }
    val filteredApps = remember(state.installedApps, query) {
        val q = query.trim()
        if (q.isEmpty()) state.installedApps
        else state.installedApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE80C101A))
            .padding(horizontal = if (isCompact) 18.dp else 28.dp, vertical = if (isCompact) 14.dp else 22.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "แอปทั้งหมด (${filteredApps.size})",
                    color = Color.White,
                    fontSize = if (isCompact) 17.sp else 20.sp,
                    fontWeight = FontWeight.SemiBold
                )

                // Search bar
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "ค้นหาแอป... (กดค้างเพื่อปักหมุดแอปโปรด)",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 3-way Auto / Day / Night theme cycle chip
                DrawerPillButton(
                    text = state.themeMode.labelThai,
                    onClick = onCycleThemeMode
                )

                // Permissions status chip
                val needsSetup = (BuildConfig.HAS_MEDIA_LISTENER && !state.media.hasPermission) || !state.hasLocationPermission
                DrawerPillButton(
                    text = if (needsSetup) "สิทธิ์ (!)" else "สิทธิ์",
                    highlighted = needsSetup,
                    onClick = onOpenPermissions
                )

                // Manual update check (only runs when tapped)
                DrawerPillButton(
                    text = "ตรวจอัปเดต",
                    onClick = onOpenUpdate
                )

                // Close button
                SquishClickable(
                    onClick = onClose,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color.White.copy(alpha = 0.16f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CarIcons.Close,
                            contentDescription = "ปิด",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isCompact) 96.dp else 118.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = filteredApps,
                    key = { it.packageName }
                ) { app ->
                    val isPinned = pinnedSet.contains(app.packageName)
                    SquishClickable(
                        onClick = { onLaunchApp(app.packageName) },
                        onLongClick = { onTogglePinFavorite(app.packageName) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                            .border(
                                1.dp,
                                Color.White.copy(alpha = if (isPinned) 0.45f else 0.12f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppIconView(
                                    packageName = app.packageName,
                                    appRepository = appRepository,
                                    size = if (isCompact) 50.dp else 60.dp,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = app.label,
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = if (isCompact) 12.sp else 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (isPinned) {
                                Icon(
                                    imageVector = CarIcons.StarFilled,
                                    contentDescription = "ปักหมุดแล้ว",
                                    tint = Color(0xFFFFCA4B),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(end = 4.dp)
                                        .size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerPillButton(
    text: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    SquishClickable(
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier
            .background(
                if (highlighted) Color(0x55F57E26) else Color.White.copy(alpha = 0.14f),
                CircleShape
            )
            .border(
                1.dp,
                if (highlighted) Color(0xFFF5A352) else Color.White.copy(alpha = 0.28f),
                CircleShape
            )
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun FavoriteQuickActionDialog(
    slotIndex: Int,
    appLabel: String,
    onDismiss: () -> Unit,
    onMoveToFront: () -> Unit,
    onChangeApp: () -> Unit,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF1A1F2E))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = appLabel,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (slotIndex > 0) {
                DialogActionButton("ย้ายมาหน้าสุด", onMoveToFront)
            }
            DialogActionButton("เปลี่ยนแอป", onChangeApp)
            DialogActionButton("นำออกจากแอปโปรด", onRemove, destructive = true)
            DialogActionButton("ยกเลิก", onDismiss, subtle = true)
        }
    }
}

@Composable
private fun AppPickerDialog(
    title: String,
    apps: List<InstalledApp>,
    appRepository: AppRepository,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps
        else apps.filter { it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB000000))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF171C2A))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                DrawerPillButton("ปิด", onClick = onDismiss)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                if (query.isEmpty()) {
                    Text("ค้นหาแอป...", color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    SquishClickable(
                        onClick = { onSelect(app.packageName) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                            .padding(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AppIconView(
                                packageName = app.packageName,
                                appRepository = appRepository,
                                size = 48.dp,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = app.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsStatusDialog(
    hasNotificationAccess: Boolean,
    hasLocationPermission: Boolean,
    isDefaultHome: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onRequestLocation: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB000000))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(440.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF171C2A))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "สถานะสิทธิ์และการตั้งค่า",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (BuildConfig.HAS_MEDIA_LISTENER) {
                PermissionRow(
                    title = "การเข้าถึงการแจ้งเตือน (คุมเพลง MediaSession)",
                    granted = hasNotificationAccess,
                    actionLabel = if (hasNotificationAccess) "เปิดแล้ว" else "ตั้งค่า",
                    onClick = onOpenNotificationSettings
                )
            } else {
                PermissionRow(
                    title = "โหมดติดตั้งง่าย: ไม่ขอสิทธิ์อ่านแจ้งเตือน",
                    granted = true,
                    actionLabel = "พร้อมใช้",
                    onClick = {}
                )
            }
            PermissionRow(
                title = "พิกัด GPS (ความเร็ว กม./ชม. และสภาพอากาศ)",
                granted = hasLocationPermission,
                actionLabel = if (hasLocationPermission) "อนุญาตแล้ว" else "ขอสิทธิ์",
                onClick = onRequestLocation
            )
            PermissionRow(
                title = "ตั้งเป็นหน้าหลักเริ่มต้น (Default Launcher)",
                granted = isDefaultHome,
                actionLabel = if (isDefaultHome) "ใช้งานอยู่" else "เลือกหน้าหลัก",
                onClick = onOpenHomeSettings
            )
            DialogActionButton("ตรวจอัปเดต", onOpenUpdate)
            DialogActionButton("ปิด", onDismiss, subtle = true)
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 13.sp,
            modifier = Modifier.weight(1f).padding(end = 10.dp)
        )
        DrawerPillButton(
            text = actionLabel,
            highlighted = !granted,
            onClick = onClick
        )
    }
}

@Composable
private fun DialogActionButton(
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
    subtle: Boolean = false
) {
    val bg = when {
        destructive -> Color(0x44E5484D)
        subtle -> Color.White.copy(alpha = 0.07f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    SquishClickable(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(14.dp))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (destructive) Color(0xFFFF9B9E) else Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
