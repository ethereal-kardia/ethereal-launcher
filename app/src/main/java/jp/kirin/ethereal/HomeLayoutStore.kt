package jp.kirin.ethereal

import android.content.Context

/** ホーム上のアプリ/フォルダアイコンの自由配置位置（未保存なら自動整列） */
object HomeLayoutStore {
    private const val PREFS = "ethereal_home_layout"

    private fun prefKey(key: String, landscape: Boolean) = (if (landscape) "p_L_" else "p_") + key

    internal fun parsePosition(raw: String?): Pair<Int, Int>? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(",")
        if (parts.size != 2) return null
        val c = parts[0].trim().toIntOrNull() ?: return null
        val r = parts[1].trim().toIntOrNull() ?: return null
        if (c < 0 || r < 0) return null
        return c to r
    }

    fun position(ctx: Context, key: String, landscape: Boolean = false): Pair<Int, Int>? {
        val raw = runCatching {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(prefKey(key, landscape), null)
        }.getOrNull()
        return parsePosition(raw)
    }

    fun setPosition(ctx: Context, key: String, col: Int, row: Int, landscape: Boolean = false) {
        val c = col.coerceAtLeast(0)
        val r = row.coerceAtLeast(0)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(prefKey(key, landscape), "$c,$r").apply()
    }

    fun clear(ctx: Context, key: String, landscape: Boolean = false) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(prefKey(key, landscape)).apply()
    }

    /** 縦横両方の保存済み座標を削除する */
    fun clearBoth(ctx: Context, key: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(prefKey(key, false)).remove(prefKey(key, true)).apply()
    }

    /** プリファレンスキーが指定向き（縫い/横）に属するか判定（縦 "p_" が横 "p_L_" を誤一致しないようにする） */
    internal fun isOrientationKey(prefKey: String, landscape: Boolean): Boolean =
        if (landscape) prefKey.startsWith("p_L_") else prefKey.startsWith("p_") && !prefKey.startsWith("p_L_")

    /** 指定向き（縦または横）のアイコン配置だけ消して自動整列に戻す */
    fun clearOrientation(ctx: Context, landscape: Boolean) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = prefs.edit()
        for (k in prefs.all.keys) {
            if (isOrientationKey(k, landscape)) ed.remove(k)
        }
        ed.apply()
    }

    /** 横ページ挿入位置(insertAtPage)以降のアイコン列を1ページ分右へずらす純粋関数 */
    internal fun shiftColForInsertedPage(col: Int, insertAtPage: Int, columns: Int): Int {
        if (columns <= 0 || insertAtPage < 0) return col
        val threshold = insertAtPage * columns
        return if (col >= threshold) col + columns else col
    }

    /**
     * 指定位置(insertAtPage)に横ページを挿入するため、該当向きでそれ以降のアイコン列を右へ1ページ分シフトする。
     * 未保存の自動配置アイコンが新しい空ページへ吸い込まれないよう、currentItems の該当アイテムも確定保存する。
     */
    fun insertHorizontalPage(
        ctx: Context,
        insertAtPage: Int,
        columns: Int,
        landscape: Boolean,
        currentItems: List<OverviewItem> = emptyList()
    ) {
        if (columns <= 0 || insertAtPage < 0) return
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = prefs.edit()
        val shiftedSavedKeys = HashSet<String>()
        for ((k, v) in prefs.all) {
            if (!isOrientationKey(k, landscape)) continue
            val pos = parsePosition(v as? String) ?: continue
            val newCol = shiftColForInsertedPage(pos.first, insertAtPage, columns)
            if (newCol != pos.first) {
                ed.putString(k, "$newCol,${pos.second}")
            }
            shiftedSavedKeys.add(k)
        }
        val threshold = insertAtPage * columns
        currentItems.forEach { item ->
            val pk = prefKey(item.key, landscape)
            if (pk !in shiftedSavedKeys && item.col >= threshold) {
                ed.putString(pk, "${item.col + columns},${item.row.coerceAtLeast(0)}")
            }
        }
        ed.apply()
    }

    /** 横ページ削除位置(removeAtPage)より後ろのアイコン列を1ページ分左へずらす純粋関数 */
    internal fun shiftColForRemovedPage(col: Int, removeAtPage: Int, columns: Int): Int {
        if (columns <= 0 || removeAtPage < 0) return col
        val threshold = (removeAtPage + 1) * columns
        return if (col >= threshold) col - columns else col
    }

    /**
     * 指定位置(removeAtPage)の横ページ削除に伴い、該当向きでそれより後ろのアイコン列を左へ1ページ分シフトする。
     * 未保存の自動配置アイコンの位置ズレを防ぐため、currentItems の該当アイテムも確定保存する。
     */
    fun removeHorizontalPage(
        ctx: Context,
        removeAtPage: Int,
        columns: Int,
        landscape: Boolean,
        currentItems: List<OverviewItem> = emptyList()
    ) {
        if (columns <= 0 || removeAtPage < 0) return
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = prefs.edit()
        val shiftedSavedKeys = HashSet<String>()
        for ((k, v) in prefs.all) {
            if (!isOrientationKey(k, landscape)) continue
            val pos = parsePosition(v as? String) ?: continue
            val newCol = shiftColForRemovedPage(pos.first, removeAtPage, columns)
            if (newCol != pos.first) {
                ed.putString(k, "$newCol,${pos.second}")
            }
            shiftedSavedKeys.add(k)
        }
        val threshold = (removeAtPage + 1) * columns
        currentItems.forEach { item ->
            val pk = prefKey(item.key, landscape)
            if (pk !in shiftedSavedKeys && item.col >= threshold) {
                ed.putString(pk, "${item.col - columns},${item.row.coerceAtLeast(0)}")
            }
        }
        ed.apply()
    }

    /** 2つの横ページ(pageA, pageB)のアイコン列を入れ替える純粋関数 */
    internal fun shiftColForSwappedPages(col: Int, pageA: Int, pageB: Int, columns: Int): Int {
        if (columns <= 0 || pageA < 0 || pageB < 0 || pageA == pageB) return col
        return when (col / columns) {
            pageA -> col + (pageB - pageA) * columns
            pageB -> col + (pageA - pageB) * columns
            else -> col
        }
    }

    /**
     * 2つの横ページ(pageA, pageB)にあるアイコン列を入れ替える。
     * 未保存の自動配置アイコンの位置ズレを防ぐため、currentItems の対象ページ分も確定保存する。
     */
    fun swapHorizontalPages(
        ctx: Context,
        pageA: Int,
        pageB: Int,
        columns: Int,
        landscape: Boolean,
        currentItems: List<OverviewItem> = emptyList()
    ) {
        if (columns <= 0 || pageA < 0 || pageB < 0 || pageA == pageB) return
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ed = prefs.edit()
        val handledKeys = HashSet<String>()
        for ((k, v) in prefs.all) {
            if (!isOrientationKey(k, landscape)) continue
            val pos = parsePosition(v as? String) ?: continue
            val newCol = shiftColForSwappedPages(pos.first, pageA, pageB, columns)
            if (newCol != pos.first) {
                ed.putString(k, "$newCol,${pos.second}")
            }
            handledKeys.add(k)
        }
        currentItems.forEach { item ->
            val pk = prefKey(item.key, landscape)
            if (pk !in handledKeys) {
                val newCol = shiftColForSwappedPages(item.col, pageA, pageB, columns)
                if (newCol != item.col) {
                    ed.putString(pk, "$newCol,${item.row.coerceAtLeast(0)}")
                }
            }
        }
        ed.apply()
    }

    /** 保存済みのアイコン配置をすべて消して自動整列に戻す */
    fun clearAll(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
