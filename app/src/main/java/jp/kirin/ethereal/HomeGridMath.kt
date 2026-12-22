package jp.kirin.ethereal

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import kotlin.math.ceil
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * ホームグリッド 1 セルの高さ(dp)。
 * アイコンラベル表示の ON/OFF でグリッドサイズやウィジェット高さが変化しないよう、
 * 常にラベル表示時と同じ高さを返す。
 */
internal fun homeCellHeightDp(iconDp: Int): Float {
    val extraH = when {
        iconDp <= 22 -> 18
        iconDp <= 28 -> 22
        else -> 36
    }
    return (iconDp + extraH).toFloat()
}

internal data class VerticalPageLayout(val rowsPerPage: Int, val cellHdp: Float, val canvasHeightDp: Float)

/** 縦ページ2枚以上時は1縦ページ=viewportHdpをrowsPerPage行で均等割りし、境界はみ出しを防ぐ */
internal fun computeVerticalPageLayout(
    vPageCount: Int,
    viewportHdp: Float,
    baseCellHdp: Float,
    rowsMin: Int,
    totalRows: Int
): VerticalPageLayout {
    val vp = viewportHdp.coerceAtLeast(1f)
    val base = baseCellHdp.coerceAtLeast(1f)
    if (vPageCount <= 1) {
        return VerticalPageLayout(rowsMin.coerceAtLeast(1), base, maxOf(base * totalRows.coerceAtLeast(1) + 8f, vp))
    }
    val rowsPerPage = maxOf(rowsMin.coerceAtLeast(1), floor(vp / base).toInt().coerceAtLeast(1))
    return VerticalPageLayout(rowsPerPage, (vp / rowsPerPage).coerceAtLeast(1f), vp * vPageCount)
}

internal data class HomeGridMetrics(
    val viewportWdp: Float,
    val cellWdp: Float,
    val cellHdp: Float,
    val columns: Int,
    val pageCount: Int,
    val totalCols: Int,
    val sub: Int,
    val step: Int,
    val density: Float,
    val vPageCount: Int = 1,
    val rowsPerVPage: Int = 0
) {
    val cellWpx: Float get() = cellWdp * density
    val cellHpx: Float get() = cellHdp * density
    val unitWdp: Float get() = cellWdp / sub
    val unitHdp: Float get() = cellHdp / sub
    val unitWpx: Float get() = cellWpx / sub
    val unitHpx: Float get() = cellHpx / sub
    val perPageUnits: Int get() = columns * sub
    val perVPageUnits: Int get() = rowsPerVPage * sub
    val pageWpx: Float get() = viewportWdp * density

    fun snapUnits(px: Float, unitPx: Float): Int =
        if (unitPx <= 0f || step <= 0) 0 else (px / unitPx / step).roundToInt() * step

    // 列 → x(dp)。ページごとに左右8dpの余白を挟む
    fun colXdp(col: Int): Float {
        val pg = col / perPageUnits
        return pg * viewportWdp + 8f + (col - pg * perPageUnits) * unitWdp
    }

    fun colXpx(col: Int): Float = colXdp(col) * density
    fun cellColXdp(col: Int): Float = colXdp(col * sub)
    fun cellColXpx(col: Int): Float = colXpx(col * sub)

    // コンテンツx(px) → 連続サブカラム。ページの余白/ギャップは近いページ端へ寄せる
    fun xPxToColF(xPx: Float): Float {
        if (unitWpx <= 0f) return 0f
        if (pageWpx <= 0f) return ((xPx - 8f * density) / unitWpx).coerceIn(0f, (totalCols * sub).toFloat())
        val pg = floor(xPx / pageWpx).toInt()
        val raw = when {
            pg < 0 -> (xPx - 8f * density) / unitWpx
            pg >= pageCount -> (pageCount - 1) * perPageUnits +
                ((xPx - (pageCount - 1) * pageWpx - 8f * density) / unitWpx)
            else -> pg * perPageUnits + ((xPx - pg * pageWpx - 8f * density) / unitWpx)
        }
        return raw.coerceIn(0f, (totalCols * sub).toFloat())
    }

    fun cellColFromXpx(xPx: Float): Int =
        floor(xPxToColF(xPx) / sub).toInt().coerceIn(0, (totalCols - 1).coerceAtLeast(0))

    // ドラッグ移動量からスナップ後のサブカラムを求める（ページ間余白ギャップも跨ぐ）
    fun snapColForDrag(startCol: Int, dxPx: Float): Int =
        (xPxToColF(colXpx(startCol) + dxPx) / step).roundToInt() * step

    // ウィジェットドラッグ共通: キャンバス移動量からスナップ候補矩形を計算する（横・縦ページ境界跨ぎを防止）
    fun computeWidgetDragCandidate(start: WidgetGrid, dxCanvas: Float, dyCanvas: Float, totalColsUnits: Int): WidgetGrid {
        val rawCol = snapColForDrag(start.col, dxCanvas)
            .coerceIn(0, (totalColsUnits - start.spanX).coerceAtLeast(0))
        val nc = clampWidgetColToPage(rawCol, start.spanX, perPageUnits, pageCount)
        val rawRow = (start.row + snapUnits(dyCanvas, unitHpx)).coerceAtLeast(0)
        val nr = if (vPageCount > 1 && perVPageUnits > 0) {
            clampWidgetColToPage(rawRow, start.spanY, perVPageUnits, vPageCount)
        } else rawRow
        return start.copy(col = nc, row = nr)
    }
}

