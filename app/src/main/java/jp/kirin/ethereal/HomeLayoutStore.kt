package jp.kirin.ethereal

import android.content.Context

/** ホーム上のアプリ/フォルダアイコンの自由配置位置（未保存なら自動整列） */
object HomeLayoutStore {
    private const val PREFS = "ethereal_home_layout"

    fun position(ctx: Context, key: String): Pair<Int, Int>? {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("p_$key", null) ?: return null
        val parts = raw.split(",")
        if (parts.size != 2) return null
        val c = parts[0].toIntOrNull() ?: return null
        val r = parts[1].toIntOrNull() ?: return null
        return c to r
    }

    fun setPosition(ctx: Context, key: String, col: Int, row: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("p_$key", "$col,$row").apply()
    }

    fun clear(ctx: Context, key: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove("p_$key").apply()
    }

    /** 保存済みのアイコン配置をすべて消して自動整列に戻す */
    fun clearAll(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
