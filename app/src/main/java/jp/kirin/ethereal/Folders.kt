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
    private const val HOME_LINKED_DRAWER_KEY = "home_linked_drawer_ids"
    private const val HOME_LINKED_DRAWER_KEY_LANDSCAPE = "home_linked_drawer_ids_landscape"

    /** ホームフォルダ用の向き別スコープ名（縦="home", 横="home_landscape"） */
    fun homeScope(landscape: Boolean): String = if (landscape) "home_landscape" else "home"

    internal fun linkedDrawerKey(landscape: Boolean): String =
        if (landscape) HOME_LINKED_DRAWER_KEY_LANDSCAPE else HOME_LINKED_DRAWER_KEY

    internal fun parseLinkedIds(raw: String): Set<Long> {
        if (raw.isBlank()) return emptySet()
        return raw.trim().removePrefix("[").removeSuffix("]")
            .split(',')
            .mapNotNull { it.trim().toLongOrNull()?.takeIf { id -> id >= 0L } }
            .toSet()
    }

    internal fun serializeLinkedIds(ids: Set<Long>): String =
        ids.filter { it >= 0L }.sorted().joinToString(",")

    /** 実在するドロワーフォルダID集合だけを残して孤立リンクIDを除去する */
    internal fun pruneLinkedIds(linkedIds: Set<Long>, existingFolders: List<AppFolder>): Set<Long> {
        val valid = existingFolders.mapTo(HashSet()) { it.id }
        return linkedIds.filterTo(HashSet()) { it in valid }
    }

    /** ホームにリンク配置されているドロワーフォルダの ID 集合（縦横完全独立） */
    fun homeLinkedDrawerIds(ctx: Context, landscape: Boolean = false): Set<Long> {
        val raw = runCatching {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(linkedDrawerKey(landscape), "")
        }.getOrNull() ?: ""
        return parseLinkedIds(raw)
    }

    /** ドロワーフォルダのホーム配置リンクを ON/OFF する（縦横完全独立） */
    fun setDrawerFolderOnHome(ctx: Context, id: Long, onHome: Boolean, landscape: Boolean = false) {
        val cur = homeLinkedDrawerIds(ctx, landscape)
        val next = if (onHome) cur + id else cur - id
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(linkedDrawerKey(landscape), serializeLinkedIds(next)).apply()
    }

    fun list(ctx: Context, scope: String): List<AppFolder> {
        val raw = runCatching { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(scope, "") }.getOrNull() ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val keysArr = o.optJSONArray("keys") ?: JSONArray()
                val keys = (0 until keysArr.length()).mapNotNull { j ->
                    if (keysArr.isNull(j)) null else keysArr.optString(j).takeIf { it.isNotBlank() }
                }.distinct()
                val name = (if (o.isNull("name")) "" else o.optString("name", "")).trim().ifBlank { "フォルダ" }
                AppFolder(o.optLong("id", 0L), name, keys)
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
        val ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(scope, arr.toString())
        if (scope == "drawer") {
            for (land in listOf(false, true)) {
                val curLinked = homeLinkedDrawerIds(ctx, land)
                val pruned = pruneLinkedIds(curLinked, folders)
                if (pruned != curLinked) ed.putString(linkedDrawerKey(land), serializeLinkedIds(pruned))
            }
        }
        ed.apply()
    }

    internal fun applyCreate(cur: List<AppFolder>, name: String, keys: List<String>, nowMs: Long): Pair<List<AppFolder>, AppFolder> {
        val cleanKeys = keys.filter { it.isNotBlank() }.distinct()
        val nextId = maxOf(nowMs, (cur.maxOfOrNull { it.id } ?: 0L) + 1L)
        // 同じアプリが別フォルダにも入らないよう除去し、空になった他フォルダも自動掃除
        val stripped = cur.map { it.copy(keys = it.keys.filter { k -> k !in cleanKeys }) }
            .filter { it.keys.isNotEmpty() }
        val folder = AppFolder(nextId, name.trim().ifBlank { "フォルダ" }, cleanKeys)
        return (stripped + folder) to folder
    }

    internal fun applySetMembers(cur: List<AppFolder>, id: Long, keys: List<String>): List<AppFolder> {
        val clean = keys.filter { it.isNotBlank() }.distinct()
        return cur.map {
            when {
                it.id == id -> it.copy(keys = clean)
                else -> it.copy(keys = it.keys.filter { k -> k !in clean })
            }
        }.filter { it.keys.isNotEmpty() }
    }

    internal fun applyAssign(cur: List<AppFolder>, key: String, folderId: Long?): List<AppFolder> {
        if (key.isBlank()) return cur
        return cur.map { f ->
            val without = f.keys.filter { it != key }
            if (folderId != null && f.id == folderId) f.copy(keys = without + key) else f.copy(keys = without)
        }.filter { it.keys.isNotEmpty() }
    }

    internal fun applyRemoveKeyFromAll(cur: List<AppFolder>, key: String): List<AppFolder> =
        cur.map { it.copy(keys = it.keys.filter { k -> k != key }) }.filter { it.keys.isNotEmpty() }

    fun create(ctx: Context, scope: String, name: String, keys: List<String>): AppFolder {
        val (updated, folder) = applyCreate(list(ctx, scope), name, keys, System.currentTimeMillis())
        save(ctx, scope, updated)
        return folder
    }

    fun rename(ctx: Context, scope: String, id: Long, name: String) {
        save(ctx, scope, list(ctx, scope).map { if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it })
    }

    fun delete(ctx: Context, scope: String, id: Long) {
        save(ctx, scope, list(ctx, scope).filter { it.id != id })
        if (scope == "drawer") {
            setDrawerFolderOnHome(ctx, id, false, false)
            setDrawerFolderOnHome(ctx, id, false, true)
        }
    }

    /** フォルダのメンバーを丸ごと置き換え（別フォルダとの重複は除去し、空になったフォルダは自動削除） */
    fun setMembers(ctx: Context, scope: String, id: Long, keys: List<String>) {
        save(ctx, scope, applySetMembers(list(ctx, scope), id, keys))
    }

    /** アプリを指定フォルダへ入れ替え（他フォルダからは外す）。folderId が null なら全フォルダから外す。空になったフォルダは自動削除 */
    fun assign(ctx: Context, scope: String, key: String, folderId: Long?) {
        save(ctx, scope, applyAssign(list(ctx, scope), key, folderId))
    }

    fun removeKeyFromAll(ctx: Context, scope: String, key: String) {
        save(ctx, scope, applyRemoveKeyFromAll(list(ctx, scope), key))
    }

    /** キーが入っているフォルダ（無ければ null） */
    fun folderOf(folders: List<AppFolder>, key: String): AppFolder? =
        folders.firstOrNull { it.keys.contains(key) }
}
