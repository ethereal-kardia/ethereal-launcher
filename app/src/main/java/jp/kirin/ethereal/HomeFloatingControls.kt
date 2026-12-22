package jp.kirin.ethereal

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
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

        Box(
            Modifier
                .offset {
                    val drawX = if (posX >= 0f) posX.coerceIn(marginPx, maxX) else maxX
                    val drawY = if (posY >= 0f) posY.coerceIn(marginPx, maxY) else maxY
                    IntOffset(drawX.roundToInt(), drawY.roundToInt())
                }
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

private enum class NavBarGlyph { BACK, HOME, RECENTS }

/**
 * Android 標準3ボタンナビゲーションバーと同位置・同寸法（全幅×48dp、3ボタン中心間隔128dp）のナビバー。
 * ScreenLockService の AccessibilityService グローバルアクションを実行する。
 */
@Composable
internal fun HomeNavigationBar(
    ctx: Context,
    barHeight: Dp = 48.dp,
    darkIcons: Boolean = false,
    onHomeFallback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    fun notifyAccessibilityRequired() {
        Toast.makeText(ctx, "設定 > ユーザー補助 で「Ethereal 画面ロック」を有効にして", Toast.LENGTH_SHORT).show()
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 384.dp)
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavBarButton(
                glyph = NavBarGlyph.BACK,
                darkIcons = darkIcons,
                description = "ナビ: 戻る",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!ScreenLockService.back()) notifyAccessibilityRequired()
                }
            )
            NavBarButton(
                glyph = NavBarGlyph.HOME,
                darkIcons = darkIcons,
                description = "ナビ: ホーム",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHomeFallback()
                    ScreenLockService.home()
                }
            )
            NavBarButton(
                glyph = NavBarGlyph.RECENTS,
                darkIcons = darkIcons,
                description = "ナビ: 履歴",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!ScreenLockService.recents()) notifyAccessibilityRequired()
                }
            )
        }
    }
}

@Composable
private fun NavBarButton(
    glyph: NavBarGlyph,
    darkIcons: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val iconColor = if (darkIcons) Color(0xD9000000) else Color.White
    val shadowColor = if (darkIcons) Color.Transparent else Color(0x38000000)
    val reusablePath = remember { Path() }
    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(16.dp)) {
            if (shadowColor != Color.Transparent) {
                drawNavGlyph(glyph, shadowColor, Offset(0f, 1.dp.toPx()), reusablePath)
            }
            drawNavGlyph(glyph, iconColor, Offset.Zero, reusablePath)
        }
    }
}

/** AOSP 3ボタンナビバー実寸準拠の ◀ (14x16dp) / ● (16dp) / ■ (15dp角丸) を描画する */
private fun DrawScope.drawNavGlyph(glyph: NavBarGlyph, color: Color, offset: Offset, path: Path) {
    when (glyph) {
        NavBarGlyph.BACK -> {
            val strokePx = 1.5.dp.toPx()
            val inset = strokePx / 2f
            val left = 1.dp.toPx() + inset + offset.x
            val right = size.width - 1.dp.toPx() - inset + offset.x
            val top = inset + offset.y
            val bottom = size.height - inset + offset.y
            val midY = (top + bottom) / 2f
            path.reset()
            path.moveTo(left, midY)
            path.lineTo(right, top)
            path.lineTo(right, bottom)
            path.close()
            drawPath(path, color = color, style = Fill)
            drawPath(path, color = color, style = Stroke(width = strokePx, join = StrokeJoin.Round))
        }
        NavBarGlyph.HOME -> {
            drawCircle(
                color = color,
                radius = size.minDimension / 2f,
                center = center + offset
            )
        }
        NavBarGlyph.RECENTS -> {
            val side = 15.dp.toPx()
            val pad = (size.minDimension - side) / 2f
            val r = 2.dp.toPx()
            drawRoundRect(
                color = color,
                topLeft = Offset(pad + offset.x, pad + offset.y),
                size = Size(side, side),
                cornerRadius = CornerRadius(r, r)
            )
        }
    }
}