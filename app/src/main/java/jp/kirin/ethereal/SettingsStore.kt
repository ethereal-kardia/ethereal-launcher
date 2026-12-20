package jp.kirin.ethereal

import android.content.Context

object SettingsStore {
    const val MIN_COLUMNS = 2
    const val MAX_COLUMNS = 20
    const val DEFAULT_COLUMNS = 4
    const val DEFAULT_COLUMNS_LANDSCAPE = 10
    const val DEFAULT_DRAWER_COLUMNS = 4
    const val DEFAULT_DRAWER_COLUMNS_LANDSCAPE = 8
    const val MIN_ROWS = 3
    const val MAX_ROWS = 20
    const val DEFAULT_ROWS = 5
    const val DEFAULT_ROWS_LANDSCAPE = 6
    const val MIN_ICON_SCALE = -2
    const val MAX_ICON_SCALE = 4
    const val DEFAULT_ICON_SCALE = 1
    const val DEFAULT_ICON_SCALE_LANDSCAPE = -1
    const val DEFAULT_WIDGET_PADDING = 0
    const val DEFAULT_SUBGRID_STEP = 2
    const val MIN_HOME_PAGES = 1
    const val MAX_HOME_PAGES = 99
    const val DEFAULT_HOME_PAGES = 2
    const val DEFAULT_HOME_VERTICAL_PAGES = 1
    const val DOCK_BOTTOM = 0
    const val DOCK_TOP = 1
    const val DOCK_LEFT = 2
    const val DOCK_RIGHT = 3
    const val MIN_DOCK_ROWS = 1
    const val MAX_DOCK_ROWS = 4
    const val DEFAULT_DOCK_ROWS = 1
    const val MIN_DOCK_SLOTS = 2
    const val MAX_DOCK_SLOTS = 12
    const val DEFAULT_DOCK_SLOTS = 5
    const val DEFAULT_DOCK_SLOTS_LANDSCAPE = 8
    const val MIN_DOCK_THICKNESS = 56
    const val MAX_DOCK_THICKNESS = 420
    const val DEFAULT_DOCK_THICKNESS = 0 // 0 = 段数から自動
    const val DOCK_BG_WHITE = 0
    const val DOCK_BG_BLACK = 1
    const val DOCK_BG_NAVY = 2
    const val DOCK_BG_TEAL = 3
    const val DOCK_BG_NONE = 4
    const val DOCK_ALPHA_LIGHT = 0
    const val DOCK_ALPHA_MEDIUM = 1
    const val DOCK_ALPHA_DARK = 2
    const val DOCK_ALPHA_SOLID = 3
    const val SYSTEM_BAR_LIGHT_ICONS = 0 // 白アイコン（暗い壁紙向け・既定）
    const val SYSTEM_BAR_DARK_ICONS = 1  // 黒アイコン（明るい壁紙向け）
    const val SYSTEM_BAR_AUTO = 2        // システムテーマ追従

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
    private const val KEY_HOME_VERTICAL_PAGES = "home_vertical_pages"
    private const val KEY_DOCK_ROWS = "dock_rows"
    private const val KEY_DOCK_SLOTS = "dock_slots"
    private const val KEY_DOCK_THICKNESS = "dock_thickness"
    private const val KEY_DOCK_POS_PORTRAIT = "dock_pos_portrait"
    private const val KEY_DOCK_POS_LANDSCAPE = "dock_pos_landscape"
    private const val KEY_DOCK_SCROLL_WITH = "dock_scroll_with_content"
    private const val KEY_DOCK_LABELS_VISIBLE = "dock_labels_visible"
    private const val KEY_DOCK_BG_COLOR = "dock_bg_color"
    private const val KEY_DOCK_BG_ALPHA = "dock_bg_alpha"
    private const val KEY_DOUBLE_TAP_LOCK = "double_tap_lock"
    private const val KEY_NAV_BAR_VISIBLE = "nav_bar_visible"
    private const val KEY_DRAWER_SWIPE = "drawer_swipe"
    private const val KEY_DRAWER_SORT_ALPHA = "drawer_sort_alpha"
    private const val KEY_DRAWER_RECENT = "drawer_recent"
    private const val KEY_SYSTEM_BAR_STYLE = "system_bar_style"
    private const val KEY_DRAWER_BTN_POS = "drawer_btn_pos"
    private const val KEY_DRAWER_BTN_POS_LANDSCAPE = "drawer_btn_pos_landscape"
    private const val KEY_DRAWER_ICON_SEEDED = "drawer_icon_seeded"

