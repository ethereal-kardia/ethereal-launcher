package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverviewMathTest {

    @Test
    fun overviewThumbSize_flipsAspectForLandscape() {
        val (pw, ph) = overviewThumbSize(false)
        val (lw, lh) = overviewThumbSize(true)
        assertTrue(ph > pw)
        assertTrue(lw > lh)
    }

    @Test
    fun overviewIconSize_fitsBothAxes() {
        // 横画面・高密度行数でも縦セル高を超えない
        val sz = overviewIconSize(thumbW = 132f, thumbH = 84f, cols = 4, rows = 10)
        assertTrue(sz <= 84f / 10f)
    }

    @Test
    fun computeOverviewRows_includesWidgetBottomRows() {
        val widgets = listOf(WidgetGrid(col = 0, row = 20, spanX = 8, spanY = 12)) // bottom sub-row 32 => cell row 8
        assertEquals(8, computeOverviewRows(rowsMin = 5, itemMaxRow = 3, widgets = widgets, sub = 4))
        assertEquals(6, computeOverviewRows(rowsMin = 5, itemMaxRow = 5, widgets = emptyList(), sub = 4))
    }

    @Test
    fun overviewInitialScrollIndex_keepsCurrentPageVisibleWithLeadingContext() {
        assertEquals(0, overviewInitialScrollIndex(0, 1))
        assertEquals(0, overviewInitialScrollIndex(0, 20))
        assertEquals(0, overviewInitialScrollIndex(1, 20))
        assertEquals(9, overviewInitialScrollIndex(10, 20))
        assertEquals(18, overviewInitialScrollIndex(99, 20))
    }

    @Test
    fun overviewInitialScrollIndex_accountsForInsertSlots() {
        assertEquals(0, overviewInitialScrollIndex(0, 1, hasInsertSlots = true))
        assertEquals(0, overviewInitialScrollIndex(0, 5, hasInsertSlots = true))
        assertEquals(2, overviewInitialScrollIndex(1, 5, hasInsertSlots = true))
        assertEquals(8, overviewInitialScrollIndex(99, 5, hasInsertSlots = true))
    }

    @Test
    fun hasItemsInVerticalPageFrom_detectsItemsAndWidgetsOnLastVerticalPage() {
        val itemsP0 = listOf(OverviewItem("app:a", col = 0, row = 5))
        val itemsP1 = listOf(OverviewItem("app:b", col = 0, row = 6))
        val widgetP0 = listOf(OverviewWidget(col = 0, row = 16, spanX = 4, spanY = 8)) // bottom=24 (row 6)
        val widgetP1 = listOf(OverviewWidget(col = 0, row = 24, spanX = 4, spanY = 4)) // bottom=28 (>24)
        assertFalse(hasItemsInVerticalPageFrom(minRow = 6, sub = 4, items = itemsP0, widgets = widgetP0))
        assertTrue(hasItemsInVerticalPageFrom(minRow = 6, sub = 4, items = itemsP1, widgets = emptyList()))
        assertTrue(hasItemsInVerticalPageFrom(minRow = 6, sub = 4, items = emptyList(), widgets = widgetP1))
    }

    @Test
    fun hasItemsInHorizontalPage_checksTargetPageItemsAndWidgets() {
        val items = listOf(OverviewItem("app:a", col = 0, row = 0), OverviewItem("app:b", col = 8, row = 0))
        val widgets = listOf(OverviewWidget(col = 32, row = 0, spanX = 8, spanY = 4)) // page 2 (cols=4, sub=4 -> 16/page)
        assertTrue(hasItemsInHorizontalPage(page = 0, columns = 4, sub = 4, items = items, widgets = widgets))
        assertFalse(hasItemsInHorizontalPage(page = 1, columns = 4, sub = 4, items = items, widgets = widgets))
        assertTrue(hasItemsInHorizontalPage(page = 2, columns = 4, sub = 4, items = emptyList(), widgets = widgets))
    }

    @Test
    fun pageAfterHorizontalRemoval_tracksCurrentPageSafely() {
        // 現在ページより前を削除 -> 左へ追従
        assertEquals(1, pageAfterHorizontalRemoval(currentPage = 2, removedPage = 0, newPageCount = 2))
        // 現在ページ自体を削除 -> 範囲内へクランプ
        assertEquals(1, pageAfterHorizontalRemoval(currentPage = 2, removedPage = 2, newPageCount = 2))
        assertEquals(1, pageAfterHorizontalRemoval(currentPage = 1, removedPage = 1, newPageCount = 2))
        // 現在ページより後ろを削除 -> そのまま
        assertEquals(0, pageAfterHorizontalRemoval(currentPage = 0, removedPage = 2, newPageCount = 2))
    }

    @Test
    fun pageAfterHorizontalSwap_followsSwappedCurrentPage() {
        assertEquals(1, pageAfterHorizontalSwap(currentPage = 0, pageA = 0, pageB = 1))
        assertEquals(0, pageAfterHorizontalSwap(currentPage = 1, pageA = 0, pageB = 1))
        assertEquals(2, pageAfterHorizontalSwap(currentPage = 2, pageA = 0, pageB = 1))
    }
}
