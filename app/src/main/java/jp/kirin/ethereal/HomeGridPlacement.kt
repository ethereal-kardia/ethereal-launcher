package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import kotlin.math.ceil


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
                occupied.add(rr * 1000L + cc)
            }
        }
    }

    fun findFree(sx: Int, sy: Int, preferPage: Int = -1): WidgetGrid =
        findFreeWidgetSpot(sx, sy, preferPage, columns, pageCount, totalCols, rowsMin, sub, ::fitsFree)

    widgetViews.forEach { hv ->
        val id = hv.appWidgetId
        if (id == pendingNewWidget || id == pendingLocal) return@forEach
        val minDp = widgetManager.infoMinSizeDp(id)
        val defSX = ceil(minDp.first / cellWdp).toInt().coerceIn(1, columns) * sub
        val defSY = ceil(minDp.second / cellHdp).toInt().coerceIn(1, 8) * sub
        val dragged = dragRects[id]
        val baseRect = dragged ?: widgetManager.gridRect(id, landscape)
        val rect: WidgetGrid = if (baseRect != null) {
            val sx = baseRect.spanX.coerceIn(1, totalCols * sub)
            val sy = baseRect.spanY.coerceIn(1, 16 * sub)
            val c = baseRect.col.coerceIn(0, (totalCols * sub - sx).coerceAtLeast(0))
            val fixed = WidgetGrid(c, baseRect.row.coerceAtLeast(0), sx, sy)
            if (dragged != null || fitsFree(fixed)) fixed else findFree(defSX, defSY, currentPage)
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
            is GridItem.FolderItem -> "folder:" + item.folder.id
        }
        val saved = dragPositions[itemKey] ?: HomeLayoutStore.position(ctx, itemKey, landscape)
        var pr = 0
        var pc = 0
        var found = false
        if (saved != null) {
            val c = saved.first
            val r = saved.second
            if (c in 0 until totalCols && r >= 0 && !occupied.contains(r * 1000L + c)) {
                pc = c
                pr = r
                found = true
            }
        }
        if (!found && homeDrop != null && itemKey == homeDrop.itemKey) {
            var bestC = -1
            var bestR = -1
            var bestD = Float.MAX_VALUE
            val maxScanR = maxOf(rowsMin * 2, 24)
            for (r in 0..maxScanR) {
                for (c in 0 until totalCols) {
                    if (occupied.contains(r * 1000L + c)) continue
                    val dc = (c - dropCol0).toFloat()
                    val dr = (r - dropRow0).toFloat()
                    val dist = dc * dc + dr * dr * 1.4f
                    if (dist < bestD) { bestD = dist; bestC = c; bestR = r }
                }
            }
            if (bestC >= 0) {
                pc = bestC; pr = bestR; found = true
                dropMemo[0] = bestC; dropMemo[1] = bestR
            }
        }
        if (!found) {
            val pageRows = rowsMin.coerceAtLeast(1)
            var band = 0
            while (!found && band < 100) {
                for (pg in 0 until pageCount) {
                    for (r in band * pageRows until (band + 1) * pageRows) {
                        for (c in pg * columns until (pg + 1) * columns) {
                            if (!occupied.contains(r * 1000L + c)) {
                                pc = c; pr = r; found = true; break
                            }
                        }
                        if (found) break
                    }
                    if (found) break
                }
                band++
            }
            if (!found) {
                var r = 0
                while (!found && r < 500) {
                    for (c in 0 until totalCols) {
                        if (!occupied.contains(r * 1000L + c)) {
                            pc = c; pr = r; found = true; break
                        }
                    }
                    r++
                }
            }
        }
        occupied.add(pr * 1000L + pc)
        placements.add(Triple(item, itemKey, intArrayOf(pc, pr)))
        if (pr > maxRow) maxRow = pr
    }
    effective.forEach { (_, r) ->
        val bottomCell = (r.row + r.spanY - 1) / sub
        if (bottomCell > maxRow) maxRow = bottomCell
    }
    return HomeGridLayoutResult(effective, placements, maxRow)
}
