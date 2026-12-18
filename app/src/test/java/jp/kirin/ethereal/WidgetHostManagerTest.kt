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
}
