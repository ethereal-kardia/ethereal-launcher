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
}