/**
 * ウィジェットの左端 col がページ境界を跨ぐ場合、最寄りのページ端へ吸着させる純粋関数。
 * 1ページ幅を超える spanX は呼び出し前に perPageUnits 以下へ丸められている前提。
 */
internal fun clampWidgetColToPage(col: Int, spanX: Int, perPageUnits: Int, pageCount: Int): Int {
    if (perPageUnits <= 0 || pageCount <= 1) return col.coerceAtLeast(0)
    val clampedSpan = spanX.coerceIn(1, perPageUnits)
    val maxTotal = perPageUnits * pageCount
    val c = col.coerceIn(0, (maxTotal - clampedSpan).coerceAtLeast(0))
    val pg = (c / perPageUnits).coerceIn(0, pageCount - 1)
    val pageStart = pg * perPageUnits
    val pageEnd = pageStart + perPageUnits
    if (c + clampedSpan <= pageEnd) return c
    // 境界を跨いだ場合、はみ出し量と次ページ先頭までの距離を比べて近い側へ寄せる
    val snapLeft = (pageEnd - clampedSpan).coerceAtLeast(pageStart)
    val nextPageStart = (pg + 1) * perPageUnits
    return if (pg + 1 < pageCount && (nextPageStart - c) < (c - snapLeft)) nextPageStart else snapLeft
}

/** 2つのウィジェット矩形が重なるか（サブグリッド単位） */
internal fun widgetsOverlap(a: WidgetGrid, b: WidgetGrid): Boolean =
    a.col < b.col + b.spanX && a.col + a.spanX > b.col &&
        a.row < b.row + b.spanY && a.row + a.spanY > b.row

/** 衝突相手となる最初のウィジェットIDを返す（重なり無しなら null） */
internal fun findConflictPartner(cand: WidgetGrid, selfId: Int, rects: Map<Int, WidgetGrid>): Int? =
    rects.entries.firstOrNull { (oid, o) -> oid != selfId && widgetsOverlap(cand, o) }?.key

/**
 * リサイズ候補 [wanted] が他のウィジェットと重なる場合、ハンドル方向 [dirH]/[dirV] の辺を
 * 隣接ウィジェットの端まで 1 サブユニット単位で詰める（半セル刻みのままだと 1/4 セル分の
 * 隙間が残るため）。重なりが解消できない場合は wanted をそのまま返す（呼び出し側が衝突判定）。
 */
internal fun clampResizeToNeighbors(
    start: WidgetGrid,
    wanted: WidgetGrid,
    dirH: Int,
    dirV: Int,
    others: List<WidgetGrid>,
    maxColUnits: Int,
    maxRowsUnits: Int
): WidgetGrid {
    var c = wanted.col
    var r = wanted.row
    var sx = wanted.spanX
    var sy = wanted.spanY
    // 水平: 縦方向に重なる相手だけが左右の壁になる
    val overlapV = others.filter { it.row < r + sy && it.row + it.spanY > r }
    if (dirH > 0) {
        val right0 = start.col + start.spanX
        var maxRight = maxColUnits
        for (o in overlapV) if (o.col >= right0) maxRight = minOf(maxRight, o.col)
        sx = (minOf(c + sx, maxRight) - c).coerceAtLeast(1)
    } else if (dirH < 0) {
        val rightEdge = start.col + start.spanX
        var minLeft = 0
        for (o in overlapV) if (o.col + o.spanX <= start.col) minLeft = maxOf(minLeft, o.col + o.spanX)
        c = maxOf(c, minLeft).coerceAtMost(rightEdge - 1)
        sx = rightEdge - c
    }
    // 垂直: 横方向に重なる相手だけが上下の壁になる
    val overlapH = others.filter { it.col < c + sx && it.col + it.spanX > c }
    if (dirV > 0) {
        val bottom0 = start.row + start.spanY
        var maxBottom = maxRowsUnits
        for (o in overlapH) if (o.row >= bottom0) maxBottom = minOf(maxBottom, o.row)
        sy = (minOf(r + sy, maxBottom) - r).coerceAtLeast(1)
    } else if (dirV < 0) {
        val bottomEdge = start.row + start.spanY
        var minTop = 0
        for (o in overlapH) if (o.row + o.spanY <= start.row) minTop = maxOf(minTop, o.row + o.spanY)
        r = maxOf(r, minTop).coerceAtMost(bottomEdge - 1)
        sy = bottomEdge - r
    }
    return WidgetGrid(c, r, sx, sy)
}

