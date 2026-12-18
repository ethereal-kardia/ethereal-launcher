package jp.kirin.ethereal

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** ドロワー/ホームのアプリフォルダ。scope は "drawer" か "home" */
data class AppFolder(
    val id: Long,
    val name: String,
    val keys: List<String>
)

object FolderStore {
    private const val PREFS = "ethereal_folders"

    fun list(ctx: Context, scope: String): List<AppFolder> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(scope, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val keysArr = o.optJSONArray("keys") ?: JSONArray()
                val keys = (0 until keysArr.length()).mapNotNull { j -> keysArr.optString(j).takeIf { it.isNotEmpty() } }
                AppFolder(o.optLong("id", 0L), o.optString("name", "フォルダ"), keys)
            }
        }.getOrDefault(emptyList())
    }

    fun save(ctx: Context, scope: String, folders: List<AppFolder>) {
        val arr = JSONArray()
        folders.forEach { f ->
            val o = JSONObject()
            o.put("id", f.id)
            o.put("name", f.name)
            o.put("keys", JSONArray(f.keys))
            arr.put(o)
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(scope, arr.toString()).apply()
    }

    fun create(ctx: Context, scope: String, name: String, keys: List<String>): AppFolder {
        val cur = list(ctx, scope)
        val cleanKeys = keys.distinct()
        // 同じアプリが別フォルダにも入らないよう、全フォルダから除去してから追加
        val stripped = cur.map { it.copy(keys = it.keys.filter { k -> k !in cleanKeys }) }
        val folder = AppFolder(System.currentTimeMillis(), name.ifBlank { "フォルダ" }, cleanKeys)
        save(ctx, scope, stripped + folder)
        return folder
    }

    fun rename(ctx: Context, scope: String, id: Long, name: String) {
        save(ctx, scope, list(ctx, scope).map { if (it.id == id) it.copy(name = name.ifBlank { it.name }) else it })
    }

    fun delete(ctx: Context, scope: String, id: Long) {
        save(ctx, scope, list(ctx, scope).filter { it.id != id })
    }

    /** フォルダのメンバーを丸ごと置き換え（別フォルダとの重複は除去） */
    fun setMembers(ctx: Context, scope: String, id: Long, keys: List<String>) {
        val clean = keys.distinct()
        save(ctx, scope, list(ctx, scope).map {
            when {
                it.id == id -> it.copy(keys = clean)
                else -> it.copy(keys = it.keys.filter { k -> k !in clean })
            }
        })
    }

    /** アプリを指定フォルダへ入れ替え（他フォルダからは外す）。folderId が null なら全フォルダから外す。空になったフォルダは自動削除 */
    fun assign(ctx: Context, scope: String, key: String, folderId: Long?) {
        save(ctx, scope, list(ctx, scope).map { f ->
            val without = f.keys.filter { it != key }
            if (folderId != null && f.id == folderId) f.copy(keys = without + key) else f.copy(keys = without)
        }.filter { it.keys.isNotEmpty() })
    }

    fun removeKeyFromAll(ctx: Context, scope: String, key: String) {
        save(ctx, scope, list(ctx, scope).map { it.copy(keys = it.keys.filter { k -> k != key }) }.filter { it.keys.isNotEmpty() })
    }

    /** キーが入っているフォルダ（無ければ null） */
    fun folderOf(folders: List<AppFolder>, key: String): AppFolder? =
        folders.firstOrNull { it.keys.contains(key) }
}
