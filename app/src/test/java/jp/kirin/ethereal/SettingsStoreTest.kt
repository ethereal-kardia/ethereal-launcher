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
}
