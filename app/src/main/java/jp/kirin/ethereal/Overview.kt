package jp.kirin.ethereal

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
    val widgets: List<OverviewWidget>
)

/** HomeGrid が現在のレイアウトを書き出し、ホームメニュー(オーバービュー)が読む。ページ移動要求も逆流させる */
object HomeOverviewBus {
    var snapshot by mutableStateOf<OverviewSnapshot?>(null)
    var jumpRequest by mutableStateOf<Int?>(null)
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

/**
 * ページサムネイルの横並び。アイコン配置とウィジェット矩形を縮小して描き、
 * タップでそのページへ移動する（Nova のピンチインオーバービュー風）。
 */
@Composable
fun HomeOverviewStrip(appsByKey: Map<String, AppEntry>, onSelectPage: (Int) -> Unit) {
    val snap = HomeOverviewBus.snapshot ?: return
    val (thumbW, thumbH) = overviewThumbSize(snap.landscape)
    val cols = snap.columns.coerceAtLeast(1)
    val rows = snap.rows.coerceAtLeast(1)
    val sub = snap.sub.coerceAtLeast(1)
    val totalSubCols = cols * sub
    val totalSubRows = rows * sub
    val widgetsByPage = remember(snap.widgets, totalSubCols) { snap.widgets.groupBy { it.col / totalSubCols } }
    val itemsByPage = remember(snap.items, cols) { snap.items.groupBy { it.col / cols } }
    val initialIdx = overviewInitialScrollIndex(snap.currentPage, snap.pageCount)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIdx)
    LaunchedEffect(snap.currentPage, snap.pageCount) {
        listState.scrollToItem(overviewInitialScrollIndex(snap.currentPage, snap.pageCount))
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(snap.pageCount, key = { it }) { p ->
            val sel = p == snap.currentPage
            val pageWidgets = widgetsByPage[p].orEmpty()
            val pageItems = itemsByPage[p].orEmpty()
            Box(
                Modifier.size(thumbW.dp, thumbH.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1B2329))
                    .border(1.5.dp, if (sel) Color(0xFF3FB8C9) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .clickable { onSelectPage(p) }
            ) {
                if (pageWidgets.isEmpty() && pageItems.isEmpty()) {
                    Text(
                        "空",
                        color = Color.White.copy(alpha = 0.25f),
                        fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                // ウィジェットは半透明の矩形で表現
                pageWidgets.forEach { wg ->
                    val pg = wg.col / totalSubCols
                    val x = ((wg.col - pg * totalSubCols) * thumbW / totalSubCols).dp
                    val y = (wg.row * thumbH / totalSubRows).dp
                    val ww = (wg.spanX * thumbW / totalSubCols).coerceAtLeast(4f).dp
                    val wh = (wg.spanY * thumbH / totalSubRows).coerceAtLeast(4f).dp
                    Box(
                        Modifier.offset(x, y).size(ww, wh)
                            .background(Color.White.copy(alpha = 0.13f), RoundedCornerShape(4.dp))
                    )
                }
                // アイコンをセル位置どおりに縮小配置
                pageItems.forEach { it ->
                    val c = it.col % cols
                    val r = it.row.coerceIn(0, rows - 1)
                    val iw = overviewIconSize(thumbW, thumbH, cols, rows)
                    val x = (c * thumbW / cols + (thumbW / cols - iw) / 2f).dp
                    val y = (r * thumbH / rows + (thumbH / rows - iw) / 2f).dp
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
                Text(
                    "${p + 1}",
                    color = if (sel) Color(0xFF7FE3EE) else Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                )
            }
        }
    }
}

/** オーバービューを開いたときに現在ページが見えやすい開始インデックスを返す純粋関数 */
internal fun overviewInitialScrollIndex(currentPage: Int, pageCount: Int): Int {
    if (pageCount <= 1) return 0
    return (currentPage.coerceIn(0, pageCount - 1) - 1).coerceAtLeast(0)
}

/** 画面の向きに応じたオーバービューサムネイル寸法(dp)を返す純粋関数 */
internal fun overviewThumbSize(landscape: Boolean): Pair<Float, Float> =
    if (landscape) 132f to 84f else 88f to 140f

/** サムネイル内で縦横どちらのセルにも収まるアイコンサイズ(dp)を返す純粋関数 */
internal fun overviewIconSize(thumbW: Float, thumbH: Float, cols: Int, rows: Int): Float =
    minOf(thumbW / cols.coerceAtLeast(1), thumbH / rows.coerceAtLeast(1)) * 0.62f

/** アイコンとウィジェット双方の下端を含めたオーバービュー必要行数を計算する純粋関数 */
internal fun computeOverviewRows(rowsMin: Int, itemMaxRow: Int?, widgets: Collection<WidgetGrid>, sub: Int): Int {
    val safeSub = sub.coerceAtLeast(1)
    val itemRows = if (itemMaxRow != null) itemMaxRow + 1 else 0
    val widgetRows = widgets.maxOfOrNull { (it.row + it.spanY + safeSub - 1) / safeSub } ?: 0
    return maxOf(rowsMin.coerceAtLeast(1), itemRows, widgetRows)
}
