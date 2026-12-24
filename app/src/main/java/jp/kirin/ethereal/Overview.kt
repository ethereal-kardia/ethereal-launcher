package jp.kirin.ethereal

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** オーバービュー用: ホーム1マス分のアイコン情報（col は全ページ通しのセル列） */
data class OverviewItem(val key: String, val col: Int, val row: Int)

/** オーバービュー用: ウィジェット矩形（サブグリッド単位） */
data class OverviewWidget(val col: Int, val row: Int, val spanX: Int, val spanY: Int)

/** ピンチインで開くページ俯瞰に使うホームのスナップショット */
data class OverviewSnapshot(
    val pageCount: Int,
    val columns: Int,
    val rows: Int,
    val sub: Int,
    val landscape: Boolean = false,
    val currentPage: Int,
    val items: List<OverviewItem>,
    val widgets: List<OverviewWidget>,
    val rowsPerVPage: Int = 0,
    val vPageCount: Int = 1,
    val currentVPage: Int = 0
)

/** 指定行以降の縦ページにアイコン・フォルダ・ウィジェットが残っているか判定する純粋関数 */
internal fun hasItemsInVerticalPageFrom(
    minRow: Int,
    sub: Int,
    items: List<OverviewItem>,
    widgets: List<OverviewWidget>
): Boolean {
    if (minRow <= 0 || sub <= 0) return false
    val minSubRow = minRow * sub
    return items.any { it.row >= minRow } || widgets.any { it.row + it.spanY > minSubRow }
}

/** 指定した横ページ(0始まり)にアイコン・フォルダ・ウィジェットが残っているか判定する純粋関数 */
internal fun hasItemsInHorizontalPage(
    page: Int,
    columns: Int,
    sub: Int,
    items: List<OverviewItem>,
    widgets: List<OverviewWidget>
): Boolean {
    if (page < 0 || columns <= 0 || sub <= 0) return false
    val pageSubCols = columns * sub
    val startSub = page * pageSubCols
    val endSub = startSub + pageSubCols
    return items.any { it.col / columns == page } ||
        widgets.any { it.col < endSub && it.col + it.spanX > startSub }
}

/** 横ページ削除後に表示すべきページ番号を返す純粋関数 */
internal fun pageAfterHorizontalRemoval(currentPage: Int, removedPage: Int, newPageCount: Int): Int {
    if (newPageCount <= 1) return 0
    val next = if (currentPage > removedPage) currentPage - 1 else currentPage
    return next.coerceIn(0, newPageCount - 1)
}

/** 2つの横ページを入れ替えた後に表示すべきページ番号を返す純粋関数 */
internal fun pageAfterHorizontalSwap(currentPage: Int, pageA: Int, pageB: Int): Int = when (currentPage) {
    pageA -> pageB
    pageB -> pageA
    else -> currentPage
}

/** HomeGrid が現在のレイアウトを書き出し、ホームメニュー(オーバービュー)が読む。ページ移動要求も逆流させる */
object HomeOverviewBus {
    var snapshot by mutableStateOf<OverviewSnapshot?>(null)
    var jumpRequest by mutableStateOf<Int?>(null)
    var verticalJumpRequest by mutableStateOf<Int?>(null)
}

@Composable
private fun MiniOverviewIcon(app: AppEntry, modifier: Modifier = Modifier, size: Dp) {
    val bmp = remember(app.component) { runCatching { AppRepository.iconBitmap(app, 48) }.getOrNull() }
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = modifier.size(size))
    } else {
        Box(modifier.size(size).background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(3.dp)))
    }
}

