package com.nuwa.carlauncher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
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
import com.nuwa.carlauncher.data.CarSpot
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.SpeedVolumeLevel
import com.nuwa.carlauncher.data.LauncherThemeMode
import com.nuwa.carlauncher.data.NetworkState
import com.nuwa.carlauncher.data.SmartShortcuts
import com.nuwa.carlauncher.data.WeatherDisplay
import com.nuwa.carlauncher.media.MediaUiState
import com.nuwa.carlauncher.update.RemoteRelease
import java.io.File

@Immutable
data class LauncherUiState(
    val clockText: String = "00:00",
    val dateText: String = "",
    val networkState: NetworkState = NetworkState.OFFLINE,
    val speedKmh: Int? = null,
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
    val preferredYoutubePackage: String? = null,
    val isDefaultHome: Boolean = false,
    val nightDimmerPercent: Int = 0,
    val speedAlertLimitKmh: Int = 0,
    val autoCheckUpdates: Boolean = true,
    val autoDownloadWifi: Boolean = true,
    val screenBlackout: Boolean = false,
    /** Null when only the head unit's MCU knows the real level. */
    val volumePercent: Int? = 50,
    val isMuted: Boolean = false,
    val volumeViaMcu: Boolean = false,
    val volumeForcedToMcu: Boolean = false,
    val headUnitLabel: String? = null,
    val driveMode: Boolean = false,
    val driveModeAuto: Boolean = true,
    val speedVolumeLevel: SpeedVolumeLevel = SpeedVolumeLevel.OFF,
    val autoUpdateRelease: RemoteRelease? = null,
    val autoUpdateFile: File? = null
)

@Immutable
private data class LayoutMetrics(
    val isCompact: Boolean,
    val outerPadH: Dp,
    val outerPadV: Dp,
    val colGap: Dp,
    val clockSp: TextUnit,
    val dateSp: TextUnit,
    val sectionTitleSp: TextUnit,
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
    val dockHeight: Dp,
    val dockLabelSp: TextUnit
)

