package jp.kirin.ethereal

import android.content.Context

/** 改行区切りストア用の単一キー正規化（空文字・改行混入を拒否） */
internal fun sanitizeStoreKey(key: String): String? {
    val trimmed = key.trim()
    return if (trimmed.isEmpty() || '\n' in trimmed || '\r' in trimmed) null else trimmed
}

/** 改行区切り文字列から重複・空行を除いたキー一覧を復元 */
internal fun parseKeyList(raw: String?): List<String> {
    if (raw.isNullOrEmpty()) return emptyList()
    return raw.split("\n").mapNotNull { sanitizeStoreKey(it) }.distinct()
}

/** キー一覧を正規化・重複排除して改行区切り文字列へ変換 */
internal fun serializeKeyList(keys: List<String>): String =
    keys.mapNotNull { sanitizeStoreKey(it) }.distinct().joinToString("\n")

/** ドックに置いたアプリ（追加した順に並ぶ） */
object DockStore {
    private const val PREFS = "ethereal_dock"
    private const val KEY = "keys"

    fun list(ctx: Context): List<String> =
        parseKeyList(runCatching { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") }.getOrNull())

    fun setList(ctx: Context, keys: List<String>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, serializeKeyList(keys))
            .apply()
    }

    fun setInDock(ctx: Context, key: String, inDock: Boolean) {
        val clean = sanitizeStoreKey(key) ?: return
        val cur = list(ctx)
        val next = if (inDock) (cur + clean).distinct() else cur.filter { it != clean }
        setList(ctx, next)
    }
}
