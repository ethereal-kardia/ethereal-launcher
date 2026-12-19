package jp.kirin.ethereal

import android.content.Context

/** ドロワー内のアイコン/フォルダの並び順（キー: "app:<flatten>" / "folder:<id>"） */
object DrawerOrderStore {
    private const val PREFS = "ethereal_drawer_order"
    private const val KEY = "order"

    fun list(ctx: Context): List<String> {
        val raw = runCatching {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "")
        }.getOrNull()
        return parseKeyList(raw)
    }

    fun save(ctx: Context, keys: List<String>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, serializeKeyList(keys)).apply()
    }
}
