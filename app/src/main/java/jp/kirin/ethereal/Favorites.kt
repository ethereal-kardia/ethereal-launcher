package jp.kirin.ethereal

import android.content.Context

/** ホームに固定したアプリ（追加した順に並ぶ）。空ならホームは全アプリ表示 */
object Favorites {
    private const val PREFS = "ethereal_favorites"
    private const val KEY = "keys"

    fun list(ctx: Context): List<String> =
        parseKeyList(runCatching { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") }.getOrNull())

    fun isFavorite(ctx: Context, key: String): Boolean = list(ctx).contains(key)

    fun setFavorite(ctx: Context, key: String, fav: Boolean) {
        val clean = sanitizeStoreKey(key) ?: return
        val cur = list(ctx)
        val next = if (fav) (cur + clean).distinct() else cur.filter { it != clean }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, serializeKeyList(next))
            .apply()
    }
}
