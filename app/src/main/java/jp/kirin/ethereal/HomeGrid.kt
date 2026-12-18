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
 * ホームのグリッドキャンバス。アイコン・フォルダ・ウィジェットを同じマス目上に配置する。
 * ウィジェットは左上ハンドルで移動、右下ハンドルでスパン単位のリサイズ。位置はWidgetHostManagerに永続化。
 * アプリ/フォルダはウィジェットが占有していないマスへ行優先で自動整列する。
 */
/** サブ単位をセル単位の表示文字列へ（1.0→"1", 1.5→"1.5", 1.25→"1.25"） */
private fun fmtUnits(v: Float): String {
    val r = kotlin.math.round(v * 100f) / 100f
    return if (r == kotlin.math.floor(r)) r.toInt().toString() else r.toString()
}

/** 移動/リサイズのUndo情報（対象ウィジェットと元の配置） */
private data class GridUndo(val items: List<Pair<Int, WidgetGrid>>, val label: String)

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
        val cellWpx = cellWdp * density
        val cellHpx = cellHdp * density
        // サブグリッド: 1セルを GRID_SUB 分割し、配置/サイズはサブ単位の整数で扱う
        val sub = GRID_SUB
        val step = subgridStep.coerceIn(1, sub) // スナップ単位（1=1/4セル, 2=1/2セル, 4=1セル）
        val unitWdp = cellWdp / sub
        val unitHdp = cellHdp / sub
        val unitWpx = cellWpx / sub
        val unitHpx = cellHpx / sub
        fun snapUnits(px: Float, unitPx: Float): Int = (px / unitPx / step).roundToInt() * step

        // 1ページ内のカラム数（セル/サブ単位）とページ幅
        val perPageUnits = columns * sub
        val perPageCells = columns
        val pageWpx = viewportWdp.value * density
        // 列 → x(dp)。ページごとに左右8dpの余白を挟む（2ページ目以降が左へ8dp食い込むのを防ぐ）
        fun colXdp(col: Int): Float {
            val pg = col / perPageUnits
            return pg * viewportWdp.value + 8f + (col - pg * perPageUnits) * unitWdp
        }
        fun colXpx(col: Int): Float = colXdp(col) * density
        fun cellColXdp(col: Int): Float = colXdp(col * sub)
        fun cellColXpx(col: Int): Float = colXpx(col * sub)
        // コンテンツx(px) → 連続サブカラム。ページの余白/ギャップは近いページ端へ寄せる
        fun xPxToColF(xPx: Float): Float {
            if (pageWpx <= 0f) return ((xPx - 8f * density) / unitWpx).coerceIn(0f, (totalCols * sub).toFloat())
            val pg = kotlin.math.floor(xPx / pageWpx).toInt()
            val raw = when {
                pg < 0 -> (xPx - 8f * density) / unitWpx
                pg >= pageCount -> (pageCount - 1) * perPageUnits +
                    ((xPx - (pageCount - 1) * pageWpx - 8f * density) / unitWpx)
                else -> pg * perPageUnits + ((xPx - pg * pageWpx - 8f * density) / unitWpx)
            }
            return raw.coerceIn(0f, (totalCols * sub).toFloat())
        }
        fun cellColFromXpx(xPx: Float): Int =
            kotlin.math.floor(xPxToColF(xPx) / sub).toInt().coerceIn(0, (totalCols - 1).coerceAtLeast(0))
        // ドラッグの移動量からスナップ後のサブカラムを求める（ページ間の余白ギャップも正しく跨ぐ）
        fun snapColForDrag(startCol: Int, dxPx: Float): Int =
            (xPxToColF(colXpx(startCol) + dxPx) / step).roundToInt() * step
        val dragRects = remember { mutableStateMapOf<Int, WidgetGrid>() }
        // ウィジェットのドラッグ中の指追従オフセット（px・キャンバス座標系。離した時にサブグリッドへスナップ）
        val dragFreeW = remember { mutableStateMapOf<Int, Offset>() }
        // 長押しドラッグ開始時点の配置（Android側シールドからのドラッグ計算用）
        val shieldStartRects = remember { mutableMapOf<Int, WidgetGrid>() }
        // ドラッグ中の最新候補位置（重なり中でも保持し、離指時に相手を押しのけて確定する）
        val dragLastCand = remember { mutableMapOf<Int, WidgetGrid>() }
        // 長押しで編集モードに入ったウィジェットのID（null=通常）
        var editingWidget by rememberSaveable { mutableStateOf<Int?>(null) }
        // 移動/リサイズのUndo（6秒間）
        var pendingGridUndo by remember { mutableStateOf<GridUndo?>(null) }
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
        var pendingUndo by remember { mutableStateOf<Int?>(null) }
        // 削除直前の配置（Undoで元の場所に戻すため）
        var undoDeletedGrid by remember { mutableStateOf<Pair<Int, WidgetGrid>?>(null) }
        // ドラッグ中に削除ボタンの上まで持ってきたか（そのまま離すと削除）
        var dragOverTrash by remember { mutableStateOf(false) }
        // 長押し確定〜指を離すまでのドラッグ中ウィジェットID（この間はAndroid側ビューへタッチを渡し続ける）
        var draggingWidget by remember { mutableStateOf<Int?>(null) }
        // ウィジェットに指が乗っている間はホームの縦/横スクロールを止める
        // (Compose 2024.x のスクロール可能コンテナは AndroidView 内のスクロールを横取りしてしまうため)
        var widgetTouchActive by remember { mutableStateOf(false) }
        // ドラッグ中の位置が他ウィジェットと重なっているか（赤枠フィードバック用）
        var dragConflictWidget by remember { mutableStateOf<Int?>(null) }
        // 重なっている相手のウィジェットID（相手側も赤枠でハイライト）
        var dragConflictPartner by remember { mutableStateOf<Int?>(null) }
        // ロック状態の再描画用カウンタ
        var lockTick by remember { mutableStateOf(0) }
        // ロック中ウィジェットを長押ししたときの解除メニュー用ID
        var lockedMenuWidget by remember { mutableStateOf<Int?>(null) }
        // リサイズハンドル操作中のウィジェットID（サイズ表示チップ用）
        var resizingWidget by remember { mutableStateOf<Int?>(null) }
        // 追加直後の未配置ウィジェット（自動配置せず浮かせて長押しドラッグで置かせる）
        var pendingRect by remember { mutableStateOf<WidgetGrid?>(null) }
        var pendingFree by remember { mutableStateOf(Offset.Zero) }
        var pendingDrag by remember { mutableStateOf(false) }
        var pendingConflict by remember { mutableStateOf<Int?>(null) }
        var pendingCand by remember { mutableStateOf<WidgetGrid?>(null) }
        // ゴミ箱→Undo で浮遊状態に戻すときの pending ウィジェットID（LauncherUi の pendingNewWidget は既に null のため）
        var pendingLocal by rememberSaveable { mutableStateOf<Int?>(null) }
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
        var pendingCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
        // pointerInput のコルーチンから最新の配置を読むための共有マップ（状態ではない）
        val latestRects = remember { mutableMapOf<Int, WidgetGrid>() }
        val latestColumns = remember { intArrayOf(totalCols * sub) }
        latestColumns[0] = totalCols * sub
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
            latestRects.entries.firstOrNull { (oid, o) ->
                oid != self &&
                    cand.col < o.col + o.spanX && cand.col + cand.spanX > o.col &&
                    cand.row < o.row + o.spanY && cand.row + cand.spanY > o.row
            }?.key

        /**
         * 離指時に重なっていたら、相手ウィジェットを近くの空きマスへ押しのけて両方確定する。
         * 成功したら true（selfId は selfCand に、相手は空きマスに保存済み）。
         */
        fun displaceOnDrop(selfId: Int, selfCand: WidgetGrid): Boolean {
            val partner = latestRects.entries.firstOrNull { (oid, o) ->
                oid != selfId &&
                    selfCand.col < o.col + o.spanX && selfCand.col + selfCand.spanX > o.col &&
                    selfCand.row < o.row + o.spanY && selfCand.row + selfCand.spanY > o.row
            } ?: return false
            val pid = partner.key
            val o = partner.value
            val cols = latestColumns[0]
            var best: WidgetGrid? = null
            var bestD = Int.MAX_VALUE
            for (rr in 0..(24 * sub) step sub) {
                for (cc in 0..(cols - o.spanX) step sub) {
                    val nr = WidgetGrid(cc, rr, o.spanX, o.spanY)
                    if (nr.col < selfCand.col + selfCand.spanX && nr.col + nr.spanX > selfCand.col &&
                        nr.row < selfCand.row + selfCand.spanY && nr.row + nr.spanY > selfCand.row) continue
                    val bad = latestRects.any { (oid, oo) ->
                        oid != selfId && oid != pid &&
                            nr.col < oo.col + oo.spanX && nr.col + nr.spanX > oo.col &&
                            nr.row < oo.row + oo.spanY && nr.row + nr.spanY > oo.row
                    }
                    if (bad) continue
                    val d = kotlin.math.abs(rr - o.row) + kotlin.math.abs(cc - o.col)
                    if (d < bestD) {
                        bestD = d
                        best = nr
                    }
                }
            }
            val spot = best ?: return false
            dragRects[pid] = spot
            widgetManager.setGridRect(pid, spot, landscape)
            dragRects[selfId] = selfCand
            widgetManager.setGridRect(selfId, selfCand, landscape)
            return true
        }

        fun inBounds(r: WidgetGrid): Boolean =
            r.col >= 0 && r.row >= 0 && r.spanX >= 1 && r.spanY >= 1 && r.col + r.spanX <= totalCols * sub

        fun overlapsAny(r: WidgetGrid, ignoreId: Int): Boolean =
            effective.any { (id, o) ->
                id != ignoreId &&
                    r.col < o.col + o.spanX && r.col + r.spanX > o.col &&
                    r.row < o.row + o.spanY && r.row + r.spanY > o.row
            }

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

        // 空きマスを探す。複数ページ時はページ境界をまたがないよう preferPage を先に、
        // 満杯なら他ページを順に探す（ウィジェットがページの継ぎ目で切れないように）。
        fun findFree(sx: Int, sy: Int, preferPage: Int = -1): WidgetGrid {
            val perPage = columns * sub
            val w = sx.coerceIn(1, perPage)
            if (pageCount > 1) {
                // 現在ページ → 次のページ → 前のページ の順（ページが満杯なら隣のページへ流す）
                // 1ページの高さは rowsMin 行ぶん（アイコン自動配置のページ帯と同じ）。そこに収まらなければ
                // 次ページへ逃がし、全ページ満杯の時だけ下の無制限スキャンへフォールバックする。
                val pageMaxRow = rowsMin.coerceAtLeast(1) * sub
                val order = if (preferPage in 0 until pageCount) {
                    listOf(preferPage) + ((preferPage + 1) until pageCount) + (0 until preferPage)
                } else (0 until pageCount).toList()
                if (sy <= pageMaxRow) {
                    for (pg in order) {
                        val c0 = pg * perPage
                        var row = 0
                        while (row + sy <= pageMaxRow) {
                            for (col in c0..(c0 + perPage - w) step sub) {
                                val cand = WidgetGrid(col, row, w, sy)
                                if (fitsFree(cand)) return cand
                            }
                            row += sub
                        }
                    }
                }
            }
            var row = 0
            while (row < 500 * sub) {
                for (col in 0..(totalCols * sub - w) step sub) {
                    val cand = WidgetGrid(col, row, w, sy)
                    if (fitsFree(cand)) return cand
                }
                row += sub
            }
            return WidgetGrid(0, row, w, sy)
        }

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
        // ウィジェット矩形がアイコン/フォルダのセルに重なるか（新規ウィジェットはアイコンを押しのけない）
        fun rectHitsIcon(g: WidgetGrid): Boolean {
            val c0 = g.col / sub
            val c1 = (g.col + g.spanX - 1) / sub
            val r0 = g.row / sub
            val r1 = (g.row + g.spanY - 1) / sub
            for (rr in r0..r1) for (cc in c0..c1) if (iconCells.contains(rr * 1000L + cc)) return true
            return false
        }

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
            Box(
                Modifier.fillMaxSize().clipToBounds().horizontalScroll(hScroll, enabled = pageCount > 1 && !widgetTouchActive && pendingNewWidget == null && pendingLocal == null)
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
                                    if (vy < edgePx) {
                                        scrollState.dispatchRawDelta(-max(8f, (edgePx - vy) * 0.3f))
                                    } else if (vy > vh - edgePx) {
                                        scrollState.dispatchRawDelta(max(8f, (vy - (vh - edgePx)) * 0.3f))
                                    }
                                    if (pageCountState.value > 1) {
                                        if (vx < edgePx) {
                                            hScroll.dispatchRawDelta(-max(8f, (edgePx - vx) * 0.3f))
                                        } else if (vx > pageWpx - edgePx) {
                                            // 最終ページの端なら新しいページを自動追加（Nova風）
                                            if (!widgetAddedPage && abs(hScroll.value - hScroll.maxValue) <= 2f && pageCountState.value < maxPages) {
                                                widgetAddedPage = true
                                                addPageState.value()
                                            }
                                            hScroll.dispatchRawDelta(max(8f, (vx - (pageWpx - edgePx)) * 0.3f))
                                        }
                                    }
                                    val dx = c.position.x - down.position.x
                                    val dy = c.position.y - cy
                                    // グリッドにスナップさせず指に自由に追従（離した時にサブグリッドへスナップ）
                                    dragFreeW[wid] = Offset(dx, dy)
                                    val cols = latestColumns[0]
                                    val nc = (st.col + snapUnits(dx, unitWpx))
                                        .coerceIn(0, (cols - st.spanX).coerceAtLeast(0))
                                    val nr = (st.row + snapUnits(dy, unitHpx)).coerceAtLeast(0)
                                    val cand = st.copy(col = nc, row = nr)
                                    val conflict = latestRects.any { (oid, o) ->
                                        oid != wid &&
                                            cand.col < o.col + o.spanX && cand.col + cand.spanX > o.col &&
                                            cand.row < o.row + o.spanY && cand.row + cand.spanY > o.row
                                    }
                                    dragLastCand[wid] = cand
                                    if (conflict) {
                                        dragConflictWidget = wid
                                        dragConflictPartner = conflictPartnerOf(cand, wid)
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
                    Canvas(Modifier.matchParentSize()) {
                        val lineColor = Color.White.copy(alpha = 0.07f)
                        val subColor = Color.White.copy(alpha = 0.03f)
                        val showSub = step < sub
                        // ページごとに左右8dp余白ぶんを空けてガイド線を引く
                        for (pg in 0 until pageCount) {
                            val base = pg * pageWpx + 8f * density
                            for (i in 0..perPageUnits) {
                                val gx = base + i * unitWpx
                                drawLine(
                                    if (showSub && i % sub != 0) subColor else lineColor,
                                    Offset(gx, 0f), Offset(gx, size.height), 1f
                                )
                            }
                        }
                        var gy = 0f
                        var iy = 0
                        while (gy <= size.height) {
                            drawLine(if (showSub && iy % sub != 0) subColor else lineColor, Offset(0f, gy), Offset(size.width, gy), 1f)
                            gy += unitHpx
                            iy++
                        }
                    }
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
                // アプリ・フォルダ（長押しでつかんでグリッド移動、長押しだけならメニュー/フォルダを開く）
                placements.forEach { (item, itemKey, pos) ->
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
                    Box(
                        Modifier.offset(
                            x = (cellColXdp(col) + (freeOff?.x ?: 0f) / density).dp,
                            y = (cellHdp * row + (freeOff?.y ?: 0f) / density).dp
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
                            .pointerInput(itemKey, cellWpx, cellHpx) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    pressedKey = itemKey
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
                                        dragOverTrash = false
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
                                        var overDockNow = false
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
                                            if (overNow && !dragOverTrash) hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragOverTrash = overNow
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
                                        val droppedOnTrash = dragOverTrash
                                        dragOverTrash = false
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
                                            HomeLayoutStore.clear(ctx, itemKey, landscape)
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
                                    } finally { pressedKey = null }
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
                // ウィジェット
                widgetViews.forEach { hv ->
                    val id = hv.appWidgetId
                    val r = effective[id] ?: return@forEach
                    val editing = editingWidget == id
                    key(id) {
                        val wfree = dragFreeW[id]
                        Box(
                            Modifier.offset(
                                x = (colXdp(r.col) + (wfree?.x ?: 0f) / density).dp,
                                y = (unitHdp * r.row + (wfree?.y ?: 0f) / density).dp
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
                                        .pointerInput(id, cellWpx, cellHpx, subgridStep) {
                                            var start: WidgetGrid? = null
                                            var accX = 0f
                                            var accY = 0f
                                            var startOff = Offset.Zero
                                            var startRoot = Offset.Zero
                                            var startRootPt = Offset.Zero
                                            var scroll0 = 0
                                            var hscroll0 = 0
                                            var lastCand: WidgetGrid? = null
                                            detectDragGestures(
                                                onDragStart = { off ->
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
                                                },
                                                onDrag = { change, drag ->
                                                    val st = start ?: return@detectDragGestures
                                                    change.consume()
                                                    // ウィジェット自身が指に追従して動くとローカル座標の差分は狂うので、ルート座標で絶対計算する
                                                    val rc = widgetCoords[id]?.takeIf { it.isAttached }?.localToRoot(change.position)
                                                    if (rc != null) {
                                                        accX = rc.x - startRootPt.x
                                                        accY = rc.y - startRootPt.y
                                                    } else {
                                                        accX += drag.x
                                                        accY += drag.y
                                                    }
                                                    // 画面端に近づいたら自動スクロール
                                                    val vpY = ((latestRects[id]?.row ?: st.row) * unitHpx) + startOff.y + accY - scrollState.value
                                                    dragOverTrash = overTrash(startRoot.x + startOff.x + accX, startRoot.y + startOff.y + accY)
                                                    val vh = viewportHpx
                                                    val edgePx = 72f * density
                                                    if (vpY < edgePx) {
                                                        scrollState.dispatchRawDelta(-max(8f, (edgePx - vpY) * 0.3f))
                                                    } else if (vpY > vh - edgePx) {
                                                        scrollState.dispatchRawDelta(max(8f, (vpY - (vh - edgePx)) * 0.3f))
                                                    }
                                                    // 画面端に近づいたら横ページも自動スクロール（編集ドラッグで別ページへ移動できる）
                                                    if (rc != null && pageCount > 1 && pageWpx > 0f) {
                                                        val vx = rc.x - vpOrigin.x - hScroll.value
                                                        val edgeX = 72f * density
                                                        if (vx < edgeX) {
                                                            hScroll.dispatchRawDelta(-max(8f, (edgeX - vx) * 0.3f))
                                                        } else if (vx > pageWpx - edgeX) {
                                                            hScroll.dispatchRawDelta(max(8f, (vx - (pageWpx - edgeX)) * 0.3f))
                                                        }
                                                    }
                                                    val cols = latestColumns[0]
                                                    // キャンバス座標系での移動量（自動スクロール分も含める）
                                                    val dxCanvas = accX + (hScroll.value - hscroll0)
                                                    val dyCanvas = accY + (scrollState.value - scroll0)
                                                    dragFreeW[id] = Offset(dxCanvas, dyCanvas)
                                                    val nc = snapColForDrag(st.col, dxCanvas)
                                                        .coerceIn(0, (cols - st.spanX).coerceAtLeast(0))
                                                    val nr = (st.row + snapUnits(dyCanvas, unitHpx)).coerceAtLeast(0)
                                                    val cand = st.copy(col = nc, row = nr)
                                                    // 他ウィジェットとの重なり（押しのけ対象）とアイコン/フォルダのセル衝突（置けない）
                                                    val conflict = latestRects.any { (oid, o) ->
                                                        oid != id &&
                                                            cand.col < o.col + o.spanX && cand.col + cand.spanX > o.col &&
                                                            cand.row < o.row + o.spanY && cand.row + cand.spanY > o.row
                                                    } || rectHitsIcon(cand)
                                                    lastCand = cand
                                                    if (conflict) {
                                                        dragConflictWidget = id
                                                        dragConflictPartner = conflictPartnerOf(cand, id)
                                                    } else {
                                                        dragConflictWidget = null
                                                        dragConflictPartner = null
                                                    }
                                                },
                                                onDragEnd = {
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
                                                        pendingUndo = id
                                                        undoDeletedGrid = latestRects[id]?.let { id to it }
                                                        widgetManager.hide(id)
                                                        onWidgetsChanged()
                                                        return@detectDragGestures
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
                                                },
                                                onDragCancel = {
                                                    dragFreeW.remove(id)
                                                    dragOverTrash = false
                                                    dragConflictWidget = null
                                                    dragConflictPartner = null
                                                    val st = start
                                                    if (st != null) dragRects[id] = st
                                                }
                                            )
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
                                WidgetResizeHandle(id, 0, -1, Alignment.TopCenter, 60.dp, 20.dp, unitWpx, unitHpx, step, latestColumns, latestRects, ::rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                                WidgetResizeHandle(id, 0, 1, Alignment.BottomCenter, 60.dp, 20.dp, unitWpx, unitHpx, step, latestColumns, latestRects, ::rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                                WidgetResizeHandle(id, -1, 0, Alignment.CenterStart, 20.dp, 60.dp, unitWpx, unitHpx, step, latestColumns, latestRects, ::rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                                WidgetResizeHandle(id, 1, 0, Alignment.CenterEnd, 20.dp, 60.dp, unitWpx, unitHpx, step, latestColumns, latestRects, ::rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                                WidgetResizeHandle(id, -1, -1, Alignment.TopStart, 32.dp, 32.dp, unitWpx, unitHpx, step, latestColumns, latestRects, ::rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                                WidgetResizeHandle(id, 1, -1, Alignment.TopEnd, 32.dp, 32.dp, unitWpx, unitHpx, step, latestColumns, latestRects, ::rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                                WidgetResizeHandle(id, -1, 1, Alignment.BottomStart, 32.dp, 32.dp, unitWpx, unitHpx, step, latestColumns, latestRects, ::rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
                                WidgetResizeHandle(id, 1, 1, Alignment.BottomEnd, 32.dp, 32.dp, unitWpx, unitHpx, step, latestColumns, latestRects, ::rectHitsIcon, dragRects, haptic, setResizeConflict, { resizingWidget = id }, { resizingWidget = null }) { old, g -> commitResize(old, g) }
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
                                Modifier.offset(
                                    x = (colXdp(pend.col) + pendingFree.x / density).dp,
                                    y = (unitHdp * pend.row + pendingFree.y / density).dp
                                )
                                    .width((unitWdp * pend.spanX).dp)
                                    .height((unitHdp * pend.spanY).dp)
                                    .zIndex(20f)
                                    .onGloballyPositioned { pendingCoords = it }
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
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                // タッチはこのオーバーレイで受ける（ウィジェット本体には触れさせない）
                                Box(
                                    Modifier.matchParentSize()
                                        .border(
                                            3.dp,
                                            if (pConflict) Color(0xFFFF5252) else Color(0xFF7FE3EE),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .pointerInput(pendId, unitWpx, unitHpx, subgridStep, density) {
                                            var startRect: WidgetGrid? = null
                                            var startRootPt = Offset.Zero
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
                                                            ?: Offset.Zero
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
                                                    val rc = pendingCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                                                    if (rc != null) {
                                                        accX = rc.x - startRootPt.x
                                                        accY = rc.y - startRootPt.y
                                                        dragOverTrash = overTrash(rc.x, rc.y)
                                                        // 画面端でホームを自動スクロール
                                                        val vx = rc.x - vpOrigin.x - hScroll.value
                                                        val vy = rc.y - vpOrigin.y - scrollState.value
                                                        val edgePx = 72f * density
                                                        if (vy < edgePx) {
                                                            scrollState.dispatchRawDelta(-max(8f, (edgePx - vy) * 0.3f))
                                                        } else if (vy > viewportHpx - edgePx) {
                                                            scrollState.dispatchRawDelta(max(8f, (vy - (viewportHpx - edgePx)) * 0.3f))
                                                        }
                                                        if (pageCountState.value > 1) {
                                                            if (vx < edgePx) {
                                                                hScroll.dispatchRawDelta(-max(8f, (edgePx - vx) * 0.3f))
                                                            } else if (vx > pageWpx - edgePx) {
                                                                hScroll.dispatchRawDelta(max(8f, (vx - (pageWpx - edgePx)) * 0.3f))
                                                            }
                                                        }
                                                    } else {
                                                        accX += drag.x
                                                        accY += drag.y
                                                        dragOverTrash = false
                                                    }
                                                    val dxCanvas = accX + (hScroll.value - hscroll0)
                                                    val dyCanvas = accY + (scrollState.value - scroll0)
                                                    pendingFree = Offset(dxCanvas, dyCanvas)
                                                    val totalU = latestColumns[0]
                                                    val nc = snapColForDrag(st.col, dxCanvas)
                                                        .coerceIn(0, (totalU - st.spanX).coerceAtLeast(0))
                                                    val nr = (st.row + snapUnits(dyCanvas, unitHpx)).coerceAtLeast(0)
                                                    val cand = st.copy(col = nc, row = nr)
                                                    lastCand = cand
                                                    pendingCand = cand
                                                    pendingConflict = latestRects.entries.firstOrNull { (oid, o) ->
                                                        oid != pendId &&
                                                            cand.col < o.col + o.spanX && cand.col + cand.spanX > o.col &&
                                                            cand.row < o.row + o.spanY && cand.row + cand.spanY > o.row
                                                    }?.key ?: if (rectHitsIcon(cand)) -1 else null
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
                                                        pendingUndo = pendId
                                                        undoDeletedGrid = st?.let { pendId to it }
                                                        widgetManager.hide(pendId)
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
                                                        if (pendingLocal == pendId) pendingLocal = null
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

            }
            }
            // ページインジケータ（横ページが2枚以上のとき）
            if (pageCount > 1) {
                Row(
                    Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                        // 明るい壁紙でもドットが見えるよう、薄い黒の pill 背景を敷く
                        .background(Color.Black.copy(alpha = 0.28f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(pageCount) { i ->
                        val dotSize by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (i == currentPage) 8.dp else 6.dp,
                            label = "pageDotSize"
                        )
                        val dotColor by androidx.compose.animation.animateColorAsState(
                            targetValue = Color.White.copy(alpha = if (i == currentPage) 0.9f else 0.35f),
                            label = "pageDotColor"
                        )
                        Box(
                            Modifier
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    dotScope.launch {
                                        hScroll.animateScrollTo((i * pageWpx).toInt().coerceIn(0, hScroll.maxValue))
                                    }
                                }
                                .padding(4.dp)
                                .size(dotSize)
                                .background(dotColor, CircleShape)
                        )
                    }
                }
            }
            // 編集中は画面下部に削除ボタンを出す（本体の8方向ハンドルと競合しないよう本体外に配置）
            // ロック中ウィジェット長押し時の解除バー
            val lockedId = lockedMenuWidget
            if (lockedId != null && editingWidget == null) {
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF7FE3EE), modifier = Modifier.size(18.dp))
                    Text("ロック中", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
                    TextButton(onClick = {
                        widgetManager.setLocked(lockedId, false)
                        lockedMenuWidget = null
                        lockTick++
                    }) {
                        Text("ロック解除", color = Color(0xFF7FE3EE), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
            // アイコンドラッグ中の「ホームから外す」ターゲット（下部中央）
            if (dragPositions.isNotEmpty() && editingWidget == null) {
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)
                        .size(64.dp)
                        .background(
                            if (dragOverTrash) Color(0xFFE53935) else Color.Black.copy(alpha = 0.6f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "ホームから外す", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
            val editId = editingWidget
            if (editId != null) {
                lockTick // ロック状態変更で再描画
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // ロック: ロック中は長押しでの移動/編集を無効化
                    val locked = widgetManager.isLocked(editId)
                    IconButton(
                        onClick = {
                            widgetManager.setLocked(editId, !locked)
                            lockTick++
                            // ロックしたら編集モードを終了（編集中のまま動かせてしまうのを防ぐ）
                            if (!locked) editingWidget = null
                        },
                        modifier = Modifier.padding(horizontal = 8.dp)
                            .size(56.dp)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                    ) {
                        Icon(
                            if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = if (locked) "ウィジェットのロックを解除" else "ウィジェットをロック",
                            tint = if (locked) Color(0xFF7FE3EE) else Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    // ウィジェット設定（提供元が configure を持つ場合のみ）
                    val configureIntent = widgetManager.configureIntent(editId)
                    if (configureIntent != null) {
                        IconButton(
                            onClick = { runCatching { ctx.startActivity(configureIntent) } },
                            modifier = Modifier.padding(horizontal = 8.dp)
                                .size(56.dp)
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "ウィジェットを設定", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                    IconButton(
                        onClick = {
                            editingWidget = null
                            pendingUndo = editId
                            widgetManager.hide(editId)
                            onWidgetsChanged()
                        },
                        modifier = Modifier.padding(horizontal = 8.dp)
                            .size(56.dp)
                            .background(
                                if (dragOverTrash) Color(0xFFE53935) else Color.Black.copy(alpha = 0.6f),
                                RoundedCornerShape(28.dp)
                            )
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "ウィジェットを削除", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            }
            // 移動/リサイズ直後の「元に戻す」バー
            val gridUndo = pendingGridUndo
            if (gridUndo != null && pendingUndo == null) {
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 96.dp)
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${gridUndo.label}しました", color = Color.White, fontSize = 13.sp)
                    TextButton(onClick = {
                        pendingGridUndo = null
                        gridUndo.items.forEach { (wid, g) ->
                            dragRects[wid] = g
                            widgetManager.setGridRect(wid, g, landscape)
                        }
                    }) {
                        Text("元に戻す", color = Color(0xFF7FE3EE), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
            // 削除直後に「元に戻す」バーを出す
            val undoId = pendingUndo
            if (undoId != null) {
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 96.dp)
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ウィジェットを削除しました", color = Color.White, fontSize = 13.sp)
                    TextButton(onClick = {
                        val wasPending = pendingLocal == undoId
                        pendingUndo = null
                        if (wasPending) {
                            // 未配置ウィジェットの削除取消し → 選ぶ前の浮遊状態に戻す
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
                    }) {
                        Text("元に戻す", color = Color(0xFF7FE3EE), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * ウィジェット編集モードのリサイズハンドル。
 * dirH: -1=左辺, 1=右辺, 0=無し / dirV: -1=上辺, 1=下辺, 0=無し。
 */
@Composable
private fun BoxScope.WidgetResizeHandle(
    id: Int,
    dirH: Int,
    dirV: Int,
    alignment: Alignment,
    w: Dp,
    h: Dp,
    unitWpx: Float,
    unitHpx: Float,
    step: Int,
    latestColumns: IntArray,
    latestRects: Map<Int, WidgetGrid>,
    iconBlocked: (WidgetGrid) -> Boolean,
    dragRects: MutableMap<Int, WidgetGrid>,
    haptic: HapticFeedback,
    onConflict: (Boolean, Int?) -> Unit,
    onStart: () -> Unit,
    onEnd: () -> Unit,
    onCommit: (WidgetGrid?, WidgetGrid) -> Unit
) {
    Box(
        Modifier.align(alignment).size(w, h)
            .background(Color(0xFF7FE3EE).copy(alpha = 0.9f), RoundedCornerShape(50))
            .semantics {
                val hLabel = when { dirH < 0 -> "左"; dirH > 0 -> "右"; else -> "中" }
                val vLabel = when { dirV < 0 -> "上"; dirV > 0 -> "下"; else -> "中" }
                contentDescription = "サイズ変更($hLabel$vLabel)"
            }
            .pointerInput(id, dirH, dirV, unitWpx, unitHpx, step) {
                var lastStepKey = ""
                var start: WidgetGrid? = null
                var accX = 0f
                var accY = 0f
                detectDragGestures(
                    onDragStart = {
                        start = dragRects[id] ?: latestRects[id]
                        accX = 0f
                        accY = 0f
                        onStart()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDrag = { change, drag ->
                        val st = start ?: return@detectDragGestures
                        change.consume()
                        accX += drag.x
                        accY += drag.y
                        val cols = latestColumns[0]
                        val dX = (accX / unitWpx / step).roundToInt() * step
                        val dY = (accY / unitHpx / step).roundToInt() * step
                        var c = st.col
                        var sx = st.spanX
                        var r = st.row
                        var sy = st.spanY
                        if (dirH > 0) {
                            sx = (st.spanX + dX).coerceIn(1, (cols - st.col).coerceAtLeast(1))
                        } else if (dirH < 0) {
                            val nc = (st.col + dX).coerceIn(0, st.col + st.spanX - 1)
                            c = nc
                            sx = st.col + st.spanX - nc
                        }
                        if (dirV > 0) {
                            sy = (st.spanY + dY).coerceIn(1, 16 * GRID_SUB)
                        } else if (dirV < 0) {
                            val nr = (st.row + dY).coerceIn(0, st.row + st.spanY - 1)
                            r = nr
                            sy = st.row + st.spanY - nr
                        }
                        val cand = WidgetGrid(c, r, sx, sy)
                        val conflict = latestRects.any { (oid, o) ->
                            oid != id &&
                                cand.col < o.col + o.spanX && cand.col + cand.spanX > o.col &&
                                cand.row < o.row + o.spanY && cand.row + cand.spanY > o.row
                        } || iconBlocked(cand)
                        if (conflict) {
                            val partner = latestRects.entries.firstOrNull { (oid, o) ->
                                oid != id &&
                                    cand.col < o.col + o.spanX && cand.col + cand.spanX > o.col &&
                                    cand.row < o.row + o.spanY && cand.row + cand.spanY > o.row
                            }?.key
                            onConflict(true, partner)
                        } else {
                            onConflict(false, null)
                            dragRects[id] = cand
                            // 1マス拡縮するたびに軽い触覚フィードバック
                            val stepKey = "${cand.col},${cand.row},${cand.spanX},${cand.spanY}"
                            if (stepKey != lastStepKey) {
                                lastStepKey = stepKey
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onDragEnd = {
                        onConflict(false, null)
                        onEnd()
                        val cur = dragRects[id]
                        if (cur != null && cur != start) onCommit(start, cur)
                    },
                    onDragCancel = {
                        onConflict(false, null)
                        onEnd()
                        start?.let { dragRects[id] = it }
                    }
                )
            }
    )
}

/**
 * AppWidgetHostView を包み、ウィジェット本体がタッチを消費しても長押しを検知する Android 側ラッパー。
 * 長押し確定時は子へ ACTION_CANCEL を送ってウィジェット側の長押し処理を止め、以降のイベントを消費する。
 */
private class WidgetTouchShield(context: Context) : FrameLayout(context) {
    var onLongPress: (() -> Unit)? = null
    // 指が乗っているか（DOWN〜UP/CANCEL）を親へ通知
    var onTouchActive: ((Boolean) -> Unit)? = null
    // 編集中か（true の間は子ウィジェットへタッチを渡さない）
    var editingActive: (() -> Boolean)? = null
    // 編集中にタップされた → 選択をこのウィジェットに切り替える
    var onTapInEditing: (() -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val timeout = ViewConfiguration.getLongPressTimeout().toLong()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var armed = false
    private var fired = false
    private var suppressed = false
    // 0=未確定, 1=親へ委譲(横スワイプまたは非スクロール縦スワイプ), 2=子ウィジェット内スクロール優先
    private var gestureMode = 0

    private fun canAnyChildScrollVertically(v: View, dir: Int): Boolean {
        if (v !== this && v.canScrollVertically(dir)) return true
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) {
                if (canAnyChildScrollVertically(v.getChildAt(i), dir)) return true
            }
        }
        return false
    }

    private fun cancelChild(ev: MotionEvent) {
        val cancel = MotionEvent.obtain(ev)
        cancel.action = MotionEvent.ACTION_CANCEL
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
    }

    private val fire = Runnable {
        if (armed && !fired) {
            fired = true
            // 長押しドラッグ確定時のみ親のスクロールを抑止する
            onTouchActive?.invoke(true)
            parent?.requestDisallowInterceptTouchEvent(true)
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            // ウィジェット側に押下継続をキャンセルさせる
            if (!suppressed) {
                val cancel = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_CANCEL, downX, downY, 0)
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
            }
            onLongPress?.invoke()
        }
    }

    private fun disarm() {
        armed = false
        handler.removeCallbacks(fire)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                armed = true
                fired = false
                gestureMode = 0
                suppressed = editingActive?.invoke() == true
                handler.removeCallbacks(fire)
                if (suppressed) {
                    // 編集中: 子に渡さず、長押しでドラッグ開始／タップで選択切替のみ受け付ける
                    onTouchActive?.invoke(true)
                    handler.postDelayed(fire, timeout)
                    return true
                }
                handler.postDelayed(fire, timeout)
            }
            MotionEvent.ACTION_MOVE -> {
                if (suppressed) return true
                if (fired) return true
                if (gestureMode == 1) return false
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (gestureMode == 0 && (abs(dx) > slop || abs(dy) > slop)) {
                    disarm()
                    if (abs(dx) > abs(dy)) {
                        // 横スワイプ: 即座に子ウィジェットをキャンセルし、親の横ページ送りへ委譲
                        gestureMode = 1
                        cancelChild(ev)
                        onTouchActive?.invoke(false)
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return false
                    } else {
                        // 縦スワイプ: 子ウィジェットが縦スクロール可能な場合のみ優先、そうでなければ親へ委譲
                        val dir = if (dy < 0f) 1 else -1
                        if (canAnyChildScrollVertically(this, dir)) {
                            gestureMode = 2
                            onTouchActive?.invoke(true)
                            parent?.requestDisallowInterceptTouchEvent(true)
                        } else {
                            gestureMode = 1
                            cancelChild(ev)
                            onTouchActive?.invoke(false)
                            parent?.requestDisallowInterceptTouchEvent(false)
                            return false
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasPassedToParent = (gestureMode == 1)
                disarm()
                gestureMode = 0
                onTouchActive?.invoke(false)
                parent?.requestDisallowInterceptTouchEvent(false)
                if (suppressed) {
                    suppressed = false
                    if (fired) {
                        fired = false
                    } else if (ev.actionMasked == MotionEvent.ACTION_UP) {
                        onTapInEditing?.invoke()
                    }
                    return true
                }
                if (fired) {
                    fired = false
                    return true
                }
                if (wasPassedToParent) return false
            }
        }
        if (fired) return true // 長押し確定後のイベントはウィジェットに渡さない
        return super.dispatchTouchEvent(ev)
    }

    override fun onDetachedFromWindow() {
        disarm()
        onTouchActive?.invoke(false)
        super.onDetachedFromWindow()
    }
}
