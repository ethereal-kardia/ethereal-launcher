package jp.kirin.ethereal

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * ランチャー全体の設定状態ホルダー。
 * 縦向き/横向き（landscape）に応じた SettingsStore の読み書き・復元リロードを一元管理する。
 */
@Stable
class LauncherSettingsState(
    private val ctx: Context,
    val landscape: Boolean
) {
    var columns by mutableIntStateOf(SettingsStore.gridColumns(ctx, landscape))
        private set
    var drawerColumns by mutableIntStateOf(SettingsStore.drawerColumns(ctx, landscape))
        private set
    var clockVisible by mutableStateOf(SettingsStore.clockVisible(ctx, landscape))
        private set
    var doubleTapLock by mutableStateOf(SettingsStore.doubleTapLock(ctx))
        private set
    var navBarVisible by mutableStateOf(SettingsStore.navBarVisible(ctx))
        private set
    var drawerSwipeEnabled by mutableStateOf(SettingsStore.drawerSwipeEnabled(ctx))
        private set
    var drawerSortAlpha by mutableStateOf(SettingsStore.drawerSortAlpha(ctx))
        private set
    var drawerRecent by mutableStateOf(SettingsStore.drawerRecentVisible(ctx))
        private set
    var homeLabelsVisible by mutableStateOf(SettingsStore.homeLabelsVisible(ctx, landscape))
        private set
    var drawerLabelsVisible by mutableStateOf(SettingsStore.drawerLabelsVisible(ctx))
        private set
    var iconScale by mutableIntStateOf(SettingsStore.iconScale(ctx, landscape))
        private set
    var widgetPadding by mutableIntStateOf(SettingsStore.widgetPadding(ctx, landscape))
        private set
    var subgridStep by mutableIntStateOf(SettingsStore.subgridStep(ctx, landscape))
        private set
    var gridRows by mutableIntStateOf(SettingsStore.gridRows(ctx, landscape))
        private set
    var searchVisible by mutableStateOf(SettingsStore.searchVisible(ctx, landscape))
        private set
    var homePages by mutableIntStateOf(SettingsStore.homePages(ctx, landscape))
        private set
    var homeVerticalPages by mutableIntStateOf(SettingsStore.homeVerticalPages(ctx, landscape))
        private set
    var dockVisible by mutableStateOf(SettingsStore.dockVisible(ctx, landscape))
        private set
    var dockRows by mutableIntStateOf(SettingsStore.dockRows(ctx, landscape))
        private set
    var dockSlots by mutableIntStateOf(SettingsStore.dockSlots(ctx, landscape))
        private set
    var dockThickness by mutableIntStateOf(SettingsStore.dockThickness(ctx, landscape))
        private set
    var dockPosPortrait by mutableIntStateOf(SettingsStore.dockPosPortrait(ctx))
        private set
    var dockPosLandscape by mutableIntStateOf(SettingsStore.dockPosLandscape(ctx))
        private set
    var dockScrollWith by mutableStateOf(SettingsStore.dockScrollWithContent(ctx))
        private set
    var dockLabelsVisible by mutableStateOf(SettingsStore.dockLabelsVisible(ctx, landscape))
        private set
    var dockBgColor by mutableIntStateOf(SettingsStore.dockBgColor(ctx, landscape))
        private set
    var dockBgAlpha by mutableIntStateOf(SettingsStore.dockBgAlpha(ctx, landscape))
        private set
    var systemBarStyle by mutableIntStateOf(SettingsStore.systemBarStyle(ctx))
        private set

    /** バックアップ復元時などに全設定を SettingsStore から再読込する */
    fun reload() {
        columns = SettingsStore.gridColumns(ctx, landscape)
        drawerColumns = SettingsStore.drawerColumns(ctx, landscape)
        clockVisible = SettingsStore.clockVisible(ctx, landscape)
        doubleTapLock = SettingsStore.doubleTapLock(ctx)
        navBarVisible = SettingsStore.navBarVisible(ctx)
        drawerSwipeEnabled = SettingsStore.drawerSwipeEnabled(ctx)
        drawerSortAlpha = SettingsStore.drawerSortAlpha(ctx)
        drawerRecent = SettingsStore.drawerRecentVisible(ctx)
        homeLabelsVisible = SettingsStore.homeLabelsVisible(ctx, landscape)
        drawerLabelsVisible = SettingsStore.drawerLabelsVisible(ctx)
        iconScale = SettingsStore.iconScale(ctx, landscape)
        widgetPadding = SettingsStore.widgetPadding(ctx, landscape)
        subgridStep = SettingsStore.subgridStep(ctx, landscape)
        gridRows = SettingsStore.gridRows(ctx, landscape)
        searchVisible = SettingsStore.searchVisible(ctx, landscape)
        homePages = SettingsStore.homePages(ctx, landscape)
        homeVerticalPages = SettingsStore.homeVerticalPages(ctx, landscape)
        dockVisible = SettingsStore.dockVisible(ctx, landscape)
        dockRows = SettingsStore.dockRows(ctx, landscape)
        dockSlots = SettingsStore.dockSlots(ctx, landscape)
        dockThickness = SettingsStore.dockThickness(ctx, landscape)
        dockPosPortrait = SettingsStore.dockPosPortrait(ctx)
        dockPosLandscape = SettingsStore.dockPosLandscape(ctx)
        dockScrollWith = SettingsStore.dockScrollWithContent(ctx)
        dockLabelsVisible = SettingsStore.dockLabelsVisible(ctx, landscape)
        dockBgColor = SettingsStore.dockBgColor(ctx, landscape)
        dockBgAlpha = SettingsStore.dockBgAlpha(ctx, landscape)
        systemBarStyle = SettingsStore.systemBarStyle(ctx)
    }

    fun updateColumns(v: Int) { val c = v.coerceIn(SettingsStore.MIN_COLUMNS, SettingsStore.MAX_COLUMNS); columns = c; SettingsStore.setGridColumns(ctx, c, landscape) }
    fun updateGridRows(v: Int) { val c = v.coerceIn(SettingsStore.MIN_ROWS, SettingsStore.MAX_ROWS); gridRows = c; SettingsStore.setGridRows(ctx, c, landscape) }
    fun updateDrawerColumns(v: Int) { val c = v.coerceIn(SettingsStore.MIN_COLUMNS, SettingsStore.MAX_DRAWER_COLUMNS); drawerColumns = c; SettingsStore.setDrawerColumns(ctx, c, landscape) }
    fun updateClockVisible(v: Boolean) { clockVisible = v; SettingsStore.setClockVisible(ctx, v, landscape) }
    fun updateDoubleTapLock(v: Boolean) { doubleTapLock = v; SettingsStore.setDoubleTapLock(ctx, v) }
    fun updateNavBarVisible(v: Boolean) { navBarVisible = v; SettingsStore.setNavBarVisible(ctx, v) }
    fun updateDrawerSwipeEnabled(v: Boolean) { drawerSwipeEnabled = v; SettingsStore.setDrawerSwipeEnabled(ctx, v) }
    fun updateDrawerSortAlpha(v: Boolean) { drawerSortAlpha = v; SettingsStore.setDrawerSortAlpha(ctx, v) }
    fun updateDrawerRecent(v: Boolean) { drawerRecent = v; SettingsStore.setDrawerRecentVisible(ctx, v) }
    fun updateHomeLabelsVisible(v: Boolean) { homeLabelsVisible = v; SettingsStore.setHomeLabelsVisible(ctx, v, landscape) }
    fun updateDrawerLabelsVisible(v: Boolean) { drawerLabelsVisible = v; SettingsStore.setDrawerLabelsVisible(ctx, v) }
    fun updateIconScale(v: Int) { val c = v.coerceIn(SettingsStore.MIN_ICON_SCALE, SettingsStore.MAX_ICON_SCALE); iconScale = c; SettingsStore.setIconScale(ctx, c, landscape) }
    fun updateWidgetPadding(v: Int) { val c = v.coerceIn(0, 32); widgetPadding = c; SettingsStore.setWidgetPadding(ctx, c, landscape) }
    fun updateSubgridStep(v: Int) { val c = if (v == 1 || v == 2 || v == 4) v else 2; subgridStep = c; SettingsStore.setSubgridStep(ctx, c, landscape) }
    fun updateSearchVisible(v: Boolean) { searchVisible = v; SettingsStore.setSearchVisible(ctx, v, landscape) }
    fun updateHomePages(v: Int) { val c = v.coerceIn(SettingsStore.MIN_HOME_PAGES, SettingsStore.MAX_HOME_PAGES); homePages = c; SettingsStore.setHomePages(ctx, c, landscape) }
    fun updateHomeVerticalPages(v: Int) { val c = v.coerceIn(SettingsStore.MIN_HOME_PAGES, SettingsStore.MAX_HOME_PAGES); homeVerticalPages = c; SettingsStore.setHomeVerticalPages(ctx, c, landscape) }

    fun updateDockVisible(v: Boolean) { dockVisible = v; SettingsStore.setDockVisible(ctx, v, landscape) }

    fun updateDockRows(v: Int) {
        val c = v.coerceIn(SettingsStore.MIN_DOCK_ROWS, SettingsStore.MAX_DOCK_ROWS)
        dockRows = c
        SettingsStore.setDockRows(ctx, c, landscape)
        // 段数を変えたら太さは自動に戻す
        dockThickness = 0
        SettingsStore.setDockThickness(ctx, 0, landscape)
    }

    fun updateDockSlots(v: Int) {
        val clamped = v.coerceIn(SettingsStore.MIN_DOCK_SLOTS, SettingsStore.MAX_DOCK_SLOTS)
        dockSlots = clamped
        SettingsStore.setDockSlots(ctx, clamped, landscape)
    }

    fun previewDockThickness(v: Int) { dockThickness = if (v <= 0) 0 else v.coerceIn(SettingsStore.MIN_DOCK_THICKNESS, SettingsStore.MAX_DOCK_THICKNESS) }
    fun commitDockThickness() { SettingsStore.setDockThickness(ctx, dockThickness, landscape) }
    fun resetDockThickness() { dockThickness = 0; SettingsStore.setDockThickness(ctx, 0, landscape) }

    fun updateDockPosPortrait(v: Int) { val c = SettingsStore.sanitizeDockPos(v); dockPosPortrait = c; SettingsStore.setDockPosPortrait(ctx, c) }
    fun updateDockPosLandscape(v: Int) { val c = SettingsStore.sanitizeDockPos(v, SettingsStore.DOCK_LEFT); dockPosLandscape = c; SettingsStore.setDockPosLandscape(ctx, c) }
    fun updateDockScrollWith(v: Boolean) { dockScrollWith = v; SettingsStore.setDockScrollWithContent(ctx, v) }
    fun updateDockLabelsVisible(v: Boolean) { dockLabelsVisible = v; SettingsStore.setDockLabelsVisible(ctx, v, landscape) }
    fun updateDockBgColor(v: Int) { dockBgColor = SettingsStore.sanitizeDockBgColor(v); SettingsStore.setDockBgColor(ctx, v, landscape) }
    fun updateDockBgAlpha(v: Int) { dockBgAlpha = SettingsStore.sanitizeDockBgAlpha(v); SettingsStore.setDockBgAlpha(ctx, v, landscape) }
    fun updateSystemBarStyle(v: Int) { systemBarStyle = SettingsStore.sanitizeSystemBarStyle(v); SettingsStore.setSystemBarStyle(ctx, v) }
}

@Composable
fun rememberLauncherSettingsState(ctx: Context, landscape: Boolean): LauncherSettingsState =
    remember(landscape) { LauncherSettingsState(ctx, landscape) }