package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.content.Context
import kotlin.math.ceil


/** (row, col) を衝突しない 64bit キーへパックする（col >= 1000 の多ページでも隣接行と衝突しない） */
internal fun cellKey(row: Int, col: Int): Long =
    (row.toLong() shl 32) or (col.toLong() and 0xFFFFFFFFL)

internal data class HomeGridLayoutResult(
    val effective: LinkedHashMap<Int, WidgetGrid>,
    val placements: ArrayList<Triple<GridItem, String, IntArray>>,
    val maxRow: Int
)

/**
 * ウィジェットとアプリ/フォルダの配置（effective / placements / maxRow）を計算する純粋レイアウト計算。
 */
internal fun computeHomeGridLayout(
    ctx: Context,
    entries: List<GridItem>,
    widgetViews: List<AppWidgetHostView>,
    widgetManager: WidgetHostManager,
    metrics: HomeGridMetrics,
    rowsMin: Int,
    landscape: Boolean,
    currentPage: Int,
    pendingNewWidget: Int?,
    pendingLocal: Int?,
    dragRects: Map<Int, WidgetGrid>,
    dragPositions: Map<String, Pair<Int, Int>>,
    homeDrop: HomeDropRequest?,
    dropCol0: Int,
    dropRow0: Int,
    dropMemo: IntArray
): HomeGridLayoutResult {
    val columns = metrics.columns
    val pageCount = metrics.pageCount
    val totalCols = metrics.totalCols
    val sub = metrics.sub
    val cellWdp = metrics.cellWdp
    val cellHdp = metrics.cellHdp

    val effective = LinkedHashMap<Int, WidgetGrid>()
    val occupied = HashSet<Long>()

    fun inBounds(r: WidgetGrid): Boolean =
        r.col >= 0 && r.row >= 0 && r.spanX >= 1 && r.spanY >= 1 && r.col + r.spanX <= totalCols * sub

    fun overlapsAny(r: WidgetGrid, ignoreId: Int): Boolean =
        effective.any { (id, o) -> id != ignoreId && widgetsOverlap(r, o) }

    fun fitsFree(r: WidgetGrid): Boolean = inBounds(r) && !overlapsAny(r, -1)

    fun mark(r: WidgetGrid) {
        val c0 = r.col / sub
        val c1 = (r.col + r.spanX - 1) / sub
        val r0 = r.row / sub
        val r1 = (r.row + r.spanY - 1) / sub
        for (rr in r0..r1) {
            for (cc in c0..c1) {
                occupied.add(cellKey(rr, cc))
            }
        }
    }

    fun findFree(sx: Int, sy: Int, preferPage: Int = -1): WidgetGrid =
        findFreeWidgetSpot(sx, sy, preferPage, columns, pageCount, totalCols, rowsMin, sub, ::fitsFree, metrics.perVPageUnits, metrics.vPageCount)

    widgetViews.forEach { hv ->
        val id = hv.appWidgetId
        if (id == pendingNewWidget || id == pendingLocal) return@forEach
        val minDp = widgetManager.infoMinSizeDp(id)
        val defSX = ceil(minDp.first / cellWdp.coerceAtLeast(1f)).toInt().coerceIn(1, columns) * sub
        val maxDefRows = if (metrics.vPageCount > 1 && metrics.rowsPerVPage > 0) metrics.rowsPerVPage else 8
        val defSY = ceil(minDp.second / cellHdp.coerceAtLeast(1f)).toInt().coerceIn(1, maxDefRows) * sub
        val dragged = dragRects[id]
        val baseRect = dragged ?: widgetManager.gridRect(id, landscape)
        val rect: WidgetGrid = if (baseRect != null) {
            val fixed = clampWidgetRect(baseRect, columns, totalCols, sub, metrics.rowsPerVPage, metrics.vPageCount)
            val basePage = (fixed.col / (columns * sub).coerceAtLeast(1)).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            if (dragged != null || fitsFree(fixed)) fixed else findFree(fixed.spanX, fixed.spanY, basePage)
        } else {
            findFree(defSX, defSY, currentPage)
        }
        effective[id] = rect
        mark(rect)
    }

    val placements = ArrayList<Triple<GridItem, String, IntArray>>()
    var maxRow = rowsMin - 1
    entries.forEach { item ->
        val itemKey = when (item) {
            is GridItem.AppItem -> "app:" + item.app.component.flattenToString()
            is GridItem.FolderItem -> if (item.scope == "drawer") "dfolder:" + item.folder.id else "folder:" + item.folder.id
            is GridItem.ShortcutItem -> "shortcut:" + item.shortcut.key
        }
        val saved = dragPositions[itemKey] ?: HomeLayoutStore.position(ctx, itemKey, landscape)
        var pr = 0
        var pc = 0
        var found = false
        if (saved != null) {
            val c = saved.first
            val r = saved.second
            if (c in 0 until totalCols && r >= 0 && !occupied.contains(cellKey(r, c))) {
                pc = c
                pr = r
                found = true
            }
        }
        if (!found && homeDrop != null && itemKey == homeDrop.itemKey) {
            val best = findNearestFreeCell(occupied, totalCols, rowsMin, dropCol0, dropRow0)
            if (best != null) {
                pc = best.first; pr = best.second; found = true
                dropMemo[0] = best.first; dropMemo[1] = best.second
            }
        }
        if (!found) {
            val next = findNextFreeCellInBands(occupied, columns, pageCount, totalCols, rowsMin)
            if (next != null) {
                pc = next.first; pr = next.second; found = true
            }
        }
        occupied.add(cellKey(pr, pc))
        placements.add(Triple(item, itemKey, intArrayOf(pc, pr)))
        if (pr > maxRow) maxRow = pr
    }
    effective.forEach { (_, r) ->
        val bottomCell = (r.row + r.spanY - 1) / sub
        if (bottomCell > maxRow) maxRow = bottomCell
    }
    return HomeGridLayoutResult(effective, placements, maxRow)
}

