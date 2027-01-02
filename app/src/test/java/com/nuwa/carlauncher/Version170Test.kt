package com.nuwa.carlauncher

import com.nuwa.carlauncher.data.MemoryBudget
import com.nuwa.carlauncher.data.PackageChangePolicy
import com.nuwa.carlauncher.data.WhatsNew
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Version170Test {

    @Test
    fun trimMemory_uiHiddenDoesNotEvictAllIcons() {
        assertEquals(
            MemoryBudget.TRIM_MODERATE_ICON_CACHE_SIZE,
            MemoryBudget.trimTargetForLevel(MemoryBudget.LEVEL_UI_HIDDEN)
        )
        assertEquals(
            MemoryBudget.TRIM_MODERATE_ICON_CACHE_SIZE,
            MemoryBudget.trimTargetForLevel(MemoryBudget.LEVEL_BACKGROUND)
        )
        assertEquals(
            MemoryBudget.TRIM_MODERATE_ICON_CACHE_SIZE,
            MemoryBudget.trimTargetForLevel(MemoryBudget.LEVEL_MODERATE)
        )
        assertEquals(
            MemoryBudget.TRIM_MODERATE_ICON_CACHE_SIZE,
            MemoryBudget.trimTargetForLevel(MemoryBudget.LEVEL_RUNNING_LOW)
        )
    }

    @Test
    fun trimMemory_criticalAndCompleteEvictAllIcons() {
        assertEquals(0, MemoryBudget.trimTargetForLevel(MemoryBudget.LEVEL_RUNNING_CRITICAL))
        assertEquals(0, MemoryBudget.trimTargetForLevel(MemoryBudget.LEVEL_COMPLETE))
        assertNull(MemoryBudget.trimTargetForLevel(5))
    }

    @Test
    fun packageChangePolicy_ignoresComponentOnlyAndSelfBroadcasts() {
        val self = "com.nuwa.carlauncher"
        assertFalse(
            PackageChangePolicy.shouldReload(
                PackageChangePolicy.ACTION_PACKAGE_CHANGED,
                "com.google.android.gms",
                self,
                arrayOf("com.google.android.gms.SomeInternalReceiver")
            )
        )
        assertTrue(
            PackageChangePolicy.shouldReload(
                PackageChangePolicy.ACTION_PACKAGE_CHANGED,
                "com.example.music",
                self,
                arrayOf("com.example.music")
            )
        )
        assertFalse(
            PackageChangePolicy.shouldReload(
                "android.intent.action.PACKAGE_REPLACED",
                self,
                self,
                null
            )
        )
        assertTrue(
            PackageChangePolicy.shouldReload(
                "android.intent.action.PACKAGE_ADDED",
                "com.example.newapp",
                self,
                null
            )
        )
    }

    @Test
    fun whatsNew_isUpdatedForV170() {
        assertEquals(12, WhatsNew.CURRENT_RELEASE.versionCode)
        assertEquals("1.7.0", WhatsNew.CURRENT_RELEASE.versionName)
        assertTrue(WhatsNew.shouldShowWhatsNew(10, 12))
        assertTrue(WhatsNew.shouldShowWhatsNew(11, 12))
        assertFalse(WhatsNew.shouldShowWhatsNew(12, 12))
    }
}
