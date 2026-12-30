package com.nuwa.carlauncher.media

import com.nuwa.carlauncher.data.SpeedVolume
import com.nuwa.carlauncher.data.SpeedVolumeLevel

/**
 * Raises the volume a little as the car speeds up and takes exactly that amount back.
 * Works only while the launcher is on screen; [undo] runs when it leaves.
 */
class SpeedVolumeController(
    private val getVolume: () -> Int,
    private val getMax: () -> Int,
    private val setVolume: (Int) -> Unit,
    private val loadState: () -> String?,
    private val saveState: (String?) -> Unit
) {
    private var applied = 0
    private var lastAppliedVolume: Int? = null

    /** One step per GPS fix, so the change is gradual. Fast no-op when OFF with 0 AudioManager IPCs. */
    fun onSpeed(speedKmh: Int, level: SpeedVolumeLevel) {
        if (level == SpeedVolumeLevel.OFF && applied == 0) return
        val current = getVolume()
        val max = getMax()
        if (current <= 0 || max <= 0) return // muted: leave it alone
        // If user manually adjusted volume while boost was active, respect their new baseline.
        val last = lastAppliedVolume
        if (applied > 0 && last != null && current != last) {
            lastAppliedVolume = current
        }
        val target = SpeedVolume.targetSteps(speedKmh, level, max, applied)
        if (target > applied) {
            val next = SpeedVolume.nextVolume(current, applied, applied + 1, max)
            if (next == current || !change(next)) return
            val after = getVolume()
            applied += after - current
            lastAppliedVolume = after
        } else if (target < applied) {
            val next = SpeedVolume.nextVolume(current, applied, applied - 1, max)
            if (next == current || !change(next)) return
            applied--
            lastAppliedVolume = if (applied > 0) getVolume() else null
        } else {
            return
        }
        remember()
    }

    fun undo() {
        if (applied == 0) {
            lastAppliedVolume = null
            remember()
            return
        }
        val current = getVolume()
        if (applied > 0 && current > 0) change(SpeedVolume.nextVolume(current, applied, 0, getMax()))
        applied = 0
        lastAppliedVolume = null
        remember()
    }

    /** After a power cut the unit may come back at the raised level; undo it if nobody changed it. */
    fun recover() {
        if (applied > 0) return
        val (steps, volume) = loadState()?.split(":")?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 2 } ?: return
        if (steps > 0 && getVolume() == volume) applied = steps
        undo()
    }

    private fun change(value: Int): Boolean {
        runCatching { setVolume(value) }
        return getVolume() == value
    }

    private fun remember() = saveState(if (applied > 0) "$applied:${getVolume()}" else null)
}
