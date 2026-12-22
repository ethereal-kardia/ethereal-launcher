package jp.kirin.ethereal

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

/**
 * アイコンごとの個別カスタマイズ（カスタム表示名・個別ラベル表示 ON/OFF）を保持する不変スナップショット。
 * CompositionLocal 経由で全画面（ホーム・ドック・ドロワー・フォルダ・検索）へ即時伝播する。
 */
@Immutable
data class ItemCustomMap(
    val labels: Map<String, String> = emptyMap(),
    val labelModes: Map<String, Int> = emptyMap()
) {
    fun customLabel(appKey: String): String? = labels[appKey]?.takeIf { it.isNotBlank() }

    fun labelMode(appKey: String): Int = ItemCustomStore.sanitizeLabelMode(labelModes[appKey] ?: ItemCustomStore.LABEL_DEFAULT)

    fun displayName(appKey: String, originalLabel: String): String =
        ItemCustomStore.resolveDisplayName(labels[appKey], originalLabel)

    fun isLabelVisible(appKey: String, globalDefault: Boolean): Boolean =
        ItemCustomStore.resolveLabelVisible(labelMode(appKey), globalDefault)
}

val LocalItemCustom = compositionLocalOf { ItemCustomMap() }

/**
 * アイコンごとのカスタム表示名とラベル表示モードの永続ストア（バックアップ対象: ethereal_item_custom）。
 */
object ItemCustomStore {
    const val PREFS = "ethereal_item_custom"
    const val LABEL_DEFAULT = 0 // 全体設定に従う
    const val LABEL_SHOW = 1    // 個別に常に表示
    const val LABEL_HIDE = 2    // 個別に常に非表示

    private const val PREFIX_NAME = "n_"
    private const val PREFIX_LABEL_MODE = "l_"

    internal fun sanitizeLabelMode(v: Int): Int =
        if (v in LABEL_DEFAULT..LABEL_HIDE) v else LABEL_DEFAULT

    internal fun resolveLabelVisible(mode: Int, globalDefault: Boolean): Boolean = when (sanitizeLabelMode(mode)) {
        LABEL_SHOW -> true
        LABEL_HIDE -> false
        else -> globalDefault
    }

    internal fun resolveDisplayName(customLabel: String?, originalLabel: String): String =
        customLabel?.trim()?.takeIf { it.isNotEmpty() } ?: originalLabel

    fun setCustomLabel(ctx: Context, appKey: String, label: String?) {
        if (appKey.isBlank()) return
        val trimmed = label?.trim().orEmpty()
        val ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (trimmed.isEmpty()) ed.remove(PREFIX_NAME + appKey) else ed.putString(PREFIX_NAME + appKey, trimmed)
        ed.apply()
    }

    fun setLabelMode(ctx: Context, appKey: String, mode: Int) {
        if (appKey.isBlank()) return
        val safe = sanitizeLabelMode(mode)
        val ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (safe == LABEL_DEFAULT) ed.remove(PREFIX_LABEL_MODE + appKey) else ed.putInt(PREFIX_LABEL_MODE + appKey, safe)
        ed.apply()
    }

    fun snapshot(ctx: Context): ItemCustomMap {
        val all = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
        val labels = HashMap<String, String>()
        val modes = HashMap<String, Int>()
        all.forEach { (k, v) ->
            when {
                k.startsWith(PREFIX_NAME) && v is String -> {
                    val key = k.removePrefix(PREFIX_NAME)
                    val t = v.trim()
                    if (key.isNotBlank() && t.isNotEmpty()) labels[key] = t
                }
                k.startsWith(PREFIX_LABEL_MODE) && v is Number -> {
                    val key = k.removePrefix(PREFIX_LABEL_MODE)
                    val m = sanitizeLabelMode(v.toInt())
                    if (key.isNotBlank() && m != LABEL_DEFAULT) modes[key] = m
                }
            }
        }
        return ItemCustomMap(labels = labels, labelModes = modes)
    }
}