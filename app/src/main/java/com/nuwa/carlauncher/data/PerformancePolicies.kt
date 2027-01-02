package com.nuwa.carlauncher.data

import kotlin.math.cos
import kotlin.math.hypot

/**
 * Pure, JVM-testable performance policies for 2GB RAM head units (v1.6.2).
 * Keeps UI, features, and Auto Update behavior unchanged while eliminating wasted CPU/RAM/I/O.
 */
class AdaptiveGpsPolicy(
    private val movingIntervalMs: Long = MOVING_INTERVAL_MS,
    private val parkedIntervalMs: Long = PARKED_INTERVAL_MS,
    private val parkedSwitchAfterMs: Long = PARKED_SWITCH_AFTER_MS
) {
    private var parkedSinceMs: Long? = null
    var currentIntervalMs: Long = movingIntervalMs
        private set

    /**
     * Switches GPS polling to [parkedIntervalMs] after staying <= [MOVING_THRESHOLD_KMH]
     * for [parkedSwitchAfterMs], and snaps back to [movingIntervalMs] immediately when moving.
     */
    fun onSpeedFix(speedKmh: Int?, nowMs: Long): Long {
        if (speedKmh != null && speedKmh > MOVING_THRESHOLD_KMH) {
            parkedSinceMs = null
            currentIntervalMs = movingIntervalMs
            return currentIntervalMs
        }
        val since = parkedSinceMs ?: nowMs.also { parkedSinceMs = it }
        if (nowMs - since >= parkedSwitchAfterMs) {
            currentIntervalMs = parkedIntervalMs
        }
        return currentIntervalMs
    }

    @Synchronized fun reset() {
        parkedSinceMs = null
        currentIntervalMs = movingIntervalMs
    }

    companion object {
        const val MOVING_INTERVAL_MS = 1_500L
        const val PARKED_INTERVAL_MS = 5_000L
        const val PARKED_SWITCH_AFTER_MS = 20_000L
        const val MOVING_THRESHOLD_KMH = 3
        const val MAX_VALID_SPEED_ACCURACY_M = 50f

        /** Rejects noisy non-zero speed spikes when GPS accuracy is too coarse. */
        fun isAcceptableSpeedFix(accuracyM: Float?, speedKmh: Int): Boolean {
            if (speedKmh <= 0) return true
            if (accuracyM == null) return true
            return accuracyM <= MAX_VALID_SPEED_ACCURACY_M
        }

        /** Deduplicates consecutive identical speed values before touching Compose state. */
        fun shouldEmitSpeed(previousKmh: Int?, nextKmh: Int?): Boolean = previousKmh != nextKmh
    }
}

/**
 * State-transition policy for saving the car's parking spot without writing SharedPreferences
 * on every parked GPS drift fix.
 */
object CarSpotPolicy {
    const val TRANSITION_MIN_DISTANCE_M = 5.0
    const val PARKED_MIN_DISTANCE_M = 10.0
    const val MOVING_MIN_DISTANCE_M = 15.0
    const val MOVING_SAVE_INTERVAL_MS = 30_000L

    fun shouldSave(
        candidate: CarSpot,
        lastSaved: CarSpot?,
        isStopped: Boolean,
        transitionedToStopped: Boolean,
        nowMs: Long,
        lastSavedAtMs: Long
    ): Boolean {
        if (lastSaved == null) return true
        val distance = lastSaved.distanceTo(candidate)
        if (transitionedToStopped) {
            return distance >= TRANSITION_MIN_DISTANCE_M
        }
        if (isStopped) {
            // While parked or at a red light, ignore GPS jitter smaller than accuracy.
            val driftGate = maxOf(PARKED_MIN_DISTANCE_M, candidate.accuracyM.toDouble())
            return distance >= driftGate
        }
        return distance >= MOVING_MIN_DISTANCE_M && (nowMs - lastSavedAtMs >= MOVING_SAVE_INTERVAL_MS)
    }
}

/**
 * Exponential backoff for silent background network retries (weather, auto-update).
 */
class BackoffPolicy(
    private val baseDelayMs: Long,
    private val maxDelayMs: Long
) {
    var failureCount: Int = 0
        private set
    private var nextAllowedAtMs: Long = 0L

    @Synchronized fun canAttempt(nowMs: Long): Boolean = nowMs >= nextAllowedAtMs

    @Synchronized fun recordSuccess() {
        failureCount = 0
        nextAllowedAtMs = 0L
    }

    @Synchronized fun recordFailure(nowMs: Long): Long {
        failureCount = (failureCount + 1).coerceAtMost(10)
        val shift = (failureCount - 1).coerceAtMost(6)
        val delay = (baseDelayMs * (1L shl shift)).coerceAtMost(maxDelayMs)
        nextAllowedAtMs = nowMs + delay
        return delay
    }

    fun reset() {
        failureCount = 0
        nextAllowedAtMs = 0L
    }
}

