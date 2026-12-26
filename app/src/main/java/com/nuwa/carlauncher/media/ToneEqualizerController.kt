package com.nuwa.carlauncher.media

import android.media.audiofx.Equalizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class TonePreset(val labelThai: String) {
    FLAT("ปกติ (Flat)"),
    BASS("เบสแน่น (Bass)"),
    VOCAL("เสียงร้องชัด (Vocal)"),
    DYNAMIC("ป๊อป/ร็อก (Dynamic)")
}

/** Lazy global output equalizer. No service; released when the launcher activity is destroyed. */
@Suppress("DEPRECATION")
class ToneEqualizerController {
    private var equalizer: Equalizer? = null

    var selectedPreset by mutableStateOf<TonePreset?>(null)
        private set
    var statusThai by mutableStateOf("แตะเลือกโทนเสียงเพื่อเริ่มปรับ")
        private set
    var failed by mutableStateOf(false)
        private set

    fun apply(preset: TonePreset): Boolean {
        val result = runCatching {
            val eq = equalizer ?: Equalizer(0, 0).also { equalizer = it }
            check(eq.hasControl()) { "Equalizer control unavailable" }
            val bands = eq.numberOfBands.toInt()
            check(bands > 0) { "No equalizer bands" }
            val range = eq.bandLevelRange
            check(range != null && range.size >= 2) { "No band range" }
            for (i in 0 until bands) {
                val band = i.toShort()
                val hz = eq.getCenterFreq(band) / 1000
                val gain = gainFor(preset, hz)
                val level = gain.coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                eq.setBandLevel(band, level)
            }
            eq.enabled = preset != TonePreset.FLAT
            if (preset != TonePreset.FLAT) check(eq.enabled) { "Equalizer not enabled" }
            true
        }
        if (result.getOrDefault(false)) {
            selectedPreset = preset
            failed = false
            statusThai = "กำลังใช้โทนเสียง: " + preset.labelThai
            if (preset == TonePreset.FLAT) releaseEffect()
            return true
        }
        releaseEffect()
        selectedPreset = null
        failed = true
        statusThai = "จอรถเครื่องนี้ไม่อนุญาตให้แอปปรับโทนเสียงของ Android กรุณาเปิดแอป DSP / อีควอไลเซอร์ของเครื่องด้านล่าง"
        return false
    }

    fun release() {
        releaseEffect()
        selectedPreset = null
        if (!failed) statusThai = "แตะเลือกโทนเสียงเพื่อเริ่มปรับ"
    }

    private fun releaseEffect() {
        val eq = equalizer
        equalizer = null
        runCatching { eq?.release() }
    }

    companion object {
        /** Gain in millibels. */
        fun gainFor(preset: TonePreset, hz: Int): Int = when (preset) {
            TonePreset.FLAT -> 0
            TonePreset.BASS -> when {
                hz <= 120 -> 600
                hz <= 300 -> 400
                hz <= 1000 -> 0
                else -> -100
            }
            TonePreset.VOCAL -> when {
                hz <= 150 -> -200
                hz <= 500 -> 100
                hz <= 3500 -> 450
                hz <= 7000 -> 200
                else -> 0
            }
            TonePreset.DYNAMIC -> when {
                hz <= 120 -> 400
                hz <= 400 -> 200
                hz <= 1500 -> -100
                hz <= 5000 -> 200
                else -> 400
            }
        }
    }
}
