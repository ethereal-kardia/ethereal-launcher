package jp.kirin.ethereal

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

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
    val bmp = remember(app.component) { AppRepository.iconBitmap(app, 48) }
    Image(bitmap = bmp, contentDescription = null, modifier = modifier.size(size))
}

/**
 * ページサムネイルの横並び。アイコン配置とウィジェット矩形を縮小して描き、
 * タップでそのページへ移動する（Nova のピンチインオーバービュー風）。
 */
@Composable
fun HomeOverviewStrip(appsByKey: Map<String, AppEntry>, onSelectPage: (Int) -> Unit) {
    val snap = HomeOverviewBus.snapshot ?: return
    val thumbW = if (snap.landscape) 132f else 88f
    val thumbH = if (snap.landscape) 84f else 140f
    val cols = snap.columns.coerceAtLeast(1)
    val rows = snap.rows.coerceAtLeast(1)
    val sub = snap.sub.coerceAtLeast(1)
    val totalSubCols = cols * sub
    val totalSubRows = rows * sub
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (p in 0 until snap.pageCount) {
            val sel = p == snap.currentPage
            val pageWidgets = snap.widgets.filter { it.col / totalSubCols == p }
            val pageItems = snap.items.filter { it.col / cols == p }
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
                    val iw = minOf(thumbW / cols, thumbH / rows) * 0.62f
                    val x = (c * thumbW / cols + (thumbW / cols - iw) / 2f).dp
                    val y = (r * thumbH / rows + (thumbH / rows - iw) / 2f).dp
                        if (it.key.startsWith("folder:")) {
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