/** ウィジェット矩形がアイコン/フォルダのセルと重なるか */
internal fun rectHitsIcons(g: WidgetGrid, iconCells: Set<Long>, sub: Int): Boolean {
    val c0 = g.col / sub
    val c1 = (g.col + g.spanX - 1) / sub
    val r0 = g.row / sub
    val r1 = (g.row + g.spanY - 1) / sub
    for (rr in r0..r1) {
        for (cc in c0..c1) {
            if (iconCells.contains(cellKey(rr, cc))) return true
        }
    }
    return false
}

internal data class WidgetConflict(
    val hasConflict: Boolean,
    val partnerId: Int?,
    val hitsIcon: Boolean
)

/** ウィジェットドラッグ3系統共通の衝突評価 */
internal fun evaluateWidgetConflict(
    cand: WidgetGrid,
    selfId: Int,
    rects: Map<Int, WidgetGrid>,
    iconCells: Set<Long>,
    sub: Int
): WidgetConflict {
    val partner = findConflictPartner(cand, selfId, rects)
    val hitIcon = rectHitsIcons(cand, iconCells, sub)
    return WidgetConflict(hasConflict = partner != null || hitIcon, partnerId = partner, hitsIcon = hitIcon)
}

/** 離指時に重なった相手ウィジェットを退避させる最寄り空きマスを探索する */
internal fun findDisplaceSpot(
    selfId: Int,
    selfCand: WidgetGrid,
    partnerId: Int,
    partnerRect: WidgetGrid,
    totalColsUnits: Int,
    rects: Map<Int, WidgetGrid>,
    sub: Int,
    perPageUnits: Int = totalColsUnits,
    iconCells: Set<Long> = emptySet(), perVPageUnits: Int = 0, vPageCount: Int = 1
): WidgetGrid? {
    var best: WidgetGrid? = null; var bestD = Int.MAX_VALUE
    val checkPage = perPageUnits in 1 until totalColsUnits; val checkVPage = vPageCount > 1 && perVPageUnits > 0
    val maxRowUnits = if (checkVPage) (perVPageUnits * vPageCount - partnerRect.spanY).coerceAtLeast(0) else maxOf(24 * sub, partnerRect.row + 8 * sub)
    for (rr in 0..maxRowUnits step sub) {
        if (checkVPage && rr / perVPageUnits != (rr + partnerRect.spanY - 1) / perVPageUnits) continue
        for (cc in 0..(totalColsUnits - partnerRect.spanX) step sub) {
            if (checkPage && cc / perPageUnits != (cc + partnerRect.spanX - 1) / perPageUnits) continue
            val nr = WidgetGrid(cc, rr, partnerRect.spanX, partnerRect.spanY)
            if (widgetsOverlap(nr, selfCand)) continue
            if (iconCells.isNotEmpty() && rectHitsIcons(nr, iconCells, sub)) continue
            val bad = rects.any { (oid, oo) -> oid != selfId && oid != partnerId && widgetsOverlap(nr, oo) }
            if (bad) continue
            val d = abs(rr - partnerRect.row) + abs(cc - partnerRect.col)
            if (d < bestD) { bestD = d; best = nr }
        }
    }
    return best
}

