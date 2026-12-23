package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetHostManagerTest {

    @Test
    fun mergePersistedWidgetIds_preservesPendingRestoreIdsWithoutDuplicates() {
        val merged = mergePersistedWidgetIds(activeIds = listOf(10, 20), pendingRestoreIds = listOf(20, 30, 40))
        assertEquals("10,20,30,40", merged)
    }

    @Test
    fun parseWidgetGrid_supportsSubgridAndLegacyCellFormats() {
        assertEquals(WidgetGrid(2, 4, 8, 6), parseWidgetGrid("u,2,4,8,6"))
        assertEquals(WidgetGrid(4, 8, 8, 4), parseWidgetGrid("1,2,2,1"))
        assertNull(parseWidgetGrid(null))
        assertNull(parseWidgetGrid("bad,data"))
        assertNull(parseWidgetGrid("u,-1,0,4,4"))
        assertNull(parseWidgetGrid("u,0,0,0,4"))
        assertNull(parseWidgetGrid("0,0,2,0"))
    }

    @Test
    fun resolveWidgetMinSizeDp_fallsBackToTargetCellAndGuardsZeroDensity() {
        // minWidth/minHeight が 0 でも API31+ の targetCell 指定からサイズを算出
        assertEquals(280 to 140, resolveWidgetMinSizeDp(0, 0, targetCellWidth = 4, targetCellHeight = 2, density = 2f))
        // 通常 px 指定は density で割って dp 化、40dp 未満は 40dp へ丸め
        assertEquals(150 to 40, resolveWidgetMinSizeDp(300, 20, targetCellWidth = 0, targetCellHeight = 0, density = 2f))
        // density <= 0 でもクラッシュせず 1f 扱いで安全に算出
        assertEquals(100 to 100, resolveWidgetMinSizeDp(0, 0, targetCellWidth = 0, targetCellHeight = 0, density = 0f))
    }

    @Test
    fun shiftWidgetColForInsertedPage_shiftsSubgridColumnsAtOrAfterInsertPoint() {
        // columns=4, sub=4 → 1ページ = 16サブ列
        // 中間挿入(index 1): 16サブ列目以降のみ右へ、row/spanX/spanYは不変
        assertEquals(WidgetGrid(0, 1, 2, 3), shiftWidgetColForInsertedPage(WidgetGrid(0, 1, 2, 3), 1, 4))
        assertEquals(WidgetGrid(15, 1, 2, 3), shiftWidgetColForInsertedPage(WidgetGrid(15, 1, 2, 3), 1, 4))
        assertEquals(WidgetGrid(32, 1, 2, 3), shiftWidgetColForInsertedPage(WidgetGrid(16, 1, 2, 3), 1, 4))
        assertEquals(WidgetGrid(36, 1, 2, 3), shiftWidgetColForInsertedPage(WidgetGrid(20, 1, 2, 3), 1, 4))
        // 先頭挿入(index 0): col 0 -> col 16
        assertEquals(WidgetGrid(16, 1, 2, 3), shiftWidgetColForInsertedPage(WidgetGrid(0, 1, 2, 3), 0, 4))
    }

    @Test
    fun shiftWidgetColForRemovedPage_shiftsSubgridColumnsAfterRemovedPage() {
        // columns=4, sub=4 → 1ページ = 16サブ列
        // 先頭削除(index 0): page1(col 16) -> page0(col 0), page2(col 32) -> page1(col 16)
        assertEquals(WidgetGrid(0, 1, 2, 3), shiftWidgetColForRemovedPage(WidgetGrid(16, 1, 2, 3), 0, 4))
        assertEquals(WidgetGrid(16, 1, 2, 3), shiftWidgetColForRemovedPage(WidgetGrid(32, 1, 2, 3), 0, 4))
        // 中間削除(index 1): page0(col 0..15)不変、page2(col 32..36) -> page1(col 16..20)
        assertEquals(WidgetGrid(0, 1, 2, 3), shiftWidgetColForRemovedPage(WidgetGrid(0, 1, 2, 3), 1, 4))
        assertEquals(WidgetGrid(15, 1, 2, 3), shiftWidgetColForRemovedPage(WidgetGrid(15, 1, 2, 3), 1, 4))
        assertEquals(WidgetGrid(16, 1, 2, 3), shiftWidgetColForRemovedPage(WidgetGrid(32, 1, 2, 3), 1, 4))
        assertEquals(WidgetGrid(20, 1, 2, 3), shiftWidgetColForRemovedPage(WidgetGrid(36, 1, 2, 3), 1, 4))
    }

    @Test
    fun shiftWidgetColForSwappedPages_swapsOnlyTargetPages() {
        // columns=4, sub=4 → 1ページ = 16サブ列
        assertEquals(WidgetGrid(18, 1, 2, 3), shiftWidgetColForSwappedPages(WidgetGrid(2, 1, 2, 3), 0, 1, 4))
        assertEquals(WidgetGrid(2, 1, 2, 3), shiftWidgetColForSwappedPages(WidgetGrid(18, 1, 2, 3), 0, 1, 4))
        assertEquals(WidgetGrid(34, 1, 2, 3), shiftWidgetColForSwappedPages(WidgetGrid(34, 1, 2, 3), 0, 1, 4))
    }

    @Test
    fun remapWidgetColForColumnsChange_preservesPageOnExpandAndShrink() {
        // 4列(16sub) -> 5列(20sub): page1 先頭(col=16) -> page1 先頭(col=20)
        assertEquals(
            WidgetGrid(0, 0, 8, 8),
            remapWidgetColForColumnsChange(WidgetGrid(0, 0, 8, 8), oldColumns = 4, newColumns = 5)
        )
        assertEquals(
            WidgetGrid(20, 4, 8, 8),
            remapWidgetColForColumnsChange(WidgetGrid(16, 4, 8, 8), oldColumns = 4, newColumns = 5)
        )
        // 5列(20sub) -> 4列(16sub): page0 右端(col=16,spanX=4) -> page0 右端(col=12,spanX=4)
        assertEquals(
            WidgetGrid(12, 0, 4, 4),
            remapWidgetColForColumnsChange(WidgetGrid(16, 0, 4, 4), oldColumns = 5, newColumns = 4)
        )
        // 5列全幅(spanX=20) -> 4列全幅(spanX=16)に収める
        assertEquals(
            WidgetGrid(0, 0, 16, 4),
            remapWidgetColForColumnsChange(WidgetGrid(0, 0, 20, 4), oldColumns = 5, newColumns = 4)
        )
        // page1 先頭(col=20) -> page1 先頭(col=16)
        assertEquals(
            WidgetGrid(16, 2, 8, 4),
            remapWidgetColForColumnsChange(WidgetGrid(20, 2, 8, 4), oldColumns = 5, newColumns = 4)
        )
    }
}
