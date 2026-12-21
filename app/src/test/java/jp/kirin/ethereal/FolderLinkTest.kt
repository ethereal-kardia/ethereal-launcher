package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderLinkTest {
    @Test
    fun roundTripAndInvalidInput() {
        val encoded = FolderStore.serializeLinkedIds(setOf(42L, 7L, 100L))
        assertEquals("7,42,100", encoded)
        assertEquals(setOf(7L, 42L, 100L), FolderStore.parseLinkedIds(encoded))
        assertEquals(setOf(1L, 2L), FolderStore.parseLinkedIds("[1, 2, bad, -5]"))
        assertEquals(emptySet<Long>(), FolderStore.parseLinkedIds(""))
        assertEquals(emptySet<Long>(), FolderStore.parseLinkedIds("   "))
    }

    @Test
    fun pruneLinkedIds_removesDeletedFolderIds() {
        val folders = listOf(AppFolder(1L, "A", listOf("k1")), AppFolder(3L, "C", listOf("k2")))
        assertEquals(setOf(1L, 3L), FolderStore.pruneLinkedIds(setOf(1L, 2L, 3L, 99L), folders))
        assertEquals(emptySet<Long>(), FolderStore.pruneLinkedIds(setOf(2L), emptyList()))
    }
}