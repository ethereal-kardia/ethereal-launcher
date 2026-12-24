package jp.kirin.ethereal

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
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

    @Test
    fun slotList_preservesEmptyGapsWithoutAutoAlignment() {
        val slots = listOf("a", null, null, "b", null)
        val raw = serializeSlotList(slots)
        assertEquals(slots, parseSlotList(raw, 5))
        // 空きスロットへ移動しても元スロットが空のまま残り、他アイコンは動かない
        val moved = moveOrSwapDockSlot(slots, 0, 2)
        assertEquals(listOf(null, null, "a", "b", null), moved)
        // 既存アイコン同士は入れ替え
        val swapped = moveOrSwapDockSlot(moved, 2, 3)
        assertEquals(listOf(null, null, "b", "a", null), swapped)
    }

    @Test
    fun placeKeyInSlots_targetsExactSlotOrNearestEmpty() {
        val initial = listOf("a", null, null, "b", null)
        // 空きスロット(4)へ直接配置
        assertEquals(listOf("a", null, null, "b", "c"), placeKeyInSlots(initial, "c", 4, 5))
        // 埋まっているスロット(3)へドロップしたら最近傍の空き(2 または 4)へ配置し既存を消さない
        val near = placeKeyInSlots(initial, "c", 3, 5)
        assertEquals("b", near[3])
        assertTrue(near[2] == "c" || near[4] == "c")
        // 既に存在するキーを別スロットへ移すと元スロットが空きになる
        assertEquals(listOf(null, "a", null, "b", null), placeKeyInSlots(initial, "a", 1, 5))
        // 満杯のときは元の配置を壊さず新規キーを含まない
        val full = listOf("a", "b", "c")
        val fullRes = placeKeyInSlots(full, "d", 1, 3)
        assertEquals(full, fullRes)
        assertTrue("d" !in fullRes)
        // 空きスロット予約トークン "-" や空白・改行入りキーは無視する
        assertEquals(initial, placeKeyInSlots(initial, "-", 1, 5))
        assertEquals(initial, placeKeyInSlots(initial, "  \n ", 1, 5))
        // 範囲外インデックスへの移動・入れ替えは元のリストを返す
        assertEquals(initial, moveOrSwapDockSlot(initial, -1, 2))
        assertEquals(initial, moveOrSwapDockSlot(initial, 0, 99))
    }

    @Test
    fun dockSlotAtPoint_mapsHorizontalAndVerticalGrids() {
        val hBounds = Rect(0f, 1000f, 1000f, 1200f)
        // 横ドック 2段×5スロット (cols=5, rows=2)
        assertEquals(0, dockSlotAtPoint(Offset(100f, 1050f), hBounds, horizontal = true, rows = 2, slotsPerRow = 5))
        assertEquals(4, dockSlotAtPoint(Offset(950f, 1050f), hBounds, horizontal = true, rows = 2, slotsPerRow = 5))
        assertEquals(5, dockSlotAtPoint(Offset(100f, 1150f), hBounds, horizontal = true, rows = 2, slotsPerRow = 5))
        assertEquals(9, dockSlotAtPoint(Offset(950f, 1150f), hBounds, horizontal = true, rows = 2, slotsPerRow = 5))

        val vBounds = Rect(0f, 0f, 200f, 1000f)
        // 縦ドック 2段×5スロット (cols=2, rows=5)
        assertEquals(0, dockSlotAtPoint(Offset(50f, 100f), vBounds, horizontal = false, rows = 2, slotsPerRow = 5))
        assertEquals(1, dockSlotAtPoint(Offset(150f, 100f), vBounds, horizontal = false, rows = 2, slotsPerRow = 5))
        assertEquals(8, dockSlotAtPoint(Offset(50f, 900f), vBounds, horizontal = false, rows = 2, slotsPerRow = 5))
        assertEquals(9, dockSlotAtPoint(Offset(150f, 900f), vBounds, horizontal = false, rows = 2, slotsPerRow = 5))
    }

    @Test
    fun resolveDockBackgroundColor_handlesPresetsTransparentAndHighlight() {
        assertEquals(Color.Transparent, resolveDockBackgroundColor(SettingsStore.DOCK_BG_NONE, SettingsStore.DOCK_ALPHA_SOLID, resizing = false, highlight = false))
        assertTrue(resolveDockBackgroundColor(SettingsStore.DOCK_BG_NONE, SettingsStore.DOCK_ALPHA_LIGHT, resizing = false, highlight = true).alpha > 0f)
        val blackDark = resolveDockBackgroundColor(SettingsStore.DOCK_BG_BLACK, SettingsStore.DOCK_ALPHA_DARK, resizing = false, highlight = false)
        assertEquals(0f, blackDark.red, 0.001f)
        assertEquals(0.68f, blackDark.alpha, 0.01f)
    }

    @Test
    fun pageIndicatorWindow_clampsWindowForManyPages() {
        assertEquals(0..4, pageIndicatorWindow(5, 2, maxDots = 7))
        assertEquals(0..6, pageIndicatorWindow(20, 0, maxDots = 7))
        assertEquals(7..13, pageIndicatorWindow(20, 10, maxDots = 7))
        assertEquals(13..19, pageIndicatorWindow(20, 19, maxDots = 7))
    }

    @Test
    fun drawerCellScale_distinguishesIdlePressedLongPressedAndDragging() {
        assertEquals(1f, drawerCellScale(pressed = false, longPressed = false, draggingOut = false), 0.001f)
        assertTrue(drawerCellScale(pressed = true, longPressed = false, draggingOut = false) < 1f)
        assertTrue(drawerCellScale(pressed = true, longPressed = true, draggingOut = false) > 1f)
        assertTrue(drawerCellScale(pressed = true, longPressed = true, draggingOut = true) < 1f)
    }

    @Test
    fun dockSlotAtPoint_supportsTwentySlotsPerRow() {
        val hBounds = Rect(0f, 1000f, 2000f, 1100f)
        assertEquals(0, dockSlotAtPoint(Offset(10f, 1050f), hBounds, horizontal = true, rows = 1, slotsPerRow = 20))
        assertEquals(19, dockSlotAtPoint(Offset(1990f, 1050f), hBounds, horizontal = true, rows = 1, slotsPerRow = 20))
    }

    @Test
    fun fitDockIconDp_clampsWhenDenseAndPreservesWhenSpacious() {
        // 800dp幅に20個並べると1セル約39dp → 44dpアイコンは35dpへ縮小される
        val dense = fitDockIconDp(iconDp = 44, dockWidthDp = 800f, dockHeightDp = 80f, horizontal = true, cols = 20, gridRows = 1, labelsVisible = false)
        assertTrue("dense icon should shrink below 44dp, got $dense", dense in 16..39)
        // 800dp幅に5個なら十分余裕があるので44dpのまま維持
        val spacious = fitDockIconDp(iconDp = 44, dockWidthDp = 800f, dockHeightDp = 80f, horizontal = true, cols = 5, gridRows = 1, labelsVisible = false)
        assertEquals(44, spacious)
    }
}