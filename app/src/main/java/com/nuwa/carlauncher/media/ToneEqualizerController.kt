package com.nuwa.carlauncher.media

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class TonePreset(val labelThai: String, val shortLabel: String) {
    FLAT("ปกติ (Flat)", "ปกติ"),
    BASS("เบสแน่น (Bass)", "เบสแน่น"),
    VOCAL("เสียงร้องชัด (Vocal)", "เสียงร้อง"),
    DYNAMIC("ป๊อป/ร็อก (Dynamic)", "ป๊อป/ร็อก");

    companion object {
        fun fromKey(key: String?): TonePreset? = entries.firstOrNull { it.name == key }
    }
}

/** 13 band gains in dB plus a bass boost of 0..100 %. */
data class ToneCurve(val bandsDb: List<Float>, val bassPercent: Int = 0) {

    val isFlat: Boolean get() = bassPercent == 0 && bandsDb.all { it == 0f }

    /** What is actually sent to the audio engine: bands with the bass boost mixed in. */
    fun effectiveDb(): List<Float> = bandsDb.mapIndexed { i, db ->
        val hz = FREQUENCIES_HZ[i]
        val share = when {
            hz <= 80 -> 1f
            hz <= 125 -> 0.7f
            hz <= 200 -> 0.35f
            else -> 0f
        }
        (db + MAX_BASS_DB * share * bassPercent / 100f).coerceIn(-MAX_DB, MAX_DB)
    }

    /** Lowers the input as bands are raised; the limiter catches what is left. */
    fun headroomDb(): Float = -(effectiveDb().max().coerceAtLeast(0f) / 2f)

    /** Gain at any frequency, interpolated on a log scale, for devices with fewer bands. */
    fun gainAt(hz: Float): Float {
        val gains = effectiveDb()
        if (hz <= FREQUENCIES_HZ.first()) return gains.first()
        if (hz >= FREQUENCIES_HZ.last()) return gains.last()
        val hi = FREQUENCIES_HZ.indexOfFirst { it >= hz }
        val from = ln(FREQUENCIES_HZ[hi - 1].toFloat())
        val t = (ln(hz) - from) / (ln(FREQUENCIES_HZ[hi].toFloat()) - from)
        return gains[hi - 1] + (gains[hi] - gains[hi - 1]) * t
    }

    fun encode(): String =
        bassPercent.toString() + ";" + bandsDb.joinToString(",") { String.format(Locale.US, "%.1f", it) }

    companion object {
        val FREQUENCIES_HZ = listOf(50, 80, 125, 200, 315, 630, 1000, 1600, 2500, 4000, 6300, 10000, 16000)
        const val MAX_DB = 12f
        private const val MAX_BASS_DB = 6f

        val FLAT = ToneCurve(FREQUENCIES_HZ.map { 0f })

        fun of(preset: TonePreset) =
            ToneCurve(FREQUENCIES_HZ.map { ToneEqualizerController.gainFor(preset, it) / 100f })

        fun decode(raw: String?): ToneCurve? {
            val parts = raw?.split(";")?.takeIf { it.size == 2 } ?: return null
            val bass = parts[0].toIntOrNull() ?: return null
            val bands = parts[1].split(",").mapNotNull { it.toFloatOrNull()?.takeIf(Float::isFinite) }
            if (bands.size != FREQUENCIES_HZ.size) return null
            return ToneCurve(bands.map { it.coerceIn(-MAX_DB, MAX_DB) }, bass.coerceIn(0, 100))
        }
    }
}

/** Key/value storage for the tone settings, so the controller can be tested without Android. */
interface ToneStore {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

private interface ToneEngine {
    fun apply(curve: ToneCurve)
    fun release()
}

/** Global output equalizer. No service; released when the launcher activity is destroyed. */
class ToneEqualizerController(private val store: ToneStore) {
    private var engine: ToneEngine? = null
    private var active by mutableStateOf(false)

