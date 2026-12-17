package jp.kirin.ethereal

import android.content.Context

object SettingsStore {
    const val MIN_COLUMNS = 2
    const val MAX_COLUMNS = 10
    const val DEFAULT_COLUMNS = 4
    const val DEFAULT_DRAWER_COLUMNS = 4
    const val MIN_ROWS = 3
    const val MAX_ROWS = 12
    const val DEFAULT_ROWS = 5
    const val DEFAULT_WIDGET_PADDING = 16
    const val DEFAULT_SUBGRID_STEP = 2
    const val MIN_HOME_PAGES = 1
    const val MAX_HOME_PAGES = 5
    const val DEFAULT_HOME_PAGES = 2
    const val DOCK_BOTTOM = 0
    const val DOCK_TOP = 1
    const val DOCK_LEFT = 2
    const val DOCK_RIGHT = 3
    const val MIN_DOCK_ROWS = 1
    const val MAX_DOCK_ROWS = 4
    const val DEFAULT_DOCK_ROWS = 1
    const val MIN_DOCK_THICKNESS = 56
    const val MAX_DOCK_THICKNESS = 420
    const val DEFAULT_DOCK_THICKNESS = 0 // 0 = 段数から自動

    private const val KEY_GRID_COLUMNS = "grid_columns"
    private const val KEY_GRID_ROWS = "grid_rows"
    private const val KEY_SEARCH_VISIBLE = "search_visible"
    private const val KEY_WIDGET_PADDING = "widget_padding"
    private const val KEY_SUBGRID_STEP = "subgrid_step"
    private const val KEY_DRAWER_COLUMNS = "drawer_columns"
    private const val KEY_CLOCK_VISIBLE = "clock_visible"
    private const val KEY_LABELS_VISIBLE = "labels_visible"
    private const val KEY_HOME_LABELS_VISIBLE = "home_labels_visible"
    private const val KEY_DRAWER_LABELS_VISIBLE = "drawer_labels_visible"
    private const val KEY_DISMISSED_UPDATE = "dismissed_update_version"
    private const val KEY_ICON_SCALE = "icon_scale"
    private const val KEY_HOME_PAGES = "home_pages"
    private const val KEY_DOCK_ROWS = "dock_rows"
    private const val KEY_DOCK_THICKNESS = "dock_thickness"
    private const val KEY_DOCK_POS_PORTRAIT = "dock_pos_portrait"
    private const val KEY_DOCK_POS_LANDSCAPE = "dock_pos_landscape"
    private const val KEY_DOCK_SCROLL_WITH = "dock_scroll_with_content"
    private const val KEY_DOUBLE_TAP_LOCK = "double_tap_lock"
    private const val KEY_DRAWER_SWIPE = "drawer_swipe"
    private const val KEY_DRAWER_SORT_ALPHA = "drawer_sort_alpha"
    private const val KEY_DRAWER_RECENT = "drawer_recent"

