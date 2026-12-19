package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutStoreTest {

    @Test
    fun isOrientationKey_neverConfusesPortraitWithLandscape() {
        val portraitKey = "p_app:com.example/.Main"
        val landscapeKey = "p_L_app:com.example/.Main"

        assertTrue(HomeLayoutStore.isOrientationKey(portraitKey, landscape = false))
        assertFalse(HomeLayoutStore.isOrientationKey(landscapeKey, landscape = false))

        assertTrue(HomeLayoutStore.isOrientationKey(landscapeKey, landscape = true))
        assertFalse(HomeLayoutStore.isOrientationKey(portraitKey, landscape = true))
    }

    @Test
    fun settingsStore_sanitizesDockThicknessAndPosition() {
        assertEquals(0, SettingsStore.sanitizeDockThickness(0))
        assertEquals(0, SettingsStore.sanitizeDockThickness(-10))
        assertEquals(SettingsStore.MIN_DOCK_THICKNESS, SettingsStore.sanitizeDockThickness(20))
        assertEquals(120, SettingsStore.sanitizeDockThickness(120))
        assertEquals(SettingsStore.MAX_DOCK_THICKNESS, SettingsStore.sanitizeDockThickness(999))

        assertEquals(SettingsStore.DOCK_BOTTOM, SettingsStore.sanitizeDockPos(99))
        assertEquals(SettingsStore.DOCK_LEFT, SettingsStore.sanitizeDockPos(99, SettingsStore.DOCK_LEFT))
        assertEquals(SettingsStore.DOCK_RIGHT, SettingsStore.sanitizeDockPos(SettingsStore.DOCK_RIGHT, SettingsStore.DOCK_LEFT))
    }

    @Test
    fun parsePosition_acceptsValidAndRejectsInvalidOrNegative() {
        assertEquals(2 to 5, HomeLayoutStore.parsePosition("2,5"))
        assertEquals(0 to 0, HomeLayoutStore.parsePosition(" 0 , 0 "))
        assertNull(HomeLayoutStore.parsePosition(null))
        assertNull(HomeLayoutStore.parsePosition(""))
        assertNull(HomeLayoutStore.parsePosition("-1,2"))
        assertNull(HomeLayoutStore.parsePosition("1,-2"))
        assertNull(HomeLayoutStore.parsePosition("1,2,3"))
        assertNull(HomeLayoutStore.parsePosition("a,b"))
    }
}