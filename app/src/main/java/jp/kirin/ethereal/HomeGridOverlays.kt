package jp.kirin.ethereal

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 高密度グリッド時のガイド線間引き間隔（セル幅/高さが 10dp 未満なら 5 マスごと、20dp 未満なら 2 マスごと） */
internal fun guideLineStep(cellDp: Float): Int = when {
    cellDp < 10f -> 5
    cellDp < 20f -> 2
    else -> 1
}

/** サブグリッド線を描画するか（セル幅/高さが 24dp 未満の高密度時はサブ線を省略して見やすさを保つ） */
internal fun shouldShowSubGuide(cellDp: Float, step: Int, sub: Int): Boolean =
    step < sub && cellDp >= 24f

/** 編集/ドラッグ中に表示するグリッドのガイド線（ページ毎の左右8dp余白と高密度時の間引きを考慮） */
@Composable
internal fun BoxScope.HomeGridGuideLines(metrics: HomeGridMetrics) {
    Canvas(Modifier.matchParentSize()) {
        val lineColor = Color.White.copy(alpha = 0.07f)
        val subColor = Color.White.copy(alpha = 0.03f)
        val showSubX = shouldShowSubGuide(metrics.cellWdp, metrics.step, metrics.sub)
        val colStep = guideLineStep(metrics.cellWdp)
        if (metrics.unitWpx > 0f) {
            val inc = if (showSubX) 1 else metrics.sub * colStep
            for (pg in 0 until metrics.pageCount) {
                val baseX = pg * metrics.pageWpx + 8f * metrics.density
                var i = 0
                while (i <= metrics.perPageUnits) {
                    val gx = baseX + i * metrics.unitWpx
                    drawLine(
                        if (showSubX && i % metrics.sub != 0) subColor else lineColor,
                        Offset(gx, 0f), Offset(gx, size.height), 1f
                    )
                    i += inc
                }
            }
        }
        val showSubY = shouldShowSubGuide(metrics.cellHdp, metrics.step, metrics.sub)
        val rowStep = guideLineStep(metrics.cellHdp)
        if (metrics.unitHpx <= 0f) return@Canvas
        val incY = if (showSubY) 1 else metrics.sub * rowStep
        val stepPxY = metrics.unitHpx * incY
        if (stepPxY <= 0f) return@Canvas
        var gy = 0f
        var iy = 0
        while (gy <= size.height) {
            drawLine(
                if (showSubY && iy % metrics.sub != 0) subColor else lineColor,
                Offset(0f, gy), Offset(size.width, gy), 1f
            )
            gy += stepPxY
            iy += incY
        }
    }
}

/** 多ページ時にページインジケータへ表示するドット範囲を返す（最大 maxDots 個） */
internal fun pageIndicatorWindow(pageCount: Int, currentPage: Int, maxDots: Int = 7): IntRange {
    if (pageCount <= 0) return IntRange.EMPTY
    val safeCur = currentPage.coerceIn(0, pageCount - 1)
    if (pageCount <= maxDots) return 0 until pageCount
    val half = maxDots / 2
    val start = (safeCur - half).coerceIn(0, pageCount - maxDots)
    return start until (start + maxDots)
}

/** 複数ページ時のページインジケータ（タップで該当ページへジャンプ。10枚以上はウィンドウ＋数値表示） */
@Composable
internal fun HomeGridPageIndicator(
    pageCount: Int,
    currentPage: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showPageLabel: Boolean = false
) {
    if (pageCount <= 1) return
    val compact = pageCount > 9
    val visiblePages = pageIndicatorWindow(pageCount, currentPage, maxDots = if (compact) 7 else pageCount)
    val labelVisible = showPageLabel || compact
    Row(
        modifier
            .background(Color.Black.copy(alpha = if (labelVisible) 0.50f else 0.28f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in visiblePages) {
            key(i) {
                val dotSize by animateDpAsState(
                    targetValue = if (i == currentPage) 8.dp else 6.dp,
                    label = "pageDotSize"
                )
                val dotColor by animateColorAsState(
                    targetValue = Color.White.copy(alpha = if (i == currentPage) 0.9f else 0.35f),
                    label = "pageDotColor"
                )
                Box(
                    Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectPage(i) }
                        .padding(4.dp)
                        .size(dotSize)
                        .background(dotColor, CircleShape)
                )
            }
        }
        if (labelVisible) {
            Text(
                "${currentPage + 1} / $pageCount",
                color = Color(0xFF7FE3EE),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 2.dp, end = 2.dp)
            )
        }
    }
}