@Composable
private fun OverviewInsertSlot(insertAt: Int, thumbH: Float, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp, thumbH.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1B2329).copy(alpha = 0.65f))
            .border(1.dp, Color(0xFF3FB8C9).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Add,
            contentDescription = "${insertAt + 1}ページ目に追加",
            tint = Color(0xFF7FE3EE),
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * ページサムネイルの横並び。アイコン配置とウィジェット矩形を縮小して描き、
 * タップでそのページへ移動、前後・間の「＋」タップで好きな位置に新ページを挿入する。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeOverviewStrip(
    appsByKey: Map<String, AppEntry>,
    onSelectPage: (Int, Int) -> Unit,
    canAddPage: Boolean = false,
    onInsertPage: ((Int) -> Unit)? = null,
    canRemovePage: Boolean = false,
    onRemovePage: ((Int) -> Unit)? = null,
    onSwapPages: ((Int, Int) -> Unit)? = null
) {
    val snap = HomeOverviewBus.snapshot ?: return
    val haptic = LocalHapticFeedback.current
    val (thumbW, thumbH) = overviewThumbSize(snap.landscape)
    val cols = snap.columns.coerceAtLeast(1)
    val totalRows = snap.rows.coerceAtLeast(1)
    val vPageCount = snap.vPageCount.coerceAtLeast(1)
    val sub = snap.sub.coerceAtLeast(1)
    val totalSubCols = cols * sub
    val rowGapDp = 8f
    val insertSlotH = thumbH * vPageCount + rowGapDp * (vPageCount - 1)
    val widgetsByPage = remember(snap.widgets, totalSubCols) { snap.widgets.groupBy { it.col / totalSubCols } }
    val itemsByPage = remember(snap.items, cols) { snap.items.groupBy { it.col / cols } }
    val showInsert = canAddPage && onInsertPage != null
    val initialIdx = overviewInitialScrollIndex(snap.currentPage, snap.pageCount, showInsert)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIdx)
    LaunchedEffect(snap.currentPage, snap.pageCount, showInsert) {
        listState.scrollToItem(overviewInitialScrollIndex(snap.currentPage, snap.pageCount, showInsert))
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showInsert) {
            item(key = "add_0") {
                OverviewInsertSlot(insertAt = 0, thumbH = insertSlotH) { onInsertPage(0) }
            }
        }
        for (p in 0 until snap.pageCount) {
            item(key = "page_$p") {
                val pageWidgetsAll = widgetsByPage[p].orEmpty()
                val pageItemsAll = itemsByPage[p].orEmpty()
                val isHorizontalPageEmpty = pageWidgetsAll.isEmpty() && pageItemsAll.isEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(rowGapDp.dp)) {
                    for (vp in 0 until vPageCount) {
                        val rowRange = overviewVerticalRowRange(vp, vPageCount, snap.rowsPerVPage, totalRows)
                        val cellRows = (rowRange.last - rowRange.first + 1).coerceAtLeast(1)
                        val cellSubRows = cellRows * sub
                        val startSubRow = rowRange.first * sub
                        val endSubRow = (rowRange.last + 1) * sub
                        val iw = overviewIconSize(thumbW, thumbH, cols, cellRows)
                        val cellWidgets = filterOverviewWidgetsForCell(pageWidgetsAll, p, cols, sub, rowRange)
                        val cellItems = filterOverviewItemsForCell(pageItemsAll, p, cols, rowRange)
                        val sel = p == snap.currentPage && (vPageCount == 1 || vp == snap.currentVPage)
                        val cellLabel = if (vPageCount > 1) "${p + 1}-${vp + 1}" else "${p + 1}"
                        Box(
                            Modifier.size(thumbW.dp, thumbH.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1B2329))
                                .border(1.5.dp, if (sel) Color(0xFF3FB8C9) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { onSelectPage(p, vp) },
                                    onLongClick = if (canRemovePage && onRemovePage != null) {
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onRemovePage(p)
                                        }
                                    } else null
                                )
                        ) {
                            val isCellEmpty = cellWidgets.isEmpty() && cellItems.isEmpty()
                            if (isCellEmpty) {
                                Text(
                                    "空",
                                    color = Color.White.copy(alpha = 0.25f),
                                    fontSize = 13.sp,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                            if (vp == 0 && isHorizontalPageEmpty && canRemovePage && onRemovePage != null) {
                                Box(
                                    Modifier.align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0E1318).copy(alpha = 0.85f))
                                        .border(1.dp, Color(0xFFFF7A7A).copy(alpha = 0.55f), CircleShape)
                                        .clickable { onRemovePage(p) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "${p + 1}ページ目を削除",
                                        tint = Color(0xFFFF9A9A),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            // ウィジェットは半透明の矩形で表現（該当縦ページの行範囲にクランプ）
                            cellWidgets.forEach { wg ->
                                val pg = (wg.col / totalSubCols).coerceAtLeast(0)
                                val relTop = (wg.row - startSubRow).coerceIn(0, cellSubRows)
                                val relBottom = (wg.row + wg.spanY - startSubRow).coerceIn(relTop, cellSubRows)
                                val clampedSpanY = (relBottom - relTop).coerceAtLeast(1)
                                val x = ((wg.col - pg * totalSubCols).coerceAtLeast(0) * thumbW / totalSubCols).dp
                                val y = (relTop * thumbH / cellSubRows).dp
                                val ww = (wg.spanX.coerceAtLeast(1) * thumbW / totalSubCols).coerceAtLeast(4f).dp
                                val wh = (clampedSpanY * thumbH / cellSubRows).coerceAtLeast(4f).dp
                                Box(
                                    Modifier.offset(x, y).size(ww, wh)
                                        .background(Color.White.copy(alpha = 0.13f), RoundedCornerShape(4.dp))
                                )
                            }
                            // アイコンをセル位置どおりに縮小配置
                            cellItems.forEach { it ->
                                val c = (it.col % cols).coerceAtLeast(0)
                                val r = (it.row - rowRange.first).coerceIn(0, cellRows - 1)
                                val x = (c * thumbW / cols + (thumbW / cols - iw) / 2f).dp
                                val y = (r * thumbH / cellRows + (thumbH / cellRows - iw) / 2f).dp
                                if (it.key.startsWith("folder:") || it.key.startsWith("dfolder:") || it.key.startsWith("shortcut:")) {
                                    Box(
                                        Modifier.offset(x, y).size(iw.dp)
                                            .background(Color(0xFF3FB8C9).copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                    )
                                } else {
                                    val app = appsByKey[it.key.removePrefix("app:")]
                                    if (app != null) {
                                        MiniOverviewIcon(app, Modifier.offset(x, y), iw.dp)
                                    } else {
                                        Box(
                                            Modifier.offset(x, y).size(iw.dp)
                                                .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                                        )
                                    }
                                }
                            }
                            val showSwap = vp == 0 && snap.pageCount > 1 && onSwapPages != null
                            Row(
                                Modifier.align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (showSwap && p > 0) {
                                    Box(
                                        Modifier.size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0E1318).copy(alpha = 0.8f))
                                            .clickable { onSwapPages(p, p - 1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.ChevronLeft,
                                            contentDescription = "${p + 1}ページ目を左へ移動",
                                            tint = Color(0xFF7FE3EE),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    Box(Modifier.size(28.dp))
                                }
                                Text(
                                    cellLabel,
                                    color = if (sel) Color(0xFF7FE3EE) else Color.White.copy(alpha = 0.55f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (showSwap && p < snap.pageCount - 1) {
                                    Box(
                                        Modifier.size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0E1318).copy(alpha = 0.8f))
                                            .clickable { onSwapPages(p, p + 1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = "${p + 1}ページ目を右へ移動",
                                            tint = Color(0xFF7FE3EE),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    Box(Modifier.size(28.dp))
                                }
                            }
                        }
                    }
                }
            }
            if (showInsert) {
                item(key = "add_${p + 1}") {
                    OverviewInsertSlot(insertAt = p + 1, thumbH = insertSlotH) { onInsertPage(p + 1) }
                }
            }
        }
    }
}

/** オーバービューを開いたときに現在ページが見えやすい開始インデックスを返す純粋関数 */
internal fun overviewInitialScrollIndex(currentPage: Int, pageCount: Int, hasInsertSlots: Boolean = false): Int {
    if (pageCount <= 1) return 0
    val clamped = currentPage.coerceIn(0, pageCount - 1)
    return if (hasInsertSlots) {
        (clamped * 2).coerceAtLeast(0)
    } else {
        (clamped - 1).coerceAtLeast(0)
    }
}

/** 画面の向きに応じたオーバービューサムネイル寸法(dp)を返す純粋関数 */
internal fun overviewThumbSize(landscape: Boolean): Pair<Float, Float> =
    if (landscape) 220f to 136f else 140f to 220f

/** サムネイル内で縦横どちらのセルにも収まるアイコンサイズ(dp)を返す純粋関数 */
internal fun overviewIconSize(thumbW: Float, thumbH: Float, cols: Int, rows: Int): Float =
    minOf(thumbW / cols.coerceAtLeast(1), thumbH / rows.coerceAtLeast(1)) * 0.62f

/** アイコンとウィジェット双方の下端を含めたオーバービュー必要行数を計算する純粋関数 */
internal fun computeOverviewRows(rowsMin: Int, itemMaxRow: Int?, widgets: Collection<WidgetGrid>, sub: Int): Int {
    val safeSub = sub.coerceAtLeast(1)
    val itemRows = if (itemMaxRow != null) itemMaxRow + 1 else 0
    val widgetRows = widgets.maxOfOrNull { (it.row.coerceAtLeast(0) + it.spanY.coerceAtLeast(1) + safeSub - 1) / safeSub } ?: 0
    return maxOf(rowsMin.coerceAtLeast(1), itemRows, widgetRows)
}

/** 縦ページ番号に応じた表示対象のセル行範囲を返す純粋関数 */
internal fun overviewVerticalRowRange(vPage: Int, vPageCount: Int, rowsPerVPage: Int, totalRows: Int): IntRange {
    if (vPageCount <= 1 || rowsPerVPage <= 0) {
        return 0 until totalRows.coerceAtLeast(1)
    }
    val safeVp = vPage.coerceIn(0, vPageCount - 1)
    val start = safeVp * rowsPerVPage
    return start until (start + rowsPerVPage)
}

/** 指定した横ページ・縦行範囲に属するアイコンだけを抽出する純粋関数 */
internal fun filterOverviewItemsForCell(
    items: List<OverviewItem>,
    hPage: Int,
    columns: Int,
    rowRange: IntRange
): List<OverviewItem> {
    if (hPage < 0 || columns <= 0) return emptyList()
    return items.filter { it.col / columns == hPage && it.row in rowRange }
}

/** 指定した横ページ・縦行範囲と交差するウィジェットだけを抽出する純粋関数 */
internal fun filterOverviewWidgetsForCell(
    widgets: List<OverviewWidget>,
    hPage: Int,
    columns: Int,
    sub: Int,
    rowRange: IntRange
): List<OverviewWidget> {
    if (hPage < 0 || columns <= 0 || sub <= 0) return emptyList()
    val pageSubCols = columns * sub
    val startSubCol = hPage * pageSubCols
    val endSubCol = startSubCol + pageSubCols
    val startSubRow = rowRange.first * sub
    val endSubRow = (rowRange.last + 1) * sub
    return widgets.filter { wg ->
        wg.col < endSubCol && wg.col + wg.spanX > startSubCol &&
            wg.row < endSubRow && wg.row + wg.spanY > startSubRow
    }
}
