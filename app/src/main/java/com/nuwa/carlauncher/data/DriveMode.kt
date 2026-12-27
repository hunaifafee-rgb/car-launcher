package com.nuwa.carlauncher.data

import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Decides when the simplified driving screen is shown. Red lights must not flip the layout. */
class DriveModeTracker {
    private var fastFixes = 0
    private var idleSinceMs: Long? = null
    private var moving = false
    private var dismissed = false
    private var manual = false

    var autoEnabled = true

    val active: Boolean get() = manual || (autoEnabled && moving && !dismissed)

    fun update(speedKmh: Int?, nowMs: Long) {
        if (speedKmh != null && speedKmh > STOPPED_KMH) {
            idleSinceMs = null
            fastFixes = if (speedKmh >= ENTER_KMH) fastFixes + 1 else 0
            // Two fixes in a row, so one GPS spike while parked is ignored.
            if (fastFixes >= 2) moving = true
            return
        }
        fastFixes = 0
        val since = idleSinceMs ?: nowMs.also { idleSinceMs = it }
        // No speed at all is usually a tunnel, so wait longer than for a real stop.
        val limit = if (speedKmh == null) NO_SIGNAL_EXIT_MS else STOPPED_EXIT_MS
        if (nowMs - since >= limit) {
            moving = false
            dismissed = false
        }
    }

    fun open() {
        manual = true
        dismissed = false
    }

    /** Back to the normal home screen until the car has stopped and set off again. */
    fun dismiss() {
        manual = false
        dismissed = moving
    }

    companion object {
        const val ENTER_KMH = 15
        const val STOPPED_KMH = 3
        const val STOPPED_EXIT_MS = 45_000L
        const val NO_SIGNAL_EXIT_MS = 180_000L
    }
}

enum class SpeedVolumeLevel(val key: String, val labelThai: String, val maxShare: Float) {
    OFF("off", "ปิด", 0f),
    LOW("low", "น้อย", 0.07f),
    MEDIUM("medium", "กลาง", 0.13f),
    HIGH("high", "มาก", 0.20f);

    companion object {
        fun fromKey(key: String?): SpeedVolumeLevel = entries.firstOrNull { it.key == key } ?: OFF
    }
}

/** Speed-compensated volume: how many volume steps to add on top of the driver's own level. */
object SpeedVolume {
    private const val START_KMH = 40
    private const val FULL_KMH = 120
    private const val HYSTERESIS_KMH = 8

    /** Automatic boost never pushes the volume above this share of the maximum. */
    const val CEILING_SHARE = 0.8f

    fun targetSteps(speedKmh: Int, level: SpeedVolumeLevel, maxVolume: Int, currentSteps: Int): Int {
        val target = stepsAt(speedKmh, level, maxVolume)
        // Drop only once clearly slower, so cruising on a threshold does not pump the volume.
        if (target < currentSteps && stepsAt(speedKmh + HYSTERESIS_KMH, level, maxVolume) >= currentSteps) {
            return currentSteps
        }
        return target
    }

    /** New volume after moving the boost from [appliedSteps] to [targetSteps]; never mutes. */
    fun nextVolume(current: Int, appliedSteps: Int, targetSteps: Int, maxVolume: Int): Int {
        val wanted = current + targetSteps - appliedSteps
        return if (wanted > current) {
            wanted.coerceAtMost(maxOf(current, (maxVolume * CEILING_SHARE).toInt()))
        } else {
            wanted.coerceAtLeast(1)
        }
    }

    private fun stepsAt(speedKmh: Int, level: SpeedVolumeLevel, maxVolume: Int): Int {
        val factor = ((speedKmh - START_KMH).toFloat() / (FULL_KMH - START_KMH)).coerceIn(0f, 1f)
        return (maxVolume * level.maxShare * factor).roundToInt()
    }
}

/** Last known position of the car, handed to the driver's phone as a QR code. */
data class CarSpot(
    val lat: Double,
    val lon: Double,
    val timeMs: Long,
    val accuracyM: Float
) {
    val mapsUrl: String
        get() = String.format(
            Locale.US,
            "https://www.google.com/maps/search/?api=1&query=%.6f%%2C%.6f",
            lat,
            lon
        )

    fun encode(): String = "$lat|$lon|$timeMs|$accuracyM"

    /**
     * Inside a car park only coarse network fixes arrive. Keep the last good GPS fix (the entrance)
     * unless the coarse one proves the car is somewhere else.
     */
    fun shouldBeReplacedBy(new: CarSpot, isLiveFix: Boolean): Boolean {
        // Head-unit clocks can be wrong, so only cached fixes are judged by their time.
        if (!isLiveFix && new.timeMs < timeMs) return false
        if (new.accuracyM <= maxOf(GOOD_ACCURACY_M, accuracyM)) return true
        return distanceTo(new) > new.accuracyM + accuracyM
    }

    fun distanceTo(other: CarSpot): Double {
        val metersPerDegree = 111_320.0
        val dLat = (other.lat - lat) * metersPerDegree
        val dLon = (other.lon - lon) * metersPerDegree * cos(Math.toRadians(lat))
        return hypot(dLat, dLon)
    }

    companion object {
        private const val GOOD_ACCURACY_M = 50f

        fun decode(raw: String?): CarSpot? {
            val p = raw?.split("|") ?: return null
            if (p.size != 4) return null
            val lat = p[0].toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
            val lon = p[1].toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
            return CarSpot(lat, lon, p[2].toLongOrNull() ?: return null, p[3].toFloatOrNull() ?: return null)
        }
    }
}