    fun gridColumns(ctx: Context, landscape: Boolean = false): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(if (landscape) KEY_GRID_COLUMNS + "_landscape" else KEY_GRID_COLUMNS, DEFAULT_COLUMNS)
            .coerceIn(MIN_COLUMNS, MAX_COLUMNS)
    }

    fun setGridColumns(ctx: Context, n: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(if (landscape) KEY_GRID_COLUMNS + "_landscape" else KEY_GRID_COLUMNS, n.coerceIn(MIN_COLUMNS, MAX_COLUMNS))
            .apply()
    }

    fun drawerColumns(ctx: Context): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_DRAWER_COLUMNS, DEFAULT_DRAWER_COLUMNS)
            .coerceIn(MIN_COLUMNS, MAX_COLUMNS)
    }

    fun setDrawerColumns(ctx: Context, n: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DRAWER_COLUMNS, n.coerceIn(MIN_COLUMNS, MAX_COLUMNS))
            .apply()
    }

    fun clockVisible(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getBoolean(KEY_CLOCK_VISIBLE, true)
    }

    fun setClockVisible(ctx: Context, visible: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CLOCK_VISIBLE, visible)
            .apply()
    }

    /** ホーム余白のダブルタップで画面をオフにする */
    fun doubleTapLock(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getBoolean(KEY_DOUBLE_TAP_LOCK, false)
    }

    fun setDoubleTapLock(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DOUBLE_TAP_LOCK, on)
            .apply()
    }

    /** スワイプ（上スワイプ・2本指スワイプ・ドック/アイコン起点）でドロワーを開くか。既定はON */
    fun drawerSwipeEnabled(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getBoolean(KEY_DRAWER_SWIPE, true)
    }

    fun setDrawerSwipeEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DRAWER_SWIPE, enabled)
            .apply()
    }

    /** ドロワー上部に「最近使ったアプリ」を表示する（既定 ON） */
    fun drawerRecentVisible(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getBoolean(KEY_DRAWER_RECENT, true)
    }

    fun setDrawerRecentVisible(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DRAWER_RECENT, on)
            .apply()
    }

    /** ドロワーを名前順（五十音）に並べる（OFF=保存済みの並び順） */
    fun drawerSortAlpha(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getBoolean(KEY_DRAWER_SORT_ALPHA, false)
    }

    fun setDrawerSortAlpha(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DRAWER_SORT_ALPHA, on)
            .apply()
    }

    fun labelsVisible(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getBoolean(KEY_LABELS_VISIBLE, true)
    }

    fun setLabelsVisible(ctx: Context, visible: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LABELS_VISIBLE, visible)
            .apply()
    }

    /** ホームのアプリ名表示（旧 labels_visible を引き継ぐ） */
    fun homeLabelsVisible(ctx: Context): Boolean {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        return if (p.contains(KEY_HOME_LABELS_VISIBLE)) p.getBoolean(KEY_HOME_LABELS_VISIBLE, true) else labelsVisible(ctx)
    }

    fun setHomeLabelsVisible(ctx: Context, visible: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HOME_LABELS_VISIBLE, visible)
            .apply()
    }

    /** ドロワーのアプリ名表示（旧 labels_visible を引き継ぐ） */
    fun drawerLabelsVisible(ctx: Context): Boolean {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        return if (p.contains(KEY_DRAWER_LABELS_VISIBLE)) p.getBoolean(KEY_DRAWER_LABELS_VISIBLE, true) else labelsVisible(ctx)
    }

    fun setDrawerLabelsVisible(ctx: Context, visible: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DRAWER_LABELS_VISIBLE, visible)
            .apply()
    }

    /** 「×」で閉じた更新通知のバージョン。同じバージョンの通知を再表示しないため */
    fun dismissedUpdateVersion(ctx: Context): String {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getString(KEY_DISMISSED_UPDATE, "") ?: ""
    }

    fun setDismissedUpdateVersion(ctx: Context, version: String) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_UPDATE, version)
            .apply()
    }

    /** アイコンサイズ 0=小 / 1=中 / 2=大 / 3=特大 / 4=最大 */
    fun iconScale(ctx: Context): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_ICON_SCALE, 1)
            .coerceIn(0, 4)
    }

    fun setIconScale(ctx: Context, scale: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ICON_SCALE, scale.coerceIn(0, 4))
            .apply()
    }

    /** ホームの最小行数（空き行としてキャンバスに確保） */
    fun gridRows(ctx: Context, landscape: Boolean = false): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(if (landscape) KEY_GRID_ROWS + "_landscape" else KEY_GRID_ROWS, DEFAULT_ROWS)
            .coerceIn(MIN_ROWS, MAX_ROWS)
    }

    fun setGridRows(ctx: Context, rows: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(if (landscape) KEY_GRID_ROWS + "_landscape" else KEY_GRID_ROWS, rows.coerceIn(MIN_ROWS, MAX_ROWS))
            .apply()
    }

    /** ホームの検索バー表示 */
    fun searchVisible(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getBoolean(KEY_SEARCH_VISIBLE, true)
    }

    fun setSearchVisible(ctx: Context, visible: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SEARCH_VISIBLE, visible)
            .apply()
    }

    /** ウィジェット左右の余白(dp) 0..32 */
    fun widgetPadding(ctx: Context): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_WIDGET_PADDING, DEFAULT_WIDGET_PADDING)
            .coerceIn(0, 32)
    }

    fun setWidgetPadding(ctx: Context, dp: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_WIDGET_PADDING, dp.coerceIn(0, 32))
            .apply()
    }

    /** ウィジェット配置/リサイズのスナップ単位（1=1/4セル, 2=1/2セル, 4=1セル） */
    fun subgridStep(ctx: Context): Int {
        val v = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_SUBGRID_STEP, DEFAULT_SUBGRID_STEP)
        return if (v == 1 || v == 2 || v == 4) v else DEFAULT_SUBGRID_STEP
    }

    fun setSubgridStep(ctx: Context, step: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SUBGRID_STEP, if (step == 1 || step == 2 || step == 4) step else 2)
            .apply()
    }

    /** ホームの横ページ数 */
    fun homePages(ctx: Context): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_HOME_PAGES, DEFAULT_HOME_PAGES)
            .coerceIn(MIN_HOME_PAGES, MAX_HOME_PAGES)
    }

    fun setHomePages(ctx: Context, n: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_HOME_PAGES, n.coerceIn(MIN_HOME_PAGES, MAX_HOME_PAGES))
            .apply()
    }

    /** ドックの段数（横ドックの行数 / 縦ドックの列数） */
    fun dockRows(ctx: Context): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_DOCK_ROWS, DEFAULT_DOCK_ROWS)
            .coerceIn(MIN_DOCK_ROWS, MAX_DOCK_ROWS)
    }

    fun setDockRows(ctx: Context, n: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DOCK_ROWS, n.coerceIn(MIN_DOCK_ROWS, MAX_DOCK_ROWS))
            .apply()
    }

    /** ドックの太さ dp（0=段数から自動、長押しドラッグで任意値に） */
    fun dockThickness(ctx: Context): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_DOCK_THICKNESS, DEFAULT_DOCK_THICKNESS)
            .coerceIn(0, MAX_DOCK_THICKNESS)
    }

    fun setDockThickness(ctx: Context, dp: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DOCK_THICKNESS, if (dp <= 0) 0 else dp.coerceIn(MIN_DOCK_THICKNESS, MAX_DOCK_THICKNESS))
            .apply()
    }

    private fun sanitizeDockPos(p: Int): Int =
        if (p in DOCK_BOTTOM..DOCK_RIGHT) p else DOCK_BOTTOM

    /** 縦画面のドック位置（下/上/左/右 = 0..3） */
    fun dockPosPortrait(ctx: Context): Int {
        return sanitizeDockPos(
            ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
                .getInt(KEY_DOCK_POS_PORTRAIT, DOCK_BOTTOM)
        )
    }

    fun setDockPosPortrait(ctx: Context, pos: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DOCK_POS_PORTRAIT, sanitizeDockPos(pos))
            .apply()
    }

    /** 横画面のドック位置（既定は左） */
    fun dockPosLandscape(ctx: Context): Int {
        return sanitizeDockPos(
            ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
                .getInt(KEY_DOCK_POS_LANDSCAPE, DOCK_LEFT)
        )
    }

    fun setDockPosLandscape(ctx: Context, pos: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DOCK_POS_LANDSCAPE, sanitizeDockPos(pos))
            .apply()
    }

    /** ドックごとホームのスクロールに追従するか（false=ドック固定でホームだけスクロール） */
    fun dockScrollWithContent(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getBoolean(KEY_DOCK_SCROLL_WITH, false)
    }

    fun setDockScrollWithContent(ctx: Context, v: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DOCK_SCROLL_WITH, v)
            .apply()
    }
}