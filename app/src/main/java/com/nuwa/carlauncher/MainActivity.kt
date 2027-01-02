package com.nuwa.carlauncher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.location.Location
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.content.ComponentCallbacks2
import android.os.Build
import androidx.lifecycle.Lifecycle
import android.os.Bundle
import android.os.StrictMode
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.nuwa.carlauncher.data.AdaptiveGpsPolicy
import com.nuwa.carlauncher.data.AppRepository
import com.nuwa.carlauncher.data.BackoffPolicy
import com.nuwa.carlauncher.data.CarSpot
import com.nuwa.carlauncher.data.CarSpotPolicy
import com.nuwa.carlauncher.data.MemoryBudget
import com.nuwa.carlauncher.data.NetworkState
import com.nuwa.carlauncher.data.PackageChangePolicy
import com.nuwa.carlauncher.data.WeatherDisplay
import com.nuwa.carlauncher.media.MediaUiState
import com.nuwa.carlauncher.ui.ClockUiState
import com.nuwa.carlauncher.ui.VolumeUiState
import com.nuwa.carlauncher.data.DashboardFormatters
import com.nuwa.carlauncher.data.DriveModeTracker
import com.nuwa.carlauncher.data.FavoriteSlotsCodec
import com.nuwa.carlauncher.data.InstalledApp
import com.nuwa.carlauncher.data.LauncherPrefs
import com.nuwa.carlauncher.data.LauncherThemeMode
import com.nuwa.carlauncher.data.SettingsBackup
import com.nuwa.carlauncher.data.SmartShortcuts
import com.nuwa.carlauncher.data.SpeedVolumeLevel
import com.nuwa.carlauncher.data.SystemStatusManager
import com.nuwa.carlauncher.data.WeatherService
import com.nuwa.carlauncher.data.WhatsNew
import com.nuwa.carlauncher.media.CarVolume
import com.nuwa.carlauncher.media.MediaControllerManager
import com.nuwa.carlauncher.media.SpeedVolumeController
import com.nuwa.carlauncher.media.ToneEqualizerController
import com.nuwa.carlauncher.ui.LauncherScreen
import com.nuwa.carlauncher.ui.LauncherUiState
import com.nuwa.carlauncher.update.ApkInstaller
import com.nuwa.carlauncher.update.AutoInstall
import com.nuwa.carlauncher.update.AutoInstallStep
import com.nuwa.carlauncher.update.UpdateCheckResult
import com.nuwa.carlauncher.update.UpdateChecker
import com.nuwa.carlauncher.update.UpdateClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var prefs: LauncherPrefs
    private lateinit var appRepository: AppRepository
    private lateinit var weatherService: WeatherService
    private lateinit var statusManager: SystemStatusManager
    private lateinit var mediaManager: MediaControllerManager
    private lateinit var audioManager: AudioManager
    private lateinit var updateClient: UpdateClient

    private var uiState by mutableStateOf(LauncherUiState())
    // Isolated leaf states so clock, network, weather, speed, media, and volume updates ONLY recompose their own card.
    private var liveSpeedKmh by mutableStateOf<Int?>(null)
    private var clockState by mutableStateOf(ClockUiState())
    private var networkState by mutableStateOf(NetworkState.OFFLINE)
    private var weatherState by mutableStateOf<WeatherDisplay?>(null)
    private var mediaState by mutableStateOf(MediaUiState())
    private var volumeState by mutableStateOf(VolumeUiState())
    private var showDrawer by mutableStateOf(false)
    private var showWhatsNew by mutableStateOf(false)
    private var showCockpitSettings by mutableStateOf(false)
    private var showDuplicateCleanup by mutableStateOf(false)
    private var showUpdateDialog by mutableStateOf(false)
    private var usePreloadedUpdate by mutableStateOf(false)

    private var hasResumedOnce = false
    private lateinit var toneController: ToneEqualizerController
    private lateinit var carVolume: CarVolume
    private lateinit var speedVolume: SpeedVolumeController
    private val driveMode = DriveModeTracker()
    private val gpsPolicy = AdaptiveGpsPolicy()
    private val updateBackoff = BackoffPolicy(UPDATE_RETRY_MS, UPDATE_RETRY_MAX_MS)
    private var driveTickJob: Job? = null
    private var carSpot by mutableStateOf<CarSpot?>(null)
    private var savedSpot: CarSpot? = null
    private var savedSpotAtMs = 0L
    private var wasMovingForSpot = false
    private var lastSpeedFixElapsedMs = 0L
    private var weatherJob: Job? = null
    private var reloadAppsJob: Job? = null
    private var updatePromptJob: Job? = null
    private var silentInstallJob: Job? = null
    private var autoPlayTriggered = false
    private var timeReceiverRegistered = false
    private var packageReceiverRegistered = false
    private var lastNonZeroVolume = 5
    private var lastNonZeroDimmer = 35
    private var autoUpdateJob: Job? = null
    private var stoppedSinceMs: Long? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        uiState = uiState.copy(hasLocationPermission = granted)
        if (granted) {
            statusManager.startLocationUpdates()
        } else {
            Toast.makeText(
                this,
                "ยังไม่ได้อนุญาตพิกัด — ความเร็วและอากาศจะเว้นว่างไว้",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val json = SettingsBackup.encode(
                        SettingsBackup.fromPrefs(prefs, BuildConfig.VERSION_NAME)
                    )
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            Toast.makeText(
                this@MainActivity,
                if (ok) "ส่งออกไฟล์สำรองการตั้งค่าเรียบร้อย" else "ส่งออกไฟล์สำรองไม่สำเร็จ",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(4096)
                        var total = 0
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > 512 * 1024) return@use null
                            out.write(buf, 0, n)
                        }
                        SettingsBackup.decode(out.toString("UTF-8"))
                    }
                }.getOrNull()
            }
            if (parsed != null) {
                SettingsBackup.applyToPrefs(prefs, parsed)
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (parsed.nightDimmerPercent > 0) {
                    lastNonZeroDimmer = parsed.nightDimmerPercent
                }
                uiState = uiState.copy(
                    favoriteSlots = prefs.getFavoriteSlots(),
                    hiddenPackages = prefs.getHiddenPackages(),
                    themeMode = parsed.themeMode,
                    isNightActive = parsed.themeMode.resolveDark(hour),
                    autoPlayMusic = parsed.autoPlayMusic,
                    navPackage = parsed.navPackage,
                    preferredYoutubePackage = prefs.preferredYoutubePackage,
                    nightDimmerPercent = parsed.nightDimmerPercent,
                    speedAlertLimitKmh = parsed.speedAlertLimitKmh,
                    autoCheckUpdates = parsed.autoCheckUpdates,
                    autoDownloadWifi = parsed.autoDownloadWifi,
                    driveModeAuto = parsed.driveModeAuto
                )
                driveMode.autoEnabled = parsed.driveModeAuto
                applySpeedVolumeLevel(parsed.speedVolumeLevel)
                reloadInstalledApps()
                Toast.makeText(this@MainActivity, "นำเข้าการตั้งค่าเรียบร้อยแล้ว", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@MainActivity, "ไฟล์สำรองไม่ถูกต้องหรือเสียหาย", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshClockAndTheme()
        }
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val changedPkg = intent?.data?.schemeSpecificPart
            val changedComponents = intent?.getStringArrayExtra(Intent.EXTRA_CHANGED_COMPONENT_NAME_LIST)
            if (!PackageChangePolicy.shouldReload(intent?.action, changedPkg, packageName, changedComponents)) {
                return
            }
            appRepository.clearIconCache()
            reloadInstalledApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        runCatching {
            window.statusBarColor = AndroidColor.TRANSPARENT
            window.navigationBarColor = AndroidColor.TRANSPARENT
        }
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = false
        insetsController.isAppearanceLightNavigationBars = false

        prefs = LauncherPrefs(this)
        appRepository = AppRepository(this)
        weatherService = WeatherService(prefs)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        toneController = ToneEqualizerController(prefs.toneStore)
        carVolume = CarVolume(this, audioManager).apply { forceMcu = prefs.volumeViaMcu }
        speedVolume = SpeedVolumeController(
            getVolume = { carVolume.streamVolume },
            getMax = { carVolume.maxVolume },
            setVolume = { carVolume.setStream(it) },
            loadState = { prefs.speedVolumeState },
            saveState = { prefs.speedVolumeState = it }
        )
        driveMode.autoEnabled = prefs.driveModeAuto
        savedSpot = prefs.carSpot
        carSpot = savedSpot
        updateClient = UpdateClient(applicationContext)

        val savedDimmer = prefs.getNightDimmerPercent()
        if (savedDimmer > 0) lastNonZeroDimmer = savedDimmer

        statusManager = SystemStatusManager(
            context = this,
            onNetworkChanged = { net ->
                runOnUiThread {
                    if (networkState != net) {
                        networkState = net
                    }
                    if (net.isOnline) {
                        weatherService.resetBackoff()
                        updateBackoff.reset()
                        // Wi-Fi often connects long after the head unit has started.
                        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) maybeRunAutoUpdateCheck()
                    }
                }
            },
            onLocationChanged = { location, isLive ->
                val speedMps = if (isLive && location.hasSpeed()) location.speed else null
                val accuracyM = if (location.hasAccuracy()) location.accuracy else null
                if (speedMps != null) onSpeed(speedMps, accuracyM)
                rememberCarSpot(location, isLive)
                refreshWeather(location.latitude, location.longitude)
            }
        )

        mediaManager = MediaControllerManager(this) { nextMedia ->
            runOnUiThread {
                if (mediaState != nextMedia) {
                    mediaState = nextMedia
                }
            }
        }

        val cal = Calendar.getInstance()
        val themeMode = prefs.getThemeMode()
        val initClock = DashboardFormatters.formatClock(cal)
        val initDate = DashboardFormatters.formatThaiDate(cal)
        val initNet = statusManager.readCurrentNetworkState()
        val initWeather = weatherService.getValidCachedWeather() ?: weatherService.getLastKnownWeather()
        clockState = ClockUiState(initClock, initDate)
        networkState = initNet
        weatherState = initWeather
        uiState = LauncherUiState(
            clockText = DashboardFormatters.formatClock(cal),
            dateText = DashboardFormatters.formatThaiDate(cal),
            networkState = statusManager.readCurrentNetworkState(),
            speedKmh = null,
            speedText = DashboardFormatters.formatSpeedKmh(null),
            hasLocationPermission = statusManager.hasLocationPermission(),
            weather = weatherService.getValidCachedWeather() ?: weatherService.getLastKnownWeather(),
            favoriteSlots = prefs.getFavoriteSlots(),
            hiddenPackages = prefs.getHiddenPackages(),
            autoPlayMusic = prefs.isAutoPlayMusic(),
            themeMode = themeMode,
            isNightActive = themeMode.resolveDark(cal.get(Calendar.HOUR_OF_DAY)),
            navPackage = prefs.getNavigationPackage(),
            preferredYoutubePackage = prefs.preferredYoutubePackage,
            isDefaultHome = checkIsDefaultHome(),
            nightDimmerPercent = savedDimmer,
            speedAlertLimitKmh = prefs.getSpeedAlertLimitKmh(),
            autoCheckUpdates = prefs.isAutoCheckUpdates(),
            autoDownloadWifi = prefs.isAutoDownloadWifi(),
            driveModeAuto = prefs.driveModeAuto,
            speedVolumeLevel = prefs.speedVolumeLevel,
            headUnitLabel = carVolume.headUnit?.label
        )
        syncVolumeState()

        if (WhatsNew.shouldShowWhatsNew(prefs.getLastSeenVersionCode(), BuildConfig.VERSION_CODE)) {
            showWhatsNew = true
        }

        // Back button closes the topmost modal cleanly instead of exiting the launcher
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    uiState.screenBlackout -> setScreenBlackout(false)
                    showWhatsNew -> dismissWhatsNew()
                    showCockpitSettings -> showCockpitSettings = false
                    showDuplicateCleanup -> showDuplicateCleanup = false
                    showUpdateDialog -> showUpdateDialog = false
                    showDrawer -> showDrawer = false
                    uiState.driveMode -> exitDriveMode()
                }
            }
        })

        reloadInstalledApps()

        setContent {
            LauncherScreen(
                state = uiState,
                appRepository = appRepository,
                showDrawer = showDrawer,
                showWhatsNew = showWhatsNew,
                showCockpitSettings = showCockpitSettings,
                showDuplicateCleanup = showDuplicateCleanup,
                showUpdateDialog = showUpdateDialog,
                onSetShowDrawer = { showDrawer = it },
                onShowWhatsNew = { showWhatsNew = true },
                onDismissWhatsNew = { dismissWhatsNew() },
                onShowCockpitSettings = { showCockpitSettings = true },
                onDismissCockpitSettings = { showCockpitSettings = false },
                onShowDuplicateCleanup = { showDuplicateCleanup = true },
                onDismissDuplicateCleanup = { showDuplicateCleanup = false },
                onShowUpdateDialog = ::openUpdate,
                onDismissUpdateDialog = { showUpdateDialog = false },
                usePreloadedUpdate = usePreloadedUpdate,
                onDismissAutoUpdateBanner = { dismissAutoUpdateBanner() },
                onLaunchApp = { pkg -> appRepository.launchApp(pkg) },
                onLaunchCarShortcut = { app, label ->
                    if (app != null) {
                        appRepository.launchApp(app)
                    } else {
                        Toast.makeText(this, "ไม่พบแอป $label ในเครื่อง", Toast.LENGTH_SHORT).show()
                    }
                },
                onLaunchNavigation = { appRepository.launchNavigation(uiState.navPackage) },
                onOpenUrl = { url -> openExternalUrl(url) },
                onOpenSystemEq = { openSystemAudioEffectPanel() },
                onToggleAutoPlay = {
                    val next = !uiState.autoPlayMusic
                    prefs.setAutoPlayMusic(next)
                    uiState = uiState.copy(autoPlayMusic = next)
                },
                onOpenHomeSettings = { openHomeSettings() },
                onOpenNotificationSettings = { mediaManager.openMediaSetup() },
                onRequestLocationPermission = { requestLocationPermission() },
                onCycleThemeMode = { applyThemeMode(uiState.themeMode.next()) },
                onSetThemeMode = { mode -> applyThemeMode(mode) },
                onSetNightDimmer = { pct -> applyNightDimmer(pct) },
                onToggleNightDimmerQuick = { toggleNightDimmerQuick() },
                onSetScreenBlackout = { off -> setScreenBlackout(off) },
                onSetSpeedAlertLimit = { limit ->
                    prefs.setSpeedAlertLimitKmh(limit)
                    uiState = uiState.copy(speedAlertLimitKmh = prefs.getSpeedAlertLimitKmh())
                },
                onToggleAutoCheckUpdates = { enabled ->
                    prefs.setAutoCheckUpdates(enabled)
                    uiState = uiState.copy(autoCheckUpdates = enabled)
                },
                onToggleAutoDownloadWifi = { enabled ->
                    prefs.setAutoDownloadWifi(enabled)
                    uiState = uiState.copy(autoDownloadWifi = enabled)
                },
                onVolumeDown = { adjustVolumeStep(up = false) },
                onVolumeToggleMute = { toggleMute() },
                onVolumeUp = { adjustVolumeStep(up = true) },
                onExportBackup = { startExportBackup() },
                onImportBackup = { startImportBackup() },
                onMediaPrev = { mediaManager.skipPrevious() },
                onMediaPlayPause = { mediaManager.playPause() },
                onMediaNext = { mediaManager.skipNext() },
                onOpenMediaApp = {
                    val pkg = mediaState.packageName
                    if (!pkg.isNullOrBlank()) {
                        appRepository.launchApp(pkg)
                    } else {
                        mediaManager.openPreferredMusicApp()
                    }
                },
                onSetFavoriteSlot = { slotIdx, pkg ->
                    prefs.setFavoriteSlot(slotIdx, pkg)
                    uiState = uiState.copy(favoriteSlots = prefs.getFavoriteSlots())
                },
                onMoveFavoriteToFront = { slotIdx ->
                    val updated = prefs.moveFavoriteToFront(slotIdx)
                    uiState = uiState.copy(favoriteSlots = updated)
                },
                onTogglePinFavorite = { pkg -> togglePinFavorite(pkg) },
                onToggleHideApp = { pkg -> toggleHideApp(pkg) },
                onHideMultipleApps = { pkgs -> hideMultipleApps(pkgs) },
                onUnhideAllApps = { unhideAllApps() },
                onSetPreferredYoutube = { pkg ->
                    prefs.preferredYoutubePackage = pkg
                    uiState = uiState.copy(preferredYoutubePackage = prefs.preferredYoutubePackage)
                },
                onSetVolume = { fraction ->
                    val target = (fraction * carVolume.maxVolume).roundToInt()
                    if (target != carVolume.streamVolume) {
                        runCatching { carVolume.setStream(target) }
                        syncVolumeState()
                    }
                },
                carSpot = { carSpot },
                onOpenDriveMode = {
                    driveMode.open()
                    syncDriveMode()
                },
                onExitDriveMode = { exitDriveMode() },
                onSetDriveModeAuto = { enabled ->
                    prefs.driveModeAuto = enabled
                    driveMode.autoEnabled = enabled
                    uiState = uiState.copy(driveModeAuto = enabled)
                    syncDriveMode()
                },
                onSetSpeedVolume = { level -> applySpeedVolumeLevel(level) },
                onSetVolumeViaMcu = { enabled ->
                    speedVolume.undo()
                    prefs.volumeViaMcu = enabled
                    carVolume.forceMcu = enabled
                    syncVolumeState()
                },
                onVolumeChanged = { syncVolumeState() },
                speedProvider = { liveSpeedKmh },
                clockProvider = { clockState },
                networkProvider = { networkState },
                weatherProvider = { weatherState },
                mediaProvider = { mediaState },
                volumeProvider = { volumeState },
                toneController = toneController,
                onSetNavigationApp = { pkg ->
                    prefs.setNavigationPackage(pkg)
                    uiState = uiState.copy(navPackage = pkg)
                    Toast.makeText(this, "ตั้งแอปนำทางเรียบร้อย", Toast.LENGTH_SHORT).show()
                }
            )
        }

        if (prefs.isAutoPlayMusic() && !autoPlayTriggered) {
            autoPlayTriggered = true
            lifecycleScope.launch {
                delay(2500L)
                mediaManager.triggerAutoPlayIfIdle()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        registerReceivers()
        statusManager.startNetworkMonitor()
        mediaManager.start()
    }

    override fun onResume() {
        super.onResume()
        // Only reload installed apps if packages actually changed while the launcher was stopped.
        val firstResume = !hasResumedOnce
        if (hasResumedOnce && (uiState.installedApps.isEmpty() || appRepository.hasPackagesChangedSinceLastCheck())) {
            appRepository.clearIconCache()
            reloadInstalledApps()
        }
        hasResumedOnce = true
        stoppedSinceMs = null
        gpsPolicy.reset()
        refreshClockAndTheme()
        speedVolume.recover()
        syncVolumeState()
        toneController.restoreSaved()
        val hasLoc = statusManager.hasLocationPermission()
        val isDefault = checkIsDefaultHome()
        if (uiState.hasLocationPermission != hasLoc || uiState.isDefaultHome != isDefault) {
            uiState = uiState.copy(
                hasLocationPermission = hasLoc,
                isDefaultHome = isDefault
            )
        }
        if (hasLoc) {
            statusManager.startLocationUpdates()
        }
        driveTickJob?.cancel()
        driveTickJob = lifecycleScope.launch {
            // Handles speed signal timeout, drive-mode idle exit, and parked auto-update prompts
            // with adaptive cadence so a parked idle screen uses minimal CPU.
            while (true) {
                val speed = liveSpeedKmh
                val now = SystemClock.elapsedRealtime()
                if (speed != null && lastSpeedFixElapsedMs > 0L && now - lastSpeedFixElapsedMs >= SPEED_TIMEOUT_MS) {
                    clearSpeed()
                }
                val currentSpeed = liveSpeedKmh
                if (currentSpeed == null || currentSpeed <= DriveModeTracker.STOPPED_KMH) {
                    updateDriveMode(currentSpeed)
                }
                promptUpdateWhenParked(currentSpeed)
                val nextDelay = when {
                    (liveSpeedKmh ?: 0) > DriveModeTracker.STOPPED_KMH -> SPEED_WATCH_TICK_MS
                    liveSpeedKmh != null || uiState.driveMode || hasPendingUpdatePrompt() -> DRIVE_TICK_MS
                    else -> IDLE_TICK_MS
                }
                delay(nextDelay)
            }
        }
        mediaManager.refresh()
        maybeRunAutoUpdateCheck()
        // The home app is restarted by Android after an update, so starting up is the least noticeable moment.
        if (firstResume) {
            if (uiState.isDefaultHome) installSilently()
            promptUpdateWhenParked(null)
        }
    }

    override fun onPause() {
        super.onPause()
        driveTickJob?.cancel()
        driveTickJob = null
        updatePromptJob?.cancel()
        updatePromptJob = null
        statusManager.stopLocationUpdates()
        gpsPolicy.reset()
        clearSpeed()
        speedVolume.undo()
        saveCarSpot()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        MemoryBudget.trimTargetForLevel(level)?.let { target ->
            appRepository.trimIconCache(target)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setScreenBlackout(false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Another window (e.g. a reverse-camera or call screen) must never appear at blackout brightness.
        if (!hasFocus) setScreenBlackout(false)
    }

    override fun onDestroy() {
        toneController.release()
        super.onDestroy()
    }

    override fun onStop() {
        super.onStop()
        setScreenBlackout(false)
        // Updating restarts the app and drops its tone, so with a tone on it waits for the next start.
        if (!isChangingConfigurations && !toneController.canCompare) installSilently()
        unregisterReceivers()
        statusManager.stopNetworkMonitor()
        mediaManager.stop()
    }

    private fun onSpeed(speedMps: Float, accuracyM: Float?) {
        val kmh = DashboardFormatters.speedMpsToKmh(speedMps) ?: return
        if (!AdaptiveGpsPolicy.isAcceptableSpeedFix(accuracyM, kmh)) return
        val now = SystemClock.elapsedRealtime()
        lastSpeedFixElapsedMs = now
        val desiredInterval = gpsPolicy.onSpeedFix(kmh, now)
        statusManager.updateGpsInterval(desiredInterval)
        if (AdaptiveGpsPolicy.shouldEmitSpeed(liveSpeedKmh, kmh)) {
            liveSpeedKmh = kmh
        }
        updateDriveMode(kmh)
        if (!volumeState.volumeViaMcu && uiState.speedVolumeLevel != SpeedVolumeLevel.OFF) {
            val before = carVolume.streamVolume
            speedVolume.onSpeed(kmh, uiState.speedVolumeLevel)
            if (carVolume.streamVolume != before) syncVolumeState()
        }
    }

    private fun updateDriveMode(speedKmh: Int?) {
        driveMode.update(speedKmh, SystemClock.elapsedRealtime())
        syncDriveMode()
    }

    private fun syncDriveMode() {
        if (uiState.driveMode != driveMode.active) uiState = uiState.copy(driveMode = driveMode.active)
    }

    private fun exitDriveMode() {
        driveMode.dismiss()
        syncDriveMode()
    }

    private fun applySpeedVolumeLevel(level: SpeedVolumeLevel) {
        prefs.speedVolumeLevel = level
        if (level == SpeedVolumeLevel.OFF) speedVolume.undo()
        uiState = uiState.copy(speedVolumeLevel = level)
        syncVolumeState()
    }

    private fun rememberCarSpot(location: Location, isLive: Boolean) {
        val accuracy = if (location.hasAccuracy()) location.accuracy else UNKNOWN_ACCURACY_M
        val spot = CarSpot(location.latitude, location.longitude, location.time, accuracy)
        if (carSpot?.shouldBeReplacedBy(spot, isLive) == false) return
        carSpot = spot
        val stopped = (liveSpeedKmh ?: 0) <= DriveModeTracker.STOPPED_KMH
        val transitionedToStopped = wasMovingForSpot && stopped
        wasMovingForSpot = !stopped
        val now = SystemClock.elapsedRealtime()
        if (CarSpotPolicy.shouldSave(spot, savedSpot, stopped, transitionedToStopped, now, savedSpotAtMs)) {
            saveCarSpot()
        }
    }

    private fun saveCarSpot() {
        val spot = carSpot ?: return
        if (spot == savedSpot) return
        savedSpot = spot
        savedSpotAtMs = SystemClock.elapsedRealtime()
        prefs.carSpot = spot
    }

    private fun clearSpeed() {
        lastSpeedFixElapsedMs = 0L
        if (liveSpeedKmh != null) {
            liveSpeedKmh = null
        }
    }

    /** Pure-memory cache + backoff gate prevents coroutine & SharedPreferences churn on GPS fixes. */
    private fun refreshWeather(lat: Double, lon: Double) {
        if (!networkState.isOnline || weatherJob?.isActive == true) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        if (!weatherService.shouldAttemptFetch(lat, lon, isOnline = true, nowWallMs = nowWall, nowElapsedMs = nowElapsed)) {
            return
        }
        weatherJob = lifecycleScope.launch {
            val weather = weatherService.fetchIfNeeded(
                lat = lat,
                lon = lon,
                isOnline = true,
                nowMs = nowWall,
                nowElapsedMs = nowElapsed
            )
            if (weather != null && weather != weatherState) {
                weatherState = weather
            }
        }
    }

    private fun setScreenBlackout(off: Boolean) {
        if (uiState.screenBlackout == off) return
        uiState = uiState.copy(screenBlackout = off)
        window.attributes = window.attributes.apply {
            screenBrightness = if (off) {
                BLACKOUT_BRIGHTNESS
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        if (off) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun applyThemeMode(mode: LauncherThemeMode) {
        prefs.setThemeMode(mode)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        uiState = uiState.copy(
            themeMode = mode,
            isNightActive = mode.resolveDark(hour)
        )
    }

    private fun applyNightDimmer(percent: Int) {
        val clamped = percent.coerceIn(0, LauncherPrefs.MAX_DIMMER_PERCENT)
        if (clamped > 0) lastNonZeroDimmer = clamped
        prefs.setNightDimmerPercent(clamped)
        uiState = uiState.copy(nightDimmerPercent = clamped)
    }

    private fun toggleNightDimmerQuick() {
        val target = if (uiState.nightDimmerPercent > 0) 0 else lastNonZeroDimmer.coerceIn(20, 60)
        applyNightDimmer(target)
    }

    private fun syncVolumeState() {
        val cur = carVolume.streamVolume
        if (cur > 0) lastNonZeroVolume = cur
        val pct = carVolume.percent()
        val muted = cur == 0
        val viaMcu = carVolume.isMcuControlled
        val forcedMcu = carVolume.forceMcu
        val next = VolumeUiState(
            volumePercent = pct,
            isMuted = muted,
            volumeViaMcu = viaMcu,
            volumeForcedToMcu = forcedMcu
        )
        if (volumeState != next) {
            volumeState = next
        }
    }

    private fun adjustVolumeStep(up: Boolean) {
        val worked = runCatching { carVolume.step(up) }.getOrDefault(false)
        syncVolumeState()
        if (!worked) {
            Toast.makeText(this, "จอเครื่องนี้ไม่ให้แอปปรับเสียง กรุณาใช้ปุ่มเสียงของจอ", Toast.LENGTH_SHORT).show()
        } else if (carVolume.isMcuControlled) {
            // The MCU reports its new level a moment after the command.
            lifecycleScope.launch {
                delay(MCU_SETTLE_MS)
                syncVolumeState()
            }
        }
    }

    private fun toggleMute() {
        runCatching {
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (maxVol <= 0) return
            val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
            val target = if (cur > 0) {
                lastNonZeroVolume = cur
                0
            } else {
                lastNonZeroVolume.coerceIn(1, maxVol)
            }
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            syncVolumeState()
        }.onFailure {
            Toast.makeText(this, "ระบบไม่อนุญาตให้ปิด/เปิดเสียงในขณะนี้", Toast.LENGTH_SHORT).show()
        }
    }

    private fun maybeRunAutoUpdateCheck() {
        if (autoUpdateJob?.isActive == true) return
        val nowMs = System.currentTimeMillis()
        // The banner of a downloaded update is not stored, so ask again after a restart.
        val readyIsWaiting = prefs.getReadyApkVersionCode() > BuildConfig.VERSION_CODE && uiState.autoUpdateRelease == null &&
            prefs.getReadyApkVersionCode() != prefs.getDismissedUpdateVersionCode()
        val lastCheckMs = if (readyIsWaiting) 0L else prefs.getLastUpdateCheckMs()
        if (!UpdateChecker.shouldAutoCheck(prefs.isAutoCheckUpdates(), lastCheckMs, nowMs)) return
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!updateBackoff.canAttempt(nowElapsed)) return
        val net = statusManager.readCurrentNetworkState()
        if (!net.isOnline) return

        autoUpdateJob = lifecycleScope.launch {
            try {
                val flavor = BuildConfig.FLAVOR_CHANNEL
                val remote = updateClient.checkForUpdate(flavor)
                updateBackoff.recordSuccess()
                prefs.setLastUpdateCheckMs(nowMs)
                when (UpdateChecker.evaluate(remote, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)) {
                    is UpdateCheckResult.UpToDate -> {
                        withContext(Dispatchers.IO) { updateClient.clearStaleFiles(null) }
                        prefs.setReadyApk(0, null)
                        if (uiState.autoUpdateRelease != null || uiState.autoUpdateFile != null || uiState.isAutoUpdateFileReady) {
                            uiState = uiState.copy(autoUpdateRelease = null, autoUpdateFile = null, isAutoUpdateFileReady = false)
                        }
                    }
                    is UpdateCheckResult.UpdateAvailable -> {
                        val remoteCode = remote.versionCode ?: 0
                        if (remoteCode > 0 && remoteCode == prefs.getDismissedUpdateVersionCode()) return@launch
                        uiState = uiState.copy(autoUpdateRelease = remote)

                        val cached = updateClient.cachedApk(remote.apk.fileName)
                        val alreadyVerified = withContext(Dispatchers.IO) {
                            cached.isFile && UpdateChecker.verifyFile(cached, remote.apk.sha256)
                        }
                        if (alreadyVerified) {
                            prefs.setReadyApk(remoteCode, cached.name)
                            uiState = uiState.copy(
                                autoUpdateRelease = remote,
                                autoUpdateFile = cached,
                                isAutoUpdateFileReady = true
                            )
                            return@launch
                        }

                        if (prefs.isAutoDownloadWifi() && mayDownload(remote.apk.sizeBytes)) {
                            withContext(Dispatchers.IO) { updateClient.clearStaleFiles(null) }
                            val downloaded: File = updateClient.downloadApk(remote.apk) {}
                            val fileReady = withContext(Dispatchers.IO) { downloaded.isFile }
                            prefs.setReadyApk(remoteCode, downloaded.name)
                            uiState = uiState.copy(
                                autoUpdateRelease = remote,
                                autoUpdateFile = downloaded,
                                isAutoUpdateFileReady = fileReady
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                updateBackoff.recordFailure(SystemClock.elapsedRealtime())
                // Silent by design: never spam error Toasts on automatic checks
            }
        }
    }

    /** A phone hotspot counts as metered, but the launcher itself is only about 2 MB. */
    private fun mayDownload(sizeBytes: Long): Boolean =
        statusManager.isUnmeteredNetwork() || sizeBytes in 1..SMALL_UPDATE_BYTES

    private fun nextAutoInstallStep(): AutoInstallStep = AutoInstall.nextStep(
        enabled = prefs.isAutoCheckUpdates() && prefs.isAutoDownloadWifi(),
        canInstall = ApkInstaller.canInstallPackages(this),
        silentSupported = AutoInstall.silentSupported,
        currentCode = BuildConfig.VERSION_CODE,
        readyCode = prefs.getReadyApkVersionCode(),
        dismissedCode = prefs.getDismissedUpdateVersionCode(),
        silentTriedCode = prefs.silentInstallTried,
        promptTriedCode = prefs.promptInstallTried
    )

    private fun hasPendingUpdatePrompt(): Boolean = nextAutoInstallStep() == AutoInstallStep.PROMPT

    /** Validates the ready APK completely off the Main Thread with metadata caching. */
    private suspend fun readyUpdateAsync(step: AutoInstallStep): File? {
        val code = prefs.getReadyApkVersionCode()
        if (nextAutoInstallStep() != step) return null
        val file = prefs.getReadyApkFileName()?.let { updateClient.cachedApk(it) } ?: return null
        val valid = AutoInstall.isUpdateFileAsync(applicationContext, file, code)
        return file.takeIf { valid }
    }

    private fun installSilently() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (silentInstallJob?.isActive == true) return
        if (nextAutoInstallStep() != AutoInstallStep.SILENT) return
        val app = applicationContext
        silentInstallJob = lifecycleScope.launch {
            val file = readyUpdateAsync(AutoInstallStep.SILENT) ?: return@launch
            prefs.silentInstallTried = prefs.getReadyApkVersionCode()
            withContext(Dispatchers.IO) { runCatching { AutoInstall.installSilently(app, file) } }
        }
    }

    private fun promptUpdateWhenParked(speedKmh: Int?) {
        val now = SystemClock.elapsedRealtime()
        stoppedSinceMs = if (speedKmh != null && speedKmh <= DriveModeTracker.STOPPED_KMH) stoppedSinceMs ?: now else null
        val busy = uiState.driveMode || uiState.screenBlackout || showUpdateDialog || showWhatsNew || showCockpitSettings
        if (busy || (speedKmh ?: 0) > DriveModeTracker.STOPPED_KMH) return
        if (!AutoInstall.mayPrompt(now, stoppedSinceMs?.let { now - it })) return
        if (updatePromptJob?.isActive == true) return
        if (nextAutoInstallStep() != AutoInstallStep.PROMPT) return
        updatePromptJob = lifecycleScope.launch {
            val file = readyUpdateAsync(AutoInstallStep.PROMPT) ?: return@launch
            val stillBusy = uiState.driveMode || uiState.screenBlackout || showUpdateDialog || showWhatsNew || showCockpitSettings
            if (stillBusy || (liveSpeedKmh ?: 0) > DriveModeTracker.STOPPED_KMH) return@launch
            prefs.promptInstallTried = prefs.getReadyApkVersionCode()
            ApkInstaller.install(this@MainActivity, file)
        }
    }

    private fun openUpdate(preload: Boolean) {
        val file = uiState.autoUpdateFile
        if (preload && file != null && ApkInstaller.canInstallPackages(this) && ApkInstaller.install(this, file)) return
        usePreloadedUpdate = preload
        showUpdateDialog = true
    }

    private fun dismissAutoUpdateBanner() {
        val code = uiState.autoUpdateRelease?.versionCode ?: 0
        if (code > 0) {
            prefs.setDismissedUpdateVersionCode(code)
        }
        uiState = uiState.copy(autoUpdateRelease = null, autoUpdateFile = null, isAutoUpdateFileReady = false)
    }

    private fun startExportBackup() {
        try {
            exportBackupLauncher.launch("carlauncher-backup-v${BuildConfig.VERSION_NAME}.json")
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "เครื่องนี้ไม่มีตัวจัดการไฟล์สำหรับบันทึกเอกสาร", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "ไม่สามารถเปิดหน้าบันทึกไฟล์สำรองได้", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startImportBackup() {
        try {
            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "เครื่องนี้ไม่มีตัวจัดการไฟล์สำหรับเลือกเอกสาร", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "ไม่สามารถเปิดหน้าเลือกไฟล์สำรองได้", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dismissWhatsNew() {
        showWhatsNew = false
        prefs.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
    }

    private fun refreshClockAndTheme() {
        val cal = Calendar.getInstance()
        val mode = uiState.themeMode
        val clock = DashboardFormatters.formatClock(cal)
        val date = DashboardFormatters.formatThaiDate(cal)
        val night = mode.resolveDark(cal.get(Calendar.HOUR_OF_DAY))
        val nextClock = ClockUiState(clock, date)
        if (clockState != nextClock) {
            clockState = nextClock
        }
        if (uiState.isNightActive != night) {
            uiState = uiState.copy(isNightActive = night)
        }
    }

    private fun reloadInstalledApps() {
        reloadAppsJob?.cancel()
        reloadAppsJob = lifecycleScope.launch {
            val apps = appRepository.loadInstalledApps()
            // Keep legacy favorites, hidden apps and navigation tied to the same activity as before.
            val savedFavorites = prefs.getFavoriteSlots()
            val migratedFavorites = savedFavorites.map { it?.let(appRepository::canonicalKey) }
            if (prefs.isFavoritesInitialized() && migratedFavorites != savedFavorites) {
                prefs.setFavoriteSlots(migratedFavorites)
            }
            val savedHidden = prefs.getHiddenPackages()
            val migratedHidden = savedHidden.map(appRepository::canonicalKey).toSet()
            if (migratedHidden != savedHidden) prefs.setHiddenPackages(migratedHidden)
            val savedNav = prefs.getNavigationPackage()
            if (savedNav != null) {
                val migratedNav = appRepository.canonicalKey(savedNav)
                if (migratedNav != savedNav) prefs.setNavigationPackage(migratedNav)
            }
            val favorites = if (!prefs.isFavoritesInitialized()) {
                val initial = appRepository.buildInitialFavoriteSlots(apps)
                prefs.setFavoriteSlots(initial)
                initial
            } else {
                prefs.getFavoriteSlots()
            }
            val hidden = prefs.getHiddenPackages()
            val nav = prefs.getNavigationPackage()
            if (uiState.installedApps != apps ||
                uiState.favoriteSlots != favorites ||
                uiState.hiddenPackages != hidden ||
                uiState.navPackage != nav
            ) {
                uiState = uiState.copy(
                    installedApps = apps,
                    favoriteSlots = favorites,
                    hiddenPackages = hidden,
                    navPackage = nav
                )
            }
        }
    }

    private fun togglePinFavorite(packageName: String) {
        val slots = prefs.getFavoriteSlots().toMutableList()
        val target = com.nuwa.carlauncher.data.AppCatalog.resolve(uiState.installedApps, packageName)
        val existingIndex = slots.indexOfFirst { slot ->
            slot == packageName || (target != null &&
                com.nuwa.carlauncher.data.AppCatalog.matches(uiState.installedApps, slot, target))
        }
        if (existingIndex >= 0) {
            slots[existingIndex] = null
            prefs.setFavoriteSlots(slots)
            uiState = uiState.copy(favoriteSlots = slots)
            Toast.makeText(this, "นำออกจากแอปโปรดแล้ว", Toast.LENGTH_SHORT).show()
            return
        }
        val emptyIndex = slots.indexOfFirst { it.isNullOrBlank() }
        if (emptyIndex >= 0) {
            slots[emptyIndex] = packageName
        } else {
            slots[FavoriteSlotsCodec.SLOT_COUNT - 1] = packageName
        }
        prefs.setFavoriteSlots(slots)
        uiState = uiState.copy(favoriteSlots = slots)
        Toast.makeText(this, "ปักหมุดเป็นแอปโปรดแล้ว", Toast.LENGTH_SHORT).show()
    }

    private fun toggleHideApp(packageName: String) {
        val apps = uiState.installedApps
        val updated = com.nuwa.carlauncher.data.AppCatalog.toggleHidden(apps, prefs.getHiddenPackages(), packageName)
        prefs.setHiddenPackages(updated)
        uiState = uiState.copy(hiddenPackages = updated)
        val app = com.nuwa.carlauncher.data.AppCatalog.resolve(apps, packageName)
        val isNowHidden = if (app != null) com.nuwa.carlauncher.data.AppCatalog.isHidden(apps, updated, app)
            else packageName in updated
        Toast.makeText(
            this,
            if (isNowHidden) "ซ่อนแอปจากรายการแล้ว (กู้คืนได้ที่ 'ที่ซ่อน')" else "แสดงแอปกลับคืนแล้ว",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun hideMultipleApps(packages: Set<String>) {
        if (packages.isEmpty()) return
        val updated = prefs.addHiddenPackages(packages)
        uiState = uiState.copy(hiddenPackages = updated)
        Toast.makeText(
            this,
            "ซ่อนแอปที่เลือก ${packages.size} รายการแล้ว (กู้คืนได้ทุกเมื่อ)",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun unhideAllApps() {
        prefs.setHiddenPackages(emptySet())
        uiState = uiState.copy(hiddenPackages = emptySet())
        Toast.makeText(this, "แสดงแอปที่ซ่อนทั้งหมดกลับคืนแล้ว", Toast.LENGTH_SHORT).show()
    }

    private fun openExternalUrl(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("https://")) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "ไม่พบเบราว์เซอร์สำหรับเปิดลิงก์", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "ไม่สามารถเปิดลิงก์ได้", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSystemAudioEffectPanel() {
        val panelIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(panelIntent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                Toast.makeText(this, "ไม่พบหน้าตั้งค่าอีควอไลเซอร์ในเครื่อง", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun requestLocationPermission() {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "ไม่สามารถเปิดหน้าตั้งค่าหน้าหลักได้", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkIsDefaultHome(): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == packageName
        } catch (_: Exception) {
            false
        }
    }

    private fun registerReceivers() {
        if (!timeReceiverRegistered) {
            val timeFilter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    timeReceiver,
                    timeFilter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                timeReceiverRegistered = true
            }
        }
        if (!packageReceiverRegistered) {
            val pkgFilter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            }
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    packageReceiver,
                    pkgFilter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                packageReceiverRegistered = true
            }
        }
    }

    private fun unregisterReceivers() {
        if (timeReceiverRegistered) {
            runCatching { unregisterReceiver(timeReceiver) }
            timeReceiverRegistered = false
        }
        if (packageReceiverRegistered) {
            runCatching { unregisterReceiver(packageReceiver) }
            packageReceiverRegistered = false
        }
    }

    private companion object {
        const val SPEED_TIMEOUT_MS = 12_000L
        const val SPEED_WATCH_TICK_MS = 2_000L
        const val DRIVE_TICK_MS = 5_000L
        const val IDLE_TICK_MS = 15_000L
        const val UPDATE_RETRY_MS = 10 * 60_000L
        const val UPDATE_RETRY_MAX_MS = 60 * 60_000L
        const val SMALL_UPDATE_BYTES = 10L * 1024 * 1024
        const val MCU_SETTLE_MS = 300L
        const val UNKNOWN_ACCURACY_M = 100f

        /** Slightly above 0, because some panels stop responding to touch at exactly 0. */
        const val BLACKOUT_BRIGHTNESS = 0.01f
    }
}
