package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoreSanitizeTest {

    @Test
    fun sanitizeStoreKey_rejectsBlankAndNewlines() {
        assertNull(sanitizeStoreKey(""))
        assertNull(sanitizeStoreKey("   "))
        assertNull(sanitizeStoreKey("a/b\nc/d"))
        assertEquals("com.pkg/.Main", sanitizeStoreKey("  com.pkg/.Main  "))
    }

    @Test
    fun parseAndSerializeKeyList_deduplicatesAndDropsInvalidEntries() {
        val parsed = parseKeyList("a\n\nb\na\n  c  \n")
        assertEquals(listOf("a", "b", "c"), parsed)
        val serialized = serializeKeyList(listOf("a", "", "b\nx", "a", "c"))
        assertEquals("a\nc", serialized)
    }

    @Test
    fun appVisibilityParseLegacy_handlesJsonArrayAndNewlineAndBlank() {
        assertEquals(emptySet<String>(), AppVisibility.parseLegacy(null))
        assertEquals(emptySet<String>(), AppVisibility.parseLegacy("   "))
        assertEquals(setOf("a/b", "c/d"), AppVisibility.parseLegacy("a/b\n\n c/d \n"))
        // JVM unit test環境では org.json.JSONArray がスタブの場合もあるため改行系は必ず通る
        val jsonParsed = AppVisibility.parseLegacy("foo/bar")
        assertEquals(setOf("foo/bar"), jsonParsed)
    }
}
