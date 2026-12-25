package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsStoreTest {

    @Test
    fun sanitizeDockPos_usesOrientationSpecificDefaultsForInvalidValues() {
        assertEquals(SettingsStore.DOCK_BOTTOM, SettingsStore.sanitizeDockPos(99))
        assertEquals(SettingsStore.DOCK_LEFT, SettingsStore.sanitizeDockPos(99, SettingsStore.DOCK_LEFT))
        assertEquals(SettingsStore.DOCK_RIGHT, SettingsStore.sanitizeDockPos(SettingsStore.DOCK_RIGHT, SettingsStore.DOCK_LEFT))
    }

    @Test
    fun sanitizeDockThickness_handlesAutoZeroAndClampsPositiveDp() {
        assertEquals(0, SettingsStore.sanitizeDockThickness(0))
        assertEquals(0, SettingsStore.sanitizeDockThickness(-5))
        assertEquals(SettingsStore.MIN_DOCK_THICKNESS, SettingsStore.sanitizeDockThickness(1))
        assertEquals(SettingsStore.MAX_DOCK_THICKNESS, SettingsStore.sanitizeDockThickness(9999))
        assertEquals(80, SettingsStore.sanitizeDockThickness(80))
    }

    @Test
    fun sanitizeSystemBarStyle_acceptsValidAndFallsBackToLightIcons() {
        assertEquals(SettingsStore.SYSTEM_BAR_LIGHT_ICONS, SettingsStore.sanitizeSystemBarStyle(SettingsStore.SYSTEM_BAR_LIGHT_ICONS))
        assertEquals(SettingsStore.SYSTEM_BAR_DARK_ICONS, SettingsStore.sanitizeSystemBarStyle(SettingsStore.SYSTEM_BAR_DARK_ICONS))
        assertEquals(SettingsStore.SYSTEM_BAR_AUTO, SettingsStore.sanitizeSystemBarStyle(SettingsStore.SYSTEM_BAR_AUTO))
        assertEquals(SettingsStore.SYSTEM_BAR_LIGHT_ICONS, SettingsStore.sanitizeSystemBarStyle(-1))
        assertEquals(SettingsStore.SYSTEM_BAR_LIGHT_ICONS, SettingsStore.sanitizeSystemBarStyle(99))
    }

    @Test
    fun sanitizeDockBgColorAndAlpha_acceptValidAndFallback() {
        assertEquals(SettingsStore.DOCK_BG_WHITE, SettingsStore.sanitizeDockBgColor(-1))
        assertEquals(SettingsStore.DOCK_BG_NONE, SettingsStore.sanitizeDockBgColor(SettingsStore.DOCK_BG_NONE))
        assertEquals(SettingsStore.DOCK_BG_WHITE, SettingsStore.sanitizeDockBgColor(99))

        assertEquals(SettingsStore.DOCK_ALPHA_LIGHT, SettingsStore.sanitizeDockBgAlpha(-1))
        assertEquals(SettingsStore.DOCK_ALPHA_SOLID, SettingsStore.sanitizeDockBgAlpha(SettingsStore.DOCK_ALPHA_SOLID))
        assertEquals(SettingsStore.DOCK_ALPHA_LIGHT, SettingsStore.sanitizeDockBgAlpha(99))
    }

    @Test
    fun maxHomePages_isExpandedBeyondFive() {
        assertEquals(99, SettingsStore.MAX_HOME_PAGES)
        assertEquals(1, SettingsStore.DEFAULT_HOME_VERTICAL_PAGES)
    }

    @Test
    fun maxDockSlots_allowsUpToTwenty() {
        assertEquals(20, SettingsStore.MAX_DOCK_SLOTS)
    }

    @Test
    fun dockVisibleKey_isOrientationIndependent() {
        assertEquals("dock_visible", SettingsStore.orientedKey(SettingsStore.KEY_DOCK_VISIBLE, false))
        assertEquals("dock_visible_landscape", SettingsStore.orientedKey(SettingsStore.KEY_DOCK_VISIBLE, true))
    }

    @Test
    fun gridLimits_allow100OnHomeAndKeepDrawerAt20() {
        assertEquals(100, SettingsStore.MAX_COLUMNS)
        assertEquals(100, SettingsStore.MAX_ROWS)
        assertEquals(20, SettingsStore.MAX_DRAWER_COLUMNS)
    }

    @Test
    fun guideLineThinning_thinsDenseGrids() {
        assertEquals(1, guideLineStep(40f))
        assertEquals(2, guideLineStep(15f))
        assertEquals(5, guideLineStep(8f))
        assertEquals(true, shouldShowSubGuide(40f, step = 2, sub = 4))
        assertEquals(false, shouldShowSubGuide(18f, step = 2, sub = 4))
    }
}
