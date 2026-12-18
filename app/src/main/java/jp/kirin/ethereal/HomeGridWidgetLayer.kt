package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable

/**
 * HomeGrid と HomeGridWidgetLayer 間で共有するウィジェット編集・ドラッグ・未配置状態ホルダー。
 * editingWidgetState / pendingLocalState は画面回転維持のため rememberSaveable から注入する。
 */
@Stable
internal class HomeGridWidgetState(
    val editingWidgetState: MutableState<Int?>,
    val pendingLocalState: MutableState<Int?>,
    val pendingGridUndoState: MutableState<GridUndo?>,
    val pendingUndoState: MutableState<Int?>,
    val undoDeletedGridState: MutableState<Pair<Int, WidgetGrid>?>,
    val dragOverTrashState: MutableState<Boolean>,
    val draggingWidgetState: MutableState<Int?>,
    val widgetTouchActiveState: MutableState<Boolean>,
    val dragConflictWidgetState: MutableState<Int?>,
    val dragConflictPartnerState: MutableState<Int?>,
    val lockedMenuWidgetState: MutableState<Int?>,
    val resizingWidgetState: MutableState<Int?>,
    val pendingRectState: MutableState<WidgetGrid?>,
    val pendingFreeState: MutableState<Offset>,
    val pendingDragState: MutableState<Boolean>,
    val pendingConflictState: MutableState<Int?>,
    val pendingCandState: MutableState<WidgetGrid?>,
    val pendingCoordsState: MutableState<androidx.compose.ui.layout.LayoutCoordinates?>,
    val dragRects: MutableMap<Int, WidgetGrid>,
    val dragFreeW: MutableMap<Int, Offset>,
    val shieldStartRects: MutableMap<Int, WidgetGrid>,
    val widgetRootOrigin: MutableMap<Int, Offset>,
    val widgetCoords: MutableMap<Int, androidx.compose.ui.layout.LayoutCoordinates>,
    val latestRects: Map<Int, WidgetGrid>,
    val latestColumns: IntArray,
    val iconCells: Set<Long>
)

@Composable
internal fun rememberHomeGridWidgetState(
    latestRects: MutableMap<Int, WidgetGrid>,
    latestColumns: IntArray,
    iconCells: HashSet<Long>
): HomeGridWidgetState {
    val editingWidgetState = rememberSaveable { mutableStateOf<Int?>(null) }
    val pendingLocalState = rememberSaveable { mutableStateOf<Int?>(null) }
    val pendingGridUndoState = remember { mutableStateOf<GridUndo?>(null) }
    val pendingUndoState = remember { mutableStateOf<Int?>(null) }
    val undoDeletedGridState = remember { mutableStateOf<Pair<Int, WidgetGrid>?>(null) }
    val dragOverTrashState = remember { mutableStateOf(false) }
    val draggingWidgetState = remember { mutableStateOf<Int?>(null) }
    val widgetTouchActiveState = remember { mutableStateOf(false) }
    val dragConflictWidgetState = remember { mutableStateOf<Int?>(null) }
    val dragConflictPartnerState = remember { mutableStateOf<Int?>(null) }
    val lockedMenuWidgetState = remember { mutableStateOf<Int?>(null) }
    val resizingWidgetState = remember { mutableStateOf<Int?>(null) }
    val pendingRectState = remember { mutableStateOf<WidgetGrid?>(null) }
    val pendingFreeState = remember { mutableStateOf(Offset.Zero) }
    val pendingDragState = remember { mutableStateOf(false) }
    val pendingConflictState = remember { mutableStateOf<Int?>(null) }
    val pendingCandState = remember { mutableStateOf<WidgetGrid?>(null) }
    val pendingCoordsState = remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val dragRects = remember { mutableStateMapOf<Int, WidgetGrid>() }
    val dragFreeW = remember { mutableStateMapOf<Int, Offset>() }
    val shieldStartRects = remember { mutableMapOf<Int, WidgetGrid>() }
    val widgetRootOrigin = remember { mutableStateMapOf<Int, Offset>() }
    val widgetCoords = remember { mutableStateMapOf<Int, androidx.compose.ui.layout.LayoutCoordinates>() }
    return remember {
        HomeGridWidgetState(
            editingWidgetState, pendingLocalState, pendingGridUndoState, pendingUndoState,
            undoDeletedGridState, dragOverTrashState, draggingWidgetState, widgetTouchActiveState,
            dragConflictWidgetState, dragConflictPartnerState, lockedMenuWidgetState, resizingWidgetState,
            pendingRectState, pendingFreeState, pendingDragState, pendingConflictState,
            pendingCandState, pendingCoordsState, dragRects, dragFreeW, shieldStartRects,
            widgetRootOrigin, widgetCoords, latestRects, latestColumns, iconCells
        )
    }
}