/** ウィジェット矩形を画面列数・サブグリッド境界・横縦ページ境界内へ丸める純粋関数 */
internal fun clampWidgetRect(
    baseRect: WidgetGrid,
    columns: Int,
    totalCols: Int,
    sub: Int,
    rowsPerVPage: Int = 0,
    vPageCount: Int = 1
): WidgetGrid {
    val perPageUnits = (columns * sub).coerceAtLeast(1)
    val pageCount = if (columns > 0) (totalCols / columns).coerceAtLeast(1) else 1
    val sx = baseRect.spanX.coerceIn(1, perPageUnits)
    val perVPageUnits = if (vPageCount > 1 && rowsPerVPage > 0) (rowsPerVPage * sub).coerceAtLeast(1) else 0
    val maxSpanY = if (perVPageUnits > 0) perVPageUnits else (SettingsStore.MAX_ROWS * sub).coerceAtLeast(1)
    val sy = baseRect.spanY.coerceIn(1, maxSpanY)
    val rawC = baseRect.col.coerceIn(0, (totalCols * sub - sx).coerceAtLeast(0))
    val c = clampWidgetColToPage(rawC, sx, perPageUnits, pageCount)
    val rawR = baseRect.row.coerceAtLeast(0)
    val r = if (perVPageUnits > 0) clampWidgetColToPage(rawR, sy, perVPageUnits, vPageCount) else rawR
    return WidgetGrid(c, r, sx, sy)
}

/** ドロップ座標 (dropCol0, dropRow0) に最も近い空きセルを返す純粋関数 */
internal fun findNearestFreeCell(
    occupied: Set<Long>,
    totalCols: Int,
    rowsMin: Int,
    dropCol0: Int,
    dropRow0: Int
): Pair<Int, Int>? {
    if (totalCols <= 0) return null
    var bestC = -1
    var bestR = -1
    var bestD = Float.MAX_VALUE
    val maxScanR = maxOf(rowsMin * 2, dropRow0 + 4, 24)
    for (r in 0..maxScanR) {
        for (c in 0 until totalCols) {
            if (occupied.contains(cellKey(r, c))) continue
            val dc = (c - dropCol0).toFloat()
            val dr = (r - dropRow0).toFloat()
            val dist = dc * dc + dr * dr * 1.4f
            if (dist < bestD) { bestD = dist; bestC = c; bestR = r }
        }
    }
    return if (bestC >= 0) bestC to bestR else null
}

/** ページごとの帯域（rowsMin行単位）を優先して次の空きセルを探す純粋関数 */
internal fun findNextFreeCellInBands(
    occupied: Set<Long>,
    columns: Int,
    pageCount: Int,
    totalCols: Int,
    rowsMin: Int
): Pair<Int, Int>? {
    if (columns <= 0 || pageCount <= 0 || totalCols <= 0) return null
    val pageRows = rowsMin.coerceAtLeast(1)
    for (band in 0 until 100) {
        for (pg in 0 until pageCount) {
            for (r in band * pageRows until (band + 1) * pageRows) {
                for (c in pg * columns until (pg + 1) * columns) {
                    if (!occupied.contains(cellKey(r, c))) return c to r
                }
            }
        }
    }
    for (r in 0 until 500) {
        for (c in 0 until totalCols) {
            if (!occupied.contains(cellKey(r, c))) return c to r
        }
    }
    return null
}

/** 列数変更時にウィジェットとアイコンの座標をページ境界を保ってリマップし設定を更新する */
internal fun applyColumnsChange(
    ctx: Context,
    settings: LauncherSettingsState,
    widgetManager: WidgetHostManager,
    newCols: Int
): Boolean {
    val clamped = newCols.coerceIn(SettingsStore.MIN_COLUMNS, SettingsStore.MAX_COLUMNS)
    val oldCols = settings.columns
    if (clamped == oldCols) return false
    val snapItems = HomeOverviewBus.snapshot
        ?.takeIf { it.landscape == settings.landscape && it.columns == oldCols }
        ?.items.orEmpty()
    val blockedWidgetCells = widgetManager.remapForColumnChange(oldCols, clamped, settings.landscape)
    HomeLayoutStore.remapForColumnChange(
        ctx, oldCols, clamped, settings.landscape, snapItems, blockedWidgetCells
    )
    settings.updateColumns(clamped)
    return true
}
