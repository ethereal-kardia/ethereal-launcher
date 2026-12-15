package jp.kirin.ethereal

import android.content.Context
import android.content.SharedPreferences

object AppVisibility {
    private const val PREFS = "hidden_apps"
    private const val KEY = "hidden"

    fun hiddenKeys(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return HashSet(prefs.getStringSet(KEY, emptySet()) ?: emptySet())
    }

    fun isHidden(context: Context, componentKey: String): Boolean {
        return hiddenKeys(context).contains(componentKey)
    }

    fun setHidden(context: Context, componentKey: String, hidden: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val set = HashSet(prefs.getStringSet(KEY, emptySet()) ?: emptySet())
        if (hidden) {
            set.add(componentKey)
        } else {
            set.remove(componentKey)
        }
        prefs.edit().putStringSet(KEY, set).apply()
    }
}