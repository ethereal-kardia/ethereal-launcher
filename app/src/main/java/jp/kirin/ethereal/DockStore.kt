package jp.kirin.ethereal

import android.content.Context

/** ドックに置いたアプリ（追加した順に並ぶ） */
object DockStore {
    private const val PREFS = "ethereal_dock"
    private const val KEY = "keys"

    fun list(ctx: Context): List<String> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return raw.split("\n").filter { it.isNotEmpty() }
    }

    fun setList(ctx: Context, keys: List<String>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, keys.distinct().joinToString("\n"))
            .apply()
    }

    fun setInDock(ctx: Context, key: String, inDock: Boolean) {
        val cur = list(ctx)
        val next = if (inDock) (cur + key).distinct() else cur.filter { it != key }
        setList(ctx, next)
    }
}
