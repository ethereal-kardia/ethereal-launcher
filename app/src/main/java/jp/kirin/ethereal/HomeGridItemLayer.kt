package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull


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
    onFolderClick: (String, AppFolder) -> Unit,
    onDockHover: (Boolean) -> Unit,
    onAddToDock: (String) -> Unit,
    onRemoveHomeApp: (String) -> Unit,
    onRemoveHomeFolder: (Long) -> Unit,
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

    LaunchedEffect(placements) {
        val active = placements.mapTo(HashSet()) { it.second }
        cellCoords.keys.retainAll(active)
        cellOrigins.keys.retainAll(active)
    }

    placements.forEach { (item, itemKey, pos) ->
        key(itemKey) {
        val col = pos[0]
        val row = pos[1]
        val onTap: () -> Unit = {
            when (item) {
                is GridItem.AppItem -> onAppClick(item.app)
                is GridItem.FolderItem -> onFolderClick(item.scope, item.folder)
            }
        }
        val onLong: () -> Unit = {
            when (item) {
                is GridItem.AppItem -> onAppLongPress(item.app)
                is GridItem.FolderItem -> onFolderClick(item.scope, item.folder)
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
        val freeOff = dragFree[itemKey] ?: landOff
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
            Modifier.offset(
                x = animIconXdp.dp,
                y = animIconYdp.dp
            )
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
                .pointerInput(itemKey, cellWpx, cellHpx, landscape, columns, dockBounds) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        onPressedKeyChange(itemKey)
                        var overDockNow = false
                        try {
                        val longPress = awaitLongPressOrCancellation(down.id)
                        if (longPress == null) {
                            // 指が離れていればタップ、押したままならスクロール等なので無視
                            val stillPressed = currentEvent.changes.any { it.id == down.id && it.pressed }
                            if (!stillPressed) onTap()
                        } else {
                            val startPos = dragPositions[itemKey] ?: latestItemPositions[itemKey]
                            if (startPos == null) return@awaitEachGesture
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDragOverTrashChange(false)
                            dragPositions[itemKey] = startPos
                            var accX = 0f
                            var accY = 0f
                            // ドラッグ開始時の指のルート座標（アイコンのセルが動いても座標がブレない基準）
                            val startRootPt = cellCoords[itemKey]?.takeIf { it.isAttached }?.localToRoot(down.position)
                                ?: Offset((cellOrigins[itemKey]?.x ?: 0f) + down.position.x, (cellOrigins[itemKey]?.y ?: 0f) + down.position.y)
                            val startRootX = startRootPt.x
                            val startRootY = startRootPt.y
                            var moved = false
                            var shownPage = if (pageWpx > 0f) (hScroll.value / pageWpx).roundToInt().coerceAtLeast(0) else 0
                            var pageShift = 0
                            // 1回のドラッグでページ追加は1枚まで（端で長押ししても増え続けない）
                            var addedPage = false
                            var edgeArmed = true
                            while (true) {
                                val ev = awaitPointerEvent()
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) break
                                c.consume()
                                // 画面端にアイコンを運ぶと次のページへ自動スクロール（Nova風）
                                val fp = cellCoords[itemKey]?.takeIf { it.isAttached }?.localToRoot(c.position)
                                val fingerX = fp?.x ?: ((cellOrigins[itemKey]?.x ?: 0f) + c.position.x)
                                val fingerY = fp?.y ?: ((cellOrigins[itemKey]?.y ?: 0f) + c.position.y)
                                accX = fingerX - startRootX
                                accY = fingerY - startRootY
                                val overNow = overTrash(fingerX, fingerY)
                                if (overNow && !getDragOverTrash()) hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDragOverTrashChange(overNow)
                                // ドックの上に来たらドックへ追加できる（アイコンだけ・Nova風）
                                val dockHit = !overNow && item is GridItem.AppItem && dockBounds?.contains(Offset(fingerX, fingerY)) == true
                                if (dockHit != overDockNow) {
                                    if (dockHit) hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDockHover(dockHit)
                                    overDockNow = dockHit
                                }
                                val edge = 80f * density
                                val rightX = rootOrigin.x + rootSize.width - edge
                                val leftX = rootOrigin.x + edge
                                // 端に1回入るごとに1ページだけ送る（端をなぞり続けても連続で飛ばないように）
                                if (fingerX > rightX && shownPage < pageCountState.value - 1) {
                                    if (edgeArmed) { edgeArmed = false; shownPage++; pageShift++ }
                                } else if (fingerX > rightX && shownPage >= pageCountState.value - 1) {
                                    // 最終ページの端: 新ページを追加（1ドラッグ1枚まで。追加済みなら連続で増やさない）
                                    if (!addedPage && pageCountState.value < maxPages) {
                                        addedPage = true
                                        addPageState.value()
                                        shownPage++; pageShift++
                                    }
                                } else if (fingerX < leftX && shownPage > 0) {
                                    if (edgeArmed) { edgeArmed = false; shownPage--; pageShift-- }
                                } else if (fingerX < rightX && fingerX > leftX) {
                                    edgeArmed = true
                                }
                                if (pageWpx > 0f) {
                                    val want = (shownPage * pageWpx).toInt().coerceIn(0, hScroll.maxValue)
                                    if (abs(hScroll.value - want) > 4) {
                                        dotScope.launch { hScroll.animateScrollTo(want) }
                                    }
                                }
                                val rawCol = startPos.first + (accX / cellWpx).roundToInt() + pageShift * columns
                                val nc = rawCol.coerceIn(0, columns * pageCountState.value - 1)
                                val nr = (startPos.second + (accY / cellHpx).roundToInt()).coerceAtLeast(0)
                                if (abs(accX) > cellWpx * 0.25f || abs(accY) > cellHpx * 0.25f) moved = true
                                if (nc != startPos.first || nr != startPos.second) moved = true
                                // グリッドにスナップさせず指に自由に追従（ページを跨いだ分はオフセットで補正）
                                dragFree[itemKey] = Offset(accX + pageShift * pageWpx, accY)
                            }
                            val cur = run {
                                val rawCol = startPos.first + (accX / cellWpx).roundToInt() + pageShift * columns
                                val c0 = rawCol.coerceIn(0, columns * pageCountState.value - 1)
                                val r0 = (startPos.second + (accY / cellHpx).roundToInt()).coerceAtLeast(0)
                                c0 to r0
                            }
                            dragFree.remove(itemKey)
                            val droppedOnTrash = getDragOverTrash()
                            onDragOverTrashChange(false)
                            val droppedOnDock = overDockNow && !droppedOnTrash && item is GridItem.AppItem
                            if (overDockNow) onDockHover(false)
                            if (!moved) {
                                dragPositions.remove(itemKey)
                                onLong()
                            } else if (droppedOnDock) {
                                // ドックの上にドロップ→ホームから外してドックへ追加
                                dragPositions.remove(itemKey)
                                HomeLayoutStore.clear(ctx, itemKey, landscape)
                                HomeLayoutStore.clear(ctx, itemKey, !landscape)
                                onAddToDock((item as GridItem.AppItem).app.component.flattenToString())
                            } else if (droppedOnTrash) {
                                // ゴミ箱へドロップ→ホームから外す（Nova風）
                                dragPositions.remove(itemKey)
                                HomeLayoutStore.clearBoth(ctx, itemKey)
                                when (item) {
                                    is GridItem.AppItem -> onRemoveHomeApp(item.app.component.flattenToString())
                                    is GridItem.FolderItem -> onRemoveHomeFolder(item.folder.id)
                                }
                            } else if (item is GridItem.AppItem && latestItemPositions.entries.any { (k, p) -> k != itemKey && p.first == cur.first && p.second == cur.second && (k.startsWith("app:") || k.startsWith("folder:")) }) {
                                // 別のアイコンの上にドロップ→フォルダ作成 / フォルダなら中へ追加（Nova風）
                                val target = latestItemPositions.entries.firstOrNull { (k, p) -> k != itemKey && p.first == cur.first && p.second == cur.second && (k.startsWith("app:") || k.startsWith("folder:")) }?.key ?: ""
                                dragPositions.remove(itemKey)
                                HomeLayoutStore.clear(ctx, itemKey, landscape)
                                HomeLayoutStore.clear(ctx, itemKey, !landscape)
                                onDropOnItem(item.app.component.flattenToString(), target)
                            } else {
                                // アイコンはセル単位位置。ウィジェットのサブ単位矩形と重なるか（セルが矩形に重なるか）
                                val isBusy: (Pair<Int, Int>) -> Boolean = { cc ->
                                    latestRects.any { (_, o) ->
                                        o.col < (cc.first + 1) * sub && o.col + o.spanX > cc.first * sub &&
                                            o.row < (cc.second + 1) * sub && o.row + o.spanY > cc.second * sub
                                    } || latestItemPositions.any { (k, p) ->
                                        k != itemKey && p.first == cc.first && p.second == cc.second
                                    }
                                }
                                dragPositions.remove(itemKey)
                                if (!isBusy(cur)) {
                                    HomeLayoutStore.setPosition(ctx, itemKey, cur.first, cur.second, landscape)
                                } else {
                                    // 重なったら同じページ内の一番近い空きマスへ（置けないで戻るのを減らす・Nova風）
                                    val pageStart = (cur.first / columns) * columns
                                    var bestC = -1
                                    var bestR = -1
                                    var bestD = Int.MAX_VALUE
                                    for (r in 0 until 40) {
                                        for (c in pageStart until pageStart + columns) {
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
                            onPressedKeyChange(null)
                            dragPositions.remove(itemKey)
                            dragFree.remove(itemKey)
                            onDragOverTrashChange(false)
                            if (overDockNow) onDockHover(false)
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
                    maxIconDp = (cellWdp - 12).toInt(),
                    interactive = false
                )
            }
        }
        }
    }
}
