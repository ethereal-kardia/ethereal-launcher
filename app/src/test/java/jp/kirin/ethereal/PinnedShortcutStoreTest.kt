package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Test

class PinnedShortcutStoreTest {

    @Test
    fun parseItems_emptyAndBlank_returnsEmpty() {
        assertEquals(emptyList<PinnedShortcut>(), PinnedShortcutStore.parseItems(""))
        assertEquals(emptyList<PinnedShortcut>(), PinnedShortcutStore.parseItems("  \n \n"))
    }

    @Test
    fun parseItems_ignoresInvalidLinesAndFallsBackLabelToId() {
        val raw = "com.microsoft.emmx\tid1\tEdge\nbadline\n\tid2\ncom.microsoft.emmx\t\n  \ncom.microsoft.emmx\tid3"
        val parsed = PinnedShortcutStore.parseItems(raw)
        assertEquals(
            listOf(
                PinnedShortcut("com.microsoft.emmx", "id1", "Edge"),
                PinnedShortcut("com.microsoft.emmx", "id3", "id3")
            ),
            parsed
        )
    }

    @Test
    fun parseItems_deduplicatesByKey() {
        val raw = "pkg/a\tid\tA\npkg/a\tid\tB\npkg/a\tid\tC"
        assertEquals(listOf(PinnedShortcut("pkg/a", "id", "A")), PinnedShortcutStore.parseItems(raw))
    }

    @Test
    fun serializeItems_roundTripPreservesItems() {
        val items = listOf(
            PinnedShortcut("com.microsoft.emmx", "pin-1", "Edge"),
            PinnedShortcut("com.android.chrome", "pin-2", "Chrome")
        )
        val serialized = PinnedShortcutStore.serializeItems(items)
        assertEquals(items, PinnedShortcutStore.parseItems(serialized))
    }

    @Test
    fun serializeItems_sanitizesTabsAndNewlinesInFields() {
        val serialized = PinnedShortcutStore.serializeItems(
            listOf(PinnedShortcut("pkg\nx", "id\tz", "line1\nline2"))
        )
        assertEquals("pkg x\tid z\tline1 line2", serialized)
        assertEquals(
            listOf(PinnedShortcut("pkg x", "id z", "line1 line2")),
            PinnedShortcutStore.parseItems(serialized)
        )
    }

    @Test
    fun serializeItems_emptyLabelFallsBackToId() {
        assertEquals(
            "pkg\tid\tid",
            PinnedShortcutStore.serializeItems(listOf(PinnedShortcut("pkg", "id", "")))
        )
    }

    @Test
    fun serializeItems_deduplicatesByKey() {
        val serialized = PinnedShortcutStore.serializeItems(
            listOf(
                PinnedShortcut("pkg", "id", "A"),
                PinnedShortcut("pkg", "id", "B")
            )
        )
        assertEquals("pkg\tid\tA", serialized)
    }

    @Test
    fun serializeItems_dropsBlankPackageOrId() {
        val serialized = PinnedShortcutStore.serializeItems(
            listOf(
                PinnedShortcut("   ", "id1", "NoPkg"),
                PinnedShortcut("pkg1", "\t\n ", "NoId"),
                PinnedShortcut("pkg2", "id2", "Valid")
            )
        )
        assertEquals("pkg2\tid2\tValid", serialized)
    }

    @Test
    fun serializeItems_roundTripPreservesLegacyIntentUri() {
        val items = listOf(
            PinnedShortcut("com.microsoft.emmx", "pin-1", "Edge"),
            PinnedShortcut("legacy", "abc123", "Example", "intent://example.com#Intent;scheme=https;action=android.intent.action.VIEW;end")
        )
        val serialized = PinnedShortcutStore.serializeItems(items)
        assertEquals(items, PinnedShortcutStore.parseItems(serialized))
    }

    @Test
    fun mergeSystemPinned_addsMissingSystemShortcutsAndPreservesOrder() {
        val existing = listOf(PinnedShortcut("com.android.chrome", "c1", "Chrome"))
        val system = listOf(
            PinnedShortcut("com.android.chrome", "c1", "Chrome Updated"),
            PinnedShortcut("com.microsoft.emmx", "e1", "Edge Site")
        )
        val merged = PinnedShortcutStore.mergeSystemPinned(existing, system, emptySet())
        assertEquals(
            listOf(
                PinnedShortcut("com.android.chrome", "c1", "Chrome"),
                PinnedShortcut("com.microsoft.emmx", "e1", "Edge Site")
            ),
            merged
        )
    }

    @Test
    fun mergeSystemPinned_skipsDismissedShortcuts() {
        val existing = emptyList<PinnedShortcut>()
        val system = listOf(
            PinnedShortcut("com.microsoft.emmx", "e1", "Deleted"),
            PinnedShortcut("com.microsoft.emmx", "e2", "Keep")
        )
        val merged = PinnedShortcutStore.mergeSystemPinned(existing, system, setOf("com.microsoft.emmx/e1"))
        assertEquals(listOf(PinnedShortcut("com.microsoft.emmx", "e2", "Keep")), merged)
    }

    @Test
    fun renameItem_updatesMatchingShortcutLabelAndPreservesIntentUri() {
        val items = listOf(
            PinnedShortcut("com.android.chrome", "c1", "Example Domain", "https://example.com"),
            PinnedShortcut("com.microsoft.emmx", "e1", "GitHub")
        )
        val renamed = PinnedShortcutStore.renameItem(items, "com.android.chrome/c1", "  マイサイト\n2 ")
        assertEquals(
            listOf(
                PinnedShortcut("com.android.chrome", "c1", "マイサイト 2", "https://example.com"),
                PinnedShortcut("com.microsoft.emmx", "e1", "GitHub")
            ),
            renamed
        )
    }

    @Test
    fun renameItem_ignoresBlankLabelOrUnknownKey() {
        val items = listOf(PinnedShortcut("com.android.chrome", "c1", "Example"))
        assertEquals(items, PinnedShortcutStore.renameItem(items, "com.android.chrome/c1", "   \t\n "))
        assertEquals(items, PinnedShortcutStore.renameItem(items, "com.android.chrome/unknown", "New"))
    }
}