/** 縦ページ用の右端縦インジケータ（タップで該当縦ページへジャンプ。10枚以上はウィンドウ＋数値表示） */
@Composable
internal fun HomeGridVerticalPageIndicator(
    pageCount: Int,
    currentPage: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showPageLabel: Boolean = false
) {
    if (pageCount <= 1) return
    val compact = pageCount > 9
    val visiblePages = pageIndicatorWindow(pageCount, currentPage, maxDots = if (compact) 7 else pageCount)
    val labelVisible = showPageLabel || compact
    androidx.compose.foundation.layout.Column(
        modifier
            .background(Color.Black.copy(alpha = if (labelVisible) 0.50f else 0.28f), CircleShape)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (i in visiblePages) {
            key(i) {
                val dotSize by animateDpAsState(
                    targetValue = if (i == currentPage) 8.dp else 6.dp,
                    label = "vPageDotSize"
                )
                val dotColor by animateColorAsState(
                    targetValue = Color.White.copy(alpha = if (i == currentPage) 0.9f else 0.35f),
                    label = "vPageDotColor"
                )
                Box(
                    Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectPage(i) }
                        .padding(4.dp)
                        .size(dotSize)
                        .background(dotColor, CircleShape)
                )
            }
        }
        if (labelVisible) {
            Text(
                "${currentPage + 1}/$pageCount",
                color = Color(0xFF7FE3EE),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/**
 * ホームグリッド下部オーバーレイ群:
 * ロック解除バー / アイコンドラッグゴミ箱ターゲット / ウィジェット編集ツールバー / 移動リサイズUndo / 削除Undo。
 */
@Composable
internal fun BoxScope.HomeGridActionOverlays(
    ctx: Context,
    widgetManager: WidgetHostManager,
    lockedMenuWidget: Int?,
    editingWidget: Int?,
    lockTick: Int,
    hasDraggingIcon: Boolean,
    isDraggingWidget: Boolean = false,
    dragOverTrash: Boolean,
    pendingGridUndo: GridUndo?,
    pendingUndo: Int?,
    onUnlockWidget: (Int) -> Unit,
    onDoneEditing: () -> Unit,
    onToggleEditLock: (Int, Boolean) -> Unit,
    onDeleteEditWidget: (Int) -> Unit,
    onUndoGrid: (GridUndo) -> Unit,
    onUndoDelete: (Int) -> Unit
) {
    // ロック中ウィジェット長押し時の解除バー
    if (lockedMenuWidget != null && editingWidget == null) {
        Row(
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF7FE3EE), modifier = Modifier.size(18.dp))
            Text("ロック中", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
            TextButton(onClick = { onUnlockWidget(lockedMenuWidget) }) {
                Text("ロック解除", color = Color(0xFF7FE3EE), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
    // アイコン/ウィジェットドラッグ中の削除ターゲット（下部中央・overTrash判定と座標を完全一致させる）
    if (isDraggingWidget || (hasDraggingIcon && editingWidget == null)) {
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
    // ウィジェット編集モード下部ツールバー（ドラッグ中は中央ゴミ箱へ切り替える）
    if (editingWidget != null && !isDraggingWidget) {
        lockTick // ロック状態変更で再描画
        Row(
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val locked = widgetManager.isLocked(editingWidget)
            // 画面がウィジェットで埋まっていても編集モードを抜けられるよう、明示の完了ボタンを置く
            IconButton(
                onClick = { onDoneEditing() },
                modifier = Modifier.padding(horizontal = 8.dp)
                    .size(56.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
            ) {
                Icon(Icons.Default.Check, contentDescription = "編集を完了", tint = Color(0xFF7FE3EE), modifier = Modifier.size(26.dp))
            }
            IconButton(
                onClick = { onToggleEditLock(editingWidget, locked) },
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
            if (widgetManager.hasConfigure(editingWidget)) {
                IconButton(
                    onClick = {
                        val started = (ctx as? MainActivity)?.startWidgetReconfigure(editingWidget)
                            ?: ((ctx as? android.app.Activity)?.let { act ->
                                widgetManager.startConfigure(act, editingWidget, MainActivity.REQ_WIDGET_RECONFIGURE)
                            } ?: false)
                        if (!started) {
                            val ok = widgetManager.configureIntent(editingWidget)?.let { ci ->
                                if (ctx !is android.app.Activity) ci.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { ctx.startActivity(ci); true }.getOrDefault(false)
                            } ?: false
                            if (!ok) {
                                android.widget.Toast.makeText(ctx, "ウィジェットの設定画面を開けなかった", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.padding(horizontal = 8.dp)
                        .size(56.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "ウィジェットを設定", tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
            IconButton(
                onClick = { onDeleteEditWidget(editingWidget) },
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
    if (pendingGridUndo != null && pendingUndo == null) {
        Row(
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${pendingGridUndo.label}しました", color = Color.White, fontSize = 13.sp)
            TextButton(onClick = { onUndoGrid(pendingGridUndo) }) {
                Text("元に戻す", color = Color(0xFF7FE3EE), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
    // 削除直後に「元に戻す」バーを出す
    if (pendingUndo != null) {
        Row(
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 96.dp)
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ウィジェットを削除しました", color = Color.White, fontSize = 13.sp)
            TextButton(onClick = { onUndoDelete(pendingUndo) }) {
                Text("元に戻す", color = Color(0xFF7FE3EE), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}
