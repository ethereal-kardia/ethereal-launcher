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

    /**
     * 列数変更時にアイコン座標マップを所属ページを保って新列数へ変換する純粋関数。
     * 第1パスで新列数に収まり非衝突のアイテムを確定し、
     * 第2パスではみ出し・衝突アイテムを同じページ内の最寄り空きセルへ収める。
     */
    internal fun remapPositionsForColumnsChange(
        positions: Map<String, Pair<Int, Int>>,
        oldColumns: Int,
        newColumns: Int,
        blockedCells: Set<Long> = emptySet()
    ): Map<String, Pair<Int, Int>> {
        if (oldColumns <= 0 || newColumns <= 0 || oldColumns == newColumns) return positions
        val occupied = HashSet<Long>(blockedCells)
        val result = LinkedHashMap<String, Pair<Int, Int>>()
        data class Pending(val key: String, val page: Int, val targetLocalCol: Int, val targetRow: Int)
        val overflow = ArrayList<Pending>()

        val sorted = positions.entries.sortedWith(
            compareBy<Map.Entry<String, Pair<Int, Int>>>({ it.value.first }, { it.value.second }, { it.key })
        )

        // 第1パス: そのまま新列数に収まり非衝突のアイテムを優先固定
        for ((key, pos) in sorted) {
            val col = pos.first.coerceAtLeast(0)
            val row = pos.second.coerceAtLeast(0)
            val page = col / oldColumns
            val localCol = col % oldColumns
            if (localCol < newColumns) {
                val newCol = page * newColumns + localCol
                val ck = cellKey(row, newCol)
                if (!occupied.contains(ck)) {
                    result[key] = newCol to row
                    occupied.add(ck)
                    continue
                }
            }
            overflow.add(Pending(key, page, localCol.coerceAtMost(newColumns - 1), row))
        }

        // 第2パス: はみ出し・衝突アイテムを同じページ内の最寄り空きセルへ配置
        for (p in overflow) {
            val pageStart = p.page * newColumns
            val pageEnd = pageStart + newColumns - 1
            val targetCol = pageStart + p.targetLocalCol
            var bestC = -1
            var bestR = -1
            var bestDist = Float.MAX_VALUE
            val maxScanR = maxOf(p.targetRow + 12, 32)
            for (r in 0..maxScanR) {
                for (c in pageStart..pageEnd) {
                    if (occupied.contains(cellKey(r, c))) continue
                    val dc = (c - targetCol).toFloat()
                    val dr = (r - p.targetRow).toFloat()
                    val dist = dc * dc + dr * dr * 1.4f
                    if (dist < bestDist) {
                        bestDist = dist
                        bestC = c
                        bestR = r
                    }
                }
            }
            if (bestC < 0) {
                var r = maxScanR + 1
                outer@ while (r < maxScanR + 500) {
                    for (c in pageStart..pageEnd) {
                        if (!occupied.contains(cellKey(r, c))) {
                            bestC = c
                            bestR = r
                            break@outer
                        }
                    }
                    r++
                }
            }
            val fc = if (bestC >= 0) bestC else targetCol
            val fr = if (bestR >= 0) bestR else p.targetRow
            result[p.key] = fc to fr
            occupied.add(cellKey(fr, fc))
        }

        return result
    }

    /**
     * 列数変更時に該当向きの全アイコン（保存済み＋未保存の現在配置）を
     * 所属ページを保ったまま新列数へリマップして保存する。
     */
    fun remapForColumnChange(
        ctx: Context,
        oldColumns: Int,
        newColumns: Int,
        landscape: Boolean,
        currentItems: List<OverviewItem> = emptyList(),
        blockedCells: Set<Long> = emptySet()
    ) {
        if (oldColumns <= 0 || newColumns <= 0 || oldColumns == newColumns) return
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val combined = LinkedHashMap<String, Pair<Int, Int>>()
        for ((k, v) in prefs.all) {
            if (!isOrientationKey(k, landscape)) continue
            val pos = parsePosition(v as? String) ?: continue
            combined[k] = pos
        }
        currentItems.forEach { item ->
            val pk = prefKey(item.key, landscape)
            if (pk !in combined) {
                combined[pk] = item.col.coerceAtLeast(0) to item.row.coerceAtLeast(0)
            }
        }
        if (combined.isEmpty()) return
        val remapped = remapPositionsForColumnsChange(combined, oldColumns, newColumns, blockedCells)
        val ed = prefs.edit()
        for ((pk, pos) in remapped) {
            ed.putString(pk, "${pos.first},${pos.second}")
        }
        ed.apply()
    }

    /** 保存済みのアイコン配置をすべて消して自動整列に戻す */
    fun clearAll(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