    var selectedPreset by mutableStateOf<TonePreset?>(null)
        private set
    var selectedSlot by mutableStateOf<Int?>(null)
        private set
    var curve by mutableStateOf(ToneCurve.FLAT)
        private set
    var statusThai by mutableStateOf(IDLE_STATUS)
        private set
    var failed by mutableStateOf(false)
        private set
    private val slots = mutableStateListOf<ToneCurve?>().apply {
        repeat(SLOT_COUNT) { add(ToneCurve.decode(store.get(slotKey(it)))) }
    }

    /** Short name of the tone in use for the home screen, or null when nothing was chosen. */
    val activeLabel: String?
        get() = selectedPreset?.labelThai
            ?: selectedSlot?.let { "Custom ${it + 1}" }
            ?: if (curve.isFlat) null else "ปรับเอง"

    fun hasSlot(index: Int): Boolean = slots[index] != null

    fun apply(preset: TonePreset): Boolean {
        select(preset = preset)
        curve = ToneCurve.of(preset)
        return commit()
    }

    fun applySlot(index: Int): Boolean {
        val saved = slots[index] ?: return false
        select(slot = index)
        curve = saved
        return commit()
    }

    fun saveSlot(index: Int) {
        slots[index] = curve
        store.put(slotKey(index), curve.encode())
        select(slot = index)
        commit()
    }

    /** Live change while a finger is on the graph; call [commit] when it lifts. */
    fun setBand(index: Int, db: Float) = preview(
        curve.copy(bandsDb = curve.bandsDb.toMutableList().also {
            // Half-dB steps keep a drag from flooding the audio service.
            it[index] = ((db * 2).roundToInt() / 2f).coerceIn(-ToneCurve.MAX_DB, ToneCurve.MAX_DB)
        })
    )

    fun setBass(percent: Int) = preview(curve.copy(bassPercent = percent.coerceIn(0, 100)))

    private fun preview(next: ToneCurve) {
        if (next == curve) return
        select()
        curve = next
        // After a failure only a finished gesture retries, not every movement.
        if (!failed) applyToEngine()
    }

    /** Plays the untouched sound while held, so the driver can hear that the tone really works. */
    fun compareOriginal(on: Boolean) {
        runCatching { engine?.apply(if (on) ToneCurve.FLAT else curve) }
    }

    val canCompare: Boolean get() = active && !failed && !curve.isFlat

    /** Applies the current curve and remembers it for the next start. */
    fun commit(): Boolean {
        val ok = applyToEngine()
        store.put(KEY_CURVE, if (ok) curve.encode() else null)
        store.put(KEY_PRESET, if (ok) selectedPreset?.name ?: selectedSlot?.let { SLOT_PREFIX + it } else null)
        if (!ok) {
            select()
            curve = ToneCurve.FLAT
        }
        return ok
    }

    /** Re-applies the remembered tone; a failure keeps it saved so the next resume can retry. */
    fun restoreSaved() {
        if (active) return
        val key = store.get(KEY_PRESET)
        val preset = TonePreset.fromKey(key)
        // Builds before the 13-band editor stored only the preset name.
        val saved = ToneCurve.decode(store.get(KEY_CURVE)) ?: preset?.let { ToneCurve.of(it) } ?: return
        select(preset, key?.removePrefix(SLOT_PREFIX)?.toIntOrNull()?.takeIf { it in 0 until SLOT_COUNT })
        curve = saved
        if (!applyToEngine()) {
            select()
            curve = ToneCurve.FLAT
            statusThai = "ยังใช้โทนเสียงที่บันทึกไว้ไม่ได้ จะลองใหม่เมื่อกลับมาหน้านี้"
        }
    }

    /** The user is switching to the head unit's own EQ: stop ours and do not bring it back later. */
    fun handOffToExternalEq() {
        store.put(KEY_PRESET, null)
        store.put(KEY_CURVE, null)
        release()
    }

    /** Frees the effect but keeps the remembered tone. */
    fun release() {
        releaseEngine()
        active = false
        select()
        curve = ToneCurve.FLAT
        if (!failed) statusThai = IDLE_STATUS
    }

    private fun select(preset: TonePreset? = null, slot: Int? = null) {
        selectedPreset = preset
        selectedSlot = slot
    }

