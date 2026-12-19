package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DockMathTest {

    @Test
    fun dockIsHorizontal_matchesBottomAndTopOnly() {
        assertTrue(dockIsHorizontal(SettingsStore.DOCK_BOTTOM))
        assertTrue(dockIsHorizontal(SettingsStore.DOCK_TOP))
        assertFalse(dockIsHorizontal(SettingsStore.DOCK_LEFT))
        assertFalse(dockIsHorizontal(SettingsStore.DOCK_RIGHT))
    }

    @Test
    fun computeDockResizeThickness_handlesAllFourEdgesAndClamps() {
        // 下ドック: 上方向(-Y)ドラッグで太くなる
        assertEquals(120, computeDockResizeThickness(SettingsStore.DOCK_BOTTOM, 100, 0f, -30f, 1.5f))
        // 上ドック: 下方向(+Y)ドラッグで太くなる
        assertEquals(120, computeDockResizeThickness(SettingsStore.DOCK_TOP, 100, 0f, 30f, 1.5f))
        // 左ドック: 右方向(+X)ドラッグで太くなる
        assertEquals(120, computeDockResizeThickness(SettingsStore.DOCK_LEFT, 100, 30f, 0f, 1.5f))
        // 右ドック: 左方向(-X)ドラッグで太くなる
        assertEquals(120, computeDockResizeThickness(SettingsStore.DOCK_RIGHT, 100, -30f, 0f, 1.5f))
        // 下限・上限クランプ
        assertEquals(SettingsStore.MIN_DOCK_THICKNESS, computeDockResizeThickness(SettingsStore.DOCK_BOTTOM, 80, 0f, 300f, 1.5f))
        assertEquals(SettingsStore.MAX_DOCK_THICKNESS, computeDockResizeThickness(SettingsStore.DOCK_BOTTOM, 300, 0f, -600f, 1.5f))
    }

    @Test
    fun dockRowCellDpAndAutoThickness_scaleWithRowsAndLabels() {
        val noLabel = dockRowCellDp(horizontal = true, iconDp = 44, labelsVisible = false)
        val withLabel = dockRowCellDp(horizontal = true, iconDp = 44, labelsVisible = true)
        assertTrue(withLabel > noLabel)

        val h1 = dockAutoThicknessDp(horizontal = true, rows = 1, iconDp = 44, labelsVisible = true)
        val h2 = dockAutoThicknessDp(horizontal = true, rows = 2, iconDp = 44, labelsVisible = true)
        assertTrue(h2 > h1)
        assertTrue(h1 >= SettingsStore.MIN_DOCK_THICKNESS)
        assertTrue(h2 <= SettingsStore.MAX_DOCK_THICKNESS)

        val v1 = dockAutoThicknessDp(horizontal = false, rows = 1, iconDp = 44, labelsVisible = false)
        assertTrue(v1 >= SettingsStore.MIN_DOCK_THICKNESS)
    }
}