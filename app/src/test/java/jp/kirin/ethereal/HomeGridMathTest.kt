package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGridMathTest {

    private fun sampleMetrics(step: Int = 2, pageCount: Int = 2): HomeGridMetrics = HomeGridMetrics(
        viewportWdp = 400f,
        cellWdp = 96f,
        cellHdp = 96f,
        columns = 4,
        pageCount = pageCount,
        totalCols = 4 * pageCount,
        sub = 4,
        step = step,
        density = 1.5f
    )

    @Test
    fun colXdp_respectsPerPage8dpMargin() {
        val m = sampleMetrics(pageCount = 2)
        // page 0 の先頭列は左余白 8dp
        assertEquals(8f, m.colXdp(0), 0.01f)
        // page 1 の先頭列は viewportWdp + 8dp = 408dp
        assertEquals(408f, m.colXdp(16), 0.01f)
        // page 1 の 2列目 (sub=+4) は 408 + 96 = 504dp
        assertEquals(504f, m.colXdp(20), 0.01f)
    }

    @Test
    fun xPxToColF_roundTripsAcrossPages() {
        val m = sampleMetrics(pageCount = 2)
        for (col in listOf(0, 2, 4, 12, 16, 18, 24, 28)) {
            val px = m.colXpx(col)
            assertEquals("col=$col", col.toFloat(), m.xPxToColF(px), 0.01f)
        }
    }

    @Test
    fun snapColForDrag_respectsStep() {
        val mHalf = sampleMetrics(step = 2, pageCount = 1)
        // 1/2 セル (= 48dp * 1.5 = 72px) 動かすと sub=+2 にスナップ
        assertEquals(2, mHalf.snapColForDrag(0, 48f * 1.5f))
        // 1/4 セル弱だと 0 に丸まる
        assertEquals(0, mHalf.snapColForDrag(0, 20f * 1.5f))

        val mQuarter = sampleMetrics(step = 1, pageCount = 1)
        // 1/4 セル (= 24dp * 1.5 = 36px) で sub=+1 にスナップ
        assertEquals(1, mQuarter.snapColForDrag(0, 24f * 1.5f))
    }

    @Test
    fun widgetsOverlap_and_rectHitsIcons() {
        assertTrue(widgetsOverlap(WidgetGrid(0, 0, 4, 4), WidgetGrid(2, 2, 4, 4)))
        assertFalse(widgetsOverlap(WidgetGrid(0, 0, 4, 4), WidgetGrid(4, 0, 4, 4)))
        assertFalse(widgetsOverlap(WidgetGrid(0, 0, 4, 4), WidgetGrid(0, 4, 4, 4)))

        // セル (col=1, row=2) にアイコンがある
        val icons = setOf(cellKey(2, 1))
        assertTrue(rectHitsIcons(WidgetGrid(4, 8, 4, 4), icons, sub = 4))
        assertFalse(rectHitsIcons(WidgetGrid(0, 8, 4, 4), icons, sub = 4))
        assertFalse(rectHitsIcons(WidgetGrid(4, 4, 4, 4), icons, sub = 4))
    }

    @Test
    fun findDisplaceSpot_avoidsIconsAndPageBoundary() {
        // 4列 x 2ページ (perPageUnits=16, totalColsUnits=32, sub=4)
        // selfCand が page0 右側 (col=8..16, row=0..4) を占有。
        // partnerRect (spanX=8, spanY=4) は元位置 (col=8, row=0) から最寄り空きマスへ退避。
        // col=12 (12..20) はページ境界を跨ぐため禁止。
        // さらに page0 左側 (col=0..8, row=0..4) にアイコンを置くと、そこも避けて別行か page1 に退避する。
        val selfCand = WidgetGrid(8, 0, 8, 4)
        val partner = WidgetGrid(8, 0, 8, 4)
        val iconCells = setOf(cellKey(0, 0), cellKey(0, 1)) // row=0, col=0..1 (sub 0..8)
        val spot = findDisplaceSpot(
            selfId = 1,
            selfCand = selfCand,
            partnerId = 2,
            partnerRect = partner,
            totalColsUnits = 32,
            rects = mapOf(2 to partner),
            sub = 4,
            perPageUnits = 16,
            iconCells = iconCells
        )
        assertNotNull(spot)
        val s = spot!!
        // selfCand と重ならない
        assertFalse(widgetsOverlap(s, selfCand))
        // アイコンと重ならない
        assertFalse(rectHitsIcons(s, iconCells, sub = 4))
        // ページ境界 (16) を跨がない
        assertEquals(s.col / 16, (s.col + s.spanX - 1) / 16)
    }

    @Test
    fun findFreeWidgetSpot_prefersCurrentPageAndNeverCrossesPageBoundary() {
        // 1) preferPage=1 が空いていれば page1 (col=16) に配置
        val first = findFreeWidgetSpot(
            sx = 8, sy = 4, preferPage = 1,
            columns = 4, pageCount = 2, totalCols = 8, rowsMin = 1, sub = 4,
            fitsFree = { true }
        )
        assertEquals(16, first.col)
        assertEquals(0, first.row)

        // 2) page1 が満杯なら page0 に退避
        val second = findFreeWidgetSpot(
            sx = 8, sy = 4, preferPage = 1,
            columns = 4, pageCount = 2, totalCols = 8, rowsMin = 1, sub = 4,
            fitsFree = { it.col < 16 }
        )
        assertEquals(0, second.col)
        assertEquals(0, second.row)

        // 3) 全ページ rowsMin 帯が満杯でフォールバックした場合でもページ境界 (16) を跨がない
        val fallback = findFreeWidgetSpot(
            sx = 8, sy = 4, preferPage = 0,
            columns = 4, pageCount = 2, totalCols = 8, rowsMin = 1, sub = 4,
            fitsFree = { cand -> cand.row >= 4 && cand.col >= 12 }
        )
        assertEquals(fallback.col / 16, (fallback.col + fallback.spanX - 1) / 16)
        assertEquals(16, fallback.col)
        assertEquals(4, fallback.row)
    }

    @Test
    fun findDisplaceSpot_and_findFreeWidgetSpot_respectVerticalPageBoundary() {
        // 4列 x 1横ページ, 縦2ページ (rowsPerVPage=5 -> perVPageUnits=20, sub=4)
        // row=16 (4行目) に高さ2セル(spanY=8)を置くと 16..24 で縦ページ境界(20)を跨ぐため禁止
        val selfCand = WidgetGrid(0, 12, 16, 8) // page0の下2行を占有
        val partner = WidgetGrid(0, 12, 16, 8)
        val spot = findDisplaceSpot(
            selfId = 1,
            selfCand = selfCand,
            partnerId = 2,
            partnerRect = partner,
            totalColsUnits = 16,
            rects = mapOf(2 to partner),
            sub = 4,
            perPageUnits = 16,
            perVPageUnits = 20,
            vPageCount = 2
        )
        assertNotNull(spot)
        val s = spot!!
        assertEquals(s.row / 20, (s.row + s.spanY - 1) / 20)
        assertTrue(s.row + s.spanY <= 40)

        // findFreeWidgetSpot でも row=16 (16..24) の境界跨ぎをスキップし、縦2ページ目先頭 row=20 へ配置される
        val free = findFreeWidgetSpot(
            sx = 16, sy = 8, preferPage = 0,
            columns = 4, pageCount = 1, totalCols = 4, rowsMin = 5, sub = 4,
            fitsFree = { cand -> cand.row >= 16 },
            perVPageUnits = 20, vPageCount = 2
        )
        assertEquals(20, free.row)
        assertEquals(free.row / 20, (free.row + free.spanY - 1) / 20)
    }

    @Test
    fun evaluateWidgetConflict_and_computeWidgetDragCandidate_and_fmtUnits() {
        val rects = mapOf(
            1 to WidgetGrid(0, 0, 4, 4),
            2 to WidgetGrid(4, 0, 4, 4)
        )
        val icons = setOf(cellKey(1, 0)) // row=1, col=0
        val hitWidget = evaluateWidgetConflict(WidgetGrid(4, 0, 4, 4), selfId = 1, rects = rects, iconCells = icons, sub = 4)
        assertTrue(hitWidget.hasConflict)
        assertEquals(2, hitWidget.partnerId)
        assertFalse(hitWidget.hitsIcon)

        val hitIcon = evaluateWidgetConflict(WidgetGrid(0, 4, 4, 4), selfId = 1, rects = rects, iconCells = icons, sub = 4)
        assertTrue(hitIcon.hasConflict)
        assertEquals(null, hitIcon.partnerId)
        assertTrue(hitIcon.hitsIcon)

        val m = sampleMetrics(step = 2, pageCount = 2)
        val moved = m.computeWidgetDragCandidate(WidgetGrid(0, 0, 4, 4), dxCanvas = 96f * 1.5f, dyCanvas = 48f * 1.5f, totalColsUnits = 32)
        assertEquals(4, moved.col)
        assertEquals(2, moved.row)

        assertEquals("1", fmtUnits(1.0f))
        assertEquals("1.5", fmtUnits(1.5f))
        assertEquals("1.25", fmtUnits(1.25f))
        assertEquals("2", fmtUnits(1.9999f))
    }

    @Test
    fun evaluateWidgetConflict_detectsPartnerAndIconSeparately() {
        val rects = mapOf(
            1 to WidgetGrid(0, 0, 8, 8),
            2 to WidgetGrid(8, 0, 8, 8)
        )
        val icons = setOf(cellKey(2, 0)) // cell (0, 2) => sub col 0..3, row 8..11
        val hitPartner = evaluateWidgetConflict(WidgetGrid(6, 0, 4, 4), selfId = 1, rects = rects, iconCells = icons, sub = 4)
        assertEquals(true, hitPartner.hasConflict)
        assertEquals(2, hitPartner.partnerId)
        assertEquals(false, hitPartner.hitsIcon)

        val hitIcon = evaluateWidgetConflict(WidgetGrid(0, 8, 4, 4), selfId = 1, rects = rects, iconCells = icons, sub = 4)
        assertEquals(true, hitIcon.hasConflict)
        assertEquals(null, hitIcon.partnerId)
        assertEquals(true, hitIcon.hitsIcon)
    }

    @Test
    fun clampResizeToNeighbors_snapsFlushToNeighborEdge() {
        // 左辺を伸ばす: 隣のウィジェット (col=1..5) の右端 5 まで詰める（2,4 で止まって 1 隙間を残さない）
        val start = WidgetGrid(8, 0, 4, 4)
        val neighbor = WidgetGrid(1, 0, 4, 8)
        val wanted = WidgetGrid(2, 0, 10, 4) // col=2 まで広げたかった
        val clamped = clampResizeToNeighbors(start, wanted, dirH = -1, dirV = 0, others = listOf(neighbor), maxColUnits = 40, maxRowsUnits = 80)
        assertEquals(WidgetGrid(5, 0, 7, 4), clamped)
        assertFalse(widgetsOverlap(clamped, neighbor))

        // 右辺を伸ばす: 隣 (col=9..13) の左端 9 まで詰める
        val startR = WidgetGrid(4, 0, 4, 4)
        val neighborR = WidgetGrid(9, 0, 4, 4)
        val CR = clampResizeToNeighbors(startR, WidgetGrid(4, 0, 8, 4), dirH = 1, dirV = 0, others = listOf(neighborR), maxColUnits = 40, maxRowsUnits = 80)
        assertEquals(WidgetGrid(4, 0, 5, 4), CR)
        assertFalse(widgetsOverlap(CR, neighborR))

        // 下辺を伸ばす: 下の隣 (row=11..) の上端 11 まで
        val startD = WidgetGrid(0, 0, 4, 8)
        val neighborD = WidgetGrid(0, 11, 4, 8)
        val CD = clampResizeToNeighbors(startD, WidgetGrid(0, 0, 4, 14), dirH = 0, dirV = 1, others = listOf(neighborD), maxColUnits = 40, maxRowsUnits = 80)
        assertEquals(WidgetGrid(0, 0, 4, 11), CD)
        assertFalse(widgetsOverlap(CD, neighborD))

        // 角 (右下): 横に詰めた結果その列ではもう重ならないので、縦は要求どおり伸ばせる（重なりは解消）
        val startC = WidgetGrid(4, 0, 4, 4)
        val neighborC = WidgetGrid(9, 7, 4, 4)
        val CC = clampResizeToNeighbors(startC, WidgetGrid(4, 0, 8, 10), dirH = 1, dirV = 1, others = listOf(neighborC), maxColUnits = 40, maxRowsUnits = 80)
        assertEquals(WidgetGrid(4, 0, 5, 10), CC)
        assertFalse(widgetsOverlap(CC, neighborC))

        // 真下の壁も併せて詰まるケース（横に跨る隣）: 両軸とも端で止まる
        val neighborB = WidgetGrid(0, 7, 8, 4) // col 0..8, row 7..11
        val CB = clampResizeToNeighbors(WidgetGrid(0, 0, 4, 4), WidgetGrid(0, 0, 8, 10), dirH = 1, dirV = 1, others = listOf(neighborB), maxColUnits = 40, maxRowsUnits = 80)
        assertEquals(WidgetGrid(0, 0, 8, 7), CB)
        assertFalse(widgetsOverlap(CB, neighborB))

        // 干渉する隣が無ければ wanted そのまま
        val free = clampResizeToNeighbors(start, WidgetGrid(4, 0, 8, 4), dirH = -1, dirV = 0, others = emptyList(), maxColUnits = 40, maxRowsUnits = 80)
        assertEquals(WidgetGrid(4, 0, 8, 4), free)
    }

    @Test
    fun metrics_guardsZeroCellSizeWithoutNaN() {
        val m = HomeGridMetrics(
            viewportWdp = 0f, cellWdp = 0f, cellHdp = 0f,
            columns = 4, pageCount = 1, totalCols = 4, sub = 4, step = 2, density = 2f
        )
        assertEquals(0, m.snapUnits(100f, 0f))
        assertEquals(0f, m.xPxToColF(50f), 0.001f)
        val cand = m.computeWidgetDragCandidate(WidgetGrid(0, 0, 4, 4), 100f, 100f, 16)
        assertEquals(WidgetGrid(0, 0, 4, 4), cand)
    }

    @Test
    fun cellColFromXpx_clampsNegativeAndCrossPageEdges() {
        val m = HomeGridMetrics(
            viewportWdp = 416f, cellWdp = 100f, cellHdp = 100f,
            columns = 4, pageCount = 2, totalCols = 8, sub = 4, step = 2, density = 1f
        )
        assertEquals(0, m.cellColFromXpx(-50f))
        assertEquals(0, m.cellColFromXpx(10f))
        assertEquals(3, m.cellColFromXpx(350f))
        // 2ページ目先頭 (viewportWdp=416 + 8dp余白 = 424)
        assertEquals(4, m.cellColFromXpx(430f))
        // ページ数超過は最終列 (totalCols - 1 = 7) にクランプ
        assertEquals(7, m.cellColFromXpx(9999f))
    }

    @Test
    fun clampWidgetColToPage_preventsCrossPageSplit() {
        // 4列(perPageUnits=16) x 2ページ、spanX=8
        // ページ内に収まる col=8 (8..16) はそのまま
        assertEquals(8, clampWidgetColToPage(col = 8, spanX = 8, perPageUnits = 16, pageCount = 2))
        // 境界跨ぎ col=10 (10..18) は page0 右端 col=8 に吸着（左まで2、右まで6）
        assertEquals(8, clampWidgetColToPage(col = 10, spanX = 8, perPageUnits = 16, pageCount = 2))
        // 境界跨ぎ col=14 (14..22) は page1 左端 col=16 に吸着（左まで6、右まで2）
        assertEquals(16, clampWidgetColToPage(col = 14, spanX = 8, perPageUnits = 16, pageCount = 2))
        // 最終ページ右端超えは最終ページ内に収める
        assertEquals(24, clampWidgetColToPage(col = 30, spanX = 8, perPageUnits = 16, pageCount = 2))
    }

    @Test
    fun computeSnapTargetPage_flickAndSlowDrag() {
        val pageWpx = 1000f
        val density = 1f
        val velThreshold = 420f * density
        // 左フリック（速度が閾値超）→ 現ページから次ページへ
        assertEquals(2, computeSnapTargetPage(1200f, pageWpx, pageCount = 3, scrollVelocityPxPerSec = velThreshold + 80f, density = density))
        // 右フリック（速度が負の閾値超）→ 前ページへ戻る
        assertEquals(1, computeSnapTargetPage(1200f, pageWpx, pageCount = 3, scrollVelocityPxPerSec = -(velThreshold + 80f), density = density))
        // 低速ドラッグ: ページ半分超えなら次ページ、未満なら現ページに留まる
        assertEquals(2, computeSnapTargetPage(1600f, pageWpx, pageCount = 3, scrollVelocityPxPerSec = 0f, density = density))
        assertEquals(1, computeSnapTargetPage(1400f, pageWpx, pageCount = 3, scrollVelocityPxPerSec = 0f, density = density))
        // クランプ: 範囲外（負・最終ページ超え）は 0 と pageCount-1 に丸まる
        assertEquals(2, computeSnapTargetPage(5000f, pageWpx, pageCount = 3, scrollVelocityPxPerSec = velThreshold + 80f, density = density))
        assertEquals(0, computeSnapTargetPage(-500f, pageWpx, pageCount = 3, scrollVelocityPxPerSec = -(velThreshold + 80f), density = density))
    }

    @Test
    fun homeCellHeightDp_isStableAcrossIconSizes() {
        // ラベル表示 ON/OFF に依存せず、各アイコンサイズに対して一定のセル高さを返す
        assertEquals(40f, homeCellHeightDp(22), 0.01f)
        assertEquals(50f, homeCellHeightDp(28), 0.01f)
        assertEquals(72f, homeCellHeightDp(36), 0.01f)
        assertEquals(80f, homeCellHeightDp(44), 0.01f)
        assertEquals(88f, homeCellHeightDp(52), 0.01f)
        assertEquals(98f, homeCellHeightDp(62), 0.01f)
        assertEquals(108f, homeCellHeightDp(72), 0.01f)
    }

    @Test
    fun edgePageTurn_ignoresDragStartedAtEdgeAndRequiresHold() {
        val edgePx = 54f
        val rootW = 1000f
        // 右端からドラッグ開始 → 未武装(armed=false)なので長時間いても勝手に飛ばない・新規ページ追加もされない
        var st = initialEdgePageTurnState(startFingerX = 980f, rootLeft = 0f, rootWidth = rootW, edgePx = edgePx)
        assertFalse(st.armed)
        val stayAtEdge = stepEdgePageTurn(st, fingerX = 990f, rootLeft = 0f, rootWidth = rootW, edgePx = edgePx, nowMs = 1000L, shownPage = 1, pageCount = 2, maxPages = 99)
        assertEquals(0, stayAtEdge.pageDelta)
        assertFalse(stayAtEdge.shouldAddPage)

        // 中央へ一度戻ると再武装
        st = stepEdgePageTurn(stayAtEdge.next, fingerX = 500f, rootLeft = 0f, rootWidth = rootW, edgePx = edgePx, nowMs = 1100L, shownPage = 1, pageCount = 2, maxPages = 99).next
        assertTrue(st.armed)

        // 右端に入った直後(0ms)や 300ms 経過ではまだ飛ばない
        val enter = stepEdgePageTurn(st, fingerX = 980f, rootLeft = 0f, rootWidth = rootW, edgePx = edgePx, nowMs = 1200L, shownPage = 0, pageCount = 2, maxPages = 99)
        assertEquals(0, enter.pageDelta)
        val tooSoon = stepEdgePageTurn(enter.next, fingerX = 980f, rootLeft = 0f, rootWidth = rootW, edgePx = edgePx, nowMs = 1500L, shownPage = 0, pageCount = 2, maxPages = 99)
        assertEquals(0, tooSoon.pageDelta)

        // 420ms 以上ホールドで1ページだけ送られ、直後に未武装に戻る
        val fire = stepEdgePageTurn(tooSoon.next, fingerX = 980f, rootLeft = 0f, rootWidth = rootW, edgePx = edgePx, nowMs = 1700L, shownPage = 0, pageCount = 2, maxPages = 99)
        assertEquals(1, fire.pageDelta)
        assertFalse(fire.next.armed)

        // そのまま端に居続けても連続暴発しない
        val noRepeat = stepEdgePageTurn(fire.next, fingerX = 980f, rootLeft = 0f, rootWidth = rootW, edgePx = edgePx, nowMs = 3000L, shownPage = 1, pageCount = 2, maxPages = 99)
        assertEquals(0, noRepeat.pageDelta)
        assertFalse(noRepeat.shouldAddPage)
    }

    @Test
    fun isPointOverTrash_checksCircleAroundBottomCenter() {
        val origin = androidx.compose.ui.geometry.Offset(0f, 100f)
        val size = androidx.compose.ui.unit.IntSize(1000, 1800)
        // 中心 = (500, 100 + 1800 - 52*1.5) = (500, 1822), 半径 = 96
        assertTrue(isPointOverTrash(500f, 1822f, origin, size, 1.5f))
        assertTrue(isPointOverTrash(560f, 1822f, origin, size, 1.5f))
        assertFalse(isPointOverTrash(200f, 1822f, origin, size, 1.5f))
        assertFalse(isPointOverTrash(500f, 500f, origin, size, 1.5f))
        assertFalse(isPointOverTrash(500f, 1822f, origin, androidx.compose.ui.unit.IntSize.Zero, 1.5f))
    }

    @Test
    fun computeVerticalPageLayout_fitsMultiPageWithoutOverflow() {
        // 1ページ時は従来の連続スクロール維持
        val single = computeVerticalPageLayout(vPageCount = 1, viewportHdp = 570f, baseCellHdp = 88f, rowsMin = 6, totalRows = 8)
        assertEquals(88f, single.cellHdp, 0.01f)
        assertEquals(88f * 8 + 8f, single.canvasHeightDp, 0.01f)

        // 2ページ以上時は viewportHdp を rowsPerPage で均等割りし、総高さは厳密に viewportHdp * vPageCount
        val multi = computeVerticalPageLayout(vPageCount = 3, viewportHdp = 570f, baseCellHdp = 88f, rowsMin = 6, totalRows = 25)
        assertEquals(6, multi.rowsPerPage)
        assertEquals(570f / 6f, multi.cellHdp, 0.01f)
        assertEquals(570f * 3f, multi.canvasHeightDp, 0.01f)
        assertEquals(570f, multi.cellHdp * multi.rowsPerPage, 0.01f)

        // rowsMin が大きい場合でも1縦ページ内に収める
        val dense = computeVerticalPageLayout(vPageCount = 2, viewportHdp = 570f, baseCellHdp = 88f, rowsMin = 8, totalRows = 16)
        assertEquals(8, dense.rowsPerPage)
        assertEquals(570f / 8f, dense.cellHdp, 0.01f)
        assertEquals(1140f, dense.canvasHeightDp, 0.01f)

        // ウィジェット縦ドラッグも縦ページ境界跨ぎ・最終ページ下はみ出しを防止
        val vm = HomeGridMetrics(
            viewportWdp = 400f, cellWdp = 96f, cellHdp = 95f,
            columns = 4, pageCount = 1, totalCols = 4, sub = 4, step = 2, density = 1.5f,
            vPageCount = 2, rowsPerVPage = 6
        )
        // 1縦ページ=24sub、2縦ページ=48sub。spanY=8 を下へ大きく動かしても 40(48-8) を超えない
        val clampedBottom = vm.computeWidgetDragCandidate(WidgetGrid(0, 0, 4, 8), 0f, 10000f, 16)
        assertEquals(40, clampedBottom.row)
        // 境界(24)を跨ぐ row=20..28 はページ端へ吸着し境界を跨がない
        val across = vm.computeWidgetDragCandidate(WidgetGrid(0, 0, 4, 8), 0f, 20f * vm.unitHpx, 16)
        assertEquals(across.row / 24, (across.row + across.spanY - 1) / 24)
    }

    @Test
    fun clampResizeToNeighbors_respectsPageAndVerticalPageBounds() {
        val start = WidgetGrid(col = 0, row = 0, spanX = 4, spanY = 4)
        val neighborRight = WidgetGrid(col = 8, row = 0, spanX = 4, spanY = 4)
        val wantedRight = WidgetGrid(col = 0, row = 0, spanX = 12, spanY = 4)
        val clampedH = clampResizeToNeighbors(start, wantedRight, dirH = 1, dirV = 0, others = listOf(neighborRight), maxColUnits = 16, maxRowsUnits = 24)
        assertEquals(WidgetGrid(col = 0, row = 0, spanX = 8, spanY = 4), clampedH)

        val neighborBelow = WidgetGrid(col = 0, row = 12, spanX = 4, spanY = 4)
        val wantedDown = WidgetGrid(col = 0, row = 0, spanX = 4, spanY = 20)
        val clampedV = clampResizeToNeighbors(start, wantedDown, dirH = 0, dirV = 1, others = listOf(neighborBelow), maxColUnits = 16, maxRowsUnits = 24)
        assertEquals(WidgetGrid(col = 0, row = 0, spanX = 4, spanY = 12), clampedV)
    }

    @Test
    fun isPointOverTrash_andEdgePageTurn_guardInvalidBounds() {
        val origin = androidx.compose.ui.geometry.Offset.Zero
        assertFalse(isPointOverTrash(50f, 50f, origin, androidx.compose.ui.unit.IntSize(0, 1000), 2f))
        assertFalse(isPointOverTrash(50f, 50f, origin, androidx.compose.ui.unit.IntSize(1000, 0), 2f))
        assertTrue(isPointOverTrash(500f, 900f, origin, androidx.compose.ui.unit.IntSize(1000, 1000), 2f))
        assertFalse(isPointOverTrash(500f, 100f, origin, androidx.compose.ui.unit.IntSize(1000, 1000), 2f))

        val st = initialEdgePageTurnState(500f, 0f, 1000f, edgePx = 0f)
        assertFalse(st.armed)
        val step = stepEdgePageTurn(st.copy(armed = true), 999f, 0f, 1000f, edgePx = 0f, nowMs = 1000L, shownPage = 0, pageCount = 2, maxPages = 5)
        assertEquals(0, step.pageDelta)
    }
}
