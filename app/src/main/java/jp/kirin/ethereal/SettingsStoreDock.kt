package jp.kirin.ethereal

import android.content.Context

/**
 * SettingsStore のドック外観・ドロワーボタン位置・初回シード設定の拡張関数群。
 * SettingsStore.kt を 500 行以内に保つための凝集分離モジュール。
 */
internal fun SettingsStore.parseNormalizedPos(raw: String): Pair<Float, Float>? {
    if (raw.isBlank()) return null
    val parts = raw.split(',')
    if (parts.size != 2) return null
    val x = parts[0].trim().toFloatOrNull() ?: return null
    val y = parts[1].trim().toFloatOrNull() ?: return null
    if (!x.isFinite() || !y.isFinite()) return null
    return x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
}

internal fun SettingsStore.serializeNormalizedPos(x: Float, y: Float): String =
    String.format(java.util.Locale.US, "%.4f,%.4f", x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))

/** ドロワーボタンの自由配置位置（0f..1f 正規化座標、未設定なら null＝右下デフォルト） */
fun SettingsStore.drawerButtonPos(ctx: Context, landscape: Boolean): Pair<Float, Float>? {
    val key = if (landscape) KEY_DRAWER_BTN_POS_LANDSCAPE else KEY_DRAWER_BTN_POS
    val raw = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE).safeStr(key, "")
    return parseNormalizedPos(raw)
}

fun SettingsStore.setDrawerButtonPos(ctx: Context, xFrac: Float, yFrac: Float, landscape: Boolean) {
    val key = if (landscape) KEY_DRAWER_BTN_POS_LANDSCAPE else KEY_DRAWER_BTN_POS
    ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        .edit().putString(key, serializeNormalizedPos(xFrac, yFrac)).apply()
}

/** ドックの表示有無（縦横独立。既定は true） */
fun SettingsStore.dockVisible(ctx: Context, landscape: Boolean = false): Boolean {
    val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
    val key = orientedKey(KEY_DOCK_VISIBLE, landscape)
    return if (p.contains(key)) p.safeBool(key, true) else p.safeBool(KEY_DOCK_VISIBLE, true)
}

fun SettingsStore.setDockVisible(ctx: Context, visible: Boolean, landscape: Boolean = false) {
    ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        .edit().putBoolean(orientedKey(KEY_DOCK_VISIBLE, landscape), visible).apply()
}

/** ドックのアプリ名表示（縦横独立。未設定時はホームのアプリ名表示を継承） */
fun SettingsStore.dockLabelsVisible(ctx: Context, landscape: Boolean = false): Boolean {
    val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
    val key = orientedKey(KEY_DOCK_LABELS_VISIBLE, landscape)
    return when {
        p.contains(key) -> p.safeBool(key, true)
        p.contains(KEY_DOCK_LABELS_VISIBLE) -> p.safeBool(KEY_DOCK_LABELS_VISIBLE, true)
        else -> homeLabelsVisible(ctx, landscape)
    }
}

fun SettingsStore.setDockLabelsVisible(ctx: Context, visible: Boolean, landscape: Boolean = false) {
    ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        .edit().putBoolean(orientedKey(KEY_DOCK_LABELS_VISIBLE, landscape), visible).apply()
}

internal fun SettingsStore.sanitizeDockBgColor(v: Int): Int =
    if (v in DOCK_BG_WHITE..DOCK_BG_NONE) v else DOCK_BG_WHITE

internal fun SettingsStore.sanitizeDockBgAlpha(v: Int): Int =
    if (v in DOCK_ALPHA_LIGHT..DOCK_ALPHA_SOLID) v else DOCK_ALPHA_LIGHT

/** ドックの背景色（0=白, 1=黒, 2=濃紺, 3=シアン, 4=透明。縦横独立） */
fun SettingsStore.dockBgColor(ctx: Context, landscape: Boolean = false): Int {
    val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
    val key = orientedKey(KEY_DOCK_BG_COLOR, landscape)
    val raw = if (p.contains(key)) p.safeInt(key, DOCK_BG_WHITE) else p.safeInt(KEY_DOCK_BG_COLOR, DOCK_BG_WHITE)
    return sanitizeDockBgColor(raw)
}

fun SettingsStore.setDockBgColor(ctx: Context, color: Int, landscape: Boolean = false) {
    ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        .edit().putInt(orientedKey(KEY_DOCK_BG_COLOR, landscape), sanitizeDockBgColor(color)).apply()
}

/** ドック背景の濃さ（0=薄め, 1=中, 2=濃め, 3=不透明。縦横独立） */
fun SettingsStore.dockBgAlpha(ctx: Context, landscape: Boolean = false): Int {
    val p = ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
    val key = orientedKey(KEY_DOCK_BG_ALPHA, landscape)
    val raw = if (p.contains(key)) p.safeInt(key, DOCK_ALPHA_LIGHT) else p.safeInt(KEY_DOCK_BG_ALPHA, DOCK_ALPHA_LIGHT)
    return sanitizeDockBgAlpha(raw)
}

fun SettingsStore.setDockBgAlpha(ctx: Context, alpha: Int, landscape: Boolean = false) {
    ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        .edit().putInt(orientedKey(KEY_DOCK_BG_ALPHA, landscape), sanitizeDockBgAlpha(alpha)).apply()
}

/** アプリアイコン型の「アプリ一覧」を初回のみホームへ自動配置したかどうか */
fun SettingsStore.drawerIconSeeded(ctx: Context): Boolean =
    ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        .safeBool(KEY_DRAWER_ICON_SEEDED, false)

fun SettingsStore.setDrawerIconSeeded(ctx: Context, seeded: Boolean) {
    ctx.getSharedPreferences("ethereal_settings", Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_DRAWER_ICON_SEEDED, seeded)
        .apply()
}