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
}
