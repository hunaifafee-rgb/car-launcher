package com.nuwa.carlauncher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.nuwa.carlauncher.data.SmartShortcuts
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
    val hiddenPackages: Set<String> = emptySet(),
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
    val shortcutHeight: Dp,
    val shortcutSp: TextUnit,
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
    showWhatsNew: Boolean,
    onSetShowDrawer: (Boolean) -> Unit,
    onShowWhatsNew: () -> Unit,
    onDismissWhatsNew: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onLaunchNavigation: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSystemEq: () -> Unit,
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
    onToggleHideApp: (packageName: String) -> Unit,
    onUnhideAllApps: () -> Unit,
    onSetNavigationApp: (packageName: String) -> Unit
) {
    val appsByPkg = remember(state.installedApps) {
        state.installedApps.associateBy { it.packageName }
    }
    val youtubeApps = remember(state.installedApps) {
        SmartShortcuts.findAllVideoYoutubeApps(state.installedApps)
    }
    val bestYoutubeApp = youtubeApps.firstOrNull()
    val eqApps = remember(state.installedApps) {
        SmartShortcuts.findEqualizerApps(state.installedApps)
    }

    var actionSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pickingForSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pickingNavApp by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showYoutubeDialog by remember { mutableStateOf(false) }
    var showAudioEqDialog by remember { mutableStateOf(false) }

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
                        outerPadH = 14.dp,
                        outerPadV = 8.dp,
                        colGap = 14.dp,
                        clockSp = 44.sp,
                        dateSp = 12.sp,
                        speedSp = 12.sp,
                        sectionTitleSp = 16.sp,
                        chipTextSp = 12.sp,
                        chipPadH = 12.dp,
                        chipPadV = 6.dp,
                        cardRadius = 18.dp,
                        cardPad = 12.dp,
                        artSize = 42.dp,
                        trackTitleSp = 13.sp,
                        trackArtistSp = 11.sp,
                        mediaBtnSize = 44.dp,
                        mediaIconSize = 22.dp,
                        shortcutHeight = 36.dp,
                        shortcutSp = 12.sp,
                        ctaHeight = 42.dp,
                        ctaSp = 14.sp,
                        favIconSize = 48.dp,
                        favIconRadius = 14.dp,
                        favLabelSp = 12.sp,
                        favRowGap = 10.dp
                    )

                    isCompact -> LayoutMetrics(
                        outerPadH = 22.dp,
                        outerPadV = 14.dp,
                        colGap = 20.dp,
                        clockSp = 64.sp,
                        dateSp = 15.sp,
                        speedSp = 14.sp,
                        sectionTitleSp = 19.sp,
                        chipTextSp = 13.sp,
                        chipPadH = 14.dp,
                        chipPadV = 7.dp,
                        cardRadius = 22.dp,
                        cardPad = 15.dp,
                        artSize = 52.dp,
                        trackTitleSp = 16.sp,
                        trackArtistSp = 13.sp,
                        mediaBtnSize = 52.dp,
                        mediaIconSize = 25.dp,
                        shortcutHeight = 44.dp,
                        shortcutSp = 13.sp,
                        ctaHeight = 50.dp,
                        ctaSp = 15.sp,
                        favIconSize = 62.dp,
                        favIconRadius = 17.dp,
                        favLabelSp = 13.sp,
                        favRowGap = 14.dp
                    )

                    else -> LayoutMetrics(
                        outerPadH = 28.dp,
                        outerPadV = 20.dp,
                        colGap = 26.dp,
                        clockSp = 84.sp,
                        dateSp = 18.sp,
                        speedSp = 16.sp,
                        sectionTitleSp = 22.sp,
                        chipTextSp = 14.sp,
                        chipPadH = 16.dp,
                        chipPadV = 8.dp,
                        cardRadius = 24.dp,
                        cardPad = 18.dp,
                        artSize = 60.dp,
                        trackTitleSp = 18.sp,
                        trackArtistSp = 14.sp,
                        mediaBtnSize = 56.dp,
                        mediaIconSize = 28.dp,
                        shortcutHeight = 48.dp,
                        shortcutSp = 14.sp,
                        ctaHeight = 56.dp,
                        ctaSp = 17.sp,
                        favIconSize = 72.dp,
                        favIconRadius = 19.dp,
                        favLabelSp = 14.sp,
                        favRowGap = 18.dp
                    )
                }
            }

            // Main 2-column landscape dashboard (tightly balanced for 1280x800 & 1024x600)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = m.outerPadH, vertical = m.outerPadV),
                horizontalArrangement = Arrangement.spacedBy(m.colGap)
            ) {
                // LEFT COLUMN (~42%): Clock, Date/Net, Speed/Weather, Music Card, Quick Shortcuts, Navigation CTA
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        val clockBrush = remember {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White,
                                    Color.White.copy(alpha = 0.72f)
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
                                lineHeight = m.clockSp * 1.0f
                            ),
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(if (isVeryCompact) 2.dp else 4.dp))

                        Text(
                            text = "${state.dateText} · ${state.networkState.labelThai}",
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = m.dateSp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(if (isVeryCompact) 2.dp else 4.dp))

                        val weatherStr = state.weather?.format()
                        val speedWeatherText = when {
                            !state.hasLocationPermission -> "— กม./ชม.  ·  แตะเปิดพิกัด"
                            weatherStr != null -> "${state.speedText}   $weatherStr"
                            else -> state.speedText
                        }
                        Text(
                            text = speedWeatherText,
                            color = Color.White.copy(alpha = 0.88f),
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

                    // Bottom cluster: Music Card + Quick Shortcuts + Navigation CTA (no awkward voids)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (isVeryCompact) 8.dp else 11.dp)
                    ) {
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

                        // Quick Smart Shortcuts: YouTube (Ad-free) + Audio / EQ
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickShortcutPill(
                                label = bestYoutubeApp?.label ?: "YouTube ไม่มีโฆษณา",
                                icon = CarIcons.Play,
                                accentTint = Color(0xFFFF9A5A),
                                isNightActive = state.isNightActive,
                                height = m.shortcutHeight,
                                fontSize = m.shortcutSp,
                                onClick = {
                                    if (bestYoutubeApp != null) {
                                        onLaunchApp(bestYoutubeApp.packageName)
                                    } else {
                                        showYoutubeDialog = true
                                    }
                                },
                                onLongClick = { showYoutubeDialog = true },
                                modifier = Modifier.weight(1f)
                            )

                            QuickShortcutPill(
                                label = "ปรับเสียง / EQ",
                                icon = CarIcons.Equalizer,
                                accentTint = Color(0xFFFFCA7A),
                                isNightActive = state.isNightActive,
                                height = m.shortcutHeight,
                                fontSize = m.shortcutSp,
                                onClick = { showAudioEqDialog = true },
                                onLongClick = { showAudioEqDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Harmonized Sunset Glass Navigation CTA with crisp arrow icon
                        val navBg = if (state.isNightActive) {
                            Color(0xE8DDE5F2)
                        } else {
                            Color(0xF2FFF2E6)
                        }
                        val navBorder = if (state.isNightActive) {
                            Color.White.copy(alpha = 0.45f)
                        } else {
                            Color(0x99FFB87A)
                        }
                        SquishClickable(
                            onClick = onLaunchNavigation,
                            onLongClick = { pickingNavApp = true },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(m.ctaHeight)
                                .background(color = navBg, shape = CircleShape)
                                .border(1.dp, navBorder, CircleShape)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = CarIcons.Navigation,
                                    contentDescription = null,
                                    tint = Color(0xFFD95B16),
                                    modifier = Modifier.size(if (isVeryCompact) 18.dp else 21.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "เปิดแผนที่นำทาง",
                                    color = Color(0xFF1A1622),
                                    fontSize = m.ctaSp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // RIGHT COLUMN (~58%): Header, High-contrast Pills, Tight 4x2 Favorites Container
                Column(
                    modifier = Modifier
                        .weight(0.58f)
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
                            Box(
                                modifier = Modifier
                                    .background(
                                        Color.White.copy(alpha = if (state.isNightActive) 0.16f else 0.24f),
                                        CircleShape
                                    )
                                    .border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.42f),
                                        CircleShape
                                    )
                                    .padding(horizontal = m.chipPadH, vertical = m.chipPadV)
                            ) {
                                Text(
                                    text = "ดูทั้งหมด",
                                    color = Color.White,
                                    fontSize = m.chipTextSp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isVeryCompact) 6.dp else 8.dp))

                    // Chips row: เพลงอัตโนมัติ + หน้าหลักเริ่มต้น (upgraded contrast & spacing)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SquishClickable(
                            onClick = onToggleAutoPlay,
                            shape = CircleShape
                        ) {
                            val activeBg = if (state.autoPlayMusic) {
                                Color(0x55F58A38)
                            } else {
                                Color.White.copy(alpha = if (state.isNightActive) 0.13f else 0.21f)
                            }
                            Box(
                                modifier = Modifier
                                    .background(activeBg, CircleShape)
                                    .border(
                                        1.dp,
                                        if (state.autoPlayMusic) Color(0xFFF5B26B) else Color.White.copy(alpha = 0.34f),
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
                                        Color.White.copy(alpha = if (state.isNightActive) 0.13f else 0.21f),
                                        CircleShape
                                    )
                                    .border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.34f),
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

                    Spacer(modifier = Modifier.height(if (isVeryCompact) 8.dp else 12.dp))

                    // Balanced Frosted Glass Favorites Container (4 cols x 2 rows = 8 slots)
                    val favFill = remember(state.isNightActive) {
                        if (state.isNightActive) {
                            Brush.verticalGradient(
                                listOf(Color(0x28FFFFFF), Color(0x14FFFFFF))
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(Color(0x38201430), Color(0x281B122B))
                            )
                        }
                    }
                    val favShape = RoundedCornerShape(m.cardRadius + 2.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(favShape)
                            .background(favFill)
                            .border(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.42f),
                                        Color.White.copy(alpha = 0.16f)
                                    )
                                ),
                                favShape
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = m.cardPad, vertical = m.cardPad),
                            verticalArrangement = Arrangement.spacedBy(m.favRowGap, Alignment.CenterVertically)
                        ) {
                            for (rowIndex in 0..1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(if (isVeryCompact) 6.dp else 10.dp),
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
                                                    actionSlotIndex = slotIdx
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

            // Full-screen App Drawer overlay (95% opaque solid backdrop — zero Home bleed-through!)
            AnimatedVisibility(
                visible = showDrawer,
                enter = fadeIn(animationSpec = tween(150)),
                exit = fadeOut(animationSpec = tween(130))
            ) {
                AppDrawerOverlay(
                    state = state,
                    appRepository = appRepository,
                    isCompact = isCompact || isVeryCompact,
                    onClose = { onSetShowDrawer(false) },
                    onLaunchApp = { pkg ->
                        onSetShowDrawer(false)
                        onLaunchApp(pkg)
                    },
                    onTogglePinFavorite = onTogglePinFavorite,
                    onToggleHideApp = onToggleHideApp,
                    onUnhideAllApps = onUnhideAllApps,
                    onCycleThemeMode = onCycleThemeMode,
                    onOpenPermissions = { showPermissionsDialog = true },
                    onOpenUpdate = { showUpdateDialog = true },
                    onOpenWhatsNew = onShowWhatsNew
                )
            }

            // Long-press quick actions on a favorite slot
            val activeSlot = actionSlotIndex
            if (activeSlot != null) {
                val pkg = state.favoriteSlots.getOrNull(activeSlot)
                val app = pkg?.let { appsByPkg[it] }
                FavoriteQuickActionDialog(
                    slotNumber = activeSlot + 1,
                    appLabel = app?.label ?: "ช่องว่าง",
                    canMoveToFront = activeSlot > 0 && app != null,
                    onReplace = {
                        actionSlotIndex = null
                        pickingForSlotIndex = activeSlot
                    },
                    onMoveToFront = {
                        onMoveFavoriteToFront(activeSlot)
                        actionSlotIndex = null
                    },
                    onClear = {
                        onSetFavoriteSlot(activeSlot, null)
                        actionSlotIndex = null
                    },
                    onDismiss = { actionSlotIndex = null }
                )
            }

            // App picker dialog for replacing a favorite slot or picking navigation app
            val pickSlot = pickingForSlotIndex
            if (pickSlot != null || pickingNavApp) {
                AppPickerDialog(
                    title = if (pickingNavApp) "เลือกแอปนำทาง" else "เลือกแอปสำหรับช่อง #${pickSlot!! + 1}",
                    apps = state.installedApps,
                    appRepository = appRepository,
                    onSelect = { app ->
                        if (pickingNavApp) {
                            onSetNavigationApp(app.packageName)
                            pickingNavApp = false
                        } else if (pickSlot != null) {
                            onSetFavoriteSlot(pickSlot, app.packageName)
                            pickingForSlotIndex = null
                        }
                    },
                    onDismiss = {
                        pickingForSlotIndex = null
                        pickingNavApp = false
                    }
                )
            }

            // Permissions status dialog
            if (showPermissionsDialog) {
                PermissionsStatusDialog(
                    hasLocation = state.hasLocationPermission,
                    hasMedia = state.media.hasPermission,
                    isDefaultHome = state.isDefaultHome,
                    onRequestLocation = {
                        showPermissionsDialog = false
                        onRequestLocationPermission()
                    },
                    onOpenMediaSettings = {
                        showPermissionsDialog = false
                        onOpenNotificationSettings()
                    },
                    onOpenHomeSettings = {
                        showPermissionsDialog = false
                        onOpenHomeSettings()
                    },
                    onOpenUpdate = {
                        showPermissionsDialog = false
                        showUpdateDialog = true
                    },
                    onDismiss = { showPermissionsDialog = false }
                )
            }

            // Manual in-app update dialog
            if (showUpdateDialog) {
                UpdateDialog(onDismiss = { showUpdateDialog = false })
            }

            // Smart Ad-free YouTube dialog
            if (showYoutubeDialog) {
                YoutubeShortcutDialog(
                    installedVideoApps = youtubeApps,
                    bestApp = bestYoutubeApp,
                    appRepository = appRepository,
                    onLaunchApp = onLaunchApp,
                    onOpenUrl = onOpenUrl,
                    onDismiss = { showYoutubeDialog = false }
                )
            }

            // Smart Audio / EQ dialog
            if (showAudioEqDialog) {
                AudioEqDialog(
                    eqApps = eqApps,
                    appRepository = appRepository,
                    onLaunchApp = onLaunchApp,
                    onOpenSystemEq = onOpenSystemEq,
                    onOpenUrl = onOpenUrl,
                    onDismiss = { showAudioEqDialog = false }
                )
            }

            // What's New dialog (auto-shown once per versionCode, reopenable anytime)
            if (showWhatsNew) {
                WhatsNewDialog(onDismiss = onDismissWhatsNew)
            }
        }
    }
}

