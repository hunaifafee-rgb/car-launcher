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
    private val onLocationChanged: (lat: Double, lon: Double, speedMps: Float?) -> Unit
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private var networkRegistered = false
    private var locationListening = false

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

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val speed = if (location.hasSpeed()) location.speed else null
            onLocationChanged(location.latitude, location.longitude, speed)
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
                    if (last != null) {
                        onLocationChanged(last.latitude, last.longitude, null)
                        break
                    }
                }
            }
            if (runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1500L,
                    // 0 m: with a distance filter no fix arrives once the car stops, freezing the last speed.
                    0f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            if (runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    15000L,
                    50f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            locationListening = true
        } catch (_: Exception) {
            locationListening = false
        }
    }

    fun stopLocationUpdates() {
        if (!locationListening) return
        try {
            locationManager.removeUpdates(locationListener)
        } catch (_: Exception) {
        } finally {
            locationListening = false
        }
    }
}
