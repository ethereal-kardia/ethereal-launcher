package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerOrderTest {

    private data class Stub(val key: String, val label: String)

    @Test
    fun orderDrawerItems_preservesRankOrderDuringSearch() {
        val ranked = listOf(
            Stub("a", "カメラ"),
            Stub("b", "あいうカメラ"),
            Stub("c", "MyCamera")
        )
        val resAlpha = orderDrawerItems(ranked, hasQuery = true, sortAlpha = true, savedOrder = listOf("c", "b", "a"), keyOf = { it.key }, labelOf = { it.label })
        assertEquals(listOf("a", "b", "c"), resAlpha.map { it.key })

        val resSaved = orderDrawerItems(ranked, hasQuery = true, sortAlpha = false, savedOrder = listOf("c", "b", "a"), keyOf = { it.key }, labelOf = { it.label })
        assertEquals(listOf("a", "b", "c"), resSaved.map { it.key })
    }

    @Test
    fun orderDrawerItems_sortsByAlphaOrSavedOrderWhenNoQuery() {
        val items = listOf(
            Stub("c", "カメラ"),
            Stub("a", "アプリ"),
            Stub("z", "設定")
        )
        val alpha = orderDrawerItems(items, hasQuery = false, sortAlpha = true, savedOrder = emptyList(), keyOf = { it.key }, labelOf = { it.label })
        assertEquals(listOf("a", "c", "z"), alpha.map { it.key })

        val saved = orderDrawerItems(items, hasQuery = false, sortAlpha = false, savedOrder = listOf("z", "a"), keyOf = { it.key }, labelOf = { it.label })
        // 保存済み(z, a)が先、未保存(c)は末尾
        assertEquals(listOf("z", "a", "c"), saved.map { it.key })
    }

    @Test
    fun buildDrawerIndexGroups_buildsUniqueFirstIndicesAndHidesOnSearch() {
        val ordered = listOf(
            Stub("1", "アプリ"),
            Stub("2", "ヴィレッジ"),
            Stub("3", "カメラ"),
            Stub("4", "カレンダー"),
            Stub("5", "設定")
        )
        val groups = buildDrawerIndexGroups(ordered, sortAlpha = true, hasQuery = false, labelOf = { it.label })
        assertEquals(listOf("あ" to 0, "か" to 2, "他" to 4), groups)

        assertTrue(buildDrawerIndexGroups(ordered, sortAlpha = true, hasQuery = true, labelOf = { it.label }).isEmpty())
        assertTrue(buildDrawerIndexGroups(ordered, sortAlpha = false, hasQuery = false, labelOf = { it.label }).isEmpty())
    }
}
