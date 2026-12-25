package com.nuwa.carlauncher

import com.nuwa.carlauncher.data.DashboardFormatters
import com.nuwa.carlauncher.data.FavoriteSlotsCodec
import com.nuwa.carlauncher.data.LauncherThemeMode
import com.nuwa.carlauncher.data.WeatherFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LauncherLogicTest {

    @Test
    fun weatherCodeMappingReturnsThai() {
        assertEquals("แจ่มใส", WeatherFormatter.wmoCodeToThai(0))
        assertEquals("มีเมฆบางส่วน", WeatherFormatter.wmoCodeToThai(2))
        assertEquals("มีเมฆ", WeatherFormatter.wmoCodeToThai(3))
        assertEquals("ฝนตก", WeatherFormatter.wmoCodeToThai(61))
        assertEquals("พายุฝน", WeatherFormatter.wmoCodeToThai(95))
    }

    @Test
    fun speedFormattingHandlesNullNegativeAndValid() {
        assertEquals("— กม./ชม.", DashboardFormatters.formatSpeedKmh(null))
        assertEquals("— กม./ชม.", DashboardFormatters.formatSpeedKmh(-1f))
        assertEquals("0 กม./ชม.", DashboardFormatters.formatSpeedKmh(0f))
        assertEquals("42 กม./ชม.", DashboardFormatters.formatSpeedKmh(42f / 3.6f))
    }

    @Test
    fun thaiDateAndClockFormatCorrectly() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 25, 14, 25, 0)
        }
        assertEquals("14:25", DashboardFormatters.formatClock(cal))
        assertEquals("วันศุกร์ 25 ธันวาคม", DashboardFormatters.formatThaiDate(cal))
    }

    @Test
    fun favoriteSlotsCodecRoundTripsAndMovesToFront() {
        val slots = listOf("pkg.a", null, "pkg.c", "pkg.d", null, null, "pkg.g", null)
        val encoded = FavoriteSlotsCodec.encode(slots)
        val decoded = FavoriteSlotsCodec.decode(encoded)
        assertEquals(slots, decoded)

        val moved = FavoriteSlotsCodec.moveSlotToFront(decoded, 2)
        assertEquals("pkg.c", moved[0])
        assertEquals("pkg.a", moved[1])
        assertEquals(null, moved[2])
        assertEquals("pkg.d", moved[3])
    }

    @Test
    fun autoThemeModeResolvesNightBetween18And06() {
        assertTrue(LauncherThemeMode.AUTO.resolveDark(18))
        assertTrue(LauncherThemeMode.AUTO.resolveDark(23))
        assertTrue(LauncherThemeMode.AUTO.resolveDark(5))
        assertFalse(LauncherThemeMode.AUTO.resolveDark(6))
        assertFalse(LauncherThemeMode.AUTO.resolveDark(14))
        assertFalse(LauncherThemeMode.DAY.resolveDark(22))
        assertTrue(LauncherThemeMode.NIGHT.resolveDark(12))
    }
}