@Composable
fun LauncherScreen(
    state: LauncherUiState,
    appRepository: AppRepository,
    showDrawer: Boolean,
    showWhatsNew: Boolean,
    showCockpitSettings: Boolean,
    showDuplicateCleanup: Boolean,
    showUpdateDialog: Boolean,
    onSetShowDrawer: (Boolean) -> Unit,
    onShowWhatsNew: () -> Unit,
    onDismissWhatsNew: () -> Unit,
    onShowCockpitSettings: () -> Unit,
    onDismissCockpitSettings: () -> Unit,
    onShowDuplicateCleanup: () -> Unit,
    onDismissDuplicateCleanup: () -> Unit,
    onShowUpdateDialog: (usePreloaded: Boolean) -> Unit,
    onDismissUpdateDialog: () -> Unit,
    usePreloadedUpdate: Boolean,
    onDismissAutoUpdateBanner: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onLaunchCarShortcut: (InstalledApp?, String) -> Unit,
    onLaunchNavigation: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSystemEq: () -> Unit,
    onToggleAutoPlay: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onSetThemeMode: (LauncherThemeMode) -> Unit,
    onSetNightDimmer: (Int) -> Unit,
    onToggleNightDimmerQuick: () -> Unit,
    onSetScreenBlackout: (Boolean) -> Unit,
    onSetSpeedAlertLimit: (Int) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onToggleAutoDownloadWifi: (Boolean) -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeToggleMute: () -> Unit,
    onVolumeUp: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenMediaApp: () -> Unit,
    onSetFavoriteSlot: (slotIndex: Int, packageName: String?) -> Unit,
    onMoveFavoriteToFront: (slotIndex: Int) -> Unit,
    onTogglePinFavorite: (packageName: String) -> Unit,
    onToggleHideApp: (packageName: String) -> Unit,
    onHideMultipleApps: (Set<String>) -> Unit,
    onUnhideAllApps: () -> Unit,
    onSetNavigationApp: (packageName: String) -> Unit,
    onSetPreferredYoutube: (String?) -> Unit = {},
    onVolumeChanged: () -> Unit = {},
    carSpot: () -> CarSpot? = { null },
    onOpenDriveMode: () -> Unit = {},
    onExitDriveMode: () -> Unit = {},
    onSetDriveModeAuto: (Boolean) -> Unit = {},
    onSetSpeedVolume: (SpeedVolumeLevel) -> Unit = {},
    onSetVolumeViaMcu: (Boolean) -> Unit = {},
    toneController: com.nuwa.carlauncher.media.ToneEqualizerController
) {
    val appsByPkg = remember(state.installedApps) {
        com.nuwa.carlauncher.data.AppCatalog.index(state.installedApps)
    }
    val youtubeApps = remember(state.installedApps) {
        SmartShortcuts.findAllVideoYoutubeApps(state.installedApps)
    }
    val bestYoutubeApp = remember(state.installedApps, state.preferredYoutubePackage) {
        SmartShortcuts.resolvePreferredYoutubeApp(state.installedApps, state.preferredYoutubePackage)
    }
    val eqApps = remember(state.installedApps) {
        SmartShortcuts.findEqualizerApps(state.installedApps)
    }
    val zlinkApp = remember(state.installedApps) {
        SmartShortcuts.findZlinkApp(state.installedApps)
    }
    val radioApp = remember(state.installedApps) {
        SmartShortcuts.findRadioApp(state.installedApps)
    }
    val avInApp = remember(state.installedApps) {
        SmartShortcuts.findAvInApp(state.installedApps)
    }
    val hideSuggestions = remember(state.installedApps, state.hiddenPackages) {
        SmartShortcuts.suggestAppsToHide(state.installedApps, state.hiddenPackages)
    }

    var actionSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pickingForSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pickingNavApp by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showYoutubeDialog by remember { mutableStateOf(false) }
    var showAudioEqDialog by remember { mutableStateOf(false) }
    var showCarSpot by remember { mutableStateOf(false) }
    var drawerActionApp by remember { mutableStateOf<InstalledApp?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 1150.dp || maxHeight < 700.dp
        val m = remember(isCompact) {
            if (isCompact) {
                LayoutMetrics(
                    isCompact = true,
                    outerPadH = 18.dp,
                    outerPadV = 10.dp,
                    colGap = 16.dp,
                    clockSp = 46.sp,
                    dateSp = 13.5.sp,
                    sectionTitleSp = 18.sp,
                    cardRadius = 22.dp,
                    cardPad = 14.dp,
                    artSize = 60.dp,
                    trackTitleSp = 16.sp,
                    trackArtistSp = 13.sp,
                    mediaBtnSize = 48.dp,
                    mediaIconSize = 23.dp,
                    ctaHeight = 52.dp,
                    ctaSp = 16.sp,
                    favIconSize = 48.dp,
                    favIconRadius = 16.dp,
                    favLabelSp = 12.5.sp,
                    dockHeight = 50.dp,
                    dockLabelSp = 12.sp
                )
            } else {
                LayoutMetrics(
                    isCompact = false,
                    outerPadH = 26.dp,
                    outerPadV = 18.dp,
                    colGap = 22.dp,
                    clockSp = 56.sp,
                    dateSp = 15.sp,
                    sectionTitleSp = 21.sp,
                    cardRadius = 26.dp,
                    cardPad = 18.dp,
                    artSize = 72.dp,
                    trackTitleSp = 18.sp,
                    trackArtistSp = 14.sp,
                    mediaBtnSize = 54.dp,
                    mediaIconSize = 26.dp,
                    ctaHeight = 58.dp,
                    ctaSp = 17.5.sp,
                    favIconSize = 76.dp,
                    favIconRadius = 18.dp,
                    favLabelSp = 15.sp,
                    dockHeight = 58.dp,
                    dockLabelSp = 13.sp
                )
            }
        }

        DashboardBackground(
            isNightActive = state.isNightActive,
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.driveMode) {
                DriveModeScreen(
                    state = state,
                    onOpenMap = onLaunchNavigation,
                    onMediaPrev = onMediaPrev,
                    onMediaPlayPause = onMediaPlayPause,
                    onMediaNext = onMediaNext,
                    onVolumeDown = onVolumeDown,
                    onVolumeToggleMute = onVolumeToggleMute,
                    onVolumeUp = onVolumeUp,
                    onExit = onExitDriveMode
                )
            } else {
            // === HOME SCREEN: Cockpit v2.0 iOS Liquid Glass ===
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = m.outerPadH, vertical = m.outerPadV),
                verticalArrangement = Arrangement.spacedBy(if (m.isCompact) 10.dp else 14.dp)
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(m.colGap)
            ) {
                // === LEFT COLUMN (42%): Clock+Weather, Speedometer Arc, Music Card, Sunset-Amber Nav CTA ===
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(if (m.isCompact) 10.dp else 14.dp)
                ) {
                    // 1. Compact Apple-style Top Status Row (Hero Clock + Thai Date + Weather Pill)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = state.clockText,
                                color = Color.White,
                                fontSize = m.clockSp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1.2).sp,
                                maxLines = 1
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.networkState.isOnline) {
                                                DashboardColors.OnlineGreen
                                            } else {
                                                DashboardColors.OfflineMuted
                                            }
                                        )
                                )
                                Text(
                                    text = "${state.dateText} • ${state.networkState.labelThai}",
                                    color = DashboardColors.TextSecondary,
                                    fontSize = m.dateSp,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Compact Weather Pill right beside Clock
                        val weatherLabel = state.weather?.format()
                            ?: if (state.hasLocationPermission) "รออากาศ" else "แตะเปิด GPS"
                        val weatherBorder = rememberLiquidGlassBorder(0.20f, 0.04f)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (state.isNightActive) Color(0xCC1B2038) else Color(0x99282046))
                                .border(0.75.dp, weatherBorder, CircleShape)
                                .clickable {
                                    if (!state.hasLocationPermission) onRequestLocationPermission()
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = weatherLabel,
                                color = Color.White,
                                fontSize = if (m.isCompact) 13.sp else 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }

                    // 2. Live GPS Speedometer Arc Card (fills old dead black void!)
                    SpeedometerArcCard(
                        speedKmh = state.speedKmh,
                        speedAlertLimitKmh = state.speedAlertLimitKmh,
                        hasLocationPermission = state.hasLocationPermission,
                        isNightActive = state.isNightActive,
                        isCompact = m.isCompact,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenSettings = onShowCockpitSettings,
                        onOpenDriveMode = onOpenDriveMode,
                        onOpenCarSpot = { showCarSpot = true },
                        modifier = Modifier.weight(1f)
                    )

                    // 3. Refined Music Card
                    MusicWidgetCard(
                        media = state.media,
                        isNightActive = state.isNightActive,
                        m = m,
                        onOpenMediaApp = onOpenMediaApp,
                        onPrev = onMediaPrev,
                        onPlayPause = onMediaPlayPause,
                        onNext = onMediaNext
                    )

                    // 4. Harmonized Sunset-Amber Navigation CTA (NO blinding white glare!)
                    val navShape = CircleShape
                    val navBrush = remember {
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFFE86F38), Color(0xFFC94B5F))
                        )
                    }
                    val navBorder = rememberLiquidGlassBorder(0.32f, 0.08f)
                    PressableScale(
                        onClick = onLaunchNavigation,
                        onLongClick = { pickingNavApp = true },
                        shape = navShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(m.ctaHeight)
                                .background(navBrush)
                                .border(0.75.dp, navBorder, navShape)
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = CarIcons.Navigation,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(
                                text = "เปิดแผนที่นำทาง",
                                color = Color.White,
                                fontSize = m.ctaSp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // === RIGHT COLUMN (58%): Header, Tight Balanced Favorites 4x2, On-Screen Volume + Car Dock ===
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(if (m.isCompact) 10.dp else 14.dp)
                ) {
                    FeaturedMediaActions(
                        youtubeApp = bestYoutubeApp,
                        eqApps = eqApps,
                        isMuted = state.isMuted,
                        toneLabel = toneController.activeLabel,
                        isNightActive = state.isNightActive,
                        isCompact = m.isCompact,
                        onYoutubeClick = {
                            if (bestYoutubeApp != null) {
                                onLaunchApp(bestYoutubeApp.componentKey)
                            } else {
                                showYoutubeDialog = true
                            }
                        },
                        onYoutubeLongClick = { showYoutubeDialog = true },
                        onAudioEqClick = { showAudioEqDialog = true }
                    )

                    // 1. Minimalist iOS Header Row: แอปโปรด + [Auto-update banner if any] + Gear + ดูทั้งหมด
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "แอปโปรด",
                            color = Color.White,
                            fontSize = m.sectionTitleSp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val pillBorder = rememberLiquidGlassBorder(0.20f, 0.04f)
                            val pillBg = if (state.isNightActive) Color(0xCC1B2038) else Color(0x99282046)

                            // Power icon -> black screen, tap anywhere to wake
                            PressableScale(
                                onClick = { onSetScreenBlackout(true) },
                                shape = CircleShape
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(pillBg)
                                        .border(0.75.dp, pillBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CarIcons.Power,
                                        contentDescription = "ดับจอ",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            // Gear icon -> Cockpit Settings
                            PressableScale(
                                onClick = onShowCockpitSettings,
                                shape = CircleShape
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(pillBg)
                                        .border(0.75.dp, pillBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CarIcons.Settings,
                                        contentDescription = "ตั้งค่าหน้าจอ",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            // ดูทั้งหมด pill
                            PressableScale(
                                onClick = { onSetShowDrawer(true) },
                                shape = CircleShape
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .background(pillBg)
                                        .border(0.75.dp, pillBorder, CircleShape)
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "ดูทั้งหมด",
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Optional Auto-Update Banner (non-intrusive, dismissible)
                    if (state.autoUpdateRelease != null) {
                        AutoUpdateBanner(
                            release = state.autoUpdateRelease,
                            isPreDownloaded = state.autoUpdateFile != null && state.autoUpdateFile.isFile,
                            onOpenUpdate = { onShowUpdateDialog(true) },
                            onDismiss = onDismissAutoUpdateBanner,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // 2. Compact, Symmetrically Balanced 4x2 Favorites Card (NO huge empty gap!)
                    GlassCard(
                        isNightActive = state.isNightActive,
                        cornerRadius = m.cardRadius,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = m.cardPad, vertical = if (m.isCompact) 12.dp else 16.dp),
                            verticalArrangement = Arrangement.spacedBy(if (m.isCompact) 10.dp else 14.dp)
                        ) {
                            for (row in 0 until 2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(if (m.isCompact) 10.dp else 14.dp)
                                ) {
                                    for (col in 0 until 4) {
                                        val slotIndex = row * 4 + col
                                        val pkg = state.favoriteSlots.getOrNull(slotIndex)
                                        val app = pkg?.let { appsByPkg[it] }
                                        FavoriteSlotTile(
                                            app = app,
                                            appRepository = appRepository,
                                            isNightActive = state.isNightActive,
                                            m = m,
                                            onClick = {
                                                if (app != null) {
                                                    onLaunchApp(app.componentKey)
                                                } else {
                                                    pickingForSlotIndex = slotIndex
                                                }
                                            },
                                            onLongClick = { actionSlotIndex = slotIndex },
                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                        )
                                    }
                                }
                            }
                        }
                    }

                }
            }

            // === Full-width essential controls for head units without physical buttons ===
            QuickCarDockStrip(
                volumePercent = state.volumePercent,
                isMuted = state.isMuted,
                nightDimmerPercent = state.nightDimmerPercent,
                zlinkApp = zlinkApp,
                radioApp = radioApp,
                avInApp = avInApp,
                isNightActive = state.isNightActive,
                dockHeight = m.dockHeight,
                labelSp = m.dockLabelSp,
                onVolumeDown = onVolumeDown,
                onVolumeToggleMute = onVolumeToggleMute,
                onVolumeUp = onVolumeUp,
                onToggleNightDimmerQuick = onToggleNightDimmerQuick,
                onOpenCockpitSettings = onShowCockpitSettings,
                onAudioEqClick = { showAudioEqDialog = true },
                onZlinkClick = { onLaunchCarShortcut(zlinkApp, "ZLINK5") },
                onRadioClick = { onLaunchCarShortcut(radioApp, "วิทยุ") },
                onAvInClick = { onLaunchCarShortcut(avInApp, "Av In") }
            )
            }
            }

            // === APP DRAWER: 100% OPAQUE iOS App Library Style ===
            AnimatedVisibility(
                visible = showDrawer,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(110))
            ) {
                AppDrawerOverlay(
                    state = state,
                    appRepository = appRepository,
                    isCompact = m.isCompact,
                    hideSuggestionsCount = hideSuggestions.size,
                    onClose = { onSetShowDrawer(false) },
                    onLaunchApp = { pkg ->
                        onSetShowDrawer(false)
                        onLaunchApp(pkg)
                    },
                    onLongPressApp = { app -> drawerActionApp = app },
                    onUnhideAll = onUnhideAllApps,
                    onShowWhatsNew = onShowWhatsNew,
                    onShowUpdateDialog = { onShowUpdateDialog(state.autoUpdateRelease != null) },
                    onCycleThemeMode = onCycleThemeMode,
                    onShowCockpitSettings = onShowCockpitSettings,
                    onShowDuplicateCleanup = onShowDuplicateCleanup,
                    onShowPermissions = { showPermissionsDialog = true },
                    onDismissAutoUpdateBanner = onDismissAutoUpdateBanner
                )
            }

            // === NIGHT DIMMER OVERLAY (non-interactive, purely inside app, zero system permission!) ===
            if (state.nightDimmerPercent > 0) {
                val dimmerAlpha = (state.nightDimmerPercent.coerceIn(0, 60) / 100f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimmerAlpha))
                )
            }

            // === MODALS (rendered above Night Dimmer so settings & dialogs stay crystal clear!) ===
            actionSlotIndex?.let { slotIdx ->
                val pkg = state.favoriteSlots.getOrNull(slotIdx)
                val app = pkg?.let { appsByPkg[it] }
                FavoriteQuickActionDialog(
                    slotIndex = slotIdx,
                    app = app,
                    onChangeApp = {
                        actionSlotIndex = null
                        pickingForSlotIndex = slotIdx
                    },
                    onMoveToFront = {
                        onMoveFavoriteToFront(slotIdx)
                        actionSlotIndex = null
                    },
                    onClearSlot = {
                        onSetFavoriteSlot(slotIdx, null)
                        actionSlotIndex = null
                    },
                    onDismiss = { actionSlotIndex = null }
                )
            }

            pickingForSlotIndex?.let { slotIdx ->
                AppPickerDialog(
                    title = "เลือกแอปสำหรับช่องที่ ${slotIdx + 1}",
                    apps = state.installedApps,
                    appRepository = appRepository,
                    onPick = { app ->
                        onSetFavoriteSlot(slotIdx, app.componentKey)
                        pickingForSlotIndex = null
                    },
                    onDismiss = { pickingForSlotIndex = null }
                )
            }

            if (pickingNavApp) {
                AppPickerDialog(
                    title = "เลือกแอปนำทางหลัก",
                    apps = state.installedApps,
                    appRepository = appRepository,
                    onPick = { app ->
                        onSetNavigationApp(app.componentKey)
                        pickingNavApp = false
                    },
                    onDismiss = { pickingNavApp = false }
                )
            }

            drawerActionApp?.let { app ->
                val isPinned = com.nuwa.carlauncher.data.AppCatalog.isPinned(state.installedApps, state.favoriteSlots, app)
                val isHidden = com.nuwa.carlauncher.data.AppCatalog.isHidden(state.installedApps, state.hiddenPackages, app)
                DrawerAppActionDialog(
                    app = app,
                    isPinned = isPinned,
                    isHidden = isHidden,
                    onTogglePin = {
                        onTogglePinFavorite(app.componentKey)
                        drawerActionApp = null
                    },
                    onToggleHide = {
                        onToggleHideApp(app.componentKey)
                        drawerActionApp = null
                    },
                    onDismiss = { drawerActionApp = null }
                )
            }

            if (showYoutubeDialog) {
                YoutubeShortcutDialog(
                    installedVideoApps = youtubeApps,
                    bestApp = bestYoutubeApp,
                    appRepository = appRepository,
                    onLaunchApp = { pkg ->
                        showYoutubeDialog = false
                        onLaunchApp(pkg)
                    },
                    onOpenUrl = { url ->
                        showYoutubeDialog = false
                        onOpenUrl(url)
                    },
                    onDismiss = { showYoutubeDialog = false },
                    preferredYoutubePackage = state.preferredYoutubePackage,
                    onSetPreferredYoutube = onSetPreferredYoutube
                )
            }

            if (showAudioEqDialog) {
                AudioEqDialog(
                    eqApps = eqApps,
                    appRepository = appRepository,
                    onLaunchApp = { pkg ->
                        showAudioEqDialog = false
                        onLaunchApp(pkg)
                    },
                    onOpenSystemEq = {
                        showAudioEqDialog = false
                        onOpenSystemEq()
                    },
                    onOpenUrl = { url ->
                        showAudioEqDialog = false
                        onOpenUrl(url)
                    },
                    onDismiss = { showAudioEqDialog = false },
                    toneController = toneController,
                    volumeViaMcu = state.volumeViaMcu,
                    onVolumeChanged = onVolumeChanged
                )
            }

            if (showCarSpot) {
                CarSpotDialog(
                    spot = carSpot(),
                    hasLocationPermission = state.hasLocationPermission,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onOpenUrl = { url ->
                        showCarSpot = false
                        onOpenUrl(url)
                    },
                    onDismiss = { showCarSpot = false }
                )
            }

            if (showPermissionsDialog) {
                PermissionsStatusDialog(
                    hasLocation = state.hasLocationPermission,
                    hasMediaAccess = state.media.hasPermission,
                    isDefaultHome = state.isDefaultHome,
                    onRequestLocation = onRequestLocationPermission,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onOpenHomeSettings = onOpenHomeSettings,
                    onDismiss = { showPermissionsDialog = false }
                )
            }

            if (showDuplicateCleanup) {
                DuplicateCleanupDialog(
                    suggestions = hideSuggestions,
                    onHideSelected = { pkgs ->
                        onHideMultipleApps(pkgs)
                        onDismissDuplicateCleanup()
                    },
                    onDismiss = onDismissDuplicateCleanup
                )
            }

            if (showCockpitSettings) {
                CockpitSettingsDialog(
                    state = state,
                    onSetThemeMode = onSetThemeMode,
                    onSetNightDimmer = onSetNightDimmer,
                    onSetSpeedAlertLimit = onSetSpeedAlertLimit,
                    onSetDriveModeAuto = onSetDriveModeAuto,
                    onSetSpeedVolume = onSetSpeedVolume,
                    onSetVolumeViaMcu = onSetVolumeViaMcu,
                    onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                    onToggleAutoDownloadWifi = onToggleAutoDownloadWifi,
                    onCheckUpdatesNow = {
                        onDismissCockpitSettings()
                        onShowUpdateDialog(false)
                    },
                    onToggleAutoPlayMusic = onToggleAutoPlay,
                    onOpenHomeSettings = onOpenHomeSettings,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onDismiss = onDismissCockpitSettings
                )
            }

            if (showUpdateDialog) {
                UpdateDialog(
                    onDismiss = onDismissUpdateDialog,
                    preloadedRelease = if (usePreloadedUpdate) state.autoUpdateRelease else null,
                    preloadedFile = if (usePreloadedUpdate) state.autoUpdateFile else null
                )
            }

            if (showWhatsNew) {
                WhatsNewDialog(onDismiss = onDismissWhatsNew)
            }
        }

        if (state.screenBlackout) {
            BlackoutOverlay(onWake = { onSetScreenBlackout(false) })
        }
    }
}

