package com.nuwa.carlauncher.media

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings

/** Head-unit families whose real volume lives in the MCU, recognised by their factory packages. */
enum class HeadUnit(val label: String, val packages: List<String>) {
    NWD("NWD", listOf("com.nwd.setting.service", "com.nwd.radio", "com.nwd.bt")),
    FYT("FYT / SYU", listOf("com.syu.ms", "com.syu.bt", "com.syu.canbus")),
    TOPWAY("Topway", listOf("com.ts.MainUI", "com.tw.service", "com.tw.bt")),
    XYAUTO("XYAuto", listOf("com.xyauto.Settings", "com.xyauto.bt")),
    MICRONTEK("Microntek / HCT", listOf("android.microntek.service", "com.microntek.bluetooth", "com.hct.bt")),
    QF("QF", listOf("com.qf.framework", "com.qf.bt")),
    KSW("KSW", listOf("com.wits.ksw", "com.wits.pms"));

    companion object {
        fun detect(isInstalled: (String) -> Boolean): HeadUnit? =
            entries.firstOrNull { unit -> unit.packages.any(isInstalled) }
    }
}

/**
 * Volume steps through Android first, and through the head unit's MCU when Android volume has no
 * effect or the driver chose the MCU. Commands go only to recognised units, never to unknown ones.
 */
class CarVolume(context: Context, private val audioManager: AudioManager) {
    /** Driver's choice for units that accept Android volume changes without making them audible. */
    var forceMcu = false

    private val appContext = context.applicationContext

    val headUnit: HeadUnit? by lazy {
        HeadUnit.detect { pkg ->
            runCatching { appContext.packageManager.getPackageInfo(pkg, 0) }.isSuccess
        }
    }

    /** NWD keeps Android's stream at maximum and publishes the real level as a system setting. */
    private fun mcuLevel(): Int? {
        if (headUnit != HeadUnit.NWD) return null
        return readSetting("mcu_system_volume")
    }

    private val streamMax: Int
        get() = runCatching { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)

    val streamVolume: Int
        get() = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)

    val maxVolume: Int get() = streamMax

    /** True when Android's own stream volume is not what the driver hears. */
    val isMcuControlled: Boolean
        get() = (forceMcu && headUnit != null) || mcuLevel() != null || runCatching { audioManager.isVolumeFixed }.getOrDefault(false)

    /** Level the driver hears, or null when only the MCU knows it. */
    fun percent(): Int? {
        val mcu = mcuLevel()
        if (mcu != null) {
            val max = maxOf(readSetting("mcu_max_volume") ?: DEFAULT_MCU_MAX, mcu, 1)
            return mcu * 100 / max
        }
        if (isMcuControlled) return null
        val max = streamMax
        return if (max <= 0) 0 else Math.round(streamVolume * 100f / max).coerceIn(0, 100)
    }

    /** One step up or down. Returns false when nothing on this unit could change the volume. */
    fun step(up: Boolean): Boolean {
        if (isMcuControlled) return sendMcuStep(up)
        val max = streamMax
        val before = streamVolume
        val wanted = (before + if (up) 1 else -1).coerceIn(0, max)
        if (wanted == before) return true
        setStream(wanted)
        return streamVolume != before || sendMcuStep(up)
    }

    /** Throws SecurityException when Do Not Disturb blocks the change. */
    fun setStream(value: Int) = audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)

    private fun sendMcuStep(up: Boolean): Boolean {
        val intent = when (headUnit ?: return false) {
            HeadUnit.NWD -> Intent("com.nwd.action.EMU_RECEIVER_MCU_PROTOCAL").putExtra("protocal", nwdKeyFrame(up))
            HeadUnit.MICRONTEK -> Intent("com.microntek.irkeyDown").putExtra("keyCode", if (up) 273 else 281)
            HeadUnit.FYT -> Intent("com.syu.ms.action.VOLUME_" + suffix(up))
            HeadUnit.TOPWAY -> Intent("com.ts.MainUI.VOLUME_" + suffix(up))
            HeadUnit.XYAUTO -> Intent("com.xyauto.broadcast.VOLUME_" + suffix(up))
            HeadUnit.QF -> Intent("com.qf.action.VOLUME_" + suffix(up))
            HeadUnit.KSW -> Intent("com.wits.ksw.VOLUME_" + suffix(up))
        }
        return runCatching { appContext.sendBroadcast(intent) }.isSuccess
    }

    private fun readSetting(key: String): Int? =
        runCatching { Settings.System.getInt(appContext.contentResolver, key) }.getOrNull()?.takeIf { it >= 0 }

    companion object {
        private const val DEFAULT_MCU_MAX = 30

        private fun suffix(up: Boolean) = if (up) "UP" else "DOWN"

        /** Header, length, command, payload with the key code, then a sum of everything after the header. */
        fun nwdKeyFrame(up: Boolean): ByteArray {
            val body = byteArrayOf(6, 1, 1, 0, 0, 0, if (up) 14 else 15)
            return byteArrayOf(0xF0.toByte()) + body + body.sum().toByte()
        }
    }
}