/** ウィジェット自動配置の空きマス探索（複数ページ時は現在→次→前ページの1ページ高を優先） */
internal fun findFreeWidgetSpot(
    sx: Int,
    sy: Int,
    preferPage: Int,
    columns: Int,
    pageCount: Int,
    totalCols: Int,
    rowsMin: Int,
    sub: Int,
    fitsFree: (WidgetGrid) -> Boolean, perVPageUnits: Int = 0, vPageCount: Int = 1
): WidgetGrid {
    val perPage = columns * sub
    val checkVPage = vPageCount > 1 && perVPageUnits > 0
    val w = sx.coerceIn(1, perPage); val h = if (checkVPage) sy.coerceIn(1, perVPageUnits) else sy
    if (pageCount > 1) {
        val pageMaxRow = if (checkVPage) perVPageUnits else rowsMin.coerceAtLeast(1) * sub
        val order = if (preferPage in 0 until pageCount) {
            listOf(preferPage) + ((preferPage + 1) until pageCount) + (0 until preferPage)
        } else (0 until pageCount).toList()
        if (h <= pageMaxRow) {
            for (pg in order) {
                val c0 = pg * perPage
                var row = 0
                while (row + h <= pageMaxRow) {
                    for (col in c0..(c0 + perPage - w) step sub) {
                        val cand = WidgetGrid(col, row, w, h)
                        if (fitsFree(cand)) return cand
                    }
                    row += sub
                }
            }
        }
    }
    val maxRow = if (checkVPage) perVPageUnits * vPageCount else 500 * sub; var row = 0
    while (row + h <= maxRow) {
        if (checkVPage && row / perVPageUnits != (row + h - 1) / perVPageUnits) { row += sub; continue }
        for (col in 0..(totalCols * sub - w) step sub) {
            if (pageCount > 1 && col / perPage != (col + w - 1) / perPage) continue
            val cand = WidgetGrid(col, row, w, h)
            if (fitsFree(cand)) return cand
        }
        row += sub
    }
    return WidgetGrid(0, if (checkVPage) 0 else row, w, h)
}

/**
 * ウィジェットドラッグ3系統共通の画面端オートスクロール（縦＋横ページ）。
 * onRightEdgeAtEnd は最終ページの右端に到達したときの自動ページ追加フック。
 */
internal fun autoScrollOnEdge(
    vx: Float?,
    vy: Float,
    pageWpx: Float,
    viewportHpx: Float,
    density: Float,
    pageCount: Int,
    scrollState: ScrollState,
    hScroll: ScrollState,
    onRightEdgeAtEnd: (() -> Unit)? = null
) {
    val edgePx = 72f * density
    if (viewportHpx > 0f) {
        if (vy < edgePx) scrollState.dispatchRawDelta(-max(8f, (edgePx - vy) * 0.3f))
        else if (vy > viewportHpx - edgePx) scrollState.dispatchRawDelta(max(8f, (vy - (viewportHpx - edgePx)) * 0.3f))
    }
    if (vx != null && pageWpx > 0f) {
        if (pageCount > 1 && vx < edgePx) {
            hScroll.dispatchRawDelta(-max(8f, (edgePx - vx) * 0.3f))
        } else if (vx > pageWpx - edgePx) {
            if (onRightEdgeAtEnd != null && abs(hScroll.value - hScroll.maxValue) <= 2f) onRightEdgeAtEnd()
            if (pageCount > 1) hScroll.dispatchRawDelta(max(8f, (vx - (pageWpx - edgePx)) * 0.3f))
        }
    }
}

/** 横スクロール位置と速度（次ページ方向が正）からスナップ先ページ番号を計算する */
internal fun computeSnapTargetPage(
    curPx: Float,
    pageWpx: Float,
    pageCount: Int,
    scrollVelocityPxPerSec: Float,
    density: Float
): Int {
    if (pageCount <= 1 || pageWpx <= 0f) return 0
    val velThreshold = 420f * density
    return when {
        scrollVelocityPxPerSec > velThreshold -> (floor(curPx / pageWpx).toInt() + 1).coerceIn(0, pageCount - 1)
        scrollVelocityPxPerSec < -velThreshold -> (ceil(curPx / pageWpx).toInt() - 1).coerceIn(0, pageCount - 1)
        else -> (curPx / pageWpx).roundToInt().coerceIn(0, pageCount - 1)
    }
}

/**
 * HorizontalPager 同等のネイティブ fling 慣性・1ページ送り・スプリング吸着を提供する FlingBehavior。
 * 連続キャンバス構造（ページ跨ぎアイコン/ウィジェットドラッグ）を壊さずにページャー手触りを実現する。
 */
internal class PageSnapFlingBehavior(
    private val hScroll: ScrollState,
    private val pageWpx: Float,
    private val pageCount: Int,
    private val density: Float
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (pageCount <= 1 || pageWpx <= 0f) return 0f
        val cur = hScroll.value.toFloat()
        val targetPage = computeSnapTargetPage(cur, pageWpx, pageCount, initialVelocity, density)
        val targetPx = (targetPage * pageWpx).coerceIn(0f, hScroll.maxValue.toFloat())
        var prev = cur
        animate(
            initialValue = cur,
            targetValue = targetPx,
            initialVelocity = initialVelocity,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) { value, _ ->
            val delta = value - prev
            val consumed = scrollBy(delta)
            prev += consumed
        }
        return 0f
    }
}

