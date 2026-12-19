package jp.kirin.ethereal

import android.content.Context

object RecentStore {
    private const val PREFS = "ethereal_recent"
    private const val KEY = "keys"
    private const val MAX = 12

    /** 最近使ったアプリの component.flattenToString() を新しい順で返す */
    fun list(ctx: Context): List<String> =
        parseKeyList(runCatching { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") }.getOrNull())

    /** key を先頭に追加（既にあれば先頭へ移動）し、MAX件に切り詰めて保存 */
    fun record(ctx: Context, key: String) {
        val clean = sanitizeStoreKey(key) ?: return
        val updated = (listOf(clean) + list(ctx).filter { it != clean }).take(MAX)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, serializeKeyList(updated))
            .apply()
    }
}
