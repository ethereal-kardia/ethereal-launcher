package jp.kirin.ethereal

/** 横ページ挿入位置(insertAtPage)以降のウィジェット列を1ページ分右へずらす純粋関数 */
internal fun shiftWidgetColForInsertedPage(
    g: WidgetGrid,
    insertAtPage: Int,
    columns: Int,
    sub: Int = GRID_SUB
): WidgetGrid {
    if (columns <= 0 || sub <= 0 || insertAtPage < 0) return g
    val pageSubCols = columns * sub
    val threshold = insertAtPage * pageSubCols
    return if (g.col >= threshold) g.copy(col = g.col + pageSubCols) else g
}

/** 横ページ削除位置(removeAtPage)より後ろのウィジェット列を1ページ分左へずらす純粋関数 */
internal fun shiftWidgetColForRemovedPage(g: WidgetGrid, removeAtPage: Int, columns: Int, sub: Int = GRID_SUB): WidgetGrid {
    if (columns <= 0 || sub <= 0 || removeAtPage < 0) return g
    val pageSubCols = columns * sub
    return if (g.col >= (removeAtPage + 1) * pageSubCols) g.copy(col = g.col - pageSubCols) else g
}

/** 2つの横ページ(pageA, pageB)を入れ替える純粋関数（対象外ページは不変） */
internal fun shiftWidgetColForSwappedPages(
    g: WidgetGrid,
    pageA: Int,
    pageB: Int,
    columns: Int,
    sub: Int = GRID_SUB
): WidgetGrid {
    if (columns <= 0 || sub <= 0 || pageA < 0 || pageB < 0 || pageA == pageB) return g
    val pageSubCols = columns * sub
    val pg = g.col / pageSubCols
    return when (pg) {
        pageA -> g.copy(col = g.col + (pageB - pageA) * pageSubCols)
        pageB -> g.copy(col = g.col + (pageA - pageB) * pageSubCols)
        else -> g
    }
}

/** 列数変更時にウィジェットの所属ページとページ内位置を保ったまま新列数へ変換する純粋関数 */
internal fun remapWidgetColForColumnsChange(
    g: WidgetGrid,
    oldColumns: Int,
    newColumns: Int,
    sub: Int = GRID_SUB
): WidgetGrid {
    if (oldColumns <= 0 || newColumns <= 0 || sub <= 0 || oldColumns == newColumns) return g
    val oldPerPage = oldColumns * sub
    val newPerPage = newColumns * sub
    val page = g.col / oldPerPage
    val localCol = g.col % oldPerPage
    val newSpanX = g.spanX.coerceIn(1, newPerPage)
    val newLocalCol = localCol.coerceIn(0, (newPerPage - newSpanX).coerceAtLeast(0))
    return g.copy(col = page * newPerPage + newLocalCol, spanX = newSpanX)
}

/** リマップ後のウィジェットが既配置と重なる場合、同じページ内の空き位置を探す純粋関数 */
internal fun resolveWidgetOverlapInPage(
    remapped: WidgetGrid,
    placed: List<WidgetGrid>,
    newColumns: Int,
    sub: Int = GRID_SUB
): WidgetGrid {
    if (placed.none { widgetsOverlap(remapped, it) }) return remapped
    val newPerPage = (newColumns * sub).coerceAtLeast(1)
    val page = remapped.col / newPerPage
    val pageStart = page * newPerPage
    val pageMaxCol = pageStart + (newPerPage - remapped.spanX).coerceAtLeast(0)
    val maxRow = maxOf(remapped.row + 24 * sub, 48 * sub)
    var rr = 0
    while (rr <= maxRow) {
        var cc = pageStart
        while (cc <= pageMaxCol) {
            val cand = remapped.copy(col = cc, row = rr)
            if (placed.none { widgetsOverlap(cand, it) }) return cand
            cc += sub
        }
        rr += sub
    }
    return remapped
}

/** 復元済みIDと再試行待ちIDを重複なく結合して永続化文字列を作る純粋関数 */
internal fun mergePersistedWidgetIds(activeIds: List<Int>, pendingRestoreIds: List<Int>): String =
    (activeIds + pendingRestoreIds).distinct().joinToString(",")

/** 提供元の minWidth/minHeight(px) と API31+ targetCellWidth/Height から最小サイズ(dp)を算出する純粋関数 */
internal fun resolveWidgetMinSizeDp(
    minWidthPx: Int,
    minHeightPx: Int,
    targetCellWidth: Int,
    targetCellHeight: Int,
    density: Float
): Pair<Int, Int> {
    val d = if (density > 0f) density else 1f
    val w = when {
        minWidthPx > 0 -> (minWidthPx / d).toInt()
        targetCellWidth > 0 -> targetCellWidth * 70
        else -> 100
    }.coerceAtLeast(40)
    val h = when {
        minHeightPx > 0 -> (minHeightPx / d).toInt()
        targetCellHeight > 0 -> targetCellHeight * 70
        else -> 100
    }.coerceAtLeast(40)
    return w to h
}

/** SharedPreferences の保存文字列から WidgetGrid を復元する純粋関数（現行 "u,..." / 旧セル単位両対応） */
internal fun parseWidgetGrid(raw: String?): WidgetGrid? {
    if (raw == null) return null
    val p = raw.split(",")
    if (p.size == 5 && p[0] == "u") {
        val c = p[1].toIntOrNull() ?: return null
        val r = p[2].toIntOrNull() ?: return null
        val sx = p[3].toIntOrNull() ?: return null
        val sy = p[4].toIntOrNull() ?: return null
        if (c < 0 || r < 0 || sx <= 0 || sy <= 0) return null
        return WidgetGrid(c, r, sx, sy)
    }
    if (p.size == 4) {
        val c = p[0].toIntOrNull() ?: return null
        val r = p[1].toIntOrNull() ?: return null
        val sx = p[2].toIntOrNull() ?: return null
        val sy = p[3].toIntOrNull() ?: return null
        if (c < 0 || r < 0 || sx <= 0 || sy <= 0) return null
        return WidgetGrid(c * GRID_SUB, r * GRID_SUB, sx * GRID_SUB, sy * GRID_SUB)
    }
    return null
}