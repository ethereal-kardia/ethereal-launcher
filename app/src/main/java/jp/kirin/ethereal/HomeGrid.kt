package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull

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
    widgetViews: List<AppWidgetHostView>,
    widgetManager: WidgetHostManager,
    onAppClick: (AppEntry) -> Unit,
    onAppLongPress: (AppEntry) -> Unit,
    onFolderClick: (String, AppFolder) -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onOpenDrawer: () -> Unit = {},
    onEmptyLongPress: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = scale.coerceIn(0, 4)
    val iconDp = listOf(36, 44, 52, 62, 72)[s]
    val cellHdp = (iconDp + 42).toFloat()
    val density = LocalDensity.current.density

    BoxWithConstraints(modifier.fillMaxSize()) {
        val cellWdp = max(1f, ((maxWidth - 16.dp) / columns).value)
        val cellWpx = cellWdp * density
        val cellHpx = cellHdp * density
        val dragRects = remember(widgetViews) { mutableStateMapOf<Int, WidgetGrid>() }
        // 長押しで編集モードに入ったウィジェットのID（null=通常）
        var editingWidget by remember { mutableStateOf<Int?>(null) }
        // pointerInput のコルーチンから最新の配置を読むための共有マップ（状態ではない）
        val latestRects = remember(widgetViews) { mutableMapOf<Int, WidgetGrid>() }
        val latestColumns = remember(widgetViews) { intArrayOf(columns) }
        latestColumns[0] = columns
        // アイコン/フォルダのドラッグ中位置と最新配置
        val dragPositions = remember { mutableStateMapOf<String, Pair<Int, Int>>() }
        val latestItemPositions = remember { mutableMapOf<String, Pair<Int, Int>>() }

        val effective = LinkedHashMap<Int, WidgetGrid>()
        val occupied = HashSet<Long>()

        fun inBounds(r: WidgetGrid): Boolean =
            r.col >= 0 && r.row >= 0 && r.spanX >= 1 && r.spanY >= 1 && r.col + r.spanX <= columns

        fun overlapsAny(r: WidgetGrid, ignoreId: Int): Boolean =
            effective.any { (id, o) ->
                id != ignoreId &&
                    r.col < o.col + o.spanX && r.col + r.spanX > o.col &&
                    r.row < o.row + o.spanY && r.row + r.spanY > o.row
            }

        fun fitsFree(r: WidgetGrid): Boolean = inBounds(r) && !overlapsAny(r, -1)

        fun mark(r: WidgetGrid) {
            for (rr in r.row until r.row + r.spanY) {
                for (cc in r.col until r.col + r.spanX) {
                    occupied.add(rr * 1000L + cc)
                }
            }
        }

        fun findFree(sx: Int, sy: Int): WidgetGrid {
            var row = 0
            while (row < 500) {
                for (col in 0..(columns - sx)) {
                    val cand = WidgetGrid(col, row, sx, sy)
                    if (fitsFree(cand)) return cand
                }
                row++
            }
            return WidgetGrid(0, row, sx, sy)
        }

        // ウィジェットの配置を決める（ドラッグ中 → 保存値 → 自動配置）
        widgetViews.forEach { hv ->
            val id = hv.appWidgetId
            val minDp = widgetManager.infoMinSizeDp(id)
            val defSX = ceil(minDp.first / cellWdp).toInt().coerceIn(1, columns)
            val defSY = ceil(minDp.second / cellHdp).toInt().coerceIn(1, 8)
            val dragged = dragRects[id]
            val base = dragged ?: widgetManager.gridRect(id)
            val rect: WidgetGrid = if (base != null) {
                val sx = base.spanX.coerceIn(1, columns)
                val sy = base.spanY.coerceIn(1, 16)
                val c = base.col.coerceIn(0, (columns - sx).coerceAtLeast(0))
                val fixed = WidgetGrid(c, base.row.coerceAtLeast(0), sx, sy)
                if (dragged != null || fitsFree(fixed)) fixed else findFree(defSX, defSY)
            } else {
                findFree(defSX, defSY)
            }
            effective[id] = rect
            mark(rect)
        }

        // アプリ/フォルダは保存済み位置があればそこへ、無ければウィジェットの無いマスへ行優先で詰める
        val placements = ArrayList<Triple<GridItem, String, IntArray>>()
        var maxRow = rowsMin - 1
        entries.forEach { item ->
            val itemKey = when (item) {
                is GridItem.AppItem -> "app:" + item.app.component.flattenToString()
                is GridItem.FolderItem -> "folder:" + item.folder.id
            }
            val saved = dragPositions[itemKey] ?: HomeLayoutStore.position(ctx, itemKey)
            var pr = 0
            var pc = 0
            var found = false
            if (saved != null) {
                val c = saved.first
                val r = saved.second
                if (c in 0 until columns && r >= 0 && !occupied.contains(r * 1000L + c)) {
                    pc = c
                    pr = r
                    found = true
                }
            }
            if (!found) {
                while (!found && pr < 500) {
                    for (c in 0 until columns) {
                        if (!occupied.contains(pr * 1000L + c)) {
                            pc = c
                            found = true
                            break
                        }
                    }
                    if (!found) pr++
                }
            }
            occupied.add(pr * 1000L + pc)
            placements.add(Triple(item, itemKey, intArrayOf(pc, pr)))
            if (pr > maxRow) maxRow = pr
        }
        effective.forEach { (_, r) ->
            if (r.row + r.spanY - 1 > maxRow) maxRow = r.row + r.spanY - 1
        }
        val totalRows = (maxRow + 1).coerceAtLeast(1)
        // 画面より短くてもキャンバスを最小ビューポート高まで広げる（余白タップで編集解除できるように）
        val canvasHeight = (maxOf(cellHdp * totalRows + 8f, maxHeight.value)).dp

        latestRects.clear()
        latestRects.putAll(effective)
        latestItemPositions.clear()
        placements.forEach { (_, k, pos) -> latestItemPositions[k] = pos[0] to pos[1] }

        // ウィジェットへ実サイズを通知（リサイズ時に再通知）
        val layoutKey = effective.entries.joinToString(";") {
            "${it.key}:${it.value.col},${it.value.row},${it.value.spanX},${it.value.spanY}"
        } + "|" + columns + "|" + s
        LaunchedEffect(layoutKey) {
            effective.forEach { (id, r) ->
                val w = (r.spanX * cellWdp - widgetPadding * 2).toInt().coerceAtLeast(40)
                val h = (r.spanY * cellHdp - 4).toInt().coerceAtLeast(20)
                widgetManager.updateWidgetOptions(id, w, h)
            }
        }

        val scrollState = rememberScrollState()
        Box(Modifier.fillMaxSize()) {
            // 編集モード中は画面のどこをタップしても解除（ウィジェット本体/ハンドル以外）
            if (editingWidget != null) {
                Box(
                    Modifier.matchParentSize().clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { editingWidget = null }
                )
            }
            Box(
                Modifier.fillMaxSize().verticalScroll(scrollState).pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        // ウィジェット領域の判定（コンテンツ座標。スクロール分を足す）
                        val cx = down.position.x
                        val cy = down.position.y + scrollState.value
                        var hitId = -1
                        latestRects.forEach { (wid, r) ->
                            val x0 = 8f * density + r.col * cellWpx
                            val y0 = r.row * cellHpx
                            if (cx >= x0 && cx < x0 + r.spanX * cellWpx && cy >= y0 && cy < y0 + r.spanY * cellHpx) hitId = wid
                        }
                        // アイコン/フォルダのセル上か
                        val cellCol = ((cx - 8f * density) / cellWpx).toInt()
                        val cellRow = (cy / cellHpx).toInt()
                        val hitIcon = latestItemPositions.values.any { it.first == cellCol && it.second == cellRow }
                        if (hitId >= 0) {
                            // ウィジェットの長押し→編集モードは WidgetTouchShield(Android側)で検知する。
                            // ウィジェット自身がDOWNを消費するとCompose側のポインタ入力に届かず、
                            // ここの長押し判定に失敗する（時計/Google検索ウィジェット等）ため。
                        } else if (hitIcon) {
                            // アイコン/フォルダは各セルのジェスチャに任せる
                        } else {
                            // 余白の長押し→ホームメニュー（アイコン/ウィジェット長押しと競合しないよう個別判定）
                            val lp = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                    val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                                    if (!c.pressed) return@withTimeoutOrNull false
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
                            } else {
                                // 長押しでない時は上スワイプ等をMainパスで観測
                                var totalY = 0f
                                var fired = false
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!c.pressed) break
                                    if (!c.isConsumed) totalY += c.positionChange().y
                                    if (!fired && totalY < -90f && scrollState.maxValue == 0 && ev.changes.count { it.pressed } == 1) {
                                        fired = true
                                        onOpenDrawer()
                                    }
                                }
                            }
                        }
                    }
                }
            ) {
                Box(Modifier.fillMaxWidth().height(canvasHeight)) {
                // 編集モード中は余白タップで解除（このキャンバスは必ずビューポート以上ある）
                if (editingWidget != null) {
                    Box(
                        Modifier.matchParentSize().clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { editingWidget = null }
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
                    Box(
                        Modifier.offset(x = 8.dp + (cellWdp * col).dp, y = (cellHdp * row).dp)
                            .width(cellWdp.dp).height(cellHdp.dp)
                            .background(
                                if (dragPositions.containsKey(itemKey)) Color.White.copy(alpha = 0.18f) else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                            .pointerInput(itemKey, cellWpx, cellHpx) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val longPress = awaitLongPressOrCancellation(down.id)
                                    if (longPress == null) {
                                        // 指が離れていればタップ、押したままならスクロール等なので無視
                                        val stillPressed = currentEvent.changes.any { it.id == down.id && it.pressed }
                                        if (!stillPressed) onTap()
                                    } else {
                                        val startPos = dragPositions[itemKey] ?: latestItemPositions[itemKey]
                                        if (startPos == null) return@awaitEachGesture
                                        dragPositions[itemKey] = startPos
                                        var accX = 0f
                                        var accY = 0f
                                        var moved = false
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!c.pressed) break
                                            c.consume()
                                            accX = c.position.x - down.position.x
                                            accY = c.position.y - down.position.y
                                            val cols = latestColumns[0]
                                            val nc = (startPos.first + (accX / cellWpx).roundToInt()).coerceIn(0, cols - 1)
                                            val nr = (startPos.second + (accY / cellHpx).roundToInt()).coerceAtLeast(0)
                                            if (abs(accX) > cellWpx * 0.25f || abs(accY) > cellHpx * 0.25f) moved = true
                                            if (nc != startPos.first || nr != startPos.second) moved = true
                                            dragPositions[itemKey] = nc to nr
                                        }
                                        val cur = dragPositions[itemKey]
                                        if (!moved || cur == null) {
                                            dragPositions.remove(itemKey)
                                            onLong()
                                        } else {
                                            val conflict = latestRects.any { (_, o) ->
                                                cur.first >= o.col && cur.first < o.col + o.spanX &&
                                                    cur.second >= o.row && cur.second < o.row + o.spanY
                                            } || latestItemPositions.any { (k, p) ->
                                                k != itemKey && p.first == cur.first && p.second == cur.second
                                            }
                                            dragPositions.remove(itemKey)
                                            if (!conflict) {
                                                HomeLayoutStore.setPosition(ctx, itemKey, cur.first, cur.second)
                                            }
                                        }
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
                // ウィジェット
                widgetViews.forEach { hv ->
                    val id = hv.appWidgetId
                    val r = effective[id] ?: return@forEach
                    val editing = editingWidget == id
                    key(id) {
                        Box(
                            Modifier.offset(x = (8 + cellWdp * r.col).dp, y = (cellHdp * r.row).dp)
                                .width((cellWdp * r.spanX).dp)
                                .height((cellHdp * r.spanY).dp)
                        ) {
                            Box(
                                Modifier.fillMaxSize().padding(horizontal = widgetPadding.dp, vertical = 2.dp)
                            ) {
                                AndroidView(
                                    factory = { c ->
                                        (hv.parent as? ViewGroup)?.removeView(hv)
                                        // ウィジェット自身が DOWN を消費すると Compose 側の長押し判定に届かないため、
                                        // Android 側のラッパーで長押しを検知して編集モードへ入る
                                        WidgetTouchShield(c).apply {
                                            onLongPress = { editingWidget = id }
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
                            // 編集モード: 枠線 + 本体ドラッグで移動 + 削除/サイズ変更ハンドル
                            if (editing) {
                                Box(
                                    Modifier.matchParentSize()
                                        .border(2.dp, Color(0xFF7FE3EE), RoundedCornerShape(12.dp))
                                )
                                // 本体を指でドラッグして移動（ウィジェット操作を無効化するオーバーレイ）
                                Box(
                                    Modifier.matchParentSize()
                                        .pointerInput(id, cellWpx, cellHpx) {
                                            var start: WidgetGrid? = null
                                            var accX = 0f
                                            var accY = 0f
                                            detectDragGestures(
                                                onDragStart = {
                                                    start = dragRects[id] ?: latestRects[id]
                                                    accX = 0f
                                                    accY = 0f
                                                },
                                                onDrag = { change, drag ->
                                                    val st = start ?: return@detectDragGestures
                                                    change.consume()
                                                    accX += drag.x
                                                    accY += drag.y
                                                    val cols = latestColumns[0]
                                                    val nc = (st.col + (accX / cellWpx).roundToInt())
                                                        .coerceIn(0, (cols - st.spanX).coerceAtLeast(0))
                                                    val nr = (st.row + (accY / cellHpx).roundToInt()).coerceAtLeast(0)
                                                    dragRects[id] = st.copy(col = nc, row = nr)
                                                },
                                                onDragEnd = {
                                                    val st = start
                                                    val cur = dragRects[id]
                                                    if (st != null && cur != null) {
                                                        val conflict = latestRects.any { (oid, o) ->
                                                            oid != id &&
                                                                cur.col < o.col + o.spanX && cur.col + cur.spanX > o.col &&
                                                                cur.row < o.row + o.spanY && cur.row + cur.spanY > o.row
                                                        }
                                                        if (conflict) dragRects[id] = st else widgetManager.setGridRect(id, cur)
                                                    }
                                                },
                                                onDragCancel = {
                                                    val st = start
                                                    if (st != null) dragRects[id] = st
                                                }
                                            )
                                        }
                                )
                                // 削除（右上）
                                IconButton(
                                    onClick = {
                                        editingWidget = null
                                        onRemoveWidget(id)
                                    },
                                    modifier = Modifier.align(Alignment.TopEnd).size(36.dp)
                                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "ウィジェットを削除", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                                // リサイズハンドル（右下）
                                Box(
                                    Modifier.align(Alignment.BottomEnd).size(40.dp)
                                        .background(Color(0xFF7FE3EE).copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                                        .pointerInput(id, cellWpx, cellHpx) {
                                            var start: WidgetGrid? = null
                                            var accX = 0f
                                            var accY = 0f
                                            detectDragGestures(
                                                onDragStart = {
                                                    start = dragRects[id] ?: latestRects[id]
                                                    accX = 0f
                                                    accY = 0f
                                                },
                                                onDrag = { change, drag ->
                                                    val st = start ?: return@detectDragGestures
                                                    change.consume()
                                                    accX += drag.x
                                                    accY += drag.y
                                                    val cols = latestColumns[0]
                                                    val nsx = (st.spanX + (accX / cellWpx).roundToInt())
                                                        .coerceIn(1, (cols - st.col).coerceAtLeast(1))
                                                    val nsy = (st.spanY + (accY / cellHpx).roundToInt()).coerceIn(1, 16)
                                                    val cand = st.copy(spanX = nsx, spanY = nsy)
                                                    val conflict = latestRects.any { (oid, o) ->
                                                        oid != id &&
                                                            cand.col < o.col + o.spanX && cand.col + cand.spanX > o.col &&
                                                            cand.row < o.row + o.spanY && cand.row + cand.spanY > o.row
                                                    }
                                                    if (!conflict) dragRects[id] = cand
                                                },
                                                onDragEnd = {
                                                    val cur = dragRects[id]
                                                    val st = start
                                                    if (cur != null && cur != st) widgetManager.setGridRect(id, cur)
                                                },
                                                onDragCancel = {
                                                    val st = start
                                                    if (st != null) dragRects[id] = st
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.OpenInFull, contentDescription = "サイズ変更", tint = Color.Black, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }

            }
            }
        }
    }
}

/**
 * AppWidgetHostView を包み、ウィジェット本体がタッチを消費しても長押しを検知する Android 側ラッパー。
 * 長押し確定時は子へ ACTION_CANCEL を送ってウィジェット側の長押し処理を止め、以降のイベントを消費する。
 */
private class WidgetTouchShield(context: Context) : FrameLayout(context) {
    var onLongPress: (() -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val timeout = ViewConfiguration.getLongPressTimeout().toLong()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var armed = false
    private var fired = false

    private val fire = Runnable {
        if (armed && !fired) {
            fired = true
            // ウィジェット側に押下継続をキャンセルさせる
            val cancel = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_CANCEL, downX, downY, 0)
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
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
                handler.removeCallbacks(fire)
                handler.postDelayed(fire, timeout)
            }
            MotionEvent.ACTION_MOVE -> {
                if (armed && !fired && (abs(ev.x - downX) > slop || abs(ev.y - downY) > slop)) disarm()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                disarm()
                if (fired) {
                    fired = false
                    return true
                }
            }
        }
        if (fired) return true // 長押し確定後のイベントはウィジェットに渡さない
        return super.dispatchTouchEvent(ev)
    }

    override fun onDetachedFromWindow() {
        disarm()
        super.onDetachedFromWindow()
    }
}
