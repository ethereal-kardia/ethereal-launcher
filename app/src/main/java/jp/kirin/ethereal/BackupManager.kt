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
        "ethereal_drawer_order",
        ItemCustomStore.PREFS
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
        if (root.optString("app") != "ethereal") return false
        val files = root.getJSONObject("files")
        // 先に全ファイル分をメモリへパースして検証（途中失敗による部分破壊を防止）
        val parsed = LinkedHashMap<String, LinkedHashMap<String, Any>>()
        FILES.forEach { name ->
            val obj = files.optJSONObject(name) ?: return@forEach
            val entries = LinkedHashMap<String, Any>()
            obj.keys().forEach { k ->
                when (val v = obj.get(k)) {
                    is Boolean -> entries[k] = v
                    is Int -> entries[k] = v
                    is Long -> entries[k] = v
                    is Float -> entries[k] = v
                    is Double -> entries[k] = v.toFloat()
                    is String -> entries[k] = v
                    is JSONArray -> {
                        val set = HashSet<String>()
                        for (i in 0 until v.length()) {
                            if (!v.isNull(i)) v.optString(i).takeIf { it.isNotEmpty() }?.let { set.add(it) }
                        }
                        entries[k] = set
                    }
                    else -> {}
                }
            }
            parsed[name] = entries
        }
        if (parsed.isEmpty()) return false
        // 検証通過後にファイル単位で反映（旧版バックアップに無いファイルは既存データを保持）
        parsed.forEach { (name, entries) ->
            val ed = prefs(ctx, name).edit().clear()
            entries.forEach { (k, v) ->
                when (v) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    is Float -> ed.putFloat(k, v)
                    is String -> ed.putString(k, v)
                    is Set<*> -> @Suppress("UNCHECKED_CAST") ed.putStringSet(k, v as Set<String>)
                }
            }
            ed.commit()
        }
        true
    }.getOrDefault(false)
}
