package com.nuwa.carlauncher.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class NetworkState(val labelThai: String, val isOnline: Boolean) {
    WIFI("Wi-Fi ออนไลน์", true),
    CELLULAR("มือถือออนไลน์", true),
    ETHERNET("เชื่อมต่อสายแลน", true),
    OFFLINE("ออฟไลน์", false)
}

object DashboardFormatters {
    /** GPS drifts while parked; anything slower than this is shown as 0. */
    private const val MIN_DISPLAY_SPEED_KMH = 1.2f

    private val THAI_DAYS = arrayOf(
        "วันอาทิตย์",
        "วันจันทร์",
        "วันอังคาร",
        "วันพุธ",
        "วันพฤหัสบดี",
        "วันศุกร์",
        "วันเสาร์"
    )

    private val THAI_MONTHS = arrayOf(
        "มกราคม",
        "กุมภาพันธ์",
        "มีนาคม",
        "เมษายน",
        "พฤษภาคม",
        "มิถุนายน",
        "กรกฎาคม",
        "สิงหาคม",
        "กันยายน",
        "ตุลาคม",
        "พฤศจิกายน",
        "ธันวาคม"
    )

    fun formatClock(calendar: Calendar): String {
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    fun formatThaiDate(calendar: Calendar): String {
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) // 1=Sun .. 7=Sat
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        val month = calendar.get(Calendar.MONTH) // 0..11
        val dayName = THAI_DAYS.getOrElse(dayOfWeek - 1) { "" }
        val monthName = THAI_MONTHS.getOrElse(month) { "" }
        return "$dayName $dayOfMonth $monthName"
    }

    fun speedMpsToKmh(speedMetersPerSec: Float?): Int? {
        if (speedMetersPerSec == null || speedMetersPerSec.isNaN() || speedMetersPerSec < 0f) {
            return null
        }
        val kmh = speedMetersPerSec * 3.6f
        return if (kmh < MIN_DISPLAY_SPEED_KMH) 0 else kmh.roundToInt()
    }

    fun formatSpeedKmh(speedMetersPerSec: Float?): String {
        val kmh = speedMpsToKmh(speedMetersPerSec) ?: return "— กม./ชม."
        return "$kmh กม./ชม."
    }
}

class SystemStatusManager(
    context: Context,
    private val onNetworkChanged: (NetworkState) -> Unit,
    /** [isLive] is false for a cached position, whose speed must not be shown. */
    private val onLocationChanged: (location: Location, isLive: Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private var networkRegistered = false
    private var locationListening = false
    private var gpsListening = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentGpsIntervalMs = AdaptiveGpsPolicy.MOVING_INTERVAL_MS
    private var pendingIntervalUpdate: Runnable? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            onNetworkChanged(readCurrentNetworkState())
        }

        override fun onLost(network: Network) {
            onNetworkChanged(readCurrentNetworkState())
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            onNetworkChanged(readCurrentNetworkState())
        }
    }

    private val gpsLocationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            onLocationChanged(location, true)
        }

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    private val networkLocationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            onLocationChanged(location, true)
        }

        @Deprecated("Deprecated in Android Q")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun readCurrentNetworkState(): NetworkState {
        return try {
            val active = connectivityManager.activeNetwork ?: return NetworkState.OFFLINE
            val caps = connectivityManager.getNetworkCapabilities(active) ?: return NetworkState.OFFLINE
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                return NetworkState.OFFLINE
            }
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkState.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkState.CELLULAR
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkState.ETHERNET
                else -> NetworkState.WIFI
            }
        } catch (_: Exception) {
            NetworkState.OFFLINE
        }
    }

    fun isUnmeteredNetwork(): Boolean {
        return try {
            val active = connectivityManager.activeNetwork ?: return false
            val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        } catch (_: Exception) {
            false
        }
    }

    fun startNetworkMonitor() {
        onNetworkChanged(readCurrentNetworkState())
        if (networkRegistered) return
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
            networkRegistered = true
        } catch (_: Exception) {
            networkRegistered = false
        }
    }

    fun stopNetworkMonitor() {
        if (!networkRegistered) return
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        } finally {
            networkRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        if (!hasLocationPermission() || locationListening) return
        try {
            // Try last known location first for quick weather lookup (without faking speed)
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            for (provider in providers) {
                if (runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)) {
                    val last = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
                    if (last != null) onLocationChanged(last, false)
                }
            }
            currentGpsIntervalMs = AdaptiveGpsPolicy.MOVING_INTERVAL_MS
            registerGpsProvider(currentGpsIntervalMs)
            if (runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    30_000L,
                    100f,
                    networkLocationListener,
                    Looper.getMainLooper()
                )
            }
            locationListening = true
        } catch (_: Exception) {
            locationListening = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerGpsProvider(intervalMs: Long) {
        if (gpsListening) {
            runCatching { locationManager.removeUpdates(gpsLocationListener) }
            gpsListening = false
        }
        if (runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                intervalMs,
                // 0 m: with a distance filter no fix arrives once the car stops, freezing the last speed.
                0f,
                gpsLocationListener,
                Looper.getMainLooper()
            )
            gpsListening = true
        }
    }

    /**
     * Switches GPS polling interval (e.g. 1.5 s moving <-> 5 s parked) without duplicate listeners.
     */
    @SuppressLint("MissingPermission")
    fun updateGpsInterval(intervalMs: Long) {
        if (!locationListening || !hasLocationPermission() || intervalMs == currentGpsIntervalMs) return
        currentGpsIntervalMs = intervalMs
        pendingIntervalUpdate?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            pendingIntervalUpdate = null
            if (!locationListening || !hasLocationPermission()) return@Runnable
            try {
                // On Android 9 (API 28), re-requesting on the same LocationListener replaces
                // the interval in-place without tearing down the GNSS session or racing inside onLocationChanged.
                if (runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        currentGpsIntervalMs,
                        0f,
                        gpsLocationListener,
                        Looper.getMainLooper()
                    )
                    gpsListening = true
                }
            } catch (_: Exception) {
            }
        }
        pendingIntervalUpdate = task
        mainHandler.post(task)
    }

    fun stopLocationUpdates() {
        pendingIntervalUpdate?.let { mainHandler.removeCallbacks(it) }
        pendingIntervalUpdate = null
        if (!locationListening) return
        try {
            if (gpsListening) locationManager.removeUpdates(gpsLocationListener)
            locationManager.removeUpdates(networkLocationListener)
        } catch (_: Exception) {
        } finally {
            gpsListening = false
            locationListening = false
        }
    }
}
