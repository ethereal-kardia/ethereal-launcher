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

    fun gridColumns(ctx: Context): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_GRID_COLUMNS, DEFAULT_COLUMNS)
            .coerceIn(MIN_COLUMNS, MAX_COLUMNS)
    }

    fun setGridColumns(ctx: Context, n: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_GRID_COLUMNS, n.coerceIn(MIN_COLUMNS, MAX_COLUMNS))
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
    fun gridRows(ctx: Context): Int {
        return ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .getInt(KEY_GRID_ROWS, DEFAULT_ROWS)
            .coerceIn(MIN_ROWS, MAX_ROWS)
    }

    fun setGridRows(ctx: Context, rows: Int) {
        ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_GRID_ROWS, rows.coerceIn(MIN_ROWS, MAX_ROWS))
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
}