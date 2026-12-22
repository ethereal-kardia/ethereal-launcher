package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutStoreTest {

    @Test
    fun isOrientationKey_neverConfusesPortraitWithLandscape() {
        val portraitKey = "p_app:com.example/.Main"
        val landscapeKey = "p_L_app:com.example/.Main"

        assertTrue(HomeLayoutStore.isOrientationKey(portraitKey, landscape = false))
        assertFalse(HomeLayoutStore.isOrientationKey(landscapeKey, landscape = false))

        assertTrue(HomeLayoutStore.isOrientationKey(landscapeKey, landscape = true))
        assertFalse(HomeLayoutStore.isOrientationKey(portraitKey, landscape = true))
    }

    @Test
    fun settingsStore_sanitizesDockThicknessAndPosition() {
        assertEquals(0, SettingsStore.sanitizeDockThickness(0))
        assertEquals(0, SettingsStore.sanitizeDockThickness(-10))
        assertEquals(SettingsStore.MIN_DOCK_THICKNESS, SettingsStore.sanitizeDockThickness(20))
        assertEquals(120, SettingsStore.sanitizeDockThickness(120))
        assertEquals(SettingsStore.MAX_DOCK_THICKNESS, SettingsStore.sanitizeDockThickness(999))

        assertEquals(SettingsStore.DOCK_BOTTOM, SettingsStore.sanitizeDockPos(99))
        assertEquals(SettingsStore.DOCK_LEFT, SettingsStore.sanitizeDockPos(99, SettingsStore.DOCK_LEFT))
        assertEquals(SettingsStore.DOCK_RIGHT, SettingsStore.sanitizeDockPos(SettingsStore.DOCK_RIGHT, SettingsStore.DOCK_LEFT))
    }

    @Test
    fun parsePosition_acceptsValidAndRejectsInvalidOrNegative() {
        assertEquals(2 to 5, HomeLayoutStore.parsePosition("2,5"))
        assertEquals(0 to 0, HomeLayoutStore.parsePosition(" 0 , 0 "))
        assertNull(HomeLayoutStore.parsePosition(null))
        assertNull(HomeLayoutStore.parsePosition(""))
        assertNull(HomeLayoutStore.parsePosition("-1,2"))
        assertNull(HomeLayoutStore.parsePosition("1,-2"))
        assertNull(HomeLayoutStore.parsePosition("1,2,3"))
        assertNull(HomeLayoutStore.parsePosition("a,b"))
    }

    @Test
    fun shiftColForInsertedPage_shiftsOnlyPagesAtOrAfterInsertPoint() {
        val columns = 4
        // 先頭挿入: 全列が1ページ分右へ
        assertEquals(4, HomeLayoutStore.shiftColForInsertedPage(0, 0, columns))
        assertEquals(7, HomeLayoutStore.shiftColForInsertedPage(3, 0, columns))
        assertEquals(8, HomeLayoutStore.shiftColForInsertedPage(4, 0, columns))
        // 中間挿入: 挿入位置(index 1)以降のみ右へ
        assertEquals(0, HomeLayoutStore.shiftColForInsertedPage(0, 1, columns))
        assertEquals(3, HomeLayoutStore.shiftColForInsertedPage(3, 1, columns))
        assertEquals(8, HomeLayoutStore.shiftColForInsertedPage(4, 1, columns))
        assertEquals(11, HomeLayoutStore.shiftColForInsertedPage(7, 1, columns))
        // 末尾挿入: 挿入位置(index 2)以降のみ右へ
        assertEquals(7, HomeLayoutStore.shiftColForInsertedPage(7, 2, columns))
        assertEquals(12, HomeLayoutStore.shiftColForInsertedPage(8, 2, columns))
    }

    @Test
    fun shiftColForRemovedPage_shiftsOnlyPagesAfterRemovedPage() {
        val columns = 4
        // 先頭削除(index 0): page1(col 4..7) -> page0(col 0..3), page2(col 8) -> page1(col 4)
        assertEquals(0, HomeLayoutStore.shiftColForRemovedPage(4, 0, columns))
        assertEquals(3, HomeLayoutStore.shiftColForRemovedPage(7, 0, columns))
        assertEquals(4, HomeLayoutStore.shiftColForRemovedPage(8, 0, columns))
        // 中間削除(index 1): page0(col 0..3)不変、page2(col 8..11) -> page1(col 4..7)
        assertEquals(0, HomeLayoutStore.shiftColForRemovedPage(0, 1, columns))
        assertEquals(3, HomeLayoutStore.shiftColForRemovedPage(3, 1, columns))
        assertEquals(4, HomeLayoutStore.shiftColForRemovedPage(8, 1, columns))
        assertEquals(7, HomeLayoutStore.shiftColForRemovedPage(11, 1, columns))
    }

    @Test
    fun shiftColForSwappedPages_swapsOnlyTargetPages() {
        val columns = 4
        // page 0 (col 0..3) <-> page 1 (col 4..7), page 2 (col 8..11) は不変
        assertEquals(4, HomeLayoutStore.shiftColForSwappedPages(0, 0, 1, columns))
        assertEquals(7, HomeLayoutStore.shiftColForSwappedPages(3, 0, 1, columns))
        assertEquals(0, HomeLayoutStore.shiftColForSwappedPages(4, 0, 1, columns))
        assertEquals(3, HomeLayoutStore.shiftColForSwappedPages(7, 0, 1, columns))
        assertEquals(8, HomeLayoutStore.shiftColForSwappedPages(8, 0, 1, columns))
    }
}