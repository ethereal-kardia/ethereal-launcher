package jp.kirin.ethereal

import android.content.Context
import org.json.JSONArray

object AppVisibility {
    private const val PREFS = "hidden_apps"
    private const val KEY = "hidden"

    /**
     * hidden SET を読む。旧バックアップや別経路で文字列("[]" や改行区切り)として
     * 保存されていた場合も救済し、StringSet に直してから返す。
     * (getStringSet は型違いで ClassCastException を投げ、起動クラッシュループの原因になる)
     */
    fun hiddenKeys(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return try {
            HashSet(prefs.getStringSet(KEY, emptySet()) ?: emptySet())
        } catch (e: ClassCastException) {
            val repaired = parseLegacy(prefs.all[KEY]?.toString())
            prefs.edit().putStringSet(KEY, repaired).apply()
            repaired
        }
    }

    internal fun parseLegacy(raw: String?): MutableSet<String> {
        val set = HashSet<String>()
        if (raw.isNullOrBlank()) return set
        val trimmed = raw.trim()
        val arr = if (trimmed.startsWith("[")) runCatching { JSONArray(trimmed) }.getOrNull() else null
        if (arr != null) {
            for (i in 0 until arr.length()) {
                if (!arr.isNull(i)) arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { set.add(it) }
            }
        } else {
            raw.split("\n").filter { it.isNotBlank() }.forEach { set.add(it.trim()) }
        }
        return set
    }

    fun isHidden(context: Context, componentKey: String): Boolean {
        return hiddenKeys(context).contains(componentKey)
    }

    fun setHidden(context: Context, componentKey: String, hidden: Boolean) {
        val clean = sanitizeStoreKey(componentKey) ?: return
        setHiddenAll(context, listOf(clean), hidden)
    }

    /** 複数キーを一括で非表示/解除（SharedPreferences の1回書き込みにまとめる） */
    fun setHiddenAll(context: Context, componentKeys: Collection<String>, hidden: Boolean) {
        val cleanKeys = componentKeys.mapNotNull { sanitizeStoreKey(it) }
        if (cleanKeys.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val set = HashSet(hiddenKeys(context))
        if (hidden) set.addAll(cleanKeys) else set.removeAll(cleanKeys.toSet())
        prefs.edit().putStringSet(KEY, set).apply()
    }

    fun clearAll(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY, emptySet()).apply()
    }
}