/**
 * Covers everything in black. Wakes only after the finger lifts, and consumes the whole
 * gesture, so the waking tap can never reach a button underneath.
 */
@Composable
private fun BlackoutOverlay(onWake: () -> Unit) {
    val currentOnWake by rememberUpdatedState(onWake)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    currentOnWake()
                }
            }
    )
}

@Composable
private fun MusicWidgetCard(
    media: MediaUiState,
    isNightActive: Boolean,
    m: LayoutMetrics,
    onOpenMediaApp: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val displayTitle = when {
        media.title.isNotBlank() -> media.title
        media.isPlaying -> "กำลังเล่นเพลง"
        else -> "พร้อมเล่นเพลง"
    }
    val rawArtist = media.artist.trim()
    val rawSource = media.sourceAppName.trim()
    val displaySubtitle = when {
        rawArtist.isNotBlank() && rawSource.isNotBlank() &&
            !rawArtist.equals(rawSource, ignoreCase = true) -> "$rawArtist • $rawSource"
        rawArtist.isNotBlank() -> rawArtist
        rawSource.isNotBlank() -> rawSource
        else -> "แตะเพื่อเปิดแอปเพลง"
    }

    GlassCard(
        isNightActive = isNightActive,
        cornerRadius = m.cardRadius,
        highlight = media.isPlaying,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(m.cardPad),
            verticalArrangement = Arrangement.spacedBy(if (m.isCompact) 10.dp else 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMediaApp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AlbumArtBox(
                    albumArt = media.albumArt,
                    size = m.artSize
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = displayTitle,
                        color = Color.White,
                        fontSize = m.trackTitleSp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = displaySubtitle,
                        color = DashboardColors.TextMuted,
                        fontSize = m.trackArtistSp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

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
                    primary = false,
                    onClick = onPrev
                )
                MediaCircleButton(
                    icon = if (media.isPlaying) CarIcons.Pause else CarIcons.Play,
                    contentDescription = if (media.isPlaying) "พักเพลง" else "เล่นเพลง",
                    size = m.mediaBtnSize + 6.dp,
                    iconSize = m.mediaIconSize + 3.dp,
                    primary = true,
                    onClick = onPlayPause
                )
                MediaCircleButton(
                    icon = CarIcons.SkipNext,
                    contentDescription = "เพลงถัดไป",
                    size = m.mediaBtnSize,
                    iconSize = m.mediaIconSize,
                    primary = false,
                    onClick = onNext
                )
            }
        }
    }
}

