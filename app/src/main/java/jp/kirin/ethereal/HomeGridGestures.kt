package jp.kirin.ethereal

import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlinx.coroutines.withTimeoutOrNull


/**
 * ホームグリッド親キャンバスのジェスチャディスパッチャ。
 * ウィジェット長押し追従・アイコン上スワイプ・余白ピンチ/スワイプ/ダブルタップ画面ロックを統合管理する。
 */
internal fun Modifier.homeGridCanvasGestures(
    ctx: Context,
    widgetManager: WidgetHostManager,
    metrics: HomeGridMetrics,
    landscape: Boolean,
    subgridStep: Int,
    getViewportHpx: () -> Float,
    getVpOrigin: () -> Offset,
    scrollState: ScrollState,
    hScroll: ScrollState,
    pageCountState: androidx.compose.runtime.State<Int>,
    addPageState: androidx.compose.runtime.State<() -> Unit>,
    maxPages: Int,
    openDrawerCb: androidx.compose.runtime.State<() -> Unit>,
    drawerPullCb: androidx.compose.runtime.State<(Float) -> Unit>,
    hapticFeedback: androidx.compose.ui.hapticfeedback.HapticFeedback,
    emptyTapMemory: LongArray,
    wState: HomeGridWidgetState,
    dragLastCand: MutableMap<Int, WidgetGrid>,
    latestItemPositions: Map<String, Pair<Int, Int>>,
    overTrash: (Float, Float) -> Boolean,
    displaceOnDrop: (Int, WidgetGrid) -> Boolean,

    onEmptyLongPress: () -> Unit,
    onWidgetsChanged: () -> Unit
): Modifier = this.pointerInput(metrics, subgridStep, landscape) {
    val sub = metrics.sub
    val density = metrics.density
    val pageWpx = metrics.pageWpx
    val cellHpx = metrics.cellHpx
    val unitWpx = metrics.unitWpx
    val unitHpx = metrics.unitHpx
    fun colXpx(col: Int): Float = metrics.colXpx(col)
    fun cellColFromXpx(xPx: Float): Int = metrics.cellColFromXpx(xPx)


    var editingWidget by wState.editingWidgetState
    var pendingGridUndo by wState.pendingGridUndoState
    var dragOverTrash by wState.dragOverTrashState
    var draggingWidget by wState.draggingWidgetState
    var dragConflictWidget by wState.dragConflictWidgetState
    var dragConflictPartner by wState.dragConflictPartnerState
    var lockedMenuWidget by wState.lockedMenuWidgetState
    val dragRects = wState.dragRects
    val dragFreeW = wState.dragFreeW
    val shieldStartRects = wState.shieldStartRects
    val latestRects = wState.latestRects
    val latestColumns = wState.latestColumns
    val iconCells = wState.iconCells

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val startedAtTop = scrollState.value <= 2
            val startedAtBottom = scrollState.value >= scrollState.maxValue - 2
            var drawerPullLast = 0f
            // ウィジェット領域の判定（pointerInputはスクロール後のコンテンツ座標を受け取る）
            val cx = down.position.x
            val cy = down.position.y
            var hitId = -1
            latestRects.forEach { (wid, r) ->
                val x0 = colXpx(r.col)
                val y0 = r.row * unitHpx
                if (cx >= x0 && cx < x0 + r.spanX * unitWpx && cy >= y0 && cy < y0 + r.spanY * unitHpx) hitId = wid
            }
            // アイコン/フォルダのセル上か
            val cellCol = cellColFromXpx(cx)
            val cellRow = if (cellHpx > 0f) (cy / cellHpx).toInt() else -1
            val hitIcon = latestItemPositions.values.any { it.first == cellCol && it.second == cellRow }
            if (hitId >= 0) {
                // 長押し判定は WidgetTouchShield(Android側)が担う（ウィジェット自身がDOWNを消費しても検知できる）。
                // シールドが長押しを検知したら draggingWidget が立つので、ここで指に追従して移動＆スクロール抑止。
                val wid = hitId
                var dragOwned = false
                var widgetAddedPage = false
                var released = false
                var finishedCleanly = false
                try {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    val st = shieldStartRects[wid]
                    if (draggingWidget == wid && st != null) {
                        dragOwned = true
                        c.consume()
                        // 画面端に近づいたら自動スクロール（位置計算はコンテンツ座標で行う）
                        val vy = c.position.y - scrollState.value
                        val vx = c.position.x - hScroll.value
                        val vh = getViewportHpx()
                        val overNowW = overTrash(getVpOrigin().x + vx, getVpOrigin().y + vy)
                        if (overNowW && !dragOverTrash) hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        dragOverTrash = overNowW
                        autoScrollOnEdge(
                            vx = vx,
                            vy = vy,
                            pageWpx = pageWpx,
                            viewportHpx = vh,
                            density = density,
                            pageCount = pageCountState.value,
                            scrollState = scrollState,
                            hScroll = hScroll,
                            onRightEdgeAtEnd = {
                                if (!widgetAddedPage && pageCountState.value < maxPages) {
                                    widgetAddedPage = true
                                    addPageState.value()
                                }
                            }
                        )
                        val dx = c.position.x - down.position.x
                        val dy = c.position.y - cy
                        // グリッドにスナップさせず指に自由に追従（離した時にサブグリッドへスナップ）
                        dragFreeW[wid] = Offset(dx, dy)
                        val cand = metrics.computeWidgetDragCandidate(st, dx, dy, latestColumns[0])
                        val cRes = evaluateWidgetConflict(cand, wid, latestRects, iconCells, sub)
                        dragLastCand[wid] = cand
                        wState.dragPreviewCandState.value = cand
                        if (cRes.hasConflict) {
                            dragConflictWidget = wid
                            dragConflictPartner = cRes.partnerId
                        } else {
                            dragConflictWidget = null
                            dragConflictPartner = null
                        }
                    }
                    if (!c.pressed) {
                        released = true
                        break
                    }
                }
                if (released && dragOwned && draggingWidget == wid && dragOverTrash) {
                    // ゴミ箱へドロップ→削除（6秒Undo付き）
                    dragOverTrash = false
                    draggingWidget = null
                    editingWidget = null
                    lockedMenuWidget = null
                    dragConflictWidget = null
                    dragConflictPartner = null
                    wState.dragPreviewCandState.value = null
                    dragLastCand.remove(wid)
                    dragFreeW.remove(wid)
                    val origGrid = shieldStartRects[wid]
                    dragRects.remove(wid)
                    shieldStartRects.remove(wid)
                    wState.scheduleWidgetDelete(wid, origGrid, widgetManager)
                    onWidgetsChanged()
                } else if (released && dragOwned && draggingWidget == wid) {
                    draggingWidget = null
                    dragFreeW.remove(wid)
                    val st = shieldStartRects[wid]
                    val lastCand = dragLastCand[wid]
                    val conflict = dragConflictWidget == wid
                    val partnerOld = dragConflictPartner?.let { pid -> latestRects[pid]?.let { pid to it } }
                    dragConflictWidget = null
                    dragConflictPartner = null
                    wState.dragPreviewCandState.value = null
                    dragLastCand.remove(wid)
                    if (st != null && conflict && lastCand != null) {
                        // 重なり → 相手を空きマスへ押しのけて確定を試みる。アイコン衝突なら押しのけず元位置へ戻す
                        if (!rectHitsIcons(lastCand, iconCells, sub) && displaceOnDrop(wid, lastCand)) {
                            pendingGridUndo = GridUndo(listOfNotNull(wid to st, partnerOld), "移動")
                        } else {
                            dragRects[wid] = st
                        }
                    } else if (st != null && lastCand != null && lastCand != st) {
                        // 自由追従の結果をサブグリッドへスナップして確定
                        dragRects[wid] = lastCand
                        widgetManager.setGridRect(wid, lastCand, landscape)
                        pendingGridUndo = GridUndo(listOf(wid to st), "移動")
                    } else if (st != null) {
                        dragRects[wid] = st
                    }
                    shieldStartRects.remove(wid)
                    editingWidget = wid
                }
                if (released || !dragOwned) finishedCleanly = true
                } finally {
                    if (!finishedCleanly && dragOwned) {
                        dragOverTrash = false
                        if (draggingWidget == wid) draggingWidget = null
                        if (dragConflictWidget == wid) { dragConflictWidget = null; dragConflictPartner = null }
                        wState.dragPreviewCandState.value = null
                        dragFreeW.remove(wid); dragLastCand.remove(wid); shieldStartRects.remove(wid)
                    }
                }
            } else if (hitIcon) {
                // アイコン/フォルダのドラッグは各セルに任せるが、
                // 指の素早い上下スワイプは余白と同じく通知シェード/ドロワーへ（Nova風）
                var totalY = 0f
                var fired = false
                var opened = false
                var multiTouch = false
                val swipeThreshPx = 48f * density
                try {
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.changes.count { it.pressed } >= 2) multiTouch = true
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        // UPイベントにも移動量が乗るので、離す判定より先に加算する
                        if (!c.isConsumed) totalY += c.positionChange().y
                        if (!c.pressed) break
                        val single = !multiTouch && ev.changes.count { it.pressed } == 1
                        if (single && startedAtBottom && totalY < -12f && scrollState.value >= scrollState.maxValue - 2) {
                            val pr = (-totalY / (getViewportHpx().coerceAtLeast(1f) * 0.30f)).coerceIn(0f, 1f)
                            if (kotlin.math.abs(pr - drawerPullLast) > 0.02f) {
                                drawerPullLast = pr
                                drawerPullCb.value(pr)
                            }
                        }
                        if (!fired && single && startedAtTop && totalY > swipeThreshPx && scrollState.value == 0) {
                            fired = true
                            expandNotificationPanel(ctx)
                        }
                    }
                    if (!multiTouch && startedAtBottom && totalY < -swipeThreshPx && scrollState.value >= scrollState.maxValue - 2) {
                        opened = true
                        openDrawerCb.value()
                    }
                } finally {
                    if (!opened && drawerPullLast > 0f) { drawerPullLast = 0f; drawerPullCb.value(0f) }
                }
            } else {
                // 余白の長押し→ホームメニュー（アイコン/ウィジェット長押しと競合しないよう個別判定）
                val lp = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.changes.count { it.pressed } >= 2) return@withTimeoutOrNull false
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                        if (!c.pressed) return@withTimeoutOrNull true
                        if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull false
                    }
                    @Suppress("UNREACHABLE_CODE")
                    false
                }
                if (lp == null) {
                    onEmptyLongPress()
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        c.consume()
                        if (!c.pressed) break
                    }
                } else if (lp == true) {
                    // 指が離れた＝タップ。連続2回なら余白ダブルタップで画面オフ（設定ON時のみ）
                    if (SettingsStore.doubleTapLock(ctx)) {
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - emptyTapMemory[0] in 0..400) {
                            emptyTapMemory[0] = 0L
                            if (!ScreenLockService.lock()) {
                                android.widget.Toast.makeText(ctx, "設定 > ユーザー補助 で「Ethereal 画面ロック」を有効にして", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            emptyTapMemory[0] = now
                        }
                    }
                } else {
                    // 長押しでない時は上スワイプ等をMainパスで観測
                    var totalY = 0f
                    var fired = false
                    var opened = false
                    var multiTouch = false
                    val swipeThreshPx = 48f * density
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.count { it.pressed } >= 2) multiTouch = true
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.isConsumed) totalY += c.positionChange().y
                            if (!c.pressed) break
                            val single = !multiTouch && ev.changes.count { it.pressed } == 1
                            if (single && startedAtBottom && totalY < -12f && scrollState.value >= scrollState.maxValue - 2) {
                                val pr = (-totalY / (getViewportHpx().coerceAtLeast(1f) * 0.30f)).coerceIn(0f, 1f)
                                if (kotlin.math.abs(pr - drawerPullLast) > 0.02f) {
                                    drawerPullLast = pr
                                    drawerPullCb.value(pr)
                                }
                            }
                            if (!fired && single && startedAtTop && totalY > swipeThreshPx && scrollState.value == 0) {
                                fired = true
                                expandNotificationPanel(ctx)
                            }
                        }
                        if (!multiTouch && startedAtBottom && totalY < -swipeThreshPx && scrollState.value >= scrollState.maxValue - 2) {
                            opened = true
                            openDrawerCb.value()
                        }
                    } finally {
                        if (!opened && drawerPullLast > 0f) { drawerPullLast = 0f; drawerPullCb.value(0f) }
                    }
                }
            }
        }
    }