/** サブ単位をセル単位の表示文字列へ（1.0→"1", 1.5→"1.5", 1.25→"1.25"） */
internal fun fmtUnits(v: Float): String {
    val r = kotlin.math.round(v * 100f) / 100f
    return if (r == kotlin.math.floor(r)) r.toInt().toString() else r.toString()
}

/** 移動/リサイズのUndo情報（対象ウィジェットと元の配置） */
internal data class GridUndo(val items: List<Pair<Int, WidgetGrid>>, val label: String)

internal const val EDGE_PAGE_TURN_ZONE_DP = 36f
internal const val EDGE_PAGE_TURN_HOLD_MS = 420L

/** 画面端ドラッグによるページ送り状態（開始時端ガード＋ホールド時間を管理） */
internal data class EdgePageTurnState(
    val armed: Boolean,
    val holdDir: Int = 0,
    val holdStartMs: Long = 0L,
    val addedPage: Boolean = false
)

internal data class EdgePageTurnStep(
    val next: EdgePageTurnState,
    val pageDelta: Int = 0,
    val shouldAddPage: Boolean = false
)

/** ドラッグ開始位置がすでに端ゾーン内なら未武装(armed=false)で開始し、即座の誤ページ送りを防ぐ */
internal fun initialEdgePageTurnState(
    startFingerX: Float,
    rootLeft: Float,
    rootWidth: Float,
    edgePx: Float
): EdgePageTurnState {
    if (edgePx <= 0f || rootWidth <= edgePx * 2f) return EdgePageTurnState(armed = false)
    val inCenter = startFingerX > rootLeft + edgePx && startFingerX < rootLeft + rootWidth - edgePx
    return EdgePageTurnState(armed = inCenter)
}

/** ドラッグ中の指X座標と時刻から、ページ送りの発火と次状態を計算する純粋関数 */
internal fun stepEdgePageTurn(
    state: EdgePageTurnState,
    fingerX: Float,
    rootLeft: Float,
    rootWidth: Float,
    edgePx: Float,
    nowMs: Long,
    shownPage: Int,
    pageCount: Int,
    maxPages: Int,
    holdMs: Long = EDGE_PAGE_TURN_HOLD_MS
): EdgePageTurnStep {
    if (edgePx <= 0f || rootWidth <= edgePx * 2f) return EdgePageTurnStep(state)
    val leftX = rootLeft + edgePx
    val rightX = rootLeft + rootWidth - edgePx
    val dir = when {
        fingerX > rightX -> 1
        fingerX < leftX -> -1
        else -> 0
    }
    if (dir == 0) {
        return EdgePageTurnStep(state.copy(armed = true, holdDir = 0, holdStartMs = 0L))
    }
    if (!state.armed) {
        return EdgePageTurnStep(state.copy(holdDir = 0, holdStartMs = 0L))
    }
    if (state.holdDir != dir) {
        return EdgePageTurnStep(state.copy(holdDir = dir, holdStartMs = nowMs))
    }
    if (nowMs - state.holdStartMs < holdMs) {
        return EdgePageTurnStep(state)
    }
    if (dir > 0 && shownPage < pageCount - 1) {
        return EdgePageTurnStep(
            next = state.copy(armed = false, holdDir = 0, holdStartMs = 0L),
            pageDelta = 1
        )
    }
    if (dir > 0 && shownPage >= pageCount - 1 && !state.addedPage && pageCount < maxPages) {
        return EdgePageTurnStep(
            next = state.copy(armed = false, holdDir = 0, holdStartMs = 0L, addedPage = true),
            pageDelta = 1,
            shouldAddPage = true
        )
    }
    if (dir < 0 && shownPage > 0) {
        return EdgePageTurnStep(
            next = state.copy(armed = false, holdDir = 0, holdStartMs = 0L),
            pageDelta = -1
        )
    }
    return EdgePageTurnStep(state)
}

/** ドラッグ中の指座標が下部ゴミ箱ターゲット（中央下・半径64dp）内かどうか判定する */
internal fun isPointOverTrash(
    x: Float,
    y: Float,
    rootOrigin: androidx.compose.ui.geometry.Offset,
    rootSize: androidx.compose.ui.unit.IntSize,
    density: Float
): Boolean {
    if (rootSize.width <= 0 || rootSize.height <= 0) return false
    val cx = rootOrigin.x + rootSize.width / 2f
    val cy = rootOrigin.y + rootSize.height - 52f * density
    val r = 64f * density
    val dx = x - cx
    val dy = y - cy
    return dx * dx + dy * dy <= r * r
}