    private fun orientedKey(base: String, landscape: Boolean): String =
        if (landscape) "${base}_landscape" else base

    fun gridColumns(ctx: Context, landscape: Boolean = false): Int {
        val defaultCols = if (landscape) DEFAULT_COLUMNS_LANDSCAPE else DEFAULT_COLUMNS
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeInt(orientedKey(KEY_GRID_COLUMNS, landscape), defaultCols)
            .coerceIn(MIN_COLUMNS, MAX_COLUMNS)
    }

    fun setGridColumns(ctx: Context, n: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_GRID_COLUMNS, landscape), n.coerceIn(MIN_COLUMNS, MAX_COLUMNS))
            .apply()
    }

    fun drawerColumns(ctx: Context, landscape: Boolean = false): Int {
        val defaultCols = if (landscape) DEFAULT_DRAWER_COLUMNS_LANDSCAPE else DEFAULT_DRAWER_COLUMNS
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeInt(orientedKey(KEY_DRAWER_COLUMNS, landscape), defaultCols)
            .coerceIn(MIN_COLUMNS, MAX_COLUMNS)
    }

    fun setDrawerColumns(ctx: Context, n: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_DRAWER_COLUMNS, landscape), n.coerceIn(MIN_COLUMNS, MAX_COLUMNS))
            .apply()
    }

    fun clockVisible(ctx: Context, landscape: Boolean = false): Boolean {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_CLOCK_VISIBLE, landscape)
        return if (p.contains(key)) p.safeBool(key, true) else p.safeBool(KEY_CLOCK_VISIBLE, true)
    }

    fun setClockVisible(ctx: Context, visible: Boolean, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(orientedKey(KEY_CLOCK_VISIBLE, landscape), visible)
            .apply()
    }

    /** ホームのアプリ名表示（旧 labels_visible を引き継ぐ、縦横独立） */
    fun homeLabelsVisible(ctx: Context, landscape: Boolean = false): Boolean {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_HOME_LABELS_VISIBLE, landscape)
        return when {
            p.contains(key) -> p.safeBool(key, true)
            p.contains(KEY_HOME_LABELS_VISIBLE) -> p.safeBool(KEY_HOME_LABELS_VISIBLE, true)
            else -> labelsVisible(ctx)
        }
    }

    fun setHomeLabelsVisible(ctx: Context, visible: Boolean, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(orientedKey(KEY_HOME_LABELS_VISIBLE, landscape), visible)
            .apply()
    }

    /** アイコンサイズ -2=極小(PC) / -1=超小 / 0=小 / 1=中 / 2=大 / 3=特大 / 4=最大（縦横独立） */
    fun iconScale(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_ICON_SCALE, landscape)
        val defaultVal = if (landscape) DEFAULT_ICON_SCALE_LANDSCAPE else DEFAULT_ICON_SCALE
        return p.safeInt(key, defaultVal).coerceIn(MIN_ICON_SCALE, MAX_ICON_SCALE)
    }

    fun setIconScale(ctx: Context, scale: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_ICON_SCALE, landscape), scale.coerceIn(MIN_ICON_SCALE, MAX_ICON_SCALE))
            .apply()
    }

    /** ホームの最小行数（空き行としてキャンバスに確保、縦横独立） */
    fun gridRows(ctx: Context, landscape: Boolean = false): Int {
        val defaultRows = if (landscape) DEFAULT_ROWS_LANDSCAPE else DEFAULT_ROWS
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeInt(orientedKey(KEY_GRID_ROWS, landscape), defaultRows)
            .coerceIn(MIN_ROWS, MAX_ROWS)
    }

    fun setGridRows(ctx: Context, rows: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_GRID_ROWS, landscape), rows.coerceIn(MIN_ROWS, MAX_ROWS))
            .apply()
    }

    /** ホームの検索バー表示（縦横独立） */
    fun searchVisible(ctx: Context, landscape: Boolean = false): Boolean {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_SEARCH_VISIBLE, landscape)
        return if (p.contains(key)) p.safeBool(key, true) else p.safeBool(KEY_SEARCH_VISIBLE, true)
    }

    fun setSearchVisible(ctx: Context, visible: Boolean, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(orientedKey(KEY_SEARCH_VISIBLE, landscape), visible)
            .apply()
    }

    /** ウィジェット左右の余白(dp) 0..32（縦横独立） */
    fun widgetPadding(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_WIDGET_PADDING, landscape)
        val raw = if (p.contains(key)) p.safeInt(key, DEFAULT_WIDGET_PADDING) else p.safeInt(KEY_WIDGET_PADDING, DEFAULT_WIDGET_PADDING)
        return raw.coerceIn(0, 32)
    }

    fun setWidgetPadding(ctx: Context, dp: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_WIDGET_PADDING, landscape), dp.coerceIn(0, 32))
            .apply()
    }

    /** ウィジェット配置/リサイズのスナップ単位（1=1/4セル, 2=1/2セル, 4=1セル、縃横独立） */
    fun subgridStep(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_SUBGRID_STEP, landscape)
        val v = if (p.contains(key)) p.safeInt(key, DEFAULT_SUBGRID_STEP) else p.safeInt(KEY_SUBGRID_STEP, DEFAULT_SUBGRID_STEP)
        return if (v == 1 || v == 2 || v == 4) v else DEFAULT_SUBGRID_STEP
    }

    fun setSubgridStep(ctx: Context, step: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_SUBGRID_STEP, landscape), if (step == 1 || step == 2 || step == 4) step else 2)
            .apply()
    }

    /** ホームの横ページ数（縃横独立） */
    fun homePages(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_HOME_PAGES, landscape)
        val raw = if (p.contains(key)) p.safeInt(key, DEFAULT_HOME_PAGES) else p.safeInt(KEY_HOME_PAGES, DEFAULT_HOME_PAGES)
        return raw.coerceIn(MIN_HOME_PAGES, MAX_HOME_PAGES)
    }

    fun setHomePages(ctx: Context, n: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_HOME_PAGES, landscape), n.coerceIn(MIN_HOME_PAGES, MAX_HOME_PAGES))
            .apply()
    }

    /** ホームの縦ページ数（1..99、既定1、縦横独立） */
    fun homeVerticalPages(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_HOME_VERTICAL_PAGES, landscape)
        val raw = if (p.contains(key)) p.safeInt(key, DEFAULT_HOME_VERTICAL_PAGES) else p.safeInt(KEY_HOME_VERTICAL_PAGES, DEFAULT_HOME_VERTICAL_PAGES)
        return raw.coerceIn(MIN_HOME_PAGES, MAX_HOME_PAGES)
    }

    fun setHomeVerticalPages(ctx: Context, n: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_HOME_VERTICAL_PAGES, landscape), n.coerceIn(MIN_HOME_PAGES, MAX_HOME_PAGES))
            .apply()
    }

    /** ドックの段数（横ドックの行数 / 縦ドックの列数、縃横独立） */
    fun dockRows(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_DOCK_ROWS, landscape)
        val raw = if (p.contains(key)) p.safeInt(key, DEFAULT_DOCK_ROWS) else p.safeInt(KEY_DOCK_ROWS, DEFAULT_DOCK_ROWS)
        return raw.coerceIn(MIN_DOCK_ROWS, MAX_DOCK_ROWS)
    }

    fun setDockRows(ctx: Context, n: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_DOCK_ROWS, landscape), n.coerceIn(MIN_DOCK_ROWS, MAX_DOCK_ROWS))
            .apply()
    }

    /** ドックの1段あたりアイコン数（固定スロット数、縦横独立） */
    fun dockSlots(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_DOCK_SLOTS, landscape)
        val def = if (landscape) DEFAULT_DOCK_SLOTS_LANDSCAPE else DEFAULT_DOCK_SLOTS
        val raw = if (p.contains(key)) p.safeInt(key, def) else def
        return raw.coerceIn(MIN_DOCK_SLOTS, MAX_DOCK_SLOTS)
    }

    fun setDockSlots(ctx: Context, n: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_DOCK_SLOTS, landscape), n.coerceIn(MIN_DOCK_SLOTS, MAX_DOCK_SLOTS))
            .apply()
    }

    /** ドックの太さ dp（0=段数から自動、長押しドラッグで任意値に、縫横独立） */
    internal fun sanitizeDockThickness(raw: Int): Int =
        if (raw <= 0) 0 else raw.coerceIn(MIN_DOCK_THICKNESS, MAX_DOCK_THICKNESS)

    fun dockThickness(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_DOCK_THICKNESS, landscape)
        val raw = if (p.contains(key)) p.safeInt(key, DEFAULT_DOCK_THICKNESS) else DEFAULT_DOCK_THICKNESS
        return sanitizeDockThickness(raw)
    }

    fun setDockThickness(ctx: Context, dp: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(orientedKey(KEY_DOCK_THICKNESS, landscape), if (dp <= 0) 0 else dp.coerceIn(MIN_DOCK_THICKNESS, MAX_DOCK_THICKNESS))
            .apply()
    }

    /** ホーム余白のダブルタップで画面をオフにする */
    fun doubleTapLock(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeBool(KEY_DOUBLE_TAP_LOCK, false)
    }

    fun setDoubleTapLock(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DOUBLE_TAP_LOCK, on)
            .apply()
    }

    /** ジェスチャー操作端末向けのナビゲーションボタン（戻る/ホーム/履歴）を表示する */
    fun navBarVisible(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeBool(KEY_NAV_BAR_VISIBLE, false)
    }

    fun setNavBarVisible(ctx: Context, visible: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NAV_BAR_VISIBLE, visible)
            .apply()
    }

    /** スワイプ（上スワイプ・2本指スワイプ・ドック/アイコン起点）でドロワーを開くか。既定はON */
    fun drawerSwipeEnabled(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeBool(KEY_DRAWER_SWIPE, true)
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
            .safeBool(KEY_DRAWER_RECENT, true)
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
            .safeBool(KEY_DRAWER_SORT_ALPHA, false)
    }

    fun setDrawerSortAlpha(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DRAWER_SORT_ALPHA, on)
            .apply()
    }

    fun labelsVisible(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeBool(KEY_LABELS_VISIBLE, true)
    }

    fun setLabelsVisible(ctx: Context, visible: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LABELS_VISIBLE, visible)
            .apply()
    }

    /** ドロワーのアプリ名表示（旧 labels_visible を引き継ぐ） */
    fun drawerLabelsVisible(ctx: Context): Boolean {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        return if (p.contains(KEY_DRAWER_LABELS_VISIBLE)) p.safeBool(KEY_DRAWER_LABELS_VISIBLE, true) else labelsVisible(ctx)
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
            .safeStr(KEY_DISMISSED_UPDATE, "") ?: ""
    }

    fun setDismissedUpdateVersion(ctx: Context, version: String) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_UPDATE, version)
            .apply()
    }

    internal fun sanitizeDockPos(p: Int, defaultPos: Int = DOCK_BOTTOM): Int =
        if (p in DOCK_BOTTOM..DOCK_RIGHT) p else defaultPos

    /** 縦画面のドック位置（下/上/左/右 = 0..3） */
    fun dockPosPortrait(ctx: Context): Int {
        return sanitizeDockPos(
            ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
                .safeInt(KEY_DOCK_POS_PORTRAIT, DOCK_BOTTOM)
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
                .safeInt(KEY_DOCK_POS_LANDSCAPE, DOCK_LEFT),
            DOCK_LEFT
        )
    }

    fun setDockPosLandscape(ctx: Context, pos: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DOCK_POS_LANDSCAPE, sanitizeDockPos(pos, DOCK_LEFT))
            .apply()
    }

    /** ドックごとホームのスクロールに追従するか（false=ドック固定でホームだけスクロール） */
    fun dockScrollWithContent(ctx: Context): Boolean {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeBool(KEY_DOCK_SCROLL_WITH, false)
    }

    fun setDockScrollWithContent(ctx: Context, v: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DOCK_SCROLL_WITH, v)
            .apply()
    }

    internal fun sanitizeSystemBarStyle(v: Int): Int =
        if (v in SYSTEM_BAR_LIGHT_ICONS..SYSTEM_BAR_AUTO) v else SYSTEM_BAR_LIGHT_ICONS

    /** ステータスバー/ナビバーの文字・アイコン色（0=白固定, 1=黒固定, 2=自動） */
    fun systemBarStyle(ctx: Context): Int {
        return sanitizeSystemBarStyle(
            ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
                .safeInt(KEY_SYSTEM_BAR_STYLE, SYSTEM_BAR_LIGHT_ICONS)
        )
    }

    fun setSystemBarStyle(ctx: Context, style: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SYSTEM_BAR_STYLE, sanitizeSystemBarStyle(style))
            .apply()
    }

    internal fun parseNormalizedPos(raw: String): Pair<Float, Float>? {
        if (raw.isBlank()) return null
        val parts = raw.split(',')
        if (parts.size != 2) return null
        val x = parts[0].trim().toFloatOrNull() ?: return null
        val y = parts[1].trim().toFloatOrNull() ?: return null
        if (!x.isFinite() || !y.isFinite()) return null
        return x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
    }

    internal fun serializeNormalizedPos(x: Float, y: Float): String =
        String.format(java.util.Locale.US, "%.4f,%.4f", x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))

    /** ドロワーボタンの自由配置位置（0f..1f 正規化座標、未設定なら null＝右下デフォルト） */
    fun drawerButtonPos(ctx: Context, landscape: Boolean): Pair<Float, Float>? {
        val key = if (landscape) KEY_DRAWER_BTN_POS_LANDSCAPE else KEY_DRAWER_BTN_POS
        val raw = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE).safeStr(key, "")
        return parseNormalizedPos(raw)
    }

    fun setDrawerButtonPos(ctx: Context, xFrac: Float, yFrac: Float, landscape: Boolean) {
        val key = if (landscape) KEY_DRAWER_BTN_POS_LANDSCAPE else KEY_DRAWER_BTN_POS
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit().putString(key, serializeNormalizedPos(xFrac, yFrac)).apply()
    }

    /** ドックのアプリ名表示（縦横独立。未設定時はホームのアプリ名表示を継承） */
    fun dockLabelsVisible(ctx: Context, landscape: Boolean = false): Boolean {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_DOCK_LABELS_VISIBLE, landscape)
        return when {
            p.contains(key) -> p.safeBool(key, true)
            p.contains(KEY_DOCK_LABELS_VISIBLE) -> p.safeBool(KEY_DOCK_LABELS_VISIBLE, true)
            else -> homeLabelsVisible(ctx, landscape)
        }
    }

    fun setDockLabelsVisible(ctx: Context, visible: Boolean, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit().putBoolean(orientedKey(KEY_DOCK_LABELS_VISIBLE, landscape), visible).apply()
    }

    internal fun sanitizeDockBgColor(v: Int): Int =
        if (v in DOCK_BG_WHITE..DOCK_BG_NONE) v else DOCK_BG_WHITE

    internal fun sanitizeDockBgAlpha(v: Int): Int =
        if (v in DOCK_ALPHA_LIGHT..DOCK_ALPHA_SOLID) v else DOCK_ALPHA_LIGHT

    /** ドックの背景色（0=白, 1=黒, 2=濃紺, 3=シアン, 4=透明。縦横独立） */
    fun dockBgColor(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_DOCK_BG_COLOR, landscape)
        val raw = if (p.contains(key)) p.safeInt(key, DOCK_BG_WHITE) else p.safeInt(KEY_DOCK_BG_COLOR, DOCK_BG_WHITE)
        return sanitizeDockBgColor(raw)
    }

    fun setDockBgColor(ctx: Context, color: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit().putInt(orientedKey(KEY_DOCK_BG_COLOR, landscape), sanitizeDockBgColor(color)).apply()
    }

    /** ドック背景の濃さ（0=薄め, 1=中, 2=濃め, 3=不透明。縦横独立） */
    fun dockBgAlpha(ctx: Context, landscape: Boolean = false): Int {
        val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        val key = orientedKey(KEY_DOCK_BG_ALPHA, landscape)
        val raw = if (p.contains(key)) p.safeInt(key, DOCK_ALPHA_LIGHT) else p.safeInt(KEY_DOCK_BG_ALPHA, DOCK_ALPHA_LIGHT)
        return sanitizeDockBgAlpha(raw)
    }

    fun setDockBgAlpha(ctx: Context, alpha: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit().putInt(orientedKey(KEY_DOCK_BG_ALPHA, landscape), sanitizeDockBgAlpha(alpha)).apply()
    }

    /** アプリアイコン型の「アプリ一覧」を初回のみホームへ自動配置したかどうか */
    fun drawerIconSeeded(ctx: Context): Boolean =
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .safeBool(KEY_DRAWER_ICON_SEEDED, false)

    fun setDrawerIconSeeded(ctx: Context, seeded: Boolean) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DRAWER_ICON_SEEDED, seeded)
            .apply()
    }

    // 型違いの壊れたバックアップ値で ClassCastException 起動クラッシュループになるのを防ぐ安全アクセサ
    private fun android.content.SharedPreferences.safeInt(key: String, def: Int): Int =
        runCatching { getInt(key, def) }.getOrDefault(def)

    private fun android.content.SharedPreferences.safeBool(key: String, def: Boolean): Boolean =
        runCatching { getBoolean(key, def) }.getOrDefault(def)

    private fun android.content.SharedPreferences.safeStr(key: String, def: String): String =
        runCatching { getString(key, def) ?: def }.getOrDefault(def)
}
