package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemCustomStoreTest {

    @Test
    fun resolveLabelVisible_respectsOverrideAndFallsBackToGlobal() {
        assertTrue(ItemCustomStore.resolveLabelVisible(ItemCustomStore.LABEL_DEFAULT, globalDefault = true))
        assertFalse(ItemCustomStore.resolveLabelVisible(ItemCustomStore.LABEL_DEFAULT, globalDefault = false))
        assertTrue(ItemCustomStore.resolveLabelVisible(ItemCustomStore.LABEL_SHOW, globalDefault = false))
        assertFalse(ItemCustomStore.resolveLabelVisible(ItemCustomStore.LABEL_HIDE, globalDefault = true))
        assertTrue(ItemCustomStore.resolveLabelVisible(99, globalDefault = true))
    }

    @Test
    fun resolveDisplayName_prefersTrimmedCustomLabelAndFallsBackToOriginal() {
        assertEquals("カメラ", ItemCustomStore.resolveDisplayName(null, "カメラ"))
        assertEquals("カメラ", ItemCustomStore.resolveDisplayName("   ", "カメラ"))
        assertEquals("写真機", ItemCustomStore.resolveDisplayName("  写真機  ", "カメラ"))
    }

    @Test
    fun itemCustomMap_resolvesPerAppKeyIndependently() {
        val map = ItemCustomMap(
            labels = mapOf("pkg/a" to "メモ"),
            labelModes = mapOf("pkg/a" to ItemCustomStore.LABEL_HIDE, "pkg/b" to ItemCustomStore.LABEL_SHOW)
        )
        assertEquals("メモ", map.displayName("pkg/a", "Notes"))
        assertEquals("Browser", map.displayName("pkg/b", "Browser"))
        assertNull(map.customLabel("pkg/b"))
        assertFalse(map.isLabelVisible("pkg/a", globalDefault = true))
        assertTrue(map.isLabelVisible("pkg/b", globalDefault = false))
        assertTrue(map.isLabelVisible("pkg/c", globalDefault = true))
    }
}