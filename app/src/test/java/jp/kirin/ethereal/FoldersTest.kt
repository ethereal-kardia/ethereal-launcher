package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {

    @Test
    fun applyCreate_stripsDuplicateKeysPrunesEmptyAndGeneratesUniqueId() {
        val initial = listOf(AppFolder(1000L, "Old", listOf("a")))
        val (updated, created) = FolderStore.applyCreate(initial, "", listOf("a", "a", "b"), nowMs = 1000L)
        assertEquals(1, updated.size)
        assertEquals(1001L, created.id)
        assertEquals("フォルダ", created.name)
        assertEquals(listOf("a", "b"), created.keys)

        val (_, trimmed) = FolderStore.applyCreate(updated, "  仕事  ", listOf("c"), nowMs = 2000L)
        assertEquals("仕事", trimmed.name)
    }

    @Test
    fun applySetMembers_dedupesAndPrunesEmptyFolders() {
        val initial = listOf(
            AppFolder(1L, "F1", listOf("a", "b")),
            AppFolder(2L, "F2", listOf("c"))
        )
        // F1 に c を移すと F2 は空になって削除される
        val moved = FolderStore.applySetMembers(initial, 1L, listOf("a", "c", "c"))
        assertEquals(1, moved.size)
        assertEquals(listOf("a", "c"), moved[0].keys)

        // F1 を空にすると F1 も削除される
        val emptied = FolderStore.applySetMembers(moved, 1L, emptyList())
        assertTrue(emptied.isEmpty())
    }

    @Test
    fun applyAssignAndRemoveKey_prunesEmptyFolders() {
        val initial = listOf(
            AppFolder(1L, "F1", listOf("a")),
            AppFolder(2L, "F2", listOf("b"))
        )
        val reassigned = FolderStore.applyAssign(initial, "a", 2L)
        assertEquals(1, reassigned.size)
        assertEquals(2L, reassigned[0].id)
        assertEquals(listOf("b", "a"), reassigned[0].keys)

        val removed = FolderStore.applyRemoveKeyFromAll(reassigned, "a")
        assertEquals(listOf("b"), removed[0].keys)
    }

    @Test
    fun folderOf_findsContainingFolderOrNull() {
        val f1 = AppFolder(1L, "Work", listOf("a", "b"))
        val f2 = AppFolder(2L, "Media", listOf("c"))
        assertEquals(f1, FolderStore.folderOf(listOf(f1, f2), "b"))
        assertEquals(f2, FolderStore.folderOf(listOf(f1, f2), "c"))
        assertNull(FolderStore.folderOf(listOf(f1, f2), "z"))
    }

    @Test
    fun blankKeys_areFilteredAndIgnored() {
        val (createdList, created) = FolderStore.applyCreate(emptyList(), "Test", listOf("", "  ", "a", "a"), nowMs = 10L)
        assertEquals(listOf("a"), created.keys)

        val updated = FolderStore.applySetMembers(createdList, created.id, listOf(" ", "b", ""))
        assertEquals(listOf("b"), updated[0].keys)

        val unchanged = FolderStore.applyAssign(updated, "   ", created.id)
        assertEquals(updated, unchanged)
    }
}