@Composable
private fun AlbumArtBox(
    albumArt: ImageBitmap?,
    size: Dp
) {
    val shape = RoundedCornerShape(16.dp)
    val fallbackBrush = remember {
        Brush.linearGradient(listOf(Color(0xFF472A6D), Color(0xFFC94B5F)))
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(fallbackBrush),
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
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(size * 0.46f)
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
    primary: Boolean,
    onClick: () -> Unit
) {
    val bgBrush = remember(primary) {
        if (primary) {
            Brush.linearGradient(listOf(DashboardColors.SunsetStart, DashboardColors.SunsetEnd))
        } else {
            Brush.verticalGradient(listOf(Color(0x28FFFFFF), Color(0x14FFFFFF)))
        }
    }
    val border = rememberLiquidGlassBorder(if (primary) 0.30f else 0.16f, 0.04f)
    PressableScale(
        onClick = onClick,
        shape = CircleShape
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .background(bgBrush)
                .border(0.75.dp, border, CircleShape),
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

/**
 * Borderless soft iOS squircle Favorite Slot Tile (NO harsh wireframe boxes!).
 */
@Composable
private fun FavoriteSlotTile(
    app: InstalledApp?,
    appRepository: AppRepository,
    isNightActive: Boolean,
    m: LayoutMetrics,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tileShape = RoundedCornerShape(20.dp)
    val tileFill = remember(isNightActive, app != null) {
        if (isNightActive) {
            if (app != null) Color(0x66222845) else Color(0x331B2038)
        } else {
            if (app != null) Color(0x4CFFFFFF) else Color(0x22FFFFFF)
        }
    }

    PressableScale(
        onClick = onClick,
        onLongClick = onLongClick,
        shape = tileShape,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlass(
                    shape = tileShape,
                    topAlpha = if (app != null) 0.40f else 0.22f,
                    bottomAlpha = if (app != null) 0.28f else 0.14f
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically)
        ) {
            if (app != null) {
                AppIconBitmap(
                    packageName = app.componentKey,
                    label = app.label,
                    appRepository = appRepository,
                    size = m.favIconSize,
                    cornerRadius = m.favIconRadius
                )
                Text(
                    text = app.label,
                    color = Color.White,
                    fontSize = m.favLabelSp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(m.favIconSize)
                        .clip(RoundedCornerShape(m.favIconRadius))
                        .background(Color(0x1EFFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CarIcons.Plus,
                        contentDescription = "เพิ่มแอปโปรด",
                        tint = DashboardColors.TextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "เพิ่มแอป",
                    color = DashboardColors.TextMuted,
                    fontSize = m.favLabelSp,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AppIconBitmap(
    packageName: String,
    label: String,
    appRepository: AppRepository,
    size: Dp,
    cornerRadius: Dp
) {
    var iconBitmap by remember(packageName) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(packageName) {
        iconBitmap = appRepository.loadIcon(packageName)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0x1EFFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        } else {
            Text(
                text = label.take(1).uppercase(),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * 100% OPAQUE iOS App Library-style App Drawer Overlay.
 * ZERO Home text bleed-through, ZERO harsh wireframe borders,
 * 6 columns on compact (<1150dp), 7 columns on wide (>=1150dp).
 */
@Composable
private fun AppDrawerOverlay(
    state: LauncherUiState,
    appRepository: AppRepository,
    isCompact: Boolean,
    hideSuggestionsCount: Int,
    onClose: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onLongPressApp: (InstalledApp) -> Unit,
    onUnhideAll: () -> Unit,
    onShowWhatsNew: () -> Unit,
    onShowUpdateDialog: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onShowCockpitSettings: () -> Unit,
    onShowDuplicateCleanup: () -> Unit,
    onShowPermissions: () -> Unit,
    onDismissAutoUpdateBanner: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showHiddenOnly by remember { mutableStateOf(false) }

    val activeHiddenCount = remember(state.hiddenPackages, state.installedApps) {
        SmartShortcuts.countInstalledHidden(state.installedApps, state.hiddenPackages)
    }
    val pinnedKeys = remember(state.installedApps, state.favoriteSlots) {
        state.favoriteSlots.mapNotNull {
            com.nuwa.carlauncher.data.AppCatalog.resolve(state.installedApps, it)?.componentKey
        }.toSet()
    }

    LaunchedEffect(activeHiddenCount) {
        if (showHiddenOnly && activeHiddenCount == 0) {
            showHiddenOnly = false
        }
    }

    val filteredApps = remember(state.installedApps, state.hiddenPackages, query, showHiddenOnly) {
        val q = query.trim().lowercase()
        state.installedApps.filter { app ->
            val isHidden = com.nuwa.carlauncher.data.AppCatalog.isHidden(state.installedApps, state.hiddenPackages, app)
            val visibilityMatch = if (showHiddenOnly) isHidden else !isHidden
            val queryMatch = q.isEmpty() ||
                app.label.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            visibilityMatch && queryMatch
        }
    }

    // 100% OPAQUE root backdrop + solid opaque search bar (ZERO bleed-through!)
    val opaqueBackdrop = if (state.isNightActive) Color(0xFF0A0D18) else Color(0xFF131026)
    val opaqueSearchBg = if (state.isNightActive) Color(0xFF1A1F33) else Color(0xFF221C3A)
    val tileSurface = if (state.isNightActive) Color(0xFF161B2E) else Color(0xFF1F1936)
    val pinnedSurface = if (state.isNightActive) Color(0xFF1F2642) else Color(0xFF2B224B)
    val pillBorder = rememberLiquidGlassBorder(0.18f, 0.04f)
    val columns = if (isCompact) 6 else 7

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(opaqueBackdrop)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (isCompact) 18.dp else 26.dp, vertical = if (isCompact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Row 1: Title + 100% Opaque Search Bar + Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (showHiddenOnly) "แอปที่ซ่อน ($activeHiddenCount)" else "แอปทั้งหมด (${filteredApps.size})",
                    color = Color.White,
                    fontSize = if (isCompact) 19.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )

                // Solid Opaque Search Bar
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(opaqueSearchBg)
                        .border(0.75.dp, pillBorder, CircleShape)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "ค้นหาแอป...",
                                color = DashboardColors.TextMuted,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(DashboardColors.SunsetStart),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0x28FFFFFF))
                                .clickable { query = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CarIcons.Close,
                                contentDescription = "ล้างค้นหา",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                // Close button
                PressableScale(onClick = onClose, shape = CircleShape) {
                    Row(
                        modifier = Modifier
                            .height(42.dp)
                            .background(Color(0xFF232944))
                            .border(0.75.dp, pillBorder, CircleShape)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = CarIcons.Close,
                            contentDescription = "ปิด",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ปิด",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Row 2: Touch-friendly (~40dp height) Action Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DrawerPillButton(
                    label = "v${BuildConfig.VERSION_NAME} • มีอะไรใหม่",
                    accent = true,
                    onClick = onShowWhatsNew
                )
                DrawerPillButton(
                    label = if (state.autoUpdateRelease != null) "อัปเดต v${state.autoUpdateRelease.versionName}" else "ตรวจอัปเดต",
                    accent = state.autoUpdateRelease != null,
                    onClick = onShowUpdateDialog
                )
                DrawerPillButton(
                    label = state.themeMode.labelThai,
                    onClick = onCycleThemeMode
                )
                DrawerPillButton(
                    label = "ตั้งค่าหน้าจอ",
                    onClick = onShowCockpitSettings
                )
                DrawerPillButton(
                    label = if (hideSuggestionsCount > 0) "จัดระเบียบแอปซ้ำ ($hideSuggestionsCount)" else "จัดระเบียบแอปซ้ำ",
                    accent = hideSuggestionsCount > 0,
                    onClick = onShowDuplicateCleanup
                )
                DrawerPillButton(
                    label = "สิทธิ์",
                    onClick = onShowPermissions
                )
                if (activeHiddenCount > 0) {
                    DrawerPillButton(
                        label = if (showHiddenOnly) "กลับดูแอปปกติ" else "ที่ซ่อน ($activeHiddenCount)",
                        accent = showHiddenOnly,
                        onClick = { showHiddenOnly = !showHiddenOnly }
                    )
                }
                if (showHiddenOnly && activeHiddenCount > 0) {
                    DrawerPillButton(
                        label = "แสดงทั้งหมดคืน",
                        onClick = {
                            onUnhideAll()
                            showHiddenOnly = false
                        }
                    )
                }
            }

            // Optional Auto-Update Banner inside Drawer
            if (state.autoUpdateRelease != null) {
                AutoUpdateBanner(
                    release = state.autoUpdateRelease,
                    isPreDownloaded = state.autoUpdateFile != null && state.autoUpdateFile.isFile,
                    onOpenUpdate = onShowUpdateDialog,
                    onDismiss = onDismissAutoUpdateBanner,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Subtle 1-line tip banner when unhidden duplicate/factory suggestions exist
            if (!showHiddenOnly && hideSuggestionsCount > 0 && query.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF192038))
                        .clickable(onClick = onShowDuplicateCleanup)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "พบแอปซ้ำ / แอปโรงงานแนะนำให้ซ่อน $hideSuggestionsCount รายการ (ซ่อนได้ ไม่ได้ลบจริง)",
                        color = DashboardColors.TextSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "จัดระเบียบ →",
                        color = DashboardColors.AccentGold,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // App Grid: Borderless iOS App Library-style soft frosted tiles (6 or 7 columns)
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp)
            ) {
                items(filteredApps, key = { it.componentKey }) { app ->
                    val isPinned = app.componentKey in pinnedKeys
                    val tileShape = RoundedCornerShape(20.dp)
                    PressableScale(
                        onClick = { onLaunchApp(app.componentKey) },
                        onLongClick = { onLongPressApp(app) },
                        shape = tileShape
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isPinned) pinnedSurface else tileSurface)
                                .padding(horizontal = 8.dp, vertical = if (isCompact) 11.dp else 14.dp)
                        ) {
                            if (isPinned) {
                                Icon(
                                    imageVector = CarIcons.StarFilled,
                                    contentDescription = "ปักหมุดแอปโปรด",
                                    tint = DashboardColors.AccentGold,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(14.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppIconBitmap(
                                    packageName = app.componentKey,
                                    label = app.label,
                                    appRepository = appRepository,
                                    size = if (isCompact) 54.dp else 60.dp,
                                    cornerRadius = 16.dp
                                )
                                Text(
                                    text = app.label,
                                    color = Color.White,
                                    fontSize = if (isCompact) 12.5.sp else 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    minLines = 2,
                                    lineHeight = 16.sp,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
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
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val bg = if (accent) {
        Brush.horizontalGradient(listOf(Color(0x55E86F38), Color(0x55C94B5F)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF1C223A), Color(0xFF1C223A)))
    }
    val border = rememberLiquidGlassBorder(if (accent) 0.28f else 0.16f, 0.04f)
    PressableScale(onClick = onClick, shape = CircleShape) {
        Box(
            modifier = Modifier
                .height(40.dp)
                .background(bg)
                .border(0.75.dp, border, CircleShape)
                .padding(horizontal = 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FavoriteQuickActionDialog(
    slotIndex: Int,
    app: InstalledApp?,
    onChangeApp: () -> Unit,
    onMoveToFront: () -> Unit,
    onClearSlot: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8080A14))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF15192B))
                .border(0.75.dp, rememberLiquidGlassBorder(0.20f, 0.04f), RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = app?.label ?: "ช่องแอปโปรดที่ ${slotIndex + 1}",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            DialogActionItem("เปลี่ยนแอปในช่องนี้", onClick = onChangeApp)
            if (app != null && slotIndex > 0) {
                DialogActionItem("ย้ายไปช่องแรก", onClick = onMoveToFront)
            }
            if (app != null) {
                DialogActionItem("นำออกจากแอปโปรด", danger = true, onClick = onClearSlot)
            }
            DialogActionItem("ยกเลิก", subtle = true, onClick = onDismiss)
        }
    }
}

@Composable
private fun DialogActionItem(
    label: String,
    danger: Boolean = false,
    subtle: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        danger -> Color(0x38FF5D5D)
        subtle -> Color(0x18FFFFFF)
        else -> Color(0xFF222844)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            color = if (danger) Color(0xFFFFB4B4) else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AppPickerDialog(
    title: String,
    apps: List<InstalledApp>,
    appRepository: AppRepository,
    onPick: (InstalledApp) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8080A14))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .fillMaxHeight(0.82f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF131729))
                .border(0.75.dp, rememberLiquidGlassBorder(0.20f, 0.04f), RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x26FFFFFF))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CarIcons.Close,
                        contentDescription = "ปิด",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1D223A))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text("ค้นหาแอป...", color = DashboardColors.TextMuted, fontSize = 13.5.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(DashboardColors.SunsetStart),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.componentKey }) { app ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1B2038))
                            .clickable { onPick(app) }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppIconBitmap(
                            packageName = app.componentKey,
                            label = app.label,
                            appRepository = appRepository,
                            size = 46.dp,
                            cornerRadius = 12.dp
                        )
                        Text(
                            text = app.label,
                            color = Color.White,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsStatusDialog(
    hasLocation: Boolean,
    hasMediaAccess: Boolean,
    isDefaultHome: Boolean,
    onRequestLocation: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8080A14))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF15192B))
                .border(0.75.dp, rememberLiquidGlassBorder(0.20f, 0.04f), RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "สถานะสิทธิ์ของแอป",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            PermissionRow(
                title = "พิกัด GPS (ความเร็วและอากาศ)",
                granted = hasLocation,
                actionLabel = "อนุญาต",
                onAction = onRequestLocation
            )
            if (BuildConfig.HAS_MEDIA_LISTENER) {
                PermissionRow(
                    title = "อ่านเพลงจากแถบแจ้งเตือน (รุ่นเต็ม)",
                    granted = hasMediaAccess,
                    actionLabel = "เปิดตั้งค่า",
                    onAction = onOpenNotificationSettings
                )
            }
            PermissionRow(
                title = "หน้าหลักเริ่มต้น (Default Home)",
                granted = isDefaultHome,
                actionLabel = "ตั้งค่า",
                onAction = onOpenHomeSettings
            )
            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .height(38.dp)
                    .clip(CircleShape)
                    .background(Color(0x28FFFFFF))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("ปิด", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            }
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
            .background(Color(0xFF1D2238))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (granted) "พร้อมใช้งานแล้ว" else "ยังไม่ได้ตั้งค่า",
                color = if (granted) DashboardColors.OnlineGreen else DashboardColors.AccentGold,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .height(34.dp)
                .clip(CircleShape)
                .background(if (granted) Color(0x22FFFFFF) else DashboardColors.SunsetStart)
                .clickable(onClick = onAction)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(actionLabel, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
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
                .background(Color.White.copy(alpha = 0.16f))
        )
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
            .border(0.75.dp, rememberLiquidGlassBorder(0.18f, 0.04f), RoundedCornerShape(14.dp))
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
