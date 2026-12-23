package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch


@Composable
internal fun HomeGridUndoAndBackEffects(
    wState: HomeGridWidgetState,
    widgetManager: WidgetHostManager,
    pendingNewWidget: Int?,
    onCancelNewWidget: () -> Unit,
    onWidgetsChanged: () -> Unit
) {
    var editingWidget by wState.editingWidgetState
    var pendingGridUndo by wState.pendingGridUndoState
    var pendingUndo by wState.pendingUndoState
    var lockedMenuWidget by wState.lockedMenuWidgetState
    var pendingRect by wState.pendingRectState
    var pendingLocal by wState.pendingLocalState

    LaunchedEffect(pendingGridUndo) {
        val u = pendingGridUndo
        if (u != null) {
            kotlinx.coroutines.delay(6000)
            if (pendingGridUndo === u) pendingGridUndo = null
        }
    }
    BackHandler(enabled = editingWidget != null || lockedMenuWidget != null || pendingNewWidget != null || pendingLocal != null) {
        when {
            editingWidget != null || lockedMenuWidget != null -> {
                editingWidget = null
                lockedMenuWidget = null
            }
            pendingNewWidget != null -> onCancelNewWidget()
            else -> {
                val lid = pendingLocal
                pendingLocal = null
                pendingRect = null
                if (lid != null) {
                    widgetManager.remove(lid)
                    onWidgetsChanged()
                }
            }
        }
    }
    LaunchedEffect(pendingUndo) {
        val uid = pendingUndo
        if (uid != null) {
            kotlinx.coroutines.delay(6000)
            if (pendingUndo == uid) {
                pendingUndo = null
                if (pendingLocal == uid) { pendingLocal = null; pendingRect = null }
                widgetManager.remove(uid)
                onWidgetsChanged()
            }
        }
    }
}


/**
 * ホームグリッドの副作用群:
 * ウィジェット実サイズ通知 / 未配置中央配置・回転再計算 / ページ追加・横スナップ・Overview同期 / 新規ウィジェット自動スクロール。
 */
