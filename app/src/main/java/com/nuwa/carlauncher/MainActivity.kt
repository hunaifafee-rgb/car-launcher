package com.nuwa.carlauncher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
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
import androidx.lifecycle.lifecycleScope
import com.nuwa.carlauncher.data.AppRepository
import com.nuwa.carlauncher.data.DashboardFormatters
import com.nuwa.carlauncher.data.FavoriteSlotsCodec
import com.nuwa.carlauncher.data.LauncherPrefs
import com.nuwa.carlauncher.data.SmartShortcuts
import com.nuwa.carlauncher.data.WeatherService
import com.nuwa.carlauncher.data.WhatsNew
import com.nuwa.carlauncher.media.MediaControllerManager
import com.nuwa.carlauncher.ui.LauncherScreen
import com.nuwa.carlauncher.ui.LauncherUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : ComponentActivity() {
    private lateinit var prefs: LauncherPrefs
    private lateinit var appRepository: AppRepository
    private lateinit var weatherService: WeatherService
    private lateinit var statusManager: com.nuwa.carlauncher.data.SystemStatusManager
    private lateinit var mediaManager: MediaControllerManager

    private var uiState by mutableStateOf(LauncherUiState())
    private var showDrawer by mutableStateOf(false)
    private var showWhatsNew by mutableStateOf(false)
    private var autoPlayTriggered = false
    private var timeReceiverRegistered = false
    private var packageReceiverRegistered = false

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

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshClockAndTheme()
        }
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            appRepository.clearIconCache()
            reloadInstalledApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge with transparent system bars where Android 8/9+ allows,
        // while LauncherScreen uses safeDrawingPadding() so content never clips under head-unit bars.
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

        statusManager = com.nuwa.carlauncher.data.SystemStatusManager(
            context = this,
            onNetworkChanged = { net ->
                runOnUiThread {
                    uiState = uiState.copy(networkState = net)
                }
            },
            onLocationChanged = { lat, lon, speedMps ->
                runOnUiThread {
                    if (speedMps != null) {
                        uiState = uiState.copy(
                            speedText = DashboardFormatters.formatSpeedKmh(speedMps)
                        )
                    }
                }
                lifecycleScope.launch {
                    val weather = weatherService.fetchIfNeeded(
                        lat = lat,
                        lon = lon,
                        isOnline = uiState.networkState.isOnline
                    )
                    if (weather != null) {
                        uiState = uiState.copy(weather = weather)
                    }
                }
            }
        )

        mediaManager = MediaControllerManager(this) { mediaState ->
            runOnUiThread {
                uiState = uiState.copy(media = mediaState)
            }
        }

        // Initial state from real preferences & cached weather
        val cal = Calendar.getInstance()
        val themeMode = prefs.getThemeMode()
        uiState = LauncherUiState(
            clockText = DashboardFormatters.formatClock(cal),
            dateText = DashboardFormatters.formatThaiDate(cal),
            networkState = statusManager.readCurrentNetworkState(),
            speedText = DashboardFormatters.formatSpeedKmh(null),
            hasLocationPermission = statusManager.hasLocationPermission(),
            weather = weatherService.getValidCachedWeather(),
            favoriteSlots = prefs.getFavoriteSlots(),
            hiddenPackages = prefs.getHiddenPackages(),
            autoPlayMusic = prefs.isAutoPlayMusic(),
            themeMode = themeMode,
            isNightActive = themeMode.resolveDark(cal.get(Calendar.HOUR_OF_DAY)),
            navPackage = prefs.getNavigationPackage(),
            isDefaultHome = checkIsDefaultHome()
        )

        // Show What's New dialog automatically once after updating to a newer versionCode
        if (WhatsNew.shouldShowWhatsNew(prefs.getLastSeenVersionCode(), BuildConfig.VERSION_CODE)) {
            showWhatsNew = true
        }

        // Back button closes What's New or App Drawer instead of exiting the launcher
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    showWhatsNew -> dismissWhatsNew()
                    showDrawer -> showDrawer = false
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
                onSetShowDrawer = { showDrawer = it },
                onShowWhatsNew = { showWhatsNew = true },
                onDismissWhatsNew = { dismissWhatsNew() },
                onLaunchApp = { pkg -> appRepository.launchApp(pkg) },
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
                onCycleThemeMode = {
                    val next = uiState.themeMode.next()
                    prefs.setThemeMode(next)
                    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    uiState = uiState.copy(
                        themeMode = next,
                        isNightActive = next.resolveDark(hour)
                    )
                },
                onMediaPrev = { mediaManager.skipPrevious() },
                onMediaPlayPause = { mediaManager.playPause() },
                onMediaNext = { mediaManager.skipNext() },
                onOpenMediaApp = {
                    val pkg = uiState.media.packageName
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
                onUnhideAllApps = { unhideAllApps() },
                onSetNavigationApp = { pkg ->
                    prefs.setNavigationPackage(pkg)
                    uiState = uiState.copy(navPackage = pkg)
                    Toast.makeText(this, "ตั้งแอปนำทางเรียบร้อย", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Auto-play music once on startup if enabled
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
        refreshClockAndTheme()
        val hasLoc = statusManager.hasLocationPermission()
        uiState = uiState.copy(
            hasLocationPermission = hasLoc,
            isDefaultHome = checkIsDefaultHome()
        )
        if (hasLoc) {
            statusManager.startLocationUpdates()
        }
        mediaManager.refresh()
    }

    override fun onPause() {
        super.onPause()
        statusManager.stopLocationUpdates()
    }

    override fun onStop() {
        super.onStop()
        unregisterReceivers()
        statusManager.stopNetworkMonitor()
        mediaManager.stop()
    }

    private fun dismissWhatsNew() {
        showWhatsNew = false
        prefs.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
    }

    private fun refreshClockAndTheme() {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        uiState = uiState.copy(
            clockText = DashboardFormatters.formatClock(cal),
            dateText = DashboardFormatters.formatThaiDate(cal),
            isNightActive = uiState.themeMode.resolveDark(hour)
        )
    }

    private fun reloadInstalledApps() {
        lifecycleScope.launch {
            val apps = appRepository.loadInstalledApps()
            val slots = if (!prefs.isFavoritesInitialized()) {
                val initial = appRepository.buildInitialFavoriteSlots(apps)
                prefs.setFavoriteSlots(initial)
                initial
            } else {
                prefs.getFavoriteSlots()
            }
            uiState = uiState.copy(
                installedApps = apps,
                favoriteSlots = slots
            )
        }
    }

    private fun togglePinFavorite(pkg: String) {
        val current = prefs.getFavoriteSlots().toMutableList()
        val existingIdx = current.indexOf(pkg)
        if (existingIdx >= 0) {
            current[existingIdx] = null
            prefs.setFavoriteSlots(current)
            uiState = uiState.copy(favoriteSlots = current)
            Toast.makeText(this, "นำออกจากแอปโปรดแล้ว", Toast.LENGTH_SHORT).show()
        } else {
            val emptyIdx = current.indexOfFirst { it == null }
            val targetIdx = if (emptyIdx >= 0) emptyIdx else FavoriteSlotsCodec.SLOT_COUNT - 1
            current[targetIdx] = pkg
            prefs.setFavoriteSlots(current)
            uiState = uiState.copy(favoriteSlots = current)
            Toast.makeText(this, "ปักหมุดไว้ที่แอปโปรดช่อง #${targetIdx + 1}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleHideApp(pkg: String) {
        val wasHidden = uiState.hiddenPackages.contains(pkg)
        val updated = SmartShortcuts.toggleHiddenPackage(uiState.hiddenPackages, pkg)
        prefs.setHiddenPackages(updated)
        uiState = uiState.copy(hiddenPackages = updated)
        Toast.makeText(
            this,
            if (wasHidden) "แสดงแอปกลับในหน้าแอปทั้งหมดแล้ว" else "ซ่อนแอปจากหน้าแอปทั้งหมดแล้ว",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun unhideAllApps() {
        prefs.setHiddenPackages(emptySet())
        uiState = uiState.copy(hiddenPackages = emptySet())
        Toast.makeText(this, "แสดงแอปที่ซ่อนทั้งหมดกลับแล้ว", Toast.LENGTH_SHORT).show()
    }

    private fun openExternalUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "ไม่พบเบราว์เซอร์สำหรับเปิดลิงก์", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "ไม่สามารถเปิดลิงก์ได้", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSystemAudioEffectPanel() {
        try {
            val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                Toast.makeText(this, "ไม่พบหน้าปรับเสียงของระบบในเครื่องนี้", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(this, "ไม่สามารถเปิดหน้าตั้งค่าได้", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkIsDefaultHome(): Boolean {
        return try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val resolveInfo = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            resolveInfo?.activityInfo?.packageName == packageName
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
}
