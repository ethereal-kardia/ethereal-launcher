package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchUtilTest {

    @Test
    fun normalize_handlesFullWidthHalfWidthKatakanaAndCase() {
        assertEquals("かめら", SearchUtil.normalize("カメラ"))
        assertEquals("かめら", SearchUtil.normalize("ｶﾒﾗ"))
        assertEquals("かめら", SearchUtil.normalize("かめら"))
        assertEquals("google", SearchUtil.normalize("Ｇｏｏｇｌｅ"))
    }

    @Test
    fun tokens_splitsWhitespaceAndNormalizes() {
        assertTrue(SearchUtil.tokens("   ").isEmpty())
        assertTrue(SearchUtil.tokens("　　").isEmpty())
        assertEquals(listOf("かめら", "google"), SearchUtil.tokens("  カメラ   Ｇｏｏｇｌｅ "))
        assertEquals(listOf("ぐーぐる", "まっぷ"), SearchUtil.tokens("グーグル　マップ"))
        assertTrue(SearchUtil.matches("Googleマップ", "Google　マップ"))
    }

    @Test
    fun matches_supportsJapaneseAndMultiTokens() {
        assertTrue(SearchUtil.matches("カメラ", "かめら"))
        assertTrue(SearchUtil.matches("Agent Inbox", "agent inbox"))
        assertTrue(SearchUtil.matches("Agent Inbox", ""))
        assertFalse(SearchUtil.matches("Agent Inbox", "agent mail"))
    }

    @Test
    fun rank_ordersPrefixBeforeWordBoundaryBeforeSubstring() {
        assertEquals(0, SearchUtil.rank("Hello World", listOf("hello")))
        assertEquals(1, SearchUtil.rank("Hello World", listOf("world")))
        assertEquals(1, SearchUtil.rank("hello-world", listOf("world")))
        assertEquals(2, SearchUtil.rank("helloworld", listOf("world")))
        assertEquals(Int.MAX_VALUE, SearchUtil.rank("Hello World", listOf("xyz")))
    }

    @Test
    fun sortGroupKey_mapsJapaneseRowsLatinDigitsAndKanji() {
        assertEquals("あ", sortGroupKey("アプリ"))
        assertEquals("あ", sortGroupKey("ヴィレッジ"))
        assertEquals("か", sortGroupKey("カメラ"))
        assertEquals("か", sortGroupKey("ｶﾒﾗ"))
        assertEquals("A", sortGroupKey("agent"))
        assertEquals("A", sortGroupKey("　 Agent"))
        assertEquals("#", sortGroupKey("1Password"))
        assertEquals("#", sortGroupKey("   "))
        assertEquals("他", sortGroupKey("設定"))
    }
}