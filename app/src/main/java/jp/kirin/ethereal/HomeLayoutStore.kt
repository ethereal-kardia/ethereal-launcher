package jp.kirin.ethereal

import android.content.Context

/** ホーム上のアプリ/フォルダアイコンの自由配置位置（未保存なら自動整列） */
object HomeLayoutStore {
    private const val PREFS = "ethereal_home_layout"

    private fun prefKey(key: String, landscape: Boolean) = (if (landscape) "p_L_" else "p_") + key

    internal fun parsePosition(raw: String?): Pair<Int, Int>? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(",")
        if (parts.size != 2) return null
        val c = parts[0].trim().toIntOrNull() ?: return null
        val r = parts[1].trim().toIntOrNull() ?: return null
        if (c < 0 || r < 0) return null
        return c to r
    }

    fun position(ctx: Context, key: String, landscape: Boolean = false): Pair<Int, Int>? {
        val raw = runCatching {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(prefKey(key, landscape), null)
        }.getOrNull()
        return parsePosition(raw)
    }

    fun setPosition(ctx: Context, key: String, col: Int, row: Int, landscape: Boolean = false) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(prefKey(key, landscape), "$col,$row").apply()
    }

    fun clear(ctx: Context, key: String, landscape: Boolean = false) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(prefKey(key, landscape)).apply()
    }

    /** 縦横両方の保存済み座標を削除する */
    fun clearBoth(ctx: Context, key: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(prefKey(key, false)).remove(prefKey(key, true)).apply()
    }

    /** プリファレンスキーが指定向き（縫い/横）に属するか判定（縦 "p_" が横 "p_L_" を誤一致しないようにする） */
    internal fun isOrientationKey(prefKey: String, landscape: Boolean): Boolean =
        if (landscape) prefKey.startsWith("p_L_") else prefKey.startsWith("p_") && !prefKey.startsWith("p_L_")

    /** 指定向き（縦または横）のアイコン配置だけ消して自動整列に戻す */
    fun clearOrientation(ctx: Context, landscape: Boolean) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = prefs.edit()
        for (k in prefs.all.keys) {
            if (isOrientationKey(k, landscape)) ed.remove(k)
        }
        ed.apply()
    }

    /** 保存済みのアイコン配置をすべて消して自動整列に戻す */
    fun clearAll(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
