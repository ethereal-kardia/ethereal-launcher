package jp.kirin.ethereal

import android.content.Context

/** ホームに固定したアプリ（追加した順に並ぶ）。空ならホームは全アプリ表示 */
object Favorites {
    private const val PREFS = "ethereal_favorites"
    private const val KEY = "keys"

    fun list(ctx: Context): List<String> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return raw.split("\n").filter { it.isNotEmpty() }
    }

    fun isFavorite(ctx: Context, key: String): Boolean = list(ctx).contains(key)

    fun setFavorite(ctx: Context, key: String, fav: Boolean) {
        val cur = list(ctx)
        val next = if (fav) (cur + key).distinct() else cur.filter { it != key }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, next.joinToString("\n"))
            .apply()
    }
}
