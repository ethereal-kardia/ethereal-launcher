package jp.kirin.ethereal

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * ホーム画面のドロワーを開く丸ボタン（長押しドラッグで画面上の好きな位置へ自由配置・縦横別保存）。
 */
@Composable
internal fun MovableDrawerButton(
    ctx: Context,
    landscape: Boolean,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val openCb by rememberUpdatedState(onOpenDrawer)
    val density = LocalDensity.current.density
    val btnDp = 52.dp
    val marginPx = 12f * density

    BoxWithConstraints(modifier.fillMaxSize().navigationBarsPadding()) {
        val btnPx = 52f * density
        val maxX = (maxWidth.value * density - btnPx - marginPx).coerceAtLeast(marginPx)
        val maxY = (maxHeight.value * density - btnPx - marginPx).coerceAtLeast(marginPx)
        val spanX = (maxX - marginPx).coerceAtLeast(1f)
        val spanY = (maxY - marginPx).coerceAtLeast(1f)

        var posX by remember(landscape) { mutableFloatStateOf(-1f) }
        var posY by remember(landscape) { mutableFloatStateOf(-1f) }
        var dragging by remember { mutableStateOf(false) }

        LaunchedEffect(landscape, maxX, maxY) {
            val saved = SettingsStore.drawerButtonPos(ctx, landscape)
            if (saved != null) {
                posX = (marginPx + saved.first * spanX).coerceIn(marginPx, maxX)
                posY = (marginPx + saved.second * spanY).coerceIn(marginPx, maxY)
            } else {
                posX = maxX
                posY = maxY
            }
        }

        val drawX = if (posX >= 0f) posX.coerceIn(marginPx, maxX) else maxX
        val drawY = if (posY >= 0f) posY.coerceIn(marginPx, maxY) else maxY

        Box(
            Modifier
                .offset { IntOffset(drawX.roundToInt(), drawY.roundToInt()) }
                .size(btnDp)
                .graphicsLayer {
                    val sc = if (dragging) 1.12f else 1f
                    scaleX = sc
                    scaleY = sc
                }
                .background(Color.White.copy(alpha = if (dragging) 0.36f else 0.22f), CircleShape)
                .then(if (dragging) Modifier.border(2.dp, Color(0xFF7FE3EE), CircleShape) else Modifier)
                .semantics { contentDescription = "アプリ一覧" }
                .pointerInput(landscape, maxX, maxY) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        // 0=長押し成立 / 1=タップ / -1=キャンセル
                        var outcome = 0
                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val c = ev.changes.firstOrNull { it.id == down.id }
                                if (c == null) { outcome = -1; return@withTimeoutOrNull }
                                if (!c.pressed) { outcome = 1; return@withTimeoutOrNull }
                                if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    outcome = -1
                                    return@withTimeoutOrNull
                                }
                            }
                            @Suppress("UNREACHABLE_CODE")
                            Unit
                        }
                        when (outcome) {
                            1 -> openCb()
                            0 -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                dragging = true
                                var cx = if (posX >= 0f) posX else maxX
                                var cy = if (posY >= 0f) posY else maxY
                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        val delta = c.positionChange()
                                        c.consume()
                                        cx = (cx + delta.x).coerceIn(marginPx, maxX)
                                        cy = (cy + delta.y).coerceIn(marginPx, maxY)
                                        posX = cx
                                        posY = cy
                                        if (!c.pressed) break
                                    }
                                } finally {
                                    dragging = false
                                }
                                val xf = ((cx - marginPx) / spanX).coerceIn(0f, 1f)
                                val yf = ((cy - marginPx) / spanY).coerceIn(0f, 1f)
                                SettingsStore.setDrawerButtonPos(ctx, xf, yf, landscape)
                            }
                            else -> {}
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
    }
}

/**
 * ジェスチャー操作端末向けの3ボタンナビゲーションバー（戻る・ホーム・履歴）。
 * ScreenLockService の AccessibilityService グローバルアクションを実行する。
 */
@Composable
internal fun HomeNavigationBar(
    ctx: Context,
    onHomeFallback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    fun notifyAccessibilityRequired() {
        Toast.makeText(ctx, "設定 > ユーザー補助 で「Ethereal 画面ロック」を有効にして", Toast.LENGTH_SHORT).show()
    }
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC12171C))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavBarButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            description = "ナビ: 戻る",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (!ScreenLockService.back()) notifyAccessibilityRequired()
            }
        )
        NavBarButton(
            icon = Icons.Default.Home,
            description = "ナビ: ホーム",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onHomeFallback()
                if (!ScreenLockService.home()) notifyAccessibilityRequired()
            }
        )
        NavBarButton(
            icon = Icons.Default.CropSquare,
            description = "ナビ: 履歴",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (!ScreenLockService.recents()) notifyAccessibilityRequired()
            }
        )
    }
}

@Composable
private fun NavBarButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(width = 56.dp, height = 36.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(22.dp))
    }
}