@Composable
private fun QuickShortcutPill(
    label: String,
    icon: ImageVector,
    accentTint: Color,
    isNightActive: Boolean,
    height: Dp,
    fontSize: TextUnit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isNightActive) Color(0x28FFFFFF) else Color(0x401D1330)
    val borderColor = if (isNightActive) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.34f)
    SquishClickable(
        onClick = onClick,
        onLongClick = onLongClick,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(height)
            .background(bgColor, RoundedCornerShape(16.dp))
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
    val cardShape = RoundedCornerShape(m.cardRadius)
    val cardFill = remember(isNightActive) {
        if (isNightActive) {
            Brush.verticalGradient(listOf(Color(0x2CFFFFFF), Color(0x16FFFFFF)))
        } else {
            Brush.verticalGradient(listOf(Color(0x46221536), Color(0x341B122C)))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardFill)
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.44f), Color.White.copy(alpha = 0.18f))
                ),
                cardShape
            )
    ) {
        if (BuildConfig.HAS_MEDIA_LISTENER && !media.hasPermission) {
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
                            color = Color.White.copy(alpha = 0.82f),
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
                        .border(1.dp, Color.White.copy(alpha = 0.40f), CircleShape)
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
            val display = remember(media) { SmartShortcuts.resolveMusicDisplayTexts(media) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(m.cardPad),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMediaApp() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AlbumArtBox(
                        albumArt = media.albumArt,
                        size = m.artSize
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        if (display.badge != null) {
                            Box(
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.20f), CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = display.badge,
                                    color = Color.White.copy(alpha = 0.96f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = display.title,
                            color = Color.White,
                            fontSize = m.trackTitleSp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = display.subtitle,
                            color = Color.White.copy(alpha = 0.80f),
                            fontSize = m.trackArtistSp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Enlarged circular touch controls (52-56dp) for safe driving taps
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
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFF0985B), Color(0xFF7B3E78))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (albumArt != null) {
            Image(
                bitmap = albumArt,
                contentDescription = "ปกอัลบั้ม",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = CarIcons.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.50f)
            )
        }
    }
}

@Composable
private fun MediaCircleButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = if (highlighted) {
        Color.White.copy(alpha = 0.32f)
    } else {
        Color.White.copy(alpha = 0.20f)
    }
    val borderColor = if (highlighted) {
        Color.White.copy(alpha = 0.62f)
    } else {
        Color.White.copy(alpha = 0.36f)
    }
    SquishClickable(
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier
            .size(size)
            .background(bgColor, CircleShape)
            .border(1.dp, borderColor, CircleShape)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
    val tileShape = RoundedCornerShape(iconRadius)
    SquishClickable(
        onClick = onClick,
        onLongClick = onLongClick,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.padding(horizontal = 2.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (app != null) {
                // Uniform soft rounded tile framing so heterogeneous Android app icons look cohesive
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(tileShape)
                        .background(
                            Color.White.copy(alpha = if (isNightActive) 0.14f else 0.20f),
                            tileShape
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.30f), tileShape)
                        .padding(5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppIconView(
                        packageName = app.packageName,
                        appRepository = appRepository,
                        size = iconSize - 10.dp,
                        shape = RoundedCornerShape((iconRadius - 4.dp).coerceAtLeast(8.dp))
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(tileShape)
                        .background(Color.White.copy(alpha = if (isNightActive) 0.08f else 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.26f), tileShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CarIcons.Plus,
                        contentDescription = "เพิ่มแอปโปรด",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(iconSize * 0.42f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = app?.label ?: "เพิ่มแอป",
                color = if (app != null) Color.White else Color.White.copy(alpha = 0.68f),
                fontSize = labelSp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun AppIconView(
    packageName: String,
    appRepository: AppRepository,
    size: Dp,
    shape: RoundedCornerShape
) {
    var iconBitmap by remember(packageName) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(packageName) {
        iconBitmap = appRepository.loadIcon(packageName)
    }

    val bmp = iconBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.18f))
        )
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
    onToggleHideApp: (String) -> Unit,
    onUnhideAllApps: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenUpdate: () -> Unit,
    onOpenWhatsNew: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showHiddenOnly by remember { mutableStateOf(false) }
    var actionApp by remember { mutableStateOf<InstalledApp?>(null) }

    val pinnedSet = remember(state.favoriteSlots) {
        state.favoriteSlots.filterNotNull().toSet()
    }
    val installedHiddenCount = remember(state.installedApps, state.hiddenPackages) {
        SmartShortcuts.countInstalledHidden(state.installedApps, state.hiddenPackages)
    }
    LaunchedEffect(installedHiddenCount) {
        if (installedHiddenCount == 0 && showHiddenOnly) {
            showHiddenOnly = false
        }
    }

    val filteredApps = remember(state.installedApps, state.hiddenPackages, showHiddenOnly, query) {
        SmartShortcuts.filterDrawerApps(
            apps = state.installedApps,
            hiddenPackages = state.hiddenPackages,
            showHiddenOnly = showHiddenOnly,
            query = query
        )
    }

    // 95-96% opaque Sunset-tinted / Night solid backdrop: ZERO Home screen bleed-through, ZERO blur!
    val drawerBackdrop = if (state.isNightActive) Color(0xF7090C14) else Color(0xF5151226)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(drawerBackdrop)
            .padding(
                horizontal = if (isCompact) 18.dp else 26.dp,
                vertical = if (isCompact) 12.dp else 18.dp
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Row 1: Title + Search bar + Close button (cleanly spaced, never overlaps)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (showHiddenOnly) {
                        "แอปที่ซ่อน (${filteredApps.size})"
                    } else {
                        "แอปทั้งหมด (${filteredApps.size})"
                    },
                    color = Color.White,
                    fontSize = if (isCompact) 17.sp else 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.11f))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = if (showHiddenOnly) {
                                "ค้นหาแอปที่ซ่อน... (แตะเพื่อเลิกซ่อน)"
                            } else {
                                "ค้นหาแอป... (กดค้างเพื่อปักหมุดหรือซ่อนแอป)"
                            },
                            color = Color.White.copy(alpha = 0.60f),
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

                SquishClickable(
                    onClick = onClose,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color.White.copy(alpha = 0.16f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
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

            Spacer(modifier = Modifier.height(10.dp))

            // Row 2: Action pills (scrollable safety net so nothing ever clips on 1024x600 or 1280x800)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawerPillButton(
                    text = "v${BuildConfig.VERSION_NAME} • มีอะไรใหม่",
                    onClick = onOpenWhatsNew
                )

                DrawerPillButton(
                    text = "ตรวจอัปเดต",
                    onClick = onOpenUpdate
                )

                DrawerPillButton(
                    text = state.themeMode.labelThai,
                    onClick = onCycleThemeMode
                )

                val needsSetup = (BuildConfig.HAS_MEDIA_LISTENER && !state.media.hasPermission) || !state.hasLocationPermission
                DrawerPillButton(
                    text = if (needsSetup) "สิทธิ์ (!)" else "สิทธิ์",
                    highlighted = needsSetup,
                    onClick = onOpenPermissions
                )

                if (installedHiddenCount > 0) {
                    DrawerPillButton(
                        text = if (showHiddenOnly) "กลับไปหน้าแอปทั้งหมด" else "ที่ซ่อน ($installedHiddenCount)",
                        highlighted = showHiddenOnly,
                        onClick = { showHiddenOnly = !showHiddenOnly }
                    )
                }

                if (showHiddenOnly && installedHiddenCount > 0) {
                    DrawerPillButton(
                        text = "เลิกซ่อนทั้งหมด",
                        onClick = {
                            onUnhideAllApps()
                            showHiddenOnly = false
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isCompact) 104.dp else 124.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = filteredApps,
                    key = { it.packageName }
                ) { app ->
                    val isPinned = pinnedSet.contains(app.packageName)
                    val isHidden = state.hiddenPackages.contains(app.packageName)
                    val iconDim = if (isCompact) 48.dp else 56.dp
                    SquishClickable(
                        onClick = {
                            if (showHiddenOnly) {
                                // 1-tap restore when viewing hidden apps
                                onToggleHideApp(app.packageName)
                            } else {
                                onLaunchApp(app.packageName)
                            }
                        },
                        onLongClick = { actionApp = app },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isHidden) 0.72f else 1f)
                            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            .border(
                                1.dp,
                                Color.White.copy(alpha = if (isPinned) 0.48f else 0.15f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(top = 12.dp, bottom = 12.dp, start = 8.dp, end = 8.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Uniform rounded-square icon tile
                                Box(
                                    modifier = Modifier
                                        .size(iconDim + 10.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(15.dp))
                                        .padding(5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppIconView(
                                        packageName = app.packageName,
                                        appRepository = appRepository,
                                        size = iconDim,
                                        shape = RoundedCornerShape(11.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = app.label,
                                    color = Color.White.copy(alpha = 0.96f),
                                    fontSize = if (isCompact) 12.sp else 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (isHidden) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .background(Color(0x99E55353), CircleShape)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "ซ่อน",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else if (isPinned) {
                                Icon(
                                    imageVector = CarIcons.StarFilled,
                                    contentDescription = "ปักหมุดแล้ว",
                                    tint = Color(0xFFFFCA4B),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(end = 2.dp)
                                        .size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        val currentActionApp = actionApp
        if (currentActionApp != null) {
            DrawerAppActionDialog(
                app = currentActionApp,
                isPinned = pinnedSet.contains(currentActionApp.packageName),
                isHidden = state.hiddenPackages.contains(currentActionApp.packageName),
                onTogglePin = { onTogglePinFavorite(currentActionApp.packageName) },
                onToggleHide = { onToggleHideApp(currentActionApp.packageName) },
                onDismiss = { actionApp = null }
            )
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
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun FavoriteQuickActionDialog(
    slotNumber: Int,
    appLabel: String,
    canMoveToFront: Boolean,
    onReplace: () -> Unit,
    onMoveToFront: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA080A12))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF51B1E2E))
                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "ช่อง #$slotNumber · $appLabel",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            DialogActionButton(text = "เปลี่ยนแอปในช่องนี้", onClick = onReplace)
            if (canMoveToFront) {
                DialogActionButton(text = "ย้ายไปช่องแรก (#1)", onClick = onMoveToFront)
            }
            DialogActionButton(text = "นำออกจากแอปโปรด", onClick = onClear)
            DialogActionButton(text = "ปิด", secondary = true, onClick = onDismiss)
        }
    }
}

@Composable
private fun AppPickerDialog(
    title: String,
    apps: List<InstalledApp>,
    appRepository: AppRepository,
    onSelect: (InstalledApp) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps
        else apps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8080A12))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .fillMaxHeight(0.82f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF5171A28))
                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "ค้นหาแอป...",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp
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
                SquishClickable(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color.White.copy(alpha = 0.14f), CircleShape)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CarIcons.Close,
                            contentDescription = "ปิด",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items = filtered, key = { it.packageName }) { app ->
                    SquishClickable(
                        onClick = { onSelect(app) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .padding(vertical = 10.dp, horizontal = 6.dp)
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
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = app.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                maxLines = 2,
                                lineHeight = 15.sp,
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
    hasLocation: Boolean,
    hasMedia: Boolean,
    isDefaultHome: Boolean,
    onRequestLocation: () -> Unit,
    onOpenMediaSettings: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8080A12))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(440.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF51B1E2E))
                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "สถานะสิทธิ์และการตั้งค่า (v${BuildConfig.VERSION_NAME})",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )

            PermissionRow(
                title = "พิกัด GPS (ความเร็วและสภาพอากาศ)",
                granted = hasLocation,
                actionLabel = "อนุญาต",
                onAction = onRequestLocation
            )
            if (BuildConfig.HAS_MEDIA_LISTENER) {
                PermissionRow(
                    title = "สิทธิ์คุมเพลง (อ่านชื่อเพลงและปกอัลบั้ม)",
                    granted = hasMedia,
                    actionLabel = "เปิดตั้งค่า",
                    onAction = onOpenMediaSettings
                )
            }
            PermissionRow(
                title = "ตั้งเป็นหน้าหลักเริ่มต้น (Home)",
                granted = isDefaultHome,
                actionLabel = "ตั้งค่า",
                onAction = onOpenHomeSettings
            )

            DialogActionButton(text = "ตรวจอัปเดตเวอร์ชันใหม่", onClick = onOpenUpdate)
            DialogActionButton(text = "ปิด", secondary = true, onClick = onDismiss)
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                text = if (granted) "พร้อมใช้งานแล้ว" else "ยังไม่ได้ตั้งค่า",
                color = if (granted) Color(0xFF8CE6A8) else Color(0xFFFFBC75),
                fontSize = 12.sp
            )
        }
        if (!granted) {
            SquishClickable(
                onClick = onAction,
                shape = CircleShape,
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.18f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(text = actionLabel, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
internal fun DialogActionButton(
    text: String,
    secondary: Boolean = false,
    onClick: () -> Unit
) {
    SquishClickable(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (secondary) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.16f),
                RoundedCornerShape(14.dp)
            )
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = if (secondary) FontWeight.Normal else FontWeight.Medium
            )
        }
    }
}