/**
 * ホームグリッドのウィジェット描画・編集モード（移動＋8方向リサイズ）・未配置ウィジェット浮遊配置レイヤー。
 */
@Composable
internal fun HomeGridWidgetLayer(
    widgetViews: List<AppWidgetHostView>,
    effective: Map<Int, WidgetGrid>,
    widgetManager: WidgetHostManager,
    metrics: HomeGridMetrics,
    landscape: Boolean,
    widgetPadding: Int,
    subgridStep: Int,
    pendingNewWidget: Int?,
    viewportHpx: Float,
    vpOrigin: Offset,
    scrollState: ScrollState,
    hScroll: ScrollState,
    pageCountState: androidx.compose.runtime.State<Int>,
    wState: HomeGridWidgetState,
    overTrash: (Float, Float) -> Boolean,
    rectHitsIcon: (WidgetGrid) -> Boolean,
    displaceOnDrop: (Int, WidgetGrid) -> Boolean,
    onNewWidgetPlaced: () -> Unit,
    onWidgetsChanged: () -> Unit
) {
    val sub = metrics.sub
    val step = metrics.step
    val density = metrics.density
    val pageCount = metrics.pageCount
    val pageWpx = metrics.pageWpx
    val cellWpx = metrics.cellWpx
    val cellHpx = metrics.cellHpx
    val unitWdp = metrics.unitWdp
    val unitHdp = metrics.unitHdp
    val unitWpx = metrics.unitWpx
    val unitHpx = metrics.unitHpx
    fun colXdp(col: Int): Float = metrics.colXdp(col)

    var editingWidget by wState.editingWidgetState
    var pendingLocal by wState.pendingLocalState
    var pendingGridUndo by wState.pendingGridUndoState
    var pendingUndo by wState.pendingUndoState
    var undoDeletedGrid by wState.undoDeletedGridState
    var dragOverTrash by wState.dragOverTrashState
    var draggingWidget by wState.draggingWidgetState
    var widgetTouchActive by wState.widgetTouchActiveState
    var dragConflictWidget by wState.dragConflictWidgetState
    var dragConflictPartner by wState.dragConflictPartnerState
    var lockedMenuWidget by wState.lockedMenuWidgetState
    var resizingWidget by wState.resizingWidgetState
    var pendingRect by wState.pendingRectState
    var pendingFree by wState.pendingFreeState
    var pendingDrag by wState.pendingDragState
    var pendingConflict by wState.pendingConflictState
    var pendingCand by wState.pendingCandState
    var pendingCoords by wState.pendingCoordsState
    val dragRects = wState.dragRects
    val dragFreeW = wState.dragFreeW
    val shieldStartRects = wState.shieldStartRects
    val widgetRootOrigin = wState.widgetRootOrigin
    val widgetCoords = wState.widgetCoords
    val latestRects = wState.latestRects
    val latestColumns = wState.latestColumns
    val iconCells = wState.iconCells

    androidx.compose.runtime.LaunchedEffect(widgetViews) {
        val active = widgetViews.mapTo(HashSet()) { it.appWidgetId }
        widgetCoords.keys.retainAll(active)
        widgetRootOrigin.keys.retainAll(active)
    }

    widgetViews.forEach { hv ->
        val id = hv.appWidgetId
        val r = effective[id] ?: return@forEach
        val editing = editingWidget == id
        key(id) {
            val wfree = dragFreeW[id]
            val instantWidgetMove = draggingWidget == id || resizingWidget == id || wfree != null
            val animWidgetXdp by animateFloatAsState(
                targetValue = colXdp(r.col) + (wfree?.x ?: 0f) / density,
                animationSpec = if (instantWidgetMove) snap() else spring(dampingRatio = 0.80f, stiffness = 480f),
                label = "widgetLandX"
            )
            val animWidgetYdp by animateFloatAsState(
                targetValue = unitHdp * r.row + (wfree?.y ?: 0f) / density,
                animationSpec = if (instantWidgetMove) snap() else spring(dampingRatio = 0.80f, stiffness = 480f),
                label = "widgetLandY"
            )
            Box(
                Modifier.offset(
                    x = animWidgetXdp.dp,
                    y = animWidgetYdp.dp
                )
                    .width((unitWdp * r.spanX).dp)
                    .height((unitHdp * r.spanY).dp)
                    // ドラッグ中は持ち上がったように少し大きく
                    .graphicsLayer {
                        val lifted = draggingWidget == id
                        scaleX = if (lifted) 1.03f else 1f
                        scaleY = if (lifted) 1.03f else 1f
                        alpha = if (lifted) 0.94f else 1f
                    }
            ) {
                Box(
                    Modifier.fillMaxSize().padding(widgetPadding.dp)
                ) {
                    AndroidView(
                        factory = { c ->
                            (hv.parent as? ViewGroup)?.removeView(hv)
                            // ウィジェット自身が DOWN を消費すると Compose 側の長押し判定に届かないため、
                            // Android 側のラッパーで長押しを検知して編集モードへ入る
                            WidgetTouchShield(c).apply {
                                // 指がウィジェットに触れている間はホーム全体のスクロールを止めて、ウィジェット自身のスクロールを優先
                                onTouchActive = { active -> widgetTouchActive = active }
                                // 編集中は子(ウィジェット)にタッチを渡さず、タップで選択切替・長押しで即ドラッグ移動
                                editingActive = { editingWidget != null }
                                onTapInEditing = { editingWidget = id }
                                // 長押し確定 → そのまま指を動かせば移動、離せば編集モード（8方向ハンドル表示）
                                // 移動の追従は Compose 側の pointerInput で行う（スクロール抑止も含めて）
                                onLongPress = {
                                    if (widgetManager.isLocked(id)) {
                                        // ロック中は動かさず、解除メニューだけ出す
                                        lockedMenuWidget = id
                                        hv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    } else {
                                        hv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        latestRects[id]?.let {
                                            shieldStartRects[id] = it
                                            dragRects[id] = it
                                            draggingWidget = id
                                        }
                                    }
                                }
                                addView(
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
                // 長押しドラッグ中は枠線+位置チップだけ表示（タッチを奪わないよう pointerInput 無し）
                if (draggingWidget == id) {
                    val borderColor = if (dragConflictWidget == id) Color(0xFFFF5252) else Color(0xFF7FE3EE)
                    Box(
                        Modifier.matchParentSize()
                            .border(3.dp, borderColor, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier.background(
                                if (dragConflictWidget == id) Color(0xCCFF5252) else Color.Black.copy(alpha = 0.72f),
                                RoundedCornerShape(8.dp)
                            ).padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                if (dragConflictWidget == id) "ここには置けない"
                                else "列${fmtUnits(r.col / sub.toFloat() + 1f)} 行${fmtUnits(r.row / sub.toFloat() + 1f)}  ${fmtUnits(r.spanX / sub.toFloat())}×${fmtUnits(r.spanY / sub.toFloat())}",
                                color = Color.White
                            )
                        }
                    }
                }
                // ドラッグ位置が重なっている相手ウィジェットも赤枠で示す
                if (dragConflictPartner == id) {
                    Box(
                        Modifier.matchParentSize()
                            .border(3.dp, Color(0xFFFF5252), RoundedCornerShape(12.dp))
                    )
                }
                // 編集モード: 枠線 + 本体ドラッグで移動 + 削除/サイズ変更ハンドル
                if (editing) {
                    val haptic = LocalHapticFeedback.current
                    Box(
                        Modifier.matchParentSize()
                            .border(2.dp, Color(0xFF7FE3EE), RoundedCornerShape(12.dp))
                    )
                    // 本体を指でドラッグして移動（ウィジェット操作を無効化するオーバーレイ）
                    Box(
                        Modifier.matchParentSize()
                            .onGloballyPositioned {
                                widgetRootOrigin[id] = it.localToRoot(Offset.Zero)
                                widgetCoords[id] = it
                            }
                            .pointerInput(id, cellWpx, cellHpx, subgridStep, landscape, pageCount) {
                                var start: WidgetGrid? = null
                                var accX = 0f
                                var accY = 0f
                                var startOff = Offset.Zero
                                var startRoot = Offset.Zero
                                var startRootPt = Offset.Zero
                                var scroll0 = 0
                                var hscroll0 = 0
                                var lastCand: WidgetGrid? = null
                                var prevPos = Offset.Zero
                                fun onStart(off: Offset) {
                                    draggingWidget = id
                                    start = dragRects[id] ?: latestRects[id]
                                    startOff = off
                                    startRoot = widgetRootOrigin[id] ?: Offset.Zero
                                    startRootPt = widgetCoords[id]?.takeIf { it.isAttached }?.localToRoot(off)
                                        ?: (startRoot + off)
                                    scroll0 = scrollState.value
                                    hscroll0 = hScroll.value
                                    accX = 0f
                                    accY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                fun onMove(change: PointerInputChange) {
                                    val st = start ?: return
                                    val drag = change.position - prevPos
                                    prevPos = change.position
                                    // ウィジェット自身が指に追従して動くとローカル座標の差分は狂うので、ルート座標で絶対計算する
                                    val rc = widgetCoords[id]?.takeIf { it.isAttached }?.localToRoot(change.position)
                                    if (rc != null) {
                                        accX = rc.x - startRootPt.x
                                        accY = rc.y - startRootPt.y
                                    } else {
                                        accX += drag.x
                                        accY += drag.y
                                    }
                                    // 画面端に近づいたら縦・横ページを自動スクロール（3系統共通ヘルパー）
                                    val vpY = ((latestRects[id]?.row ?: st.row) * unitHpx) + startOff.y + accY - scrollState.value
                                    dragOverTrash = overTrash(startRoot.x + startOff.x + accX, startRoot.y + startOff.y + accY)
                                    autoScrollOnEdge(
                                        vx = rc?.let { it.x - vpOrigin.x - hScroll.value },
                                        vy = vpY,
                                        pageWpx = pageWpx,
                                        viewportHpx = viewportHpx,
                                        density = density,
                                        pageCount = pageCount,
                                        scrollState = scrollState,
                                        hScroll = hScroll
                                    )
                                    // キャンバス座標系での移動量（自動スクロール分も含める）
                                    val dxCanvas = accX + (hScroll.value - hscroll0)
                                    val dyCanvas = accY + (scrollState.value - scroll0)
                                    dragFreeW[id] = Offset(dxCanvas, dyCanvas)
                                    val cand = metrics.computeWidgetDragCandidate(st, dxCanvas, dyCanvas, latestColumns[0])
                                    val cRes = evaluateWidgetConflict(cand, id, latestRects, iconCells, sub)
                                    if (cand != lastCand) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    lastCand = cand
                                    if (cRes.hasConflict) {
                                        dragConflictWidget = id
                                        dragConflictPartner = cRes.partnerId
                                    } else {
                                        dragConflictWidget = null
                                        dragConflictPartner = null
                                    }
                                }
                                fun onEnd() {
                                    draggingWidget = null
                                    dragFreeW.remove(id)
                                    if (dragOverTrash) {
                                        // ゴミ箱へドロップ→削除（6秒Undo付き）
                                        dragOverTrash = false
                                        editingWidget = null
                                        lockedMenuWidget = null
                                        dragConflictWidget = null
                                        dragConflictPartner = null
                                        dragRects.remove(id)
                                        shieldStartRects.remove(id)
                                        wState.scheduleWidgetDelete(id, latestRects[id], widgetManager)
                                        onWidgetsChanged()
                                        return
                                    }
                                    val st = start
                                    val conflict = dragConflictWidget == id
                                    // 自由追従の結果をここでサブグリッドへスナップ
                                    if (!conflict && st != null && lastCand != null && lastCand != st) {
                                        dragRects[id] = lastCand!!
                                    }
                                    val cur = dragRects[id]
                                    val partnerOld = dragConflictPartner?.let { pid -> latestRects[pid]?.let { pid to it } }
                                    dragConflictWidget = null
                                    dragConflictPartner = null
                                    if (conflict) {
                                        // 重なり → 相手を空きマスへ押しのけて確定を試みる。アイコン衝突なら押しのけず元位置へ戻す
                                        val lc = lastCand
                                        if (lc != null && !rectHitsIcon(lc) && displaceOnDrop(id, lc)) {
                                            if (st != null) pendingGridUndo = GridUndo(listOfNotNull(id to st, partnerOld), "移動")
                                        } else {
                                            if (st != null) dragRects[id] = st
                                        }
                                    } else if (st != null && cur != null && cur != st) {
                                        widgetManager.setGridRect(id, cur, landscape)
                                        pendingGridUndo = GridUndo(listOf(id to st), "移動")
                                    }
                                    lastCand = null
                                }
                                fun onCancel() {
                                    draggingWidget = null
                                    dragFreeW.remove(id)
                                    dragOverTrash = false
                                    dragConflictWidget = null
                                    dragConflictPartner = null
                                    val st = start
                                    if (st != null) dragRects[id] = st
                                }
                                // タップ（スロップ未満で離す）＝編集モード終了、動けばそのまま移動ドラッグ
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    prevPos = down.position
                                    var dragChange: PointerInputChange? = null
                                    do {
                                        dragChange = awaitTouchSlopOrCancellation(down.id) { ch, _ -> ch.consume() }
                                    } while (dragChange != null && !dragChange.isConsumed)
                                    if (dragChange == null) {
                                        if (currentEvent.changes.none { it.id == down.id && it.pressed }) editingWidget = null
                                    } else {
                                        onStart(down.position)
                                        onMove(dragChange)
                                        var clean = false
                                        try {
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!c.pressed) { onMove(c); break }
                                                c.consume()
                                                onMove(c)
                                            }
                                            clean = true
                                        } finally {
                                            if (clean) onEnd() else onCancel()
                                        }
                                    }
                                }
                            }
                    )
                    // リサイズハンドル: 4辺+4隅の8方向
                    val setResizeConflict: (Boolean, Int?) -> Unit = { c, pid ->
                        dragConflictWidget = if (c) id else null
                        dragConflictPartner = pid
                    }
                    val commitResize: (WidgetGrid?, WidgetGrid) -> Unit = { old, g ->
                        widgetManager.setGridRect(id, g, landscape)
                        if (old != null) pendingGridUndo = GridUndo(listOf(id to old), "サイズ変更")
                    }
                    WidgetResizeHandle(id, 0, -1, Alignment.TopCenter, 60.dp, 20.dp, unitWpx, unitHpx, step, latestColumns, latestRects, rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                    WidgetResizeHandle(id, 0, 1, Alignment.BottomCenter, 60.dp, 20.dp, unitWpx, unitHpx, step, latestColumns, latestRects, rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                    WidgetResizeHandle(id, -1, 0, Alignment.CenterStart, 20.dp, 60.dp, unitWpx, unitHpx, step, latestColumns, latestRects, rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                    WidgetResizeHandle(id, 1, 0, Alignment.CenterEnd, 20.dp, 60.dp, unitWpx, unitHpx, step, latestColumns, latestRects, rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                    WidgetResizeHandle(id, -1, -1, Alignment.TopStart, 32.dp, 32.dp, unitWpx, unitHpx, step, latestColumns, latestRects, rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                    WidgetResizeHandle(id, 1, -1, Alignment.TopEnd, 32.dp, 32.dp, unitWpx, unitHpx, step, latestColumns, latestRects, rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                    WidgetResizeHandle(id, -1, 1, Alignment.BottomStart, 32.dp, 32.dp, unitWpx, unitHpx, step, latestColumns, latestRects, rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                    WidgetResizeHandle(id, 1, 1, Alignment.BottomEnd, 32.dp, 32.dp, unitWpx, unitHpx, step, latestColumns, latestRects, rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                    // リサイズ/移動中は現在の位置とサイズを表示
                    if (resizingWidget == id || draggingWidget == id) {
                        Box(
                            Modifier.align(Alignment.Center)
                                .background(
                                    if (dragConflictWidget == id) Color(0xCCFF5252) else Color.Black.copy(alpha = 0.72f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                if (dragConflictWidget == id) "ここには置けない"
                                else "列${fmtUnits(r.col / sub.toFloat() + 1f)} 行${fmtUnits(r.row / sub.toFloat() + 1f)}  ${fmtUnits(r.spanX / sub.toFloat())}×${fmtUnits(r.spanY / sub.toFloat())}",
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
    HomeGridPendingWidgetLayer(
        widgetViews = widgetViews,
        widgetManager = widgetManager,
        metrics = metrics,
        landscape = landscape,
        widgetPadding = widgetPadding,
        subgridStep = subgridStep,
        pendingNewWidget = pendingNewWidget,
        viewportHpx = viewportHpx,
        vpOrigin = vpOrigin,
        scrollState = scrollState,
        hScroll = hScroll,
        pageCountState = pageCountState,
        wState = wState,
        overTrash = overTrash,
        onNewWidgetPlaced = onNewWidgetPlaced,
        onWidgetsChanged = onWidgetsChanged
    )
}
