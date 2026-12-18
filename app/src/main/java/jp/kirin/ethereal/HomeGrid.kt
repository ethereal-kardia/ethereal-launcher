package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.derivedStateOf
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
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ホームのグリッドキャンバス。アイコン・フォルダ・ウィジェットを同じマス目上に配置する。
 * ウィジェットは左上ハンドルで移動、右下ハンドルでスパン単位のリサイズ。位置はWidgetHostManagerに永続化。
 * アプリ/フォルダはウィジェットが占有していないマスへ行優先で自動整列する。
 */
/** サブ単位をセル単位の表示文字列へ（1.0→"1", 1.5→"1.5", 1.25→"1.25"） */
internal fun fmtUnits(v: Float): String {
    val r = kotlin.math.round(v * 100f) / 100f
    return if (r == kotlin.math.floor(r)) r.toInt().toString() else r.toString()
}

/** 移動/リサイズのUndo情報（対象ウィジェットと元の配置） */
internal data class GridUndo(val items: List<Pair<Int, WidgetGrid>>, val label: String)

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
    pendingNewWidget: Int? = null,
    onNewWidgetPlaced: () -> Unit = {},
    // Back キーで浮遊ウィジェットの配置をやめるときの破棄通知（LauncherUi が remove する）
    onCancelNewWidget: () -> Unit = {},
    // アイコン配置リセットなどで placements を再計算させるキー（値を使わずパラメータ変更を伝えるだけ）
    layoutResetTick: Int = 0,
    onAppClick: (AppEntry) -> Unit,
    onAppLongPress: (AppEntry) -> Unit,
    onFolderClick: (String, AppFolder) -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onWidgetsChanged: () -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onDrawerPull: (Float) -> Unit = {},
    homeDrop: HomeDropRequest? = null,
    onEmptyLongPress: () -> Unit = {},
    dockBounds: Rect? = null,
    onAddToDock: (String) -> Unit = {},
    onDropOnItem: (String, String) -> Unit = { _, _ -> },
    onDockHover: (Boolean) -> Unit = {},
    onAddPage: () -> Unit = {},
    maxPages: Int = 5,
    onRemoveHomeApp: (String) -> Unit = {},
    onRemoveHomeFolder: (Long) -> Unit = {},
    pages: Int = 1,
    landscape: Boolean = false,
    scrollStateIn: ScrollState? = null,
    modifier: Modifier = Modifier
) {
    val s = scale.coerceIn(SettingsStore.MIN_ICON_SCALE, SettingsStore.MAX_ICON_SCALE)
    val idx = (s - SettingsStore.MIN_ICON_SCALE).coerceIn(0, 6)
    val iconDp = listOf(22, 28, 36, 44, 52, 62, 72)[idx]
    val extraH = when {
        !labelsVisible && iconDp <= 28 -> 8
        !labelsVisible -> 16
        iconDp <= 22 -> 18
        iconDp <= 28 -> 22
        else -> 36
    }
    val cellHdp = (iconDp + extraH).toFloat()
    val density = LocalDensity.current.density

    // pointerInput はページ数変化で再起動させないため、最新値を State 経由で読む
    val pageCountState = rememberUpdatedState(pages.coerceIn(SettingsStore.MIN_HOME_PAGES, SettingsStore.MAX_HOME_PAGES))
    val addPageState = rememberUpdatedState(onAddPage)
    // pointerInput コルーチンに古いラムダを掴ませない（設定OFFの反映に必要）
    val openDrawerCb = rememberUpdatedState(onOpenDrawer)
    val drawerPullCb = rememberUpdatedState(onDrawerPull)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageCount = pages.coerceIn(SettingsStore.MIN_HOME_PAGES, SettingsStore.MAX_HOME_PAGES)
        val totalCols = columns * pageCount
        val viewportWdp = maxWidth
        val cellWdp = max(1f, ((maxWidth - 16.dp) / columns).value)
        val sub = GRID_SUB
        val step = subgridStep.coerceIn(1, sub) // スナップ単位（1=1/4セル, 2=1/2セル, 4=1セル）
        val metrics = HomeGridMetrics(
            viewportWdp = viewportWdp.value,
            cellWdp = cellWdp,
            cellHdp = cellHdp,
            columns = columns,
            pageCount = pageCount,
            totalCols = totalCols,
            sub = sub,
            step = step,
            density = density
        )
        val cellWpx = metrics.cellWpx
        val cellHpx = metrics.cellHpx
        val unitWdp = metrics.unitWdp
        val unitHdp = metrics.unitHdp
        val unitWpx = metrics.unitWpx
        val unitHpx = metrics.unitHpx
        val perPageUnits = metrics.perPageUnits
        val perPageCells = columns
        val pageWpx = metrics.pageWpx
        fun snapUnits(px: Float, unitPx: Float): Int = metrics.snapUnits(px, unitPx)
        fun colXdp(col: Int): Float = metrics.colXdp(col)
        fun colXpx(col: Int): Float = metrics.colXpx(col)
        fun cellColXdp(col: Int): Float = metrics.cellColXdp(col)
        fun cellColXpx(col: Int): Float = metrics.cellColXpx(col)
        fun cellColFromXpx(xPx: Float): Int = metrics.cellColFromXpx(xPx)
        fun snapColForDrag(startCol: Int, dxPx: Float): Int = metrics.snapColForDrag(startCol, dxPx)
        val dragRects = remember { mutableStateMapOf<Int, WidgetGrid>() }
        // ウィジェットのドラッグ中の指追従オフセット（px・キャンバス座標系。離した時にサブグリッドへスナップ）
        val dragFreeW = remember { mutableStateMapOf<Int, Offset>() }
        // 長押しドラッグ開始時点の配置（Android側シールドからのドラッグ計算用）
        val shieldStartRects = remember { mutableMapOf<Int, WidgetGrid>() }
        // ドラッグ中の最新候補位置（重なり中でも保持し、離指時に相手を押しのけて確定する）
        val dragLastCand = remember { mutableMapOf<Int, WidgetGrid>() }
        // 長押しで編集モードに入ったウィジェットのID（null=通常）
        val editingWidgetState = rememberSaveable { mutableStateOf<Int?>(null) }
        var editingWidget by editingWidgetState
        // 移動/リサイズのUndo（6秒間）
        val pendingGridUndoState = remember { mutableStateOf<GridUndo?>(null) }
        var pendingGridUndo by pendingGridUndoState
        LaunchedEffect(pendingGridUndo) {
            val u = pendingGridUndo
            if (u != null) {
                kotlinx.coroutines.delay(6000)
                if (pendingGridUndo === u) pendingGridUndo = null
            }
        }
        // 画面下中央の削除ボタン（ゴミ箱）の当たり判定に使う実座標（ルート座標系）
        var rootOrigin by remember { mutableStateOf(Offset.Zero) }
        var rootSize by remember { mutableStateOf(IntSize.Zero) }
        var vpOrigin by remember { mutableStateOf(Offset.Zero) }
        val widgetRootOrigin = remember { mutableStateMapOf<Int, Offset>() }
        // ウィジェットのレイアウト座標（ドラッグ中もブレないルート座標の取得用）
        val widgetCoords = remember { mutableStateMapOf<Int, androidx.compose.ui.layout.LayoutCoordinates>() }
        val hapticFeedback = LocalHapticFeedback.current
        // 余白ダブルタップ（画面オフ）検出用: 直前のタップUP時刻
        val emptyTapMemory = remember { LongArray(1) }
        // ホームのアイコン/フォルダを押している間の縮小フィードバック
        var pressedKey by remember { mutableStateOf<String?>(null) }
        // 削除したウィジェットのUndo用ID（6秒間は非表示にするだけで元に戻せる）
        val pendingUndoState = remember { mutableStateOf<Int?>(null) }
        var pendingUndo by pendingUndoState
        // 削除直前の配置（Undoで元の場所に戻すため）
        val undoDeletedGridState = remember { mutableStateOf<Pair<Int, WidgetGrid>?>(null) }
        var undoDeletedGrid by undoDeletedGridState
        // ドラッグ中に削除ボタンの上まで持ってきたか（そのまま離すと削除）
        val dragOverTrashState = remember { mutableStateOf(false) }
        var dragOverTrash by dragOverTrashState
        // 長押し確定〜指を離すまでのドラッグ中ウィジェットID（この間はAndroid側ビューへタッチを渡し続ける）
        val draggingWidgetState = remember { mutableStateOf<Int?>(null) }
        var draggingWidget by draggingWidgetState
        // ウィジェットに指が乗っている間はホームの縦/横スクロールを止める
        // (Compose 2024.x のスクロール可能コンテナは AndroidView 内のスクロールを横取りしてしまうため)
        val widgetTouchActiveState = remember { mutableStateOf(false) }
        var widgetTouchActive by widgetTouchActiveState
        // ドラッグ中の位置が他ウィジェットと重なっているか（赤枠フィードバック用）
        val dragConflictWidgetState = remember { mutableStateOf<Int?>(null) }
        var dragConflictWidget by dragConflictWidgetState
        // 重なっている相手のウィジェットID（相手側も赤枠でハイライト）
        val dragConflictPartnerState = remember { mutableStateOf<Int?>(null) }
        var dragConflictPartner by dragConflictPartnerState
        // ロック状態の再描画用カウンタ
        var lockTick by remember { mutableStateOf(0) }
        // ロック中ウィジェットを長押ししたときの解除メニュー用ID
        val lockedMenuWidgetState = remember { mutableStateOf<Int?>(null) }
        var lockedMenuWidget by lockedMenuWidgetState
        // リサイズハンドル操作中のウィジェットID（サイズ表示チップ用）
        val resizingWidgetState = remember { mutableStateOf<Int?>(null) }
        var resizingWidget by resizingWidgetState
        // 追加直後の未配置ウィジェット（自動配置せず浮かせて長押しドラッグで置かせる）
        val pendingRectState = remember { mutableStateOf<WidgetGrid?>(null) }
        var pendingRect by pendingRectState
        val pendingFreeState = remember { mutableStateOf(Offset.Zero) }
        var pendingFree by pendingFreeState
        val pendingDragState = remember { mutableStateOf(false) }
        var pendingDrag by pendingDragState
        val pendingConflictState = remember { mutableStateOf<Int?>(null) }
        var pendingConflict by pendingConflictState
        val pendingCandState = remember { mutableStateOf<WidgetGrid?>(null) }
        var pendingCand by pendingCandState
        // ゴミ箱→Undo で浮遊状態に戻すときの pending ウィジェットID（LauncherUi の pendingNewWidget は既に null のため）
        val pendingLocalState = rememberSaveable { mutableStateOf<Int?>(null) }
        var pendingLocal by pendingLocalState
        // Back キー: 編集中/ロック解除バー/浮遊ウィジェットの順に抜ける（ダイアログ類は LauncherUi 側の BackHandler が先に処理）
        BackHandler(enabled = editingWidget != null || lockedMenuWidget != null || pendingNewWidget != null || pendingLocal != null) {
            when {
                editingWidget != null || lockedMenuWidget != null -> {
                    editingWidget = null
                    lockedMenuWidget = null
                }
                pendingNewWidget != null -> onCancelNewWidget()
                else -> {
                    // Undo で復帰した浮遊をやめる＝そのまま非表示のままにする
                    pendingLocal = null
                    pendingRect = null
                }
            }
        }
        // アイコン/フォルダが居るセル（セル単位: row*1000+col）。未配置ウィジェットの落下先判定に使う
        val iconCells = remember { HashSet<Long>() }
        // 削除Undoの6秒タイマー（pendingRect/pendingLocal を参照するので両方の宣言の後に置く）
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
        val pendingCoordsState = remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
        var pendingCoords by pendingCoordsState
        // pointerInput のコルーチンから最新の配置を読むための共有マップ（状態ではない）
        val latestRects = remember { mutableMapOf<Int, WidgetGrid>() }
        val latestColumns = remember { intArrayOf(totalCols * sub) }
        latestColumns[0] = totalCols * sub
        val wState = remember {
            HomeGridWidgetState(
                editingWidgetState, pendingLocalState, pendingGridUndoState, pendingUndoState,
                undoDeletedGridState, dragOverTrashState, draggingWidgetState, widgetTouchActiveState,
                dragConflictWidgetState, dragConflictPartnerState, lockedMenuWidgetState, resizingWidgetState,
                pendingRectState, pendingFreeState, pendingDragState, pendingConflictState,
                pendingCandState, pendingCoordsState, dragRects, dragFreeW, shieldStartRects,
                widgetRootOrigin, widgetCoords, latestRects, latestColumns, iconCells
            )
        }
        // アイコン/フォルダのドラッグ中位置と最新配置
        val dragPositions = remember { mutableStateMapOf<String, Pair<Int, Int>>() }
        // ドラッグ中のピクセル単位の指追従オフセット（離した時にグリッドへスナップ）
        val dragFree = remember { mutableStateMapOf<String, Offset>() }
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
        val effective = LinkedHashMap<Int, WidgetGrid>()
        val occupied = HashSet<Long>()

        fun conflictPartnerOf(cand: WidgetGrid, self: Int): Int? =
            findConflictPartner(cand, self, latestRects)

        /**
         * 離指時に重なっていたら、相手ウィジェットを近くの空きマスへ押しのけて両方確定する。
         * 成功したら true（selfId は selfCand に、相手は空きマスに保存済み）。
         */
        fun displaceOnDrop(selfId: Int, selfCand: WidgetGrid): Boolean {
            val pid = findConflictPartner(selfCand, selfId, latestRects) ?: return false
            val partnerRect = latestRects[pid] ?: return false
            val spot = findDisplaceSpot(selfId, selfCand, pid, partnerRect, latestColumns[0], latestRects, sub)
                ?: return false
            dragRects[pid] = spot
            widgetManager.setGridRect(pid, spot, landscape)
            dragRects[selfId] = selfCand
            widgetManager.setGridRect(selfId, selfCand, landscape)
            return true
        }

        fun inBounds(r: WidgetGrid): Boolean =
            r.col >= 0 && r.row >= 0 && r.spanX >= 1 && r.spanY >= 1 && r.col + r.spanX <= totalCols * sub

        fun overlapsAny(r: WidgetGrid, ignoreId: Int): Boolean =
            effective.any { (id, o) -> id != ignoreId && widgetsOverlap(r, o) }

        fun fitsFree(r: WidgetGrid): Boolean = inBounds(r) && !overlapsAny(r, -1)

        fun mark(r: WidgetGrid) {
            // サブ単位の矩形が覆うセルを占有マーク（アイコン配置の衝突用）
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

        // 空きマスを探す（HomeGridMath へ委譲）
        fun findFree(sx: Int, sy: Int, preferPage: Int = -1): WidgetGrid =
            findFreeWidgetSpot(sx, sy, preferPage, columns, pageCount, totalCols, rowsMin, sub, ::fitsFree)

        // ウィジェットの配置を決める（ドラッグ中 → 保存値 → 自動配置）
        widgetViews.forEach { hv ->
            val id = hv.appWidgetId
            // 追加直後の未配置ウィジェットはグリッドを占有しない（アイコン/他ウィジェットを動かさない）
            if (id == pendingNewWidget || id == pendingLocal) return@forEach
            val minDp = widgetManager.infoMinSizeDp(id)
            val defSX = ceil(minDp.first / cellWdp).toInt().coerceIn(1, columns) * sub
            val defSY = ceil(minDp.second / cellHdp).toInt().coerceIn(1, 8) * sub
            val dragged = dragRects[id]
            val base = dragged ?: widgetManager.gridRect(id, landscape)
            val rect: WidgetGrid = if (base != null) {
                val sx = base.spanX.coerceIn(1, totalCols * sub)
                val sy = base.spanY.coerceIn(1, 16 * sub)
                val c = base.col.coerceIn(0, (totalCols * sub - sx).coerceAtLeast(0))
                val fixed = WidgetGrid(c, base.row.coerceAtLeast(0), sx, sy)
                if (dragged != null || fitsFree(fixed)) fixed else findFree(defSX, defSY, currentPage)
            } else {
                findFree(defSX, defSY, currentPage)
            }
            effective[id] = rect
            mark(rect)
        }

        // ドックから引き出したアイコン: 指を離した位置に一番近い空きマスへ着地させ、そこへ短く滑らせる
        val dropMemo = remember(homeDrop?.serial) { intArrayOf(-1, -1) } // [col, row]
        val dropAnim = remember(homeDrop?.serial) { Animatable(1f) }    // 1=指の位置 → 0=着地位置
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
            cellColFromXpx(d.pos.x - rootOrigin.x + hScroll.value)
        } ?: 0
        val dropRow0 = homeDrop?.let { d ->
            ((d.pos.y - rootOrigin.y + scrollState.value) / cellHpx).toInt().coerceAtLeast(0)
        } ?: 0

        // アプリ/フォルダは保存済み位置があればそこへ、無ければウィジェットの無いマスへ行優先で詰める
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
                // 落下位置から一番近い空きマス（縦は少し重み付けして横優先で自然に見せる）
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
                // ページ区切りを維持: 各ページの rowsMin 行ぶんを順に埋める（埋まったら下のページ帯へ）
                val pageRows = rowsMin.coerceAtLeast(1)
                var band = 0
                while (!found && band < 100) {
                    for (pg in 0 until pageCount) {
                        for (r in band * pageRows until (band + 1) * pageRows) {
                            for (c in pg * columns until (pg + 1) * columns) {
                                if (!occupied.contains(r * 1000L + c)) {
                                    pc = c
                                    pr = r
                                    found = true
                                    break
                                }
                            }
                            if (found) break
                        }
                        if (found) break
                    }
                    band++
                }
                if (!found) {
                    // 保険: 通常の行優先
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
        val totalRows = (maxRow + 1).coerceAtLeast(1)
        // 画面より短くてもキャンバスを最小ビューポート高まで広げる（余白タップで編集解除できるように）
        val canvasHeight = (maxOf(cellHdp * totalRows + 8f, maxHeight.value)).dp

        latestRects.clear()
        latestRects.putAll(effective)
        // 未配置ウィジェットも「ウィジェット領域」として登録しておく（余白長押しでホームメニューが出るのを防ぐ）
        (pendingNewWidget ?: pendingLocal)?.let { pid -> pendingRect?.let { latestRects[pid] = it } }
        latestItemPositions.clear()
        placements.forEach { (_, k, pos) -> latestItemPositions[k] = pos[0] to pos[1] }
        iconCells.clear()
        placements.forEach { (_, _, pos) -> iconCells.add(pos[1] * 1000L + pos[0]) }
        fun rectHitsIcon(g: WidgetGrid): Boolean = rectHitsIcons(g, iconCells, sub)

        // ウィジェットへ実サイズを通知（リサイズ時に再通知）
        val layoutKey = effective.entries.joinToString(";") {
            "${it.key}:${it.value.col},${it.value.row},${it.value.spanX},${it.value.spanY}"
        } + "|" + columns + "|" + s + "|" + widgetPadding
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

        val viewportHpx = maxHeight.value * density
        // 浮遊中の未配置ウィジェットを現在ページの中央へ置き直す（初期配置・回転時の再計算）
        fun placePendingCenter(pid: Int, resetDrag: Boolean = true) {
            val minDp = widgetManager.infoMinSizeDp(pid)
            val sx = ceil(minDp.first / cellWdp).toInt().coerceIn(1, columns) * sub
            val sy = ceil(minDp.second / cellHdp).toInt().coerceIn(1, 8) * sub
            val perPage = columns * sub
            val pg = if (pageCount > 1 && pageWpx > 0f) {
                (hScroll.value / pageWpx).roundToInt().coerceIn(0, pageCount - 1)
            } else 0
            val pageCol0 = pg * perPage
            val c = (pageCol0 + ((perPage - sx) / 2).coerceAtLeast(0)).coerceAtLeast(pageCol0)
            val r = ((scrollState.value + viewportHpx / 2f) / unitHpx - sy / 2f)
                .roundToInt().coerceAtLeast(0)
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
            if (pid != null) placePendingCenter(pid)
        }
        // 削除ボタン中心（ルート座標系）: 外側Boxの下端から下パディング24dp+半分28dp
        fun overTrash(x: Float, y: Float): Boolean {
            if (rootSize.width == 0) return false
            val cx = rootOrigin.x + rootSize.width / 2f
            val cy = rootOrigin.y + rootSize.height - 52f * density
            val r = 64f * density
            val dx = x - cx
            val dy = y - cy
            return dx * dx + dy * dy <= r * r
        }
        val dotScope = rememberCoroutineScope()
        var prevPageCount by remember { mutableStateOf(pageCount) }
        // ページ追加直後は新しいページへスライドして見せる
        LaunchedEffect(pageCount, pageWpx) {
            if (pageCount > prevPageCount && pageWpx > 0f) {
                kotlinx.coroutines.delay(80)
                hScroll.animateScrollTo(((pageCount - 1) * pageWpx).toInt().coerceIn(0, hScroll.maxValue))
            }
            prevPageCount = pageCount
        }
        // 横ページはスナップ（遅延なし・スプリング吸着）。縦は連続スクロール
        LaunchedEffect(pageCount, pageWpx) {
            if (pageCount > 1 && pageWpx > 0f) {
                snapshotFlow { hScroll.value to hScroll.isScrollInProgress }
                    .collectLatest { (_, scrolling) ->
                        if (!scrolling) {
                            val p = (hScroll.value / pageWpx).roundToInt().coerceIn(0, pageCount - 1)
                            val target = (p * pageWpx).roundToInt().coerceIn(0, hScroll.maxValue)
                            if (hScroll.value != target) {
                                hScroll.animateScrollTo(
                                    target,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    }
            }
        }
        // ピンチインのページ俯瞰（オーバービュー）用に現在のレイアウトを書き出す
        val snapshotSig = placements.joinToString(",") { it.second + ":" + it.third[0] + "," + it.third[1] } +
            "|" + effective.values.joinToString(";") { "${it.col},${it.row},${it.spanX},${it.spanY}" } +
            "|" + pageCount + "|" + columns + "|" + rowsMin + "|" + sub
        LaunchedEffect(snapshotSig, currentPage) {
            HomeOverviewBus.snapshot = OverviewSnapshot(
                pageCount = pageCount,
                columns = columns,
                rows = maxOf(rowsMin, (placements.maxOfOrNull { it.third[1] } ?: 0) + 1),
                sub = sub,
                currentPage = currentPage,
                items = placements.map { OverviewItem(it.second, it.third[0], it.third[1]) },
                widgets = effective.values.map { OverviewWidget(it.col, it.row, it.spanX, it.spanY) }
            )
        }
        // オーバービューでページをタップされたらそのページへスライド
        LaunchedEffect(HomeOverviewBus.jumpRequest) {
            val pg = HomeOverviewBus.jumpRequest ?: return@LaunchedEffect
            HomeOverviewBus.jumpRequest = null
            if (pageWpx > 0f) dotScope.launch {
                hScroll.animateScrollTo((pg * pageWpx).roundToInt().coerceIn(0, hScroll.maxValue))
            }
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
                    val target = (r.row * unitHpx).toInt().coerceIn(0, scrollState.maxValue)
                    scrollState.animateScrollTo(target)
                    // 別ページに置かれた場合はそのページへも横スクロール
                    val pg = (r.col / (columns * sub)).coerceIn(0, pageCount - 1)
                    if (pageCount > 1 && pageWpx > 0f) {
                        val want = (pg * pageWpx).toInt().coerceIn(0, hScroll.maxValue)
                        if (abs(hScroll.value - want) > 4) hScroll.animateScrollTo(want)
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().onGloballyPositioned {
            rootOrigin = it.localToRoot(Offset.Zero)
            rootSize = it.size
        }) {
            // 編集モード中は画面のどこをタップしても解除（ウィジェット本体/ハンドル以外）
            if (editingWidget != null || lockedMenuWidget != null) {
                Box(
                    Modifier.matchParentSize().clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { editingWidget = null; lockedMenuWidget = null }
                )
            }
            val pageFling = remember(hScroll, pageWpx, pageCount, density) {
                PageSnapFlingBehavior(hScroll, pageWpx, pageCount, density)
            }
            Box(
                Modifier.fillMaxSize().clipToBounds().horizontalScroll(
                    state = hScroll,
                    enabled = pageCount > 1 && !widgetTouchActive && pendingNewWidget == null && pendingLocal == null,
                    flingBehavior = pageFling
                )
            ) {
                Box(
                    Modifier.width(viewportWdp * pageCount).fillMaxHeight()
                        .onGloballyPositioned { vpOrigin = it.localToRoot(Offset.Zero) }
                        .verticalScroll(scrollState, enabled = !widgetTouchActive).pointerInput(cellWpx, cellHpx, columns, density, subgridStep) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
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
                        val cellRow = (cy / cellHpx).toInt()
                        val hitIcon = latestItemPositions.values.any { it.first == cellCol && it.second == cellRow }
                        if (hitId >= 0) {
                            // 長押し判定は WidgetTouchShield(Android側)が担う（ウィジェット自身がDOWNを消費しても検知できる）。
                            // シールドが長押しを検知したら draggingWidget が立つので、ここで指に追従して移動＆スクロール抑止。
                            val wid = hitId
                            val edgePx = 72f * density
                            var dragOwned = false
                            var widgetAddedPage = false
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
                                    val vh = size.height.toFloat()
                                    val overNowW = overTrash(vpOrigin.x + c.position.x, vpOrigin.y + c.position.y)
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
                                    if (cRes.hasConflict) {
                                        dragConflictWidget = wid
                                        dragConflictPartner = cRes.partnerId
                                    } else {
                                        dragConflictWidget = null
                                        dragConflictPartner = null
                                    }
                                }
                                if (!c.pressed) break
                            }
                            if (dragOwned && draggingWidget == wid && dragOverTrash) {
                                // ゴミ箱へドロップ→削除（6秒Undo付き）
                                dragOverTrash = false
                                draggingWidget = null
                                editingWidget = null
                                lockedMenuWidget = null
                                dragConflictWidget = null
                                dragConflictPartner = null
                                dragLastCand.remove(wid)
                                dragFreeW.remove(wid)
                                val origGrid = shieldStartRects[wid]
                                dragRects.remove(wid)
                                shieldStartRects.remove(wid)
                                pendingUndo = wid
                                undoDeletedGrid = origGrid?.let { wid to it }
                                widgetManager.hide(wid)
                                onWidgetsChanged()
                            } else if (dragOwned && draggingWidget == wid) {
                                draggingWidget = null
                                dragFreeW.remove(wid)
                                val st = shieldStartRects[wid]
                                val lastCand = dragLastCand[wid]
                                val conflict = dragConflictWidget == wid
                                val partnerOld = dragConflictPartner?.let { pid -> latestRects[pid]?.let { pid to it } }
                                dragConflictWidget = null
                                dragConflictPartner = null
                                dragLastCand.remove(wid)
                                if (st != null && conflict && lastCand != null) {
                                    // 重なり → 相手を空きマスへ押しのけて確定を試みる。ダメなら元位置へ戻す
                                    if (displaceOnDrop(wid, lastCand)) {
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
                        } else if (hitIcon) {
                            // アイコン/フォルダのドラッグは各セルに任せるが、
                            // 指の素早い上下スワイプは余白と同じく通知シェード/ドロワーへ（Nova風）
                            var totalY = 0f
                            var fired = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                // UPイベントにも移動量が乗るので、離す判定より先に加算する
                                if (!c.isConsumed) totalY += c.positionChange().y
                                if (!c.pressed) break
                                val single = ev.changes.count { it.pressed } == 1
                                if (single && totalY < -12f && scrollState.value >= scrollState.maxValue - 2) {
                                    // 指の移動に追従してドロワーをせり上げる（Nova風）
                                    val pr = (-totalY / (viewportHpx * 0.30f)).coerceIn(0f, 1f)
                                    if (kotlin.math.abs(pr - drawerPullLast) > 0.02f) {
                                        drawerPullLast = pr
                                        drawerPullCb.value(pr)
                                    }
                                }
                                if (!fired && single && totalY > 90f && scrollState.value == 0) {
                                    fired = true
                                    expandNotificationPanel(ctx)
                                }
                            }
                            if (totalY < -90f && scrollState.value >= scrollState.maxValue - 2) {
                                openDrawerCb.value()
                            } else if (drawerPullLast > 0f) {
                                drawerPullLast = 0f
                                drawerPullCb.value(0f)
                            }
                        } else {
                            // 余白の長押し→ホームメニュー（アイコン/ウィジェット長押しと競合しないよう個別判定）
                            val lp = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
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
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!c.isConsumed) totalY += c.positionChange().y
                                    if (!c.pressed) break
                                    val single = ev.changes.count { it.pressed } == 1
                                    if (single && totalY < -12f && scrollState.value >= scrollState.maxValue - 2) {
                                        // 指の移動に追従してドロワーをせり上げる（Nova風）
                                        val pr = (-totalY / (viewportHpx * 0.30f)).coerceIn(0f, 1f)
                                        if (kotlin.math.abs(pr - drawerPullLast) > 0.02f) {
                                            drawerPullLast = pr
                                            drawerPullCb.value(pr)
                                        }
                                    }
                                    if (!fired && single && totalY > 90f && scrollState.value == 0) {
                                        fired = true
                                        expandNotificationPanel(ctx)
                                    }
                                }
                                if (totalY < -90f && scrollState.value >= scrollState.maxValue - 2) {
                                    openDrawerCb.value()
                                } else if (drawerPullLast > 0f) {
                                    drawerPullLast = 0f
                                    drawerPullCb.value(0f)
                                }
                            }
                        }
                    }
                }
            ) {
                Box(Modifier.fillMaxWidth().height(canvasHeight)) {
                // 編集/ドラッグ中はグリッドのガイド線を薄く出す（マス目に合わせやすく）
                if (editingWidget != null || draggingWidget != null) {
                    HomeGridGuideLines(metrics)
                }
                // 編集モード中は余白タップで解除（このキャンバスは必ずビューポート以上ある）
                if (editingWidget != null || lockedMenuWidget != null) {
                    Box(
                        Modifier.matchParentSize().clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { editingWidget = null; lockedMenuWidget = null }
                    )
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
                    onFolderClick = onFolderClick,
                    onDockHover = onDockHover,
                    onAddToDock = onAddToDock,
                    onRemoveHomeApp = onRemoveHomeApp,
                    onRemoveHomeFolder = onRemoveHomeFolder,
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
                    vpOrigin = vpOrigin,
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
            HomeGridPageIndicator(
                pageCount = pageCount,
                currentPage = currentPage,
                onSelectPage = { i ->
                    dotScope.launch {
                        hScroll.animateScrollTo((i * pageWpx).toInt().coerceIn(0, hScroll.maxValue))
                    }
                }
            )
            HomeGridActionOverlays(
                ctx = ctx,
                widgetManager = widgetManager,
                lockedMenuWidget = lockedMenuWidget,
                editingWidget = editingWidget,
                lockTick = lockTick,
                hasDraggingIcon = dragPositions.isNotEmpty(),
                dragOverTrash = dragOverTrash,
                pendingGridUndo = pendingGridUndo,
                pendingUndo = pendingUndo,
                onUnlockWidget = { lockedId ->
                    widgetManager.setLocked(lockedId, false)
                    lockedMenuWidget = null
                    lockTick++
                },
                onToggleEditLock = { editId, locked ->
                    widgetManager.setLocked(editId, !locked)
                    lockTick++
                    if (!locked) editingWidget = null
                },
                onDeleteEditWidget = { editId ->
                    editingWidget = null
                    pendingUndo = editId
                    widgetManager.hide(editId)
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
    }
}