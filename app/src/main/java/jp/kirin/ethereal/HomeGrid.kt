package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * ホームのグリッドキャンバス。アイコン・フォルダ・ウィジェットを同じマス目上に配置する。
 * ウィジェットは左上ハンドルで移動、右下ハンドルでスパン単位のリサイズ。位置はWidgetHostManagerに永続化。
 * アプリ/フォルダはウィジェットが占有していないマスへ行優先で自動整列する。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeGrid(
    entries: List<GridItem>,
    appsByKey: Map<String, AppEntry>,
    ctx: Context,
    columns: Int,
    rowsMin: Int,
    labelsVisible: Boolean,
    scale: Int,
    widgetPadding: Int,
    subgridStep: Int,
    widgetViews: List<AppWidgetHostView>,
    widgetManager: WidgetHostManager,
    modifier: Modifier = Modifier,
    pendingNewWidget: Int? = null,
    onNewWidgetPlaced: () -> Unit = {},
    // Back キーで浮遊ウィジェットの配置をやめるときの破棄通知（LauncherUi が remove する）
    onCancelNewWidget: () -> Unit = {},
    // アイコン配置リセットなどで placements を再計算させるキー（値を使わずパラメータ変更を伝えるだけ）
    layoutResetTick: Int = 0,
    onAppClick: (AppEntry) -> Unit,
    onAppLongPress: (AppEntry) -> Unit,
    onShortcutLongPress: (PinnedShortcut) -> Unit = {},
    onFolderClick: (String, AppFolder) -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onWidgetsChanged: () -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onDrawerPull: (Float) -> Unit = {},
    homeDrop: HomeDropRequest? = null,
    onEmptyLongPress: () -> Unit = {},
    dockBounds: Rect? = null,
    onAddToDock: (String, Offset) -> Unit = { _, _ -> },
    onDropOnItem: (String, String) -> Unit = { _, _ -> },
    onDockHover: (Boolean) -> Unit = {},
    onAddPage: () -> Unit = {},
    maxPages: Int = 5,
    onRemoveHomeApp: (String) -> Unit = {},
    onRemoveHomeFolder: (String, Long) -> Unit = { _, _ -> },
    onRemoveHomeShortcut: (String) -> Unit = {},
    pages: Int = 1,
    verticalPages: Int = 1,
    landscape: Boolean = false,
    scrollStateIn: ScrollState? = null
) {
    val s = scale.coerceIn(SettingsStore.MIN_ICON_SCALE, SettingsStore.MAX_ICON_SCALE)
    val idx = (s - SettingsStore.MIN_ICON_SCALE).coerceIn(0, 6)
    val iconDp = listOf(22, 28, 36, 44, 52, 62, 72)[idx]
    val baseCellHdp = homeCellHeightDp(iconDp)
    val density = LocalDensity.current.density

    // pointerInput はページ数変化で再起動させないため、最新値を State 経由で読む
    val pageCountState = rememberUpdatedState(pages.coerceIn(SettingsStore.MIN_HOME_PAGES, SettingsStore.MAX_HOME_PAGES))
    val addPageState = rememberUpdatedState(onAddPage)
    // pointerInput コルーチンに古いラムダを掴ませない（設定OFFの反映に必要）
    val openDrawerCb = rememberUpdatedState(onOpenDrawer)
    val drawerPullCb = rememberUpdatedState(onDrawerPull)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageCount = pages.coerceIn(SettingsStore.MIN_HOME_PAGES, SettingsStore.MAX_HOME_PAGES)
        val vPageCount = verticalPages.coerceIn(SettingsStore.MIN_HOME_PAGES, SettingsStore.MAX_HOME_PAGES)
        val totalCols = columns * pageCount
        val viewportWdp = maxWidth
        val cellWdp = max(1f, ((maxWidth - 16.dp) / columns).value)
        var rootSize by remember { mutableStateOf(IntSize.Zero) }
        val fallbackVpHdp = (maxHeight.value - if (pageCount > 1) 28f else 0f).coerceAtLeast(1f)
        val viewportHdp = if (rootSize.height > 0 && density > 0f) rootSize.height / density else fallbackVpHdp
        val viewportHpx = if (rootSize.height > 0) rootSize.height.toFloat() else fallbackVpHdp * density
        val vLayoutPre = computeVerticalPageLayout(vPageCount, viewportHdp, baseCellHdp, rowsMin, rowsMin)
        val sub = GRID_SUB
        val step = subgridStep.coerceIn(1, sub)
        val metrics = HomeGridMetrics(
            viewportWdp = viewportWdp.value,
            cellWdp = cellWdp,
            cellHdp = vLayoutPre.cellHdp,
            columns = columns,
            pageCount = pageCount,
            totalCols = totalCols,
            sub = sub,
            step = step,
            density = density,
            vPageCount = vPageCount,
            rowsPerVPage = vLayoutPre.rowsPerPage
        )
        val cellHpx = metrics.cellHpx
        val pageWpx = metrics.pageWpx
        val latestRects = remember { mutableMapOf<Int, WidgetGrid>() }
        val latestColumns = remember { intArrayOf(totalCols * sub) }
        latestColumns[0] = totalCols * sub
        val iconCells = remember { HashSet<Long>() }
        val wState = rememberHomeGridWidgetState(latestRects, latestColumns, iconCells)
        val dragRects = wState.dragRects
        val dragLastCand = remember { mutableMapOf<Int, WidgetGrid>() }

        var editingWidget by wState.editingWidgetState
        var pendingGridUndo by wState.pendingGridUndoState
        var pendingUndo by wState.pendingUndoState
        var undoDeletedGrid by wState.undoDeletedGridState
        var dragOverTrash by wState.dragOverTrashState
        val draggingWidget by wState.draggingWidgetState
        val widgetTouchActive by wState.widgetTouchActiveState
        var lockedMenuWidget by wState.lockedMenuWidgetState
        var pendingRect by wState.pendingRectState
        var pendingFree by wState.pendingFreeState
        var pendingDrag by wState.pendingDragState
        var pendingConflict by wState.pendingConflictState
        var pendingCand by wState.pendingCandState
        var pendingLocal by wState.pendingLocalState
        var lockTick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        var rootOrigin by remember { mutableStateOf(Offset.Zero) }
        var vpOrigin by remember { mutableStateOf(Offset.Zero) }
        val hapticFeedback = LocalHapticFeedback.current
        val emptyTapMemory = remember { LongArray(1) }
        var pressedKey by remember { mutableStateOf<String?>(null) }

        HomeGridUndoAndBackEffects(
            wState = wState,
            widgetManager = widgetManager,
            pendingNewWidget = pendingNewWidget,
            onCancelNewWidget = onCancelNewWidget,
            onWidgetsChanged = onWidgetsChanged
        )
        // アイコン/フォルダのドラッグ中位置と最新配置
        val dragPositions = remember { mutableStateMapOf<String, Pair<Int, Int>>() }
        // ドラッグ中のピクセル単位の指追従オフセット（離した時にグリッドへスナップ）
        val dragFree = remember { mutableStateMapOf<String, Offset>() }
        LaunchedEffect(landscape, layoutResetTick) {
            dragRects.clear(); dragLastCand.clear(); dragPositions.clear(); dragFree.clear(); wState.dragFreeW.clear()
            wState.draggingWidgetState.value = null; wState.resizingWidgetState.value = null; dragOverTrash = false
        }
        // アイコンのレイアウト座標（スケール込みの正しいルート座標変換に使う）
        val cellCoords = remember { mutableStateMapOf<String, androidx.compose.ui.layout.LayoutCoordinates>() }
        val latestItemPositions = remember { mutableMapOf<String, Pair<Int, Int>>() }
        val cellOrigins = remember { mutableMapOf<String, Offset>() }

        val fallbackScroll = rememberScrollState()
        val scrollState = scrollStateIn ?: fallbackScroll
        val hScroll = rememberScrollState()
        // 現在表示中のページ（新規ウィジェットの自動配置先に使う）
        val currentPage by remember(pageWpx, pageCount) {
            derivedStateOf {
                if (pageCount > 1 && pageWpx > 0f) (hScroll.value / pageWpx).roundToInt().coerceIn(0, pageCount - 1) else 0
            }
        }
        fun displaceOnDrop(selfId: Int, selfCand: WidgetGrid): Boolean {
            val pid = findConflictPartner(selfCand, selfId, latestRects) ?: return false
            val partnerRect = latestRects[pid] ?: return false
            val iconCells = latestItemPositions.values.mapTo(HashSet()) { (c, r) -> cellKey(r, c) }
            val spot = findDisplaceSpot(
                selfId, selfCand, pid, partnerRect, latestColumns[0], latestRects, sub,
                perPageUnits = metrics.perPageUnits,
                iconCells = iconCells, perVPageUnits = metrics.perVPageUnits, vPageCount = metrics.vPageCount
            ) ?: return false
            dragRects[pid] = spot
            widgetManager.setGridRect(pid, spot, landscape)
            dragRects[selfId] = selfCand
            widgetManager.setGridRect(selfId, selfCand, landscape)
            return true
        }

        val dropMemo = remember(homeDrop?.serial) { intArrayOf(-1, -1) }
        val dropAnim = remember(homeDrop?.serial) { Animatable(1f) }
        LaunchedEffect(homeDrop?.serial) {
            if (homeDrop != null) dropAnim.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
        }
        LaunchedEffect(homeDrop?.serial) {
            val d = homeDrop
            if (d != null && dropMemo[0] >= 0) {
                HomeLayoutStore.setPosition(ctx, d.itemKey, dropMemo[0], dropMemo[1], landscape)
            }
        }
        val dropCol0 = homeDrop?.let { d ->
            metrics.cellColFromXpx(d.pos.x - rootOrigin.x + hScroll.value)
        } ?: 0
        val dropRow0 = homeDrop?.let { d ->
            ((d.pos.y - rootOrigin.y + scrollState.value) / cellHpx).toInt().coerceAtLeast(0)
        } ?: 0

        val layoutRes = computeHomeGridLayout(
            ctx = ctx, entries = entries, widgetViews = widgetViews, widgetManager = widgetManager,
            metrics = metrics, rowsMin = rowsMin, landscape = landscape, currentPage = currentPage,
            pendingNewWidget = pendingNewWidget, pendingLocal = pendingLocal, dragRects = dragRects,
            dragPositions = dragPositions, homeDrop = homeDrop, dropCol0 = dropCol0, dropRow0 = dropRow0,
            dropMemo = dropMemo
        )
        val effective = layoutRes.effective
        val placements = layoutRes.placements
        val maxRow = layoutRes.maxRow
        val totalRows = (maxRow + 1).coerceAtLeast(1)
        val canvasHeight = computeVerticalPageLayout(vPageCount, viewportHdp, baseCellHdp, rowsMin, totalRows).canvasHeightDp.dp

        latestRects.clear()
        latestRects.putAll(effective)
        (pendingNewWidget ?: pendingLocal)?.let { pid -> pendingRect?.let { latestRects[pid] = it } }
        latestItemPositions.clear()
        placements.forEach { (_, k, pos) -> latestItemPositions[k] = pos[0] to pos[1] }
        iconCells.clear()
        placements.forEach { (_, _, pos) -> iconCells.add(cellKey(pos[1], pos[0])) }
        fun rectHitsIcon(g: WidgetGrid): Boolean = rectHitsIcons(g, iconCells, sub)

        val vPageCountState = rememberUpdatedState(vPageCount)
        val currentVPage by remember(viewportHpx, vPageCount) {
            derivedStateOf {
                if (vPageCount > 1 && viewportHpx > 0f) (scrollState.value / viewportHpx).roundToInt().coerceIn(0, vPageCount - 1) else 0
            }
        }
        fun overTrash(x: Float, y: Float): Boolean = isPointOverTrash(x, y, rootOrigin, rootSize, density)
        val viewportHpxState = rememberUpdatedState(viewportHpx)
        val overTrashState = rememberUpdatedState(::overTrash)
        val displaceOnDropState = rememberUpdatedState(::displaceOnDrop)
        val onEmptyLongPressState = rememberUpdatedState(onEmptyLongPress)
        val onWidgetsChangedState = rememberUpdatedState(onWidgetsChanged)
        val dotScope = rememberCoroutineScope()
        HomeGridEffects(
            widgetViews = widgetViews,
            effective = effective,
            placements = placements,
            widgetManager = widgetManager,
            metrics = metrics,
            rowsMin = rowsMin,
            landscape = landscape,
            scale = s,
            widgetPadding = widgetPadding,
            currentPage = currentPage,
            currentVPage = currentVPage,
            vPageCount = vPageCount,
            viewportHpx = viewportHpx,
            pendingNewWidget = pendingNewWidget,
            scrollState = scrollState,
            hScroll = hScroll,
            dotScope = dotScope,
            wState = wState
        )
        Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned {
            rootOrigin = it.localToRoot(Offset.Zero)
            rootSize = it.size
        }) {
            // 編集モード中は画面のどこをタップしても解除（ウィジェット本体/ハンドル以外）
            if (editingWidget != null || lockedMenuWidget != null) {
                Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, null) { editingWidget = null; lockedMenuWidget = null })
            }
            val pageFling = remember(hScroll, pageWpx, pageCount, density) {
                PageSnapFlingBehavior(hScroll, pageWpx, pageCount, density)
            }
            val vPageFling = remember(vPageCount, scrollState, viewportHpx, density) {
                if (vPageCount > 1) PageSnapFlingBehavior(scrollState, viewportHpx, vPageCount, density) else null
            }
            val metricsState = rememberUpdatedState(metrics)
            val canScroll = !widgetTouchActive && dragPositions.isEmpty() && draggingWidget == null && wState.resizingWidgetState.value == null && pendingNewWidget == null && pendingLocal == null
            Box(
                Modifier.fillMaxSize().clipToBounds().horizontalScroll(
                    state = hScroll,
                    enabled = pageCount > 1 && canScroll,
                    flingBehavior = pageFling
                )
            ) {
                Box(
                    Modifier.width(viewportWdp * pageCount).fillMaxHeight()
                        .onGloballyPositioned { vpOrigin = it.localToRoot(Offset.Zero) }
                        .verticalScroll(scrollState, enabled = canScroll, flingBehavior = vPageFling)
                        .homeGridCanvasGestures(
                            ctx = ctx,
                            widgetManager = widgetManager,
                            metricsState = metricsState,
                            landscape = landscape,
                            getViewportHpx = { viewportHpxState.value },
                            getVpOrigin = { vpOrigin },
                            scrollState = scrollState,
                            hScroll = hScroll,
                            pageCountState = pageCountState,
                            addPageState = addPageState,
                            maxPages = maxPages,
                            openDrawerCb = openDrawerCb,
                            drawerPullCb = drawerPullCb,
                            hapticFeedback = hapticFeedback,
                            emptyTapMemory = emptyTapMemory,
                            wState = wState,
                            dragLastCand = dragLastCand,
                            latestItemPositions = latestItemPositions,
                            overTrash = { x, y -> overTrashState.value(x, y) },
                            displaceOnDrop = { id, g -> displaceOnDropState.value(id, g) },
                            onEmptyLongPress = { onEmptyLongPressState.value() },
                            onWidgetsChanged = { onWidgetsChangedState.value() }
                        )
            ) {
                Box(Modifier.fillMaxWidth().height(canvasHeight)) {
                // 編集/ドラッグ中はグリッドのガイド線を薄く出す（マス目に合わせやすく）
                if (editingWidget != null || draggingWidget != null) {
                    HomeGridGuideLines(metrics)
                }
                // 編集モード中は余白タップで解除（このキャンバスは必ずビューポート以上ある）
                if (editingWidget != null || lockedMenuWidget != null) {
                    Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, null) { editingWidget = null; lockedMenuWidget = null })
                }
                // アプリ・フォルダ（長押しでつかんでグリッド移動、長押しだけならメニュー/フォルダを開く circled
                HomeGridItemLayer(
                    placements = placements,
                    metrics = metrics,
                    ctx = ctx,
                    landscape = landscape,
                    labelsVisible = labelsVisible,
                    scale = s,
                    appsByKey = appsByKey,
                    dockBounds = dockBounds,
                    hScroll = hScroll,
                    scrollState = scrollState,
                    rootOrigin = rootOrigin,
                    rootSize = rootSize,
                    homeDrop = homeDrop,
                    dropMemo = dropMemo,
                    dropAnim = dropAnim,
                    pageCountState = pageCountState,
                    vPageCountState = vPageCountState,
                    viewportHpxState = viewportHpxState,
                    addPageState = addPageState,
                    maxPages = maxPages,
                    dotScope = dotScope,
                    hapticFeedback = hapticFeedback,
                    latestRects = latestRects,
                    latestItemPositions = latestItemPositions,
                    dragPositions = dragPositions,
                    dragFree = dragFree,
                    cellCoords = cellCoords,
                    cellOrigins = cellOrigins,
                    pressedKey = pressedKey,
                    onPressedKeyChange = { pressedKey = it },
                    getDragOverTrash = { dragOverTrash },
                    onDragOverTrashChange = { dragOverTrash = it },
                    overTrash = ::overTrash,
                    onAppClick = onAppClick,
                    onAppLongPress = onAppLongPress,
                    onShortcutLongPress = onShortcutLongPress,
                    onFolderClick = onFolderClick,
                    onDockHover = onDockHover,
                    onAddToDock = onAddToDock,
                    onRemoveHomeApp = onRemoveHomeApp,
                    onRemoveHomeFolder = onRemoveHomeFolder,
                    onRemoveHomeShortcut = onRemoveHomeShortcut,
                    onDropOnItem = onDropOnItem
                )                // ウィジェット
                HomeGridWidgetLayer(
                    widgetViews = widgetViews,
                    effective = effective,
                    widgetManager = widgetManager,
                    metrics = metrics,
                    landscape = landscape,
                    widgetPadding = widgetPadding,
                    subgridStep = subgridStep,
                    pendingNewWidget = pendingNewWidget,
                    viewportHpx = viewportHpx,
                    getRootOrigin = { rootOrigin },
                    scrollState = scrollState,
                    hScroll = hScroll,
                    pageCountState = pageCountState,
                    wState = wState,
                    overTrash = ::overTrash,
                    rectHitsIcon = ::rectHitsIcon,
                    displaceOnDrop = ::displaceOnDrop,
                    onNewWidgetPlaced = onNewWidgetPlaced,
                    onWidgetsChanged = onWidgetsChanged
                )
            }

            }
            }
            if (vPageCount > 1) {
                HomeGridVerticalPageIndicator(
                    pageCount = vPageCount,
                    currentPage = currentVPage,
                    showPageLabel = dragPositions.isNotEmpty() || draggingWidget != null || pendingDrag,
                    onSelectPage = { vp ->
                        dotScope.launch { scrollState.animateScrollTo((vp * viewportHpx).toInt().coerceIn(0, scrollState.maxValue)) }
                    },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp)
                )
            }
            HomeGridActionOverlays(
                ctx = ctx,
                widgetManager = widgetManager,
                lockedMenuWidget = lockedMenuWidget,
                editingWidget = editingWidget,
                lockTick = lockTick,
                hasDraggingIcon = dragPositions.isNotEmpty() || pendingDrag,
                isDraggingWidget = draggingWidget != null,
                dragOverTrash = dragOverTrash,
                pendingGridUndo = pendingGridUndo,
                pendingUndo = pendingUndo,
                onUnlockWidget = { lockedId ->
                    widgetManager.setLocked(lockedId, false)
                    lockedMenuWidget = null
                    lockTick++
                },
                onDoneEditing = { editingWidget = null },
                onToggleEditLock = { editId, locked ->
                    widgetManager.setLocked(editId, !locked)
                    lockTick++
                    if (!locked) editingWidget = null
                },
                onDeleteEditWidget = { editId ->
                    editingWidget = null
                    wState.scheduleWidgetDelete(editId, effective[editId], widgetManager)
                    onWidgetsChanged()
                },
                onUndoGrid = { gridUndo ->
                    pendingGridUndo = null
                    gridUndo.items.forEach { (wid, g) ->
                        dragRects[wid] = g
                        widgetManager.setGridRect(wid, g, landscape)
                    }
                },
                onUndoDelete = { undoId ->
                    val wasPending = pendingLocal == undoId
                    pendingUndo = null
                    if (wasPending) {
                        undoDeletedGrid?.let { (_, g) -> pendingRect = g }
                        pendingLocal = undoId
                        undoDeletedGrid = null
                        widgetManager.unhide(undoId)
                        onWidgetsChanged()
                    } else {
                        undoDeletedGrid?.let { (uid, g) ->
                            dragRects[uid] = g
                            widgetManager.setGridRect(uid, g, landscape)
                        }
                        undoDeletedGrid = null
                        widgetManager.unhide(undoId)
                        onWidgetsChanged()
                    }
                }
            )
        }
        if (pageCount > 1) {
            Box(
                Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                HomeGridPageIndicator(
                    pageCount = pageCount,
                    currentPage = currentPage,
                    showPageLabel = dragPositions.isNotEmpty() || draggingWidget != null || pendingDrag,
                    onSelectPage = { i ->
                        dotScope.launch {
                            hScroll.animateScrollTo((i * pageWpx).toInt().coerceIn(0, hScroll.maxValue))
                        }
                    }
                )
            }
        }
        }
    }
}