/**
 * Prevents redundant weather HTTP requests when cache is fresh and the car hasn't moved far.
 */
object WeatherCachePolicy {
    const val DEFAULT_TTL_MS = 25L * 60L * 1000L
    const val SIGNIFICANT_MOVE_METERS = 10_000.0

    fun shouldFetch(
        cachedAtMs: Long?,
        cachedLat: Double?,
        cachedLon: Double?,
        lat: Double,
        lon: Double,
        nowMs: Long,
        ttlMs: Long = DEFAULT_TTL_MS,
        minMoveMeters: Double = SIGNIFICANT_MOVE_METERS
    ): Boolean {
        if (cachedAtMs == null) return true
        if (nowMs - cachedAtMs > ttlMs) return true
        if (cachedLat != null && cachedLon != null) {
            if (distanceMeters(cachedLat, cachedLon, lat, lon) >= minMoveMeters) return true
        }
        return false
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val metersPerDegree = 111_320.0
        val dLat = (lat2 - lat1) * metersPerDegree
        val dLon = (lon2 - lon1) * metersPerDegree * cos(Math.toRadians((lat1 + lat2) / 2.0))
        return hypot(dLat, dLon)
    }
}

/**
 * Bounded thread-safe cache for APK archive validation results so the same downloaded file
 * is never re-parsed repeatedly by PackageManager.getPackageArchiveInfo.
 */
class ApkValidationCache(private val maxEntries: Int = 4) {
    private data class Key(
        val path: String,
        val length: Long,
        val lastModified: Long,
        val versionCode: Int
    )

    private val map = LinkedHashMap<Key, Boolean>(maxEntries + 1, 0.75f, true)

    @Synchronized
    fun getOrPut(
        path: String,
        length: Long,
        lastModified: Long,
        versionCode: Int,
        compute: () -> Boolean
    ): Boolean {
        val key = Key(path, length, lastModified, versionCode)
        map[key]?.let { return it }
        val result = compute()
        map[key] = result
        while (map.size > maxEntries) {
            val eldest = map.entries.iterator().next().key
            map.remove(eldest)
        }
        return result
    }

    @Synchronized
    fun clear() {
        map.clear()
    }
}

/**
 * Adaptive cache sizing for 2GB RAM head units.
 */
object MemoryBudget {
    const val LOW_RAM_ICON_CACHE_SIZE = 48
    const val NORMAL_ICON_CACHE_SIZE = 64
    const val TRIM_MODERATE_ICON_CACHE_SIZE = 16

    fun iconCacheSize(isLowRamDevice: Boolean, memoryClassMb: Int): Int {
        return if (isLowRamDevice || memoryClassMb <= 192) {
            LOW_RAM_ICON_CACHE_SIZE
        } else {
            NORMAL_ICON_CACHE_SIZE
        }
    }

    // ComponentCallbacks2.TRIM_MEMORY_* integer constants so pure JVM unit tests can verify exact levels.
    const val LEVEL_RUNNING_LOW = 10
    const val LEVEL_RUNNING_CRITICAL = 15
    const val LEVEL_UI_HIDDEN = 20
    const val LEVEL_BACKGROUND = 40
    const val LEVEL_MODERATE = 60
    const val LEVEL_COMPLETE = 80

    /**
     * Returns the target LruCache maxSize for a given onTrimMemory level, or null if no trim is needed.
     * Note: TRIM_MEMORY_RUNNING_CRITICAL (15) < TRIM_MEMORY_UI_HIDDEN (20), so >= 15 would wrongly
     * wipe the entire icon cache every time the user switches to Google Maps!
     */
    fun trimTargetForLevel(level: Int): Int? = when {
        level >= LEVEL_COMPLETE -> 0
        level == LEVEL_RUNNING_CRITICAL -> 0
        level >= LEVEL_MODERATE ||
            level >= LEVEL_BACKGROUND ||
            level == LEVEL_UI_HIDDEN ||
            level == LEVEL_RUNNING_LOW -> TRIM_MODERATE_ICON_CACHE_SIZE
        else -> null
    }
}

/**
 * Filters noisy ACTION_PACKAGE_CHANGED broadcasts (e.g. internal component toggles) so the launcher
 * does not clear its icon cache and re-query PackageManager unnecessarily.
 */
object PackageChangePolicy {
    const val ACTION_PACKAGE_CHANGED = "android.intent.action.PACKAGE_CHANGED"

    fun shouldReload(
        action: String?,
        changedPackage: String?,
        selfPackage: String,
        changedComponents: Array<String>?
    ): Boolean {
        if (changedPackage == selfPackage) return false
        if (action != ACTION_PACKAGE_CHANGED) return true
        if (changedPackage.isNullOrBlank()) return false
        // Android includes the package name itself in EXTRA_CHANGED_COMPONENT_NAME_LIST when the
        // whole package is enabled/disabled; component-only toggles list only class names.
        return changedComponents != null && changedComponents.any { it == changedPackage }
    }
}
