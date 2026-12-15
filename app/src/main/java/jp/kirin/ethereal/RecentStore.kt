package jp.kirin.ethereal

import android.content.Context

object RecentStore {
    private const val PREFS = "ethereal_recent"
    private const val KEY = "keys"
    private const val MAX = 12

    /** 最近使ったアプリの component.flattenToString() を新しい順で返す */
    fun list(ctx: Context): List<String> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return raw.split("\n").filter { it.isNotEmpty() }
    }

    /** key を先頭に追加（既にあれば先頭へ移動）し、MAX件に切り詰めて保存 */
    fun record(ctx: Context, key: String) {
        val updated = (listOf(key) + list(ctx).filter { it != key }).take(MAX)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, updated.joinToString("\n"))
            .apply()
    }
}
