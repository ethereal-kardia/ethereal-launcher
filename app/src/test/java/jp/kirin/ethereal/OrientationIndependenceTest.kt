package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationIndependenceTest {

    @Test
    fun resolveWidgetLandscape_prefersExplicitSavedValue() {
        assertTrue(resolveWidgetLandscape(savedLand = true, hasPortraitGrid = false, hasLandscapeGrid = false))
        assertFalse(resolveWidgetLandscape(savedLand = false, hasPortraitGrid = true, hasLandscapeGrid = true))
    }

    @Test
    fun resolveWidgetLandscape_fallsBackToGridPresenceForLegacyWidgets() {
        // 過去に勝手に grid_L_ が作られた縦ウィジェットは縦専用(false) を維持
        assertFalse(resolveWidgetLandscape(savedLand = null, hasPortraitGrid = true, hasLandscapeGrid = true))
        assertTrue(resolveWidgetLandscape(savedLand = null, hasPortraitGrid = false, hasLandscapeGrid = true))
        assertFalse(resolveWidgetLandscape(savedLand = null, hasPortraitGrid = false, hasLandscapeGrid = false))
    }

    @Test
    fun resolvePendingWidgetLandscape_prefersStartOrientationOverCurrent() {
        // 横で開始→縦固定設定画面から復帰しても横所属になる
        assertTrue(resolvePendingWidgetLandscape(pendingLandscape = true, currentLandscape = false))
        // 縦で開始→横復帰でも縦所属になる
        assertFalse(resolvePendingWidgetLandscape(pendingLandscape = false, currentLandscape = true))
    }

    @Test
    fun resolvePendingWidgetLandscape_fallsBackToCurrentWhenNoPending() {
        assertTrue(resolvePendingWidgetLandscape(pendingLandscape = null, currentLandscape = true))
        assertFalse(resolvePendingWidgetLandscape(pendingLandscape = null, currentLandscape = false))
    }

    @Test
    fun favoritesKeys_areOrientationIndependent() {
        assertEquals("keys", Favorites.prefKey(false))
        assertEquals("keys_landscape", Favorites.prefKey(true))
    }

    @Test
    fun dockStoreKeys_areOrientationIndependent() {
        assertEquals("keys", DockStore.keysPrefKey(false))
        assertEquals("keys_landscape", DockStore.keysPrefKey(true))
        assertEquals("slots", DockStore.slotsPrefKey(false))
        assertEquals("slots_landscape", DockStore.slotsPrefKey(true))
    }

    @Test
    fun folderStoreScopesAndLinkedKeys_areOrientationIndependent() {
        assertEquals("home", FolderStore.homeScope(false))
        assertEquals("home_landscape", FolderStore.homeScope(true))
        assertEquals("home_linked_drawer_ids", FolderStore.linkedDrawerKey(false))
        assertEquals("home_linked_drawer_ids_landscape", FolderStore.linkedDrawerKey(true))
    }

    @Test
    fun pinnedShortcutKeys_areOrientationIndependent() {
        assertEquals("items", PinnedShortcutStore.itemsKey(false))
        assertEquals("items_landscape", PinnedShortcutStore.itemsKey(true))
        assertEquals("dismissed", PinnedShortcutStore.dismissedKey(false))
        assertEquals("dismissed_landscape", PinnedShortcutStore.dismissedKey(true))
    }
}