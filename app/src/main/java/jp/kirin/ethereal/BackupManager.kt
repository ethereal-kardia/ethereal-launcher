package jp.kirin.ethereal

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 設定・レイアウトのバックアップ/復元（JSON文字列）。
 * ウィジェットID(ethereal_widgets)と最近使ったアプリ(ethereal_recent)は端末固有なので除外。
 */
object BackupManager {
    private val FILES = listOf(
        "ethereal_settings",
        "ethereal_home_layout",
        "ethereal_folders",
        "ethereal_favorites",
        "ethereal_dock",
        "hidden_apps",
        "ethereal_drawer_order"
    )

    private fun prefs(ctx: Context, name: String) =
        ctx.getSharedPreferences(name, Context.MODE_PRIVATE)

    fun export(ctx: Context): String {
        val files = JSONObject()
        FILES.forEach { name ->
            val obj = JSONObject()
            prefs(ctx, name).all.forEach { (k, v) ->
                // StringSet はそのまま入れると文字列化されて型が壊れるので JSON配列にする
                if (v is Set<*>) obj.put(k, JSONArray(v.toList())) else obj.put(k, v)
            }
            files.put(name, obj)
        }
        val root = JSONObject()
        root.put("app", "ethereal")
        root.put("version", 1)
        root.put("files", files)
        return root.toString(2)
    }

    fun importJson(ctx: Context, data: String): Boolean = runCatching {
        val root = JSONObject(data)
        val files = root.getJSONObject("files")
        files.keys().forEach { name ->
            if (!FILES.contains(name)) return@forEach
            val obj = files.getJSONObject(name)
            val ed = prefs(ctx, name).edit().clear()
            obj.keys().forEach { k ->
                when (val v = obj.get(k)) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    is String -> ed.putString(k, v)
                    is JSONArray -> {
                        val set = HashSet<String>()
                        for (i in 0 until v.length()) v.optString(i).takeIf { it.isNotEmpty() }?.let { set.add(it) }
                        ed.putStringSet(k, set)
                    }
                    else -> {}
                }
            }
            ed.commit()
        }
        true
    }.getOrDefault(false)
}
