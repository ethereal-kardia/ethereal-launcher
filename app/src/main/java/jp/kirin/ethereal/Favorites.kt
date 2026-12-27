package jp.kirin.ethereal

import android.content.Context

/** ホームに固定したアプリ（追加した順に並ぶ）。縦画面と横画面で完全独立保存する */
object Favorites {
    private const val PREFS = "ethereal_favorites"
    private const val KEY = "keys"
    private const val KEY_LANDSCAPE = "keys_landscape"

    internal fun prefKey(landscape: Boolean): String = if (landscape) KEY_LANDSCAPE else KEY

    fun list(ctx: Context, landscape: Boolean = false): List<String> =
        parseKeyList(runCatching { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(prefKey(landscape), "") }.getOrNull())

    fun isFavorite(ctx: Context, key: String, landscape: Boolean = false): Boolean = list(ctx, landscape).contains(key)

    fun setFavorite(ctx: Context, key: String, fav: Boolean, landscape: Boolean = false) {
        val clean = sanitizeStoreKey(key) ?: return
        val cur = list(ctx, landscape)
        val next = if (fav) (cur + clean).distinct() else cur.filter { it != clean }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(prefKey(landscape), serializeKeyList(next))
            .apply()
    }
}