    private fun applyToEngine(): Boolean {
        val ok = runCatching {
            // Flat means "no effect", so nothing needs to be created for it.
            if (curve.isFlat && engine == null) return@runCatching
            val e = engine ?: createEngine().also { engine = it }
            e.apply(curve)
        }.isSuccess
        if (ok) {
            active = true
            failed = false
            statusThai = "กำลังใช้โทนเสียง: " + (activeLabel ?: TonePreset.FLAT.labelThai)
        } else {
            releaseEngine()
            active = false
            failed = true
            statusThai = "จอรถเครื่องนี้ไม่อนุญาตให้แอปปรับโทนเสียงของ Android กรุณาเปิดแอป DSP / อีควอไลเซอร์ของเครื่องด้านล่าง"
        }
        return ok
    }

    private fun createEngine(): ToneEngine {
        if (Build.VERSION.SDK_INT >= 28) {
            runCatching { return DynamicsEngine() }
        }
        return LegacyEngine()
    }

    private fun releaseEngine() {
        engine?.release()
        engine = null
    }

    companion object {
        const val SLOT_COUNT = 2
        private const val KEY_PRESET = "tone_preset"
        private const val KEY_CURVE = "tone_curve"
        private const val SLOT_PREFIX = "CUSTOM_"
        private const val IDLE_STATUS = "แตะเลือกโทนเสียง หรือลากนิ้วบนกราฟเพื่อปรับเอง"

        private fun slotKey(index: Int) = "tone_custom_$index"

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

/** Android 9+: a true 13-band EQ followed by a limiter on the global output mix. */
@RequiresApi(28)
private class DynamicsEngine : ToneEngine {
    private val bandCount = ToneCurve.FREQUENCIES_HZ.size
    private val eq = DynamicsProcessing.Eq(true, true, bandCount).apply {
        ToneCurve.FREQUENCIES_HZ.forEachIndexed { i, hz ->
            // Each band ends halfway (geometrically) to the next centre frequency.
            val next = ToneCurve.FREQUENCIES_HZ.getOrNull(i + 1)
            val cutoff = if (next == null) 20_000f else sqrt(hz.toFloat() * next)
            setBand(i, DynamicsProcessing.EqBand(true, cutoff, 0f))
        }
    }
    private val effect = DynamicsProcessing(
        0,
        0,
        DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            // Two channels, like the output mix: the framework copies this count as is.
            2, false, 0, false, 0, true, bandCount, true
        )
            .setPostEqAllChannelsTo(eq)
            .setLimiterAllChannelsTo(
                DynamicsProcessing.Limiter(true, true, 0, 2f, 80f, 10f, -1f, 0f)
            )
            .build()
    )

    override fun apply(curve: ToneCurve) {
        check(effect.hasControl()) { "Equalizer control unavailable" }
        curve.effectiveDb().forEachIndexed { i, db -> eq.getBand(i).gain = db }
        effect.setPostEqAllChannelsTo(eq)
        effect.setInputGainAllChannelsTo(curve.headroomDb())
        effect.enabled = true
        check(effect.enabled) { "Equalizer not enabled" }
    }

    override fun release() {
        runCatching { effect.release() }
    }
}

/** Android 8, or units without DynamicsProcessing: map the curve onto the built-in bands. */
@Suppress("DEPRECATION")
private class LegacyEngine : ToneEngine {
    private val eq = Equalizer(0, 0)

    override fun apply(curve: ToneCurve) {
        check(eq.hasControl()) { "Equalizer control unavailable" }
        val bands = eq.numberOfBands.toInt()
        check(bands > 0) { "No equalizer bands" }
        val range = eq.bandLevelRange
        for (i in 0 until bands) {
            val hz = eq.getCenterFreq(i.toShort()) / 1000f
            val level = (curve.gainAt(hz) * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt())
            eq.setBandLevel(i.toShort(), level.toShort())
        }
        eq.enabled = true
        check(eq.enabled) { "Equalizer not enabled" }
    }

    override fun release() {
        runCatching { eq.release() }
    }
}
