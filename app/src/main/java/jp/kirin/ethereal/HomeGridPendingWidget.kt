package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt



/**
 * 追加直後の未配置ウィジェット（浮遊表示＋長押しドラッグで配置先決定＋ゴミ箱ドロップ）。
 */
@Composable
internal fun HomeGridPendingWidgetLayer(
    widgetViews: List<AppWidgetHostView>,
    widgetManager: WidgetHostManager,
    metrics: HomeGridMetrics,
    landscape: Boolean,
    widgetPadding: Int,
    subgridStep: Int,
    pendingNewWidget: Int?,
    viewportHpx: Float,
    getRootOrigin: () -> Offset,
    scrollState: ScrollState,
    hScroll: ScrollState,
    pageCountState: androidx.compose.runtime.State<Int>,
    wState: HomeGridWidgetState,
    overTrash: (Float, Float) -> Boolean,
    onNewWidgetPlaced: () -> Unit,
    onWidgetsChanged: () -> Unit
) {
    val sub = metrics.sub
    val density = metrics.density
    val pageWpx = metrics.pageWpx
    val unitWdp = metrics.unitWdp
    val unitHdp = metrics.unitHdp
    val unitWpx = metrics.unitWpx
    val unitHpx = metrics.unitHpx
    fun colXdp(col: Int): Float = metrics.colXdp(col)

    var editingWidget by wState.editingWidgetState
    var pendingLocal by wState.pendingLocalState
    var dragOverTrash by wState.dragOverTrashState
    var widgetTouchActive by wState.widgetTouchActiveState
    var pendingRect by wState.pendingRectState
    var pendingFree by wState.pendingFreeState
    var pendingDrag by wState.pendingDragState
    var pendingConflict by wState.pendingConflictState
    var pendingCand by wState.pendingCandState
    var pendingCoords by wState.pendingCoordsState
    val dragRects = wState.dragRects
    val shieldStartRects = wState.shieldStartRects
    val latestRects = wState.latestRects
    val latestColumns = wState.latestColumns
    val iconCells = wState.iconCells
    val metricsState = androidx.compose.runtime.rememberUpdatedState(metrics)
    val viewportHpxState = androidx.compose.runtime.rememberUpdatedState(viewportHpx)

    // 追加直後の未配置ウィジェット: 浮かせて「長押し→ドラッグ」で置き場所を決めてもらう。
    // 置くまではグリッドを占有しないので、他のアイコンやウィジェットは動かない。
    val pendId = pendingNewWidget ?: pendingLocal
    val pend = pendingRect
    if (pendId != null && pend != null) {
        val hv = widgetViews.firstOrNull { it.appWidgetId == pendId }
        if (hv != null) {
            key("pending-$pendId") {
                val haptic = LocalHapticFeedback.current
                val pConflict = pendingConflict != null
                val pCand = pendingCand ?: pend
                Box(
                    Modifier.offset {
                        IntOffset(
                            (colXdp(pend.col) * density + pendingFree.x).roundToInt(),
                            (unitHdp * pend.row * density + pendingFree.y).roundToInt()
                        )
                    }
                        .width((unitWdp * pend.spanX).dp)
                        .height((unitHdp * pend.spanY).dp)
                        .zIndex(20f)
                        .graphicsLayer {
                            scaleX = if (pendingDrag) 1.03f else 1f
                            scaleY = if (pendingDrag) 1.03f else 1f
                            alpha = if (pendingDrag) 0.96f else 1f
                        }
                ) {
                    Box(Modifier.fillMaxSize().padding(widgetPadding.dp)) {
                        AndroidView(
                            factory = { c ->
                                (hv.parent as? ViewGroup)?.removeView(hv)
                                WidgetTouchShield(c).apply {
                                    onTouchActive = { active -> widgetTouchActive = active }
                                    addView(
                                        hv,
                                        FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    )
                                }
                            },
                            update = { shield ->
                                if (shield.childCount == 0 || shield.getChildAt(0) !== hv) {
                                    shield.removeAllViews()
                                    (hv.parent as? ViewGroup)?.removeView(hv)
                                    shield.addView(
                                        hv,
                                        FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    androidx.compose.runtime.DisposableEffect(pendId) {
                        onDispose { pendingCoords = null }
                    }
                    // タッチはこのオーバーレイで受ける（ウィジェット本体には触れさせない）
                    Box(
                        Modifier.matchParentSize()
                            .onGloballyPositioned { pendingCoords = it }
                            .border(
                                3.dp,
                                if (pConflict) Color(0xFFFF5252) else Color(0xFF7FE3EE),
                                RoundedCornerShape(12.dp)
                            )
                            .pointerInput(pendId, landscape) {
                                var startRect: WidgetGrid? = null
                                var startRootPt: Offset? = null
                                var scroll0 = 0
                                var hscroll0 = 0
                                var accX = 0f
                                var accY = 0f
                                var lastCand: WidgetGrid? = null
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { off ->
                                        val st = pendingRect
                                        if (st != null) {
                                            startRect = st
                                            startRootPt = pendingCoords?.takeIf { it.isAttached }?.localToRoot(off)
                                            scroll0 = scrollState.value
                                            hscroll0 = hScroll.value
                                            accX = 0f
                                            accY = 0f
                                            lastCand = st
                                            pendingCand = st
                                            pendingConflict = null
                                            pendingDrag = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    },
                                    onDrag = { change, drag ->
                                        val st = startRect ?: return@detectDragGesturesAfterLongPress
                                        change.consume()
                                        val mNow = metricsState.value
                                        val rc = pendingCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                                        val sr = startRootPt
                                        if (rc != null && sr != null) {
                                            accX = rc.x - sr.x
                                            accY = rc.y - sr.y
                                            val overNow = overTrash(rc.x, rc.y)
                                            if (overNow && !dragOverTrash) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragOverTrash = overNow
                                            // 画面端でホームを自動スクロール（3系統共通ヘルパー）
                                            val rOrigin = getRootOrigin()
                                            autoScrollOnEdge(
                                                vx = rc.x - rOrigin.x,
                                                vy = rc.y - rOrigin.y,
                                                pageWpx = mNow.pageWpx,
                                                viewportHpx = viewportHpxState.value,
                                                density = mNow.density,
                                                pageCount = pageCountState.value,
                                                scrollState = scrollState,
                                                hScroll = hScroll
                                            )
                                        } else {
                                            accX += drag.x
                                            accY += drag.y
                                            dragOverTrash = false
                                        }
                                        val dxCanvas = accX + (hScroll.value - hscroll0)
                                        val dyCanvas = accY + (scrollState.value - scroll0)
                                        pendingFree = Offset(dxCanvas, dyCanvas)
                                        val cand = mNow.computeWidgetDragCandidate(st, dxCanvas, dyCanvas, latestColumns[0])
                                        val cRes = evaluateWidgetConflict(cand, pendId, latestRects, iconCells, mNow.sub)
                                        if (cand != lastCand) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        lastCand = cand
                                        pendingCand = cand
                                        pendingConflict = cRes.partnerId ?: if (cRes.hitsIcon) -1 else null
                                    },
                                    onDragEnd = {
                                        val st = startRect
                                        val cand = lastCand
                                        val conflicted = pendingConflict != null
                                        val toTrash = dragOverTrash && (pendingCand ?: st) != null
                                        pendingDrag = false
                                        pendingFree = Offset.Zero
                                        pendingConflict = null
                                        pendingCand = null
                                        dragOverTrash = false
                                        if (toTrash) {
                                            // ゴミ箱へドロップ → 削除（6秒Undo付き）。Undo で浮遊状態に戻せるよう pendingLocal に残す
                                            pendingRect = null
                                            pendingLocal = pendId
                                            dragRects.remove(pendId)
                                            shieldStartRects.remove(pendId)
                                            wState.scheduleWidgetDelete(pendId, st, widgetManager)
                                            onNewWidgetPlaced()
                                            onWidgetsChanged()
                                        } else if (conflicted) {
                                            // 置けない位置 → 元の浮遊位置へ戻す
                                            if (st != null) pendingRect = st
                                        } else if (st != null && cand != null) {
                                            // 確定してそのまま編集モードへ（微調整できる）
                                            widgetManager.setGridRect(pendId, cand, landscape)
                                            dragRects[pendId] = cand
                                            pendingRect = null
                                            if (pendingLocal == pendId) {
                                                pendingLocal = null
                                                widgetManager.refreshWidget(pendId)
                                            }
                                            onNewWidgetPlaced()
                                            editingWidget = pendId
                                        }
                                        lastCand = null
                                        startRect = null
                                    },
                                    onDragCancel = {
                                        pendingDrag = false
                                        pendingFree = Offset.Zero
                                        pendingConflict = null
                                        pendingCand = null
                                        dragOverTrash = false
                                        startRect?.let { pendingRect = it }
                                        startRect = null
                                        lastCand = null
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier.background(
                                if (pConflict) Color(0xCCFF5252) else Color.Black.copy(alpha = 0.72f),
                                RoundedCornerShape(8.dp)
                            ).padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                when {
                                    pConflict -> "ここには置けない"
                                    pendingDrag -> "列${fmtUnits(pCand.col / sub.toFloat() + 1f)} 行${fmtUnits(pCand.row / sub.toFloat() + 1f)}  ${fmtUnits(pCand.spanX / sub.toFloat())}×${fmtUnits(pCand.spanY / sub.toFloat())}"
                                    else -> "長押ししてドラッグで配置"
                                },
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

}
