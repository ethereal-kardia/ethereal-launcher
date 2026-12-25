package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class HomeGridPlacementTest {

    @Test
    fun clampWidgetRect_enforcesBoundsAndSpans() {
        // columns=4, pageCount=2 => totalCols=8, sub=2 => pageWidth=8u, totalWidth=16u
        val r = clampWidgetRect(WidgetGrid(col = 14, row = -3, spanX = 12, spanY = SettingsStore.MAX_ROWS * 2 + 10), columns = 4, totalCols = 8, sub = 2)
        assertEquals(8, r.spanX)
        assertEquals(SettingsStore.MAX_ROWS * 2, r.spanY)
        assertEquals(8, r.col)
        assertEquals(0, r.row)
        // ページ境界跨ぎ (pageWidth=8u, col=6, spanX=4 -> 6..10) は page0 右端 col=4 に吸着
        val cross = clampWidgetRect(WidgetGrid(col = 6, row = 0, spanX = 4, spanY = 4), columns = 4, totalCols = 8, sub = 2)
        assertEquals(4, cross.col)
    }

    @Test
    fun clampWidgetRect_enforcesVerticalPageBounds() {
        // rowsPerVPage=6, vPageCount=2, sub=2 => perVPageUnits=12, totalVUnits=24
        val crossV = clampWidgetRect(
            WidgetGrid(col = 0, row = 10, spanX = 4, spanY = 4),
            columns = 4, totalCols = 8, sub = 2, rowsPerVPage = 6, vPageCount = 2
        )
        assertEquals(8, crossV.row)
        assertEquals(4, crossV.spanY)

        val tall = clampWidgetRect(
            WidgetGrid(col = 0, row = 18, spanX = 4, spanY = 20),
            columns = 4, totalCols = 8, sub = 2, rowsPerVPage = 6, vPageCount = 2
        )
        assertEquals(12, tall.spanY)
        assertEquals(12, tall.row)
    }

    @Test
    fun findNearestFreeCell_avoidsOccupiedAndSupportsDeepDropRow() {
        val occupied = setOf(cellKey(20, 2), cellKey(20, 1))
        val exact = findNearestFreeCell(occupied, totalCols = 4, rowsMin = 5, dropCol0 = 2, dropRow0 = 20)
        assertNotNull(exact)
        // (2,20) と (1,20) が埋まっているので同じ行の (3,20) が最短（縦移動は1.4倍重み）
        assertEquals(3 to 20, exact)
    }

    @Test
    fun findNearestFreeCell_noKeyCollisionWhenColExceeds1000() {
        // row=0, col=1005 が埋まっていても row=1, col=5 とは衝突しない
        val occupied = setOf(cellKey(0, 1005))
        val free = findNearestFreeCell(occupied, totalCols = 1100, rowsMin = 5, dropCol0 = 5, dropRow0 = 1)
        assertEquals(5 to 1, free)
    }

    @Test
    fun findNextFreeCellInBands_fillsPage0BeforePage1ThenNextBand() {
        val occupied = HashSet<Long>()
        // Page 0 (col 0..1, row 0..1) を全て埋める
        for (r in 0..1) for (c in 0..1) occupied.add(cellKey(r, c))
        assertEquals(2 to 0, findNextFreeCellInBands(occupied, columns = 2, pageCount = 2, totalCols = 4, rowsMin = 2))

        // Page 1 (col 2..3, row 0..1) も埋める -> band 1 の Page 0 先頭 (0, 2) へ
        for (r in 0..1) for (c in 2..3) occupied.add(cellKey(r, c))
        assertEquals(0 to 2, findNextFreeCellInBands(occupied, columns = 2, pageCount = 2, totalCols = 4, rowsMin = 2))
    }
}