@Composable
internal fun HomeGridEffects(
    widgetViews: List<AppWidgetHostView>,
    effective: Map<Int, WidgetGrid>,
    placements: List<Triple<GridItem, String, IntArray>>,
    widgetManager: WidgetHostManager,
    metrics: HomeGridMetrics,
    rowsMin: Int,
    landscape: Boolean,
    scale: Int,
    widgetPadding: Int,
    currentPage: Int,
    currentVPage: Int = 0,
    vPageCount: Int = 1,
    viewportHpx: Float,
    pendingNewWidget: Int?,
    scrollState: ScrollState,
    hScroll: ScrollState,
    dotScope: kotlinx.coroutines.CoroutineScope,
    wState: HomeGridWidgetState
) {
    val s = scale
    val columns = metrics.columns
    val pageCount = metrics.pageCount
    val sub = metrics.sub
    val cellWdp = metrics.cellWdp
    val cellHdp = metrics.cellHdp
    val unitWdp = metrics.unitWdp
    val unitHdp = metrics.unitHdp
    val unitHpx = metrics.unitHpx
    val pageWpx = metrics.pageWpx
    val dragRects = wState.dragRects
    var dragOverTrash by wState.dragOverTrashState
    var pendingRect by wState.pendingRectState
    var pendingFree by wState.pendingFreeState
    var pendingDrag by wState.pendingDragState
    var pendingConflict by wState.pendingConflictState
    var pendingCand by wState.pendingCandState
    val pendingLocal by wState.pendingLocalState

    // ウィジェットへ実サイズを通知（リサイズ時に再通知）
    val layoutKey = effective.entries.joinToString(";") {
        "${it.key}:${it.value.col},${it.value.row},${it.value.spanX},${it.value.spanY}"
    } + "|" + landscape + "|" + columns + "|" + unitWdp.toInt() + "x" + unitHdp.toInt() + "|" + s + "|" + widgetPadding
    LaunchedEffect(layoutKey) {
        effective.forEach { (id, r) ->
            val w = (r.spanX * unitWdp - widgetPadding * 2).toInt().coerceAtLeast(40)
            val h = (r.spanY * unitHdp - widgetPadding * 2).toInt().coerceAtLeast(20)
            widgetManager.updateWidgetOptions(id, w, h)
        }
        // 自動配置されたウィジェットはその位置を確定保存する（他のウィジェットが動いて空きができても勝手に移動しない）
        widgetViews.forEach { hv ->
            val id = hv.appWidgetId
            if (dragRects[id] == null && widgetManager.gridRect(id, landscape) == null) {
                effective[id]?.let { widgetManager.setGridRect(id, it, landscape) }
            }
        }
    }

    // 浮遊中の未配置ウィジェットを現在ページの中央へ置き直す（初期配置・回転時の再計算）
    fun placePendingCenter(pid: Int, resetDrag: Boolean = true) {
        if (cellWdp <= 0f || cellHdp <= 0f || unitHpx <= 0f) return
        val minDp = widgetManager.infoMinSizeDp(pid)
        val sx = ceil(minDp.first / cellWdp).toInt().coerceIn(1, columns) * sub
        val maxVRows = if (vPageCount > 1 && metrics.rowsPerVPage > 0) metrics.rowsPerVPage else 8
        val sy = ceil(minDp.second / cellHdp).toInt().coerceIn(1, maxVRows.coerceAtLeast(1)) * sub
        val perPage = columns * sub
        val pg = if (pageCount > 1 && pageWpx > 0f) {
            (hScroll.value / pageWpx).roundToInt().coerceIn(0, pageCount - 1)
        } else 0
        val pageCol0 = pg * perPage
        val c = (pageCol0 + ((perPage - sx) / 2).coerceAtLeast(0)).coerceAtLeast(pageCol0)
        val rawR = ((scrollState.value + viewportHpx / 2f) / unitHpx - sy / 2f).roundToInt().coerceAtLeast(0)
        val r = if (vPageCount > 1 && metrics.perVPageUnits > 0) {
            clampWidgetColToPage(rawR, sy, metrics.perVPageUnits, vPageCount)
        } else rawR
        pendingRect = WidgetGrid(c, r, sx, sy)
        if (resetDrag) {
            pendingFree = Offset.Zero
            pendingCand = null
            pendingConflict = null
        }
    }
    // 追加直後の未配置ウィジェット: 現在表示中のページの見えている範囲の中央に浮かせる
    LaunchedEffect(pendingNewWidget) {
        val pid = pendingNewWidget
        pendingConflict = null
        pendingCand = null
        pendingDrag = false
        pendingFree = Offset.Zero
        dragOverTrash = false
        if (pid == null) {
            pendingRect = null
        } else {
            placePendingCenter(pid, resetDrag = false)
        }
    }
    // 浮遊中に画面を回転したら、新しい列数・ページ幅で中央に置き直す
    LaunchedEffect(landscape, columns) {
        val pid = pendingNewWidget ?: pendingLocal
        if (pid != null && wState.pendingUndoState.value != pid) placePendingCenter(pid)
    }

    var prevPageCount by remember(landscape) { mutableIntStateOf(pageCount) }
    // ページ追加直後は新しいページ（任意位置挿入時はその位置、末尾追加時は末尾）へスライドして見せる
    LaunchedEffect(landscape, pageCount, pageWpx) {
        if (pageCount > prevPageCount && pageWpx > 0f) {
            val requested = HomeOverviewBus.jumpRequest
            if (requested != null) HomeOverviewBus.jumpRequest = null
            val targetPage = (requested ?: (pageCount - 1)).coerceIn(0, pageCount - 1)
            kotlinx.coroutines.delay(80)
            hScroll.animateScrollTo((targetPage * pageWpx).toInt().coerceIn(0, hScroll.maxValue))
        }
        prevPageCount = pageCount
    }
    var prevVPageCount by remember(landscape) { mutableIntStateOf(vPageCount) }
    // 縦ページ追加直後は新しい縦ページへスライドして見せる
    LaunchedEffect(landscape, vPageCount, viewportHpx) {
        if (vPageCount > prevVPageCount && viewportHpx > 0f) {
            kotlinx.coroutines.delay(80)
            scrollState.animateScrollTo(((vPageCount - 1) * viewportHpx).toInt().coerceIn(0, scrollState.maxValue))
        }
        prevVPageCount = vPageCount
    }
    // 横ページはスナップ（遅延なし・スプリング吸着）
    // collectLatest は animateScrollTo による isScrollInProgress=true で自己キャンセル無限ループ(ANR)を起こすため collect を使用
    LaunchedEffect(pageCount, pageWpx) {
        if (pageCount > 1 && pageWpx > 0f) {
            var lastSnapFrom = -1
            snapshotFlow { hScroll.isScrollInProgress }
                .distinctUntilChanged()
                .collect { scrolling ->
                    if (scrolling) {
                        lastSnapFrom = -1
                    } else {
                        val cur = hScroll.value
                        val p = (cur / pageWpx).roundToInt().coerceIn(0, pageCount - 1)
                        val target = (p * pageWpx).roundToInt().coerceIn(0, hScroll.maxValue)
                        if (abs(cur - target) > 1 && cur != lastSnapFrom) {
                            lastSnapFrom = cur
                            try {
                                hScroll.animateScrollTo(
                                    target,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            } catch (e: CancellationException) {
                                if (!coroutineContext.isActive) throw e
                            }
                        }
                    }
                }
        }
    }
    // 縦ページが2枚以上のときは縦方向も1画面単位でスプリング吸着（1枚なら従来の連続スクロール）
    LaunchedEffect(vPageCount, viewportHpx) {
        if (vPageCount > 1 && viewportHpx > 0f) {
            var lastSnapFrom = -1
            snapshotFlow { scrollState.isScrollInProgress }
                .distinctUntilChanged()
                .collect { scrolling ->
                    if (scrolling) {
                        lastSnapFrom = -1
                    } else {
                        val cur = scrollState.value
                        val vp = (cur / viewportHpx).roundToInt().coerceIn(0, vPageCount - 1)
                        val target = (vp * viewportHpx).roundToInt().coerceIn(0, scrollState.maxValue)
                        if (abs(cur - target) > 1 && cur != lastSnapFrom) {
                            lastSnapFrom = cur
                            try {
                                scrollState.animateScrollTo(
                                    target,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            } catch (e: CancellationException) {
                                if (!coroutineContext.isActive) throw e
                            }
                        }
                    }
                }
        }
    }
    // ピンチインのページ俯瞰（オーバービュー）用に現在のレイアウトを書き出す
    val snapshotSig = placements.joinToString(",") { it.second + ":" + it.third[0] + "," + it.third[1] } +
        "|" + effective.values.joinToString(";") { "${it.col},${it.row},${it.spanX},${it.spanY}" } +
        "|" + landscape + "|" + pageCount + "|" + vPageCount + "|" + columns + "|" + rowsMin + "|" + metrics.rowsPerVPage + "|" + sub
    LaunchedEffect(snapshotSig, currentPage, currentVPage) {
        HomeOverviewBus.snapshot = OverviewSnapshot(
            pageCount = pageCount,
            columns = columns,
            rows = computeOverviewRows(rowsMin, placements.maxOfOrNull { it.third[1] }, effective.values, sub),
            sub = sub,
            landscape = landscape,
            currentPage = currentPage,
            items = placements.map { OverviewItem(it.second, it.third[0], it.third[1]) },
            widgets = effective.values.map { OverviewWidget(it.col, it.row, it.spanX, it.spanY) },
            rowsPerVPage = metrics.rowsPerVPage,
            vPageCount = vPageCount,
            currentVPage = currentVPage
        )
    }
    // オーバービューでページをタップされたらそのページへスライド（ページ追加直後は上の pageCount 監視へ委ねる）
    LaunchedEffect(HomeOverviewBus.jumpRequest) {
        if (pageCount > prevPageCount) return@LaunchedEffect
        val pg = HomeOverviewBus.jumpRequest ?: return@LaunchedEffect
        HomeOverviewBus.jumpRequest = null
        val clamped = pg.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        if (pageWpx > 0f) dotScope.launch {
            hScroll.animateScrollTo((clamped * pageWpx).roundToInt().coerceIn(0, hScroll.maxValue))
        }
    }
    LaunchedEffect(HomeOverviewBus.verticalJumpRequest) {
        val vp = HomeOverviewBus.verticalJumpRequest ?: return@LaunchedEffect
        HomeOverviewBus.verticalJumpRequest = null
        val clampedVp = vp.coerceIn(0, (vPageCount - 1).coerceAtLeast(0))
        val target = if (clampedVp <= 0) 0 else (clampedVp * viewportHpx).roundToInt().coerceIn(0, scrollState.maxValue)
        dotScope.launch { scrollState.animateScrollTo(target) }
    }
    // 新しく追加されたウィジェットまで自動スクロールして見えるようにする
    val knownWidgetIds = remember { widgetViews.map { it.appWidgetId }.toMutableList() }
    LaunchedEffect(widgetViews) {
        val ids = widgetViews.map { it.appWidgetId }
        val added = ids.filter { it !in knownWidgetIds }
        knownWidgetIds.clear()
        knownWidgetIds.addAll(ids)
        if (added.isNotEmpty()) {
            val r = added.mapNotNull { effective[it] }.firstOrNull()
            if (r != null) {
                kotlinx.coroutines.delay(150)
                val target = if (vPageCount > 1 && metrics.perVPageUnits > 0 && viewportHpx > 0f) {
                    val vp = (r.row / metrics.perVPageUnits).coerceIn(0, vPageCount - 1)
                    (vp * viewportHpx).roundToInt().coerceIn(0, scrollState.maxValue)
                } else {
                    (r.row * unitHpx).toInt().coerceIn(0, scrollState.maxValue)
                }
                scrollState.animateScrollTo(target)
                // 別ページに置かれた場合はそのページへも横スクロール
                val pg = (r.col / (columns * sub).coerceAtLeast(1)).coerceIn(0, pageCount - 1)
                if (pageCount > 1 && pageWpx > 0f) {
                    val want = (pg * pageWpx).toInt().coerceIn(0, hScroll.maxValue)
                    if (abs(hScroll.value - want) > 4) hScroll.animateScrollTo(want)
                }
            }
        }
    }
}

/** 6秒Undo付きウィジェット削除の共通処理（猶予中の連続削除で前のIDがリークしないよう即確定する） */
internal fun HomeGridWidgetState.scheduleWidgetDelete(
    id: Int,
    savedGrid: WidgetGrid?,
    widgetManager: WidgetHostManager
) {
    val prev = pendingUndoState.value
    if (prev != null && prev != id) {
        if (pendingLocalState.value == prev) {
            pendingLocalState.value = null
            pendingRectState.value = null
        }
        widgetManager.remove(prev)
    }
    pendingUndoState.value = id
    undoDeletedGridState.value = savedGrid?.let { id to it }
    widgetManager.hide(id)
}
