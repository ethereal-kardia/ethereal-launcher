package jp.kirin.ethereal

import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch


/**
 * ホームグリッドのアプリ/フォルダ配置＆長押しドラッグレイヤー。
 * 離指着地スプリング・ページ端自動送り・ドック/ゴミ箱/フォルダ重ねドロップを担う。
 */
@Composable
internal fun HomeGridItemLayer(
    placements: List<Triple<GridItem, String, IntArray>>,
    metrics: HomeGridMetrics,
    ctx: Context,
    landscape: Boolean,
    labelsVisible: Boolean,
    scale: Int,
    appsByKey: Map<String, AppEntry>,
    dockBounds: Rect?,
    hScroll: ScrollState,
    scrollState: ScrollState,
    rootOrigin: Offset,
    rootSize: IntSize,
    homeDrop: HomeDropRequest?,
    dropMemo: IntArray,
    dropAnim: Animatable<Float, *>,
    pageCountState: androidx.compose.runtime.State<Int>,
    vPageCountState: androidx.compose.runtime.State<Int>,
    viewportHpxState: androidx.compose.runtime.State<Float>,
    addPageState: androidx.compose.runtime.State<() -> Unit>,
    maxPages: Int,
    dotScope: kotlinx.coroutines.CoroutineScope,
    hapticFeedback: androidx.compose.ui.hapticfeedback.HapticFeedback,
    latestRects: Map<Int, WidgetGrid>,
    latestItemPositions: Map<String, Pair<Int, Int>>,
    dragPositions: MutableMap<String, Pair<Int, Int>>,
    dragFree: MutableMap<String, Offset>,
    cellCoords: MutableMap<String, androidx.compose.ui.layout.LayoutCoordinates>,
    cellOrigins: MutableMap<String, Offset>,
    pressedKey: String?,
    onPressedKeyChange: (String?) -> Unit,
    getDragOverTrash: () -> Boolean,
    onDragOverTrashChange: (Boolean) -> Unit,
    overTrash: (Float, Float) -> Boolean,
    onAppClick: (AppEntry) -> Unit,
    onAppLongPress: (AppEntry) -> Unit,
    onShortcutLongPress: (PinnedShortcut) -> Unit = {},
    onFolderClick: (String, AppFolder) -> Unit,
    onDockHover: (Boolean) -> Unit,
    onAddToDock: (String, Offset) -> Unit,
    onRemoveHomeApp: (String) -> Unit,
    onRemoveHomeFolder: (String, Long) -> Unit,
    onRemoveHomeShortcut: (String) -> Unit = {},
    onDropOnItem: (String, String) -> Unit
) {
    val s = scale
    val columns = metrics.columns
    val sub = metrics.sub
    val density = metrics.density
    val cellWdp = metrics.cellWdp
    val cellHdp = metrics.cellHdp
    val cellWpx = metrics.cellWpx
    val cellHpx = metrics.cellHpx
    val pageWpx = metrics.pageWpx
    fun cellColXdp(col: Int): Float = metrics.cellColXdp(col)
    fun cellColXpx(col: Int): Float = metrics.cellColXpx(col)

    val metricsState = rememberUpdatedState(metrics)
    val dragStartScroll = remember(landscape) { mutableStateMapOf<String, Offset>() }
    val rootOriginState = rememberUpdatedState(rootOrigin)
    val rootSizeState = rememberUpdatedState(rootSize)
    val dockBoundsState = rememberUpdatedState(dockBounds)
    val overTrashState = rememberUpdatedState(overTrash)
    val getDragOverTrashState = rememberUpdatedState(getDragOverTrash)
    val onDragOverTrashChangeState = rememberUpdatedState(onDragOverTrashChange)
    val onPressedKeyChangeState = rememberUpdatedState(onPressedKeyChange)
    val onAppClickState = rememberUpdatedState(onAppClick)
    val onAppLongPressState = rememberUpdatedState(onAppLongPress)
    val onShortcutLongPressState = rememberUpdatedState(onShortcutLongPress)
    val onFolderClickState = rememberUpdatedState(onFolderClick)
    val onDockHoverState = rememberUpdatedState(onDockHover)
    val onAddToDockState = rememberUpdatedState(onAddToDock)
    val onRemoveHomeAppState = rememberUpdatedState(onRemoveHomeApp)
    val onRemoveHomeFolderState = rememberUpdatedState(onRemoveHomeFolder)
    val onRemoveHomeShortcutState = rememberUpdatedState(onRemoveHomeShortcut)
    val onDropOnItemState = rememberUpdatedState(onDropOnItem)

    LaunchedEffect(placements) {
        val active = placements.mapTo(HashSet()) { it.second }
        cellCoords.keys.retainAll(active)
        cellOrigins.keys.retainAll(active)
    }

    placements.forEach { (item, itemKey, pos) ->
        key(itemKey) {
        val itemState = rememberUpdatedState(item)
        val col = pos[0]
        val row = pos[1]
        val onTap: () -> Unit = {
            when (val curItem = itemState.value) {
                is GridItem.AppItem -> onAppClickState.value(curItem.app)
                is GridItem.FolderItem -> onFolderClickState.value(curItem.scope, curItem.folder)
                is GridItem.ShortcutItem -> PinnedShortcutStore.launch(ctx, curItem.shortcut)
            }
        }
        val onLong: () -> Unit = {
            when (val curItem = itemState.value) {
                is GridItem.AppItem -> onAppLongPressState.value(curItem.app)
                is GridItem.FolderItem -> onFolderClickState.value(curItem.scope, curItem.folder)
                is GridItem.ShortcutItem -> onShortcutLongPressState.value(curItem.shortcut)
            }
        }
        val lifted = dragPositions.containsKey(itemKey)
        // 押し込みは少し縮む、長押しドラッグ中は持ち上がって大きく＋最前面
        val pressScale by animateFloatAsState(
            targetValue = if (lifted) 1.12f else if (pressedKey == itemKey) 0.90f else 1f,
            label = "itemPressScale"
        )
        // ドックから引き出した直後は指を離した位置から着地マスまで滑らせる
        val landOff = if (homeDrop != null && itemKey == homeDrop.itemKey && dropMemo[0] >= 0) {
            val cellRoot = Offset(
                rootOrigin.x + cellColXpx(dropMemo[0]) - hScroll.value,
                rootOrigin.y + dropMemo[1] * cellHpx - scrollState.value
            )
            (homeDrop.pos - cellRoot) * dropAnim.value
        } else Offset.Zero
        val rawFree = dragFree[itemKey]
        val startScr = dragStartScroll[itemKey]
        val freeOff = if (lifted && rawFree != null && startScr != null) {
            Offset(
                rawFree.x + (hScroll.value - startScr.x),
                rawFree.y + (scrollState.value - startScr.y)
            )
        } else rawFree ?: landOff
        val targetIconXdp = cellColXdp(col) + freeOff.x / density
        val targetIconYdp = cellHdp * row + freeOff.y / density
        val animIconXdp by animateFloatAsState(
            targetValue = targetIconXdp,
            animationSpec = if (lifted) snap() else spring(dampingRatio = 0.78f, stiffness = 520f),
            label = "iconLandX"
        )
        val animIconYdp by animateFloatAsState(
            targetValue = targetIconYdp,
            animationSpec = if (lifted) snap() else spring(dampingRatio = 0.78f, stiffness = 520f),
            label = "iconLandY"
        )
        Box(
            Modifier.offset {
                androidx.compose.ui.unit.IntOffset((animIconXdp * density).roundToInt(), (animIconYdp * density).roundToInt())
            }
                .width(cellWdp.dp).height(cellHdp.dp)
                .zIndex(if (lifted) 1f else 0f)
                .graphicsLayer {
                    scaleX = pressScale; scaleY = pressScale
                    shadowElevation = if (lifted) 8f * density else 0f
                    shape = RoundedCornerShape(14.dp)
                    clip = false
                }
                .onGloballyPositioned { cellOrigins[itemKey] = it.localToRoot(Offset.Zero); cellCoords[itemKey] = it }
                .background(
                    if (dragPositions.containsKey(itemKey)) Color.White.copy(alpha = 0.18f) else Color.Transparent,
                    RoundedCornerShape(12.dp)
                )
                .pointerInput(itemKey, landscape) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        onPressedKeyChangeState.value(itemKey)
                        var overDockNow = false
                        try {
                        val longPress = awaitLongPressOrCancellation(down.id)
                        if (longPress == null) {
                            // 指が離れていればタップ、押したままならスクロール等なので無視
                            val stillPressed = currentEvent.changes.any { it.id == down.id && it.pressed }
                            if (!stillPressed) onTap()
                        } else {
                            val initMetrics = metricsState.value
                            val startPos = dragPositions[itemKey] ?: latestItemPositions[itemKey]
                            if (startPos == null || initMetrics.cellWpx <= 0f || initMetrics.cellHpx <= 0f) return@awaitEachGesture
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDragOverTrashChangeState.value(false)
                            dragPositions[itemKey] = startPos
                            dragStartScroll[itemKey] = Offset(hScroll.value.toFloat(), scrollState.value.toFloat())
                            var accX = 0f
                            var accY = 0f
                            // ドラッグ開始時の指のルート座標（アイコンのセルが動いても座標がブレない基準）
                            val startRootPt = cellCoords[itemKey]?.takeIf { it.isAttached }?.localToRoot(down.position)
                                ?: Offset((cellOrigins[itemKey]?.x ?: 0f) + down.position.x, (cellOrigins[itemKey]?.y ?: 0f) + down.position.y)
                            val startRootX = startRootPt.x
                            val startRootY = startRootPt.y
                            var moved = false
                            var shownPage = if (initMetrics.pageWpx > 0f) (hScroll.value / initMetrics.pageWpx).roundToInt().coerceAtLeast(0) else 0
                            var lastAnimatedPage = shownPage
                            var pageShift = 0
                            val startScrollY = scrollState.value
                            val initVpHpx = viewportHpxState.value
                            var shownVPage = if (vPageCountState.value > 1 && initVpHpx > 0f) (startScrollY / initVpHpx).roundToInt().coerceAtLeast(0) else 0
                            var lastAnimatedVPage = shownVPage
                            val edgePx = EDGE_PAGE_TURN_ZONE_DP * initMetrics.density
                            val initOrigin = rootOriginState.value
                            val initSize = rootSizeState.value
                            // 端の列から掴んだ直後に勝手にページが飛ばないよう、開始位置で武装状態を初期化
                            var edgeTurnState = initialEdgePageTurnState(
                                startFingerX = startRootX,
                                rootLeft = initOrigin.x,
                                rootWidth = initSize.width.toFloat(),
                                edgePx = edgePx
                            )
                            var vEdgeTurnState = initialEdgePageTurnState(
                                startFingerX = startRootY,
                                rootLeft = initOrigin.y,
                                rootWidth = initSize.height.toFloat(),
                                edgePx = edgePx
                            )
                            var lastFingerX = startRootX
                            var lastFingerY = startRootY
                            var released = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) {
                                    released = true
                                    break
                                }
                                c.consume()
                                // 画面端にアイコンを運ぶと次のページへ自動スクロール（Nova風）
                                val fp = cellCoords[itemKey]?.takeIf { it.isAttached }?.localToRoot(c.position)
                                val fingerX = fp?.x ?: ((cellOrigins[itemKey]?.x ?: 0f) + c.position.x)
                                val fingerY = fp?.y ?: ((cellOrigins[itemKey]?.y ?: 0f) + c.position.y)
                                lastFingerX = fingerX
                                lastFingerY = fingerY
                                accX = fingerX - startRootX
                                accY = fingerY - startRootY
                                val overNow = overTrashState.value(fingerX, fingerY)
                                if (overNow && !getDragOverTrashState.value()) hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDragOverTrashChangeState.value(overNow)
                                val curItemNow = itemState.value
                                // ドックの上に来たらドックへ追加できる（アイコンだけ・Nova風）
                                val dockHit = !overNow && curItemNow is GridItem.AppItem && dockBoundsState.value?.contains(Offset(fingerX, fingerY)) == true
                                if (dockHit != overDockNow) {
                                    if (dockHit) hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDockHoverState.value(dockHit)
                                    overDockNow = dockHit
                                }
                                val rOrigin = rootOriginState.value
                                val rSize = rootSizeState.value
                                val turnStep = stepEdgePageTurn(
                                    state = edgeTurnState,
                                    fingerX = fingerX,
                                    rootLeft = rOrigin.x,
                                    rootWidth = rSize.width.toFloat(),
                                    edgePx = edgePx,
                                    nowMs = c.uptimeMillis,
                                    shownPage = shownPage,
                                    pageCount = pageCountState.value,
                                    maxPages = maxPages
                                )
                                edgeTurnState = turnStep.next
                                if (turnStep.shouldAddPage) {
                                    addPageState.value()
                                }
                                if (turnStep.pageDelta != 0) {
                                    shownPage += turnStep.pageDelta
                                    pageShift += turnStep.pageDelta
                                }
                                val mNow = metricsState.value
                                val curPageWpx = mNow.pageWpx
                                if (curPageWpx > 0f && shownPage != lastAnimatedPage) {
                                    lastAnimatedPage = shownPage
                                    val targetPg = shownPage
                                    val waitForAdd = turnStep.shouldAddPage
                                    dotScope.launch {
                                        if (waitForAdd) kotlinx.coroutines.delay(80)
                                        val pw = metricsState.value.pageWpx
                                        val want = (targetPg * pw).toInt().coerceIn(0, hScroll.maxValue)
                                        hScroll.animateScrollTo(want)
                                    }
                                }
                                val vPagesNow = vPageCountState.value
                                val vpHpxNow = viewportHpxState.value
                                if (vPagesNow > 1 && vpHpxNow > 0f && !overNow && !dockHit) {
                                    val vStep = stepEdgePageTurn(
                                        state = vEdgeTurnState,
                                        fingerX = fingerY,
                                        rootLeft = rOrigin.y,
                                        rootWidth = rSize.height.toFloat(),
                                        edgePx = edgePx,
                                        nowMs = c.uptimeMillis,
                                        shownPage = shownVPage,
                                        pageCount = vPagesNow,
                                        maxPages = vPagesNow
                                    )
                                    vEdgeTurnState = vStep.next
                                    if (vStep.pageDelta != 0) {
                                        shownVPage = (shownVPage + vStep.pageDelta).coerceIn(0, vPagesNow - 1)
                                    }
                                    if (shownVPage != lastAnimatedVPage) {
                                        lastAnimatedVPage = shownVPage
                                        val wantY = (shownVPage * vpHpxNow).toInt().coerceIn(0, scrollState.maxValue)
                                        dotScope.launch { scrollState.animateScrollTo(wantY) }
                                    }
                                }
                                val scrollDeltaY = (scrollState.value - startScrollY).toFloat()
                                val safeCellW = mNow.cellWpx.coerceAtLeast(1f)
                                val safeCellH = mNow.cellHpx.coerceAtLeast(1f)
                                val rawCol = startPos.first + (accX / safeCellW).roundToInt() + pageShift * mNow.columns
                                val nc = rawCol.coerceIn(0, (mNow.columns * pageCountState.value - 1).coerceAtLeast(0))
                                val maxRowIdx = if (vPagesNow > 1 && mNow.rowsPerVPage > 0) mNow.rowsPerVPage * vPagesNow - 1 else Int.MAX_VALUE
                                val nr = (startPos.second + ((accY + scrollDeltaY) / safeCellH).roundToInt()).coerceIn(0, maxRowIdx)
                                if (abs(accX) > safeCellW * 0.25f || abs(accY + scrollDeltaY) > safeCellH * 0.25f) moved = true
                                if (nc != startPos.first || nr != startPos.second) moved = true
                                // グリッドにスナップさせず指に自由に追従（スクロール差分は描画側でリアルタイム加算）
                                dragFree[itemKey] = Offset(accX, accY)
                            }
                            if (!released) return@awaitEachGesture
                            val mEnd = metricsState.value
                            val finalScrollDeltaY = (scrollState.value - startScrollY).toFloat()
                            val cur = run {
                                val safeCellW = mEnd.cellWpx.coerceAtLeast(1f)
                                val safeCellH = mEnd.cellHpx.coerceAtLeast(1f)
                                val rawCol = startPos.first + (accX / safeCellW).roundToInt() + pageShift * mEnd.columns
                                val c0 = rawCol.coerceIn(0, (mEnd.columns * pageCountState.value - 1).coerceAtLeast(0))
                                val vPagesEnd = vPageCountState.value
                                val maxRowEnd = if (vPagesEnd > 1 && mEnd.rowsPerVPage > 0) mEnd.rowsPerVPage * vPagesEnd - 1 else Int.MAX_VALUE
                                val r0 = (startPos.second + ((accY + finalScrollDeltaY) / safeCellH).roundToInt()).coerceIn(0, maxRowEnd)
                                c0 to r0
                            }
                            dragFree.remove(itemKey)
                            dragStartScroll.remove(itemKey)
                            val curItemEnd = itemState.value
                            val droppedOnTrash = getDragOverTrashState.value()
                            onDragOverTrashChangeState.value(false)
                            val droppedOnDock = overDockNow && !droppedOnTrash && curItemEnd is GridItem.AppItem
                            if (overDockNow) onDockHoverState.value(false)
                            if (!moved) {
                                dragPositions.remove(itemKey)
                                onLong()
                            } else if (droppedOnDock) {
                                // ドック満杯時に座標が消えないよう、ホームからの削除と座標クリアはドック追加成功後に呼び出し側で行う
                                dragPositions.remove(itemKey)
                                onAddToDockState.value((curItemEnd as GridItem.AppItem).app.component.flattenToString(), Offset(lastFingerX, lastFingerY))
                            } else if (droppedOnTrash) {
                                // ゴミ箱へドロップ→ホームから外す（Nova風）
                                dragPositions.remove(itemKey)
                                HomeLayoutStore.clear(ctx, itemKey, landscape)
                                when (curItemEnd) {
                                    is GridItem.AppItem -> onRemoveHomeAppState.value(curItemEnd.app.component.flattenToString())
                                    is GridItem.FolderItem -> onRemoveHomeFolderState.value(curItemEnd.scope, curItemEnd.folder.id)
                                    is GridItem.ShortcutItem -> onRemoveHomeShortcutState.value(curItemEnd.shortcut.key)
                                }
                            } else if (curItemEnd is GridItem.AppItem && latestItemPositions.entries.any { (k, p) -> k != itemKey && p.first == cur.first && p.second == cur.second && (k.startsWith("app:") || k.startsWith("folder:") || k.startsWith("dfolder:")) }) {
                                // 別のアイコンの上にドロップ→フォルダ作成 / フォルダなら中へ追加（Nova風）
                                val target = latestItemPositions.entries.firstOrNull { (k, p) -> k != itemKey && p.first == cur.first && p.second == cur.second && (k.startsWith("app:") || k.startsWith("folder:") || k.startsWith("dfolder:")) }?.key ?: ""
                                dragPositions.remove(itemKey)
                                HomeLayoutStore.clear(ctx, itemKey, landscape)
                                onDropOnItemState.value(curItemEnd.app.component.flattenToString(), target)
                            } else {
                                // アイコンはセル単位位置。ウィジェットのサブ単位矩形と重なるか（セルが矩形に重なるか）
                                val endSub = mEnd.sub
                                val endCols = mEnd.columns
                                val isBusy: (Pair<Int, Int>) -> Boolean = { cc ->
                                    latestRects.any { (_, o) ->
                                        o.col < (cc.first + 1) * endSub && o.col + o.spanX > cc.first * endSub &&
                                            o.row < (cc.second + 1) * endSub && o.row + o.spanY > cc.second * endSub
                                    } || latestItemPositions.any { (k, p) ->
                                        k != itemKey && p.first == cc.first && p.second == cc.second
                                    }
                                }
                                dragPositions.remove(itemKey)
                                if (!isBusy(cur)) {
                                    HomeLayoutStore.setPosition(ctx, itemKey, cur.first, cur.second, landscape)
                                } else {
                                    // 重なったら同じページ内の一番近い空きマスへ（縦複数ページ時は総行数の範囲内に制限）
                                    val pageStart = (cur.first / endCols) * endCols
                                    val vPagesEnd = vPageCountState.value
                                    val maxSearchRow = if (vPagesEnd > 1 && mEnd.rowsPerVPage > 0) {
                                        (mEnd.rowsPerVPage * vPagesEnd - 1).coerceAtLeast(0)
                                    } else 39
                                    var bestC = -1
                                    var bestR = -1
                                    var bestD = Int.MAX_VALUE
                                    for (r in 0..maxSearchRow) {
                                        for (c in pageStart until pageStart + endCols) {
                                            if (!isBusy(c to r)) {
                                                val d = kotlin.math.abs(c - cur.first) + kotlin.math.abs(r - cur.second)
                                                if (d < bestD) { bestD = d; bestC = c; bestR = r }
                                            }
                                        }
                                    }
                                    if (bestC >= 0) {
                                        HomeLayoutStore.setPosition(ctx, itemKey, bestC, bestR, landscape)
                                    }
                                }
                            }
                        }
                        } finally {
                            onPressedKeyChangeState.value(null)
                            dragPositions.remove(itemKey)
                            dragFree.remove(itemKey)
                            dragStartScroll.remove(itemKey)
                            onDragOverTrashChangeState.value(false)
                            if (overDockNow) onDockHoverState.value(false)
                        }
                    }
                },
            contentAlignment = Alignment.TopCenter
        ) {
            when (item) {
                is GridItem.AppItem -> AppCell(
                    item.app,
                    onLongPress = onAppLongPress,
                    onLaunch = onAppClick,
                    showLabel = labelsVisible,
                    scale = s,
                    maxIconDp = (cellWdp - 8).toInt(),
                    interactive = false
                )
                is GridItem.FolderItem -> FolderCell(
                    folder = item.folder,
                    appsByKey = appsByKey,
                    onOpen = { onFolderClick(item.scope, item.folder) },
                    showLabel = labelsVisible,
                    scale = s,
                    maxIconDp = (cellWdp - 4).toInt(),
                    interactive = false
                )
                is GridItem.ShortcutItem -> PinnedShortcutCell(
                    shortcut = item.shortcut,
                    ctx = ctx,
                    showLabel = labelsVisible,
                    scale = s,
                    maxIconDp = (cellWdp - 8).toInt()
                )
            }
        }
        }
    }
}
