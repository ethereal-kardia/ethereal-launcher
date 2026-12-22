package jp.kirin.ethereal

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * ランチャーのウィンドウ内に重ねて描くスクリム付きオーバーレイ。
 * 別ウィンドウ(Dialog)を使わないので、端末側の dim やウィンドウ透過の影響を受けず
 * ホームと同じ発色で表示される。表示時はスクリムのフェード+内容の少しの拡大で出す。
 */
@Composable
fun ScrimDialog(
    onDismiss: () -> Unit,
    scrimAlpha: Float = 0.55f,
    dismissOnPinchOut: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    BackHandler(onBack = onDismiss)
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
    }
    Box(
        Modifier.fillMaxSize()
            .drawBehind { drawRect(Color.Black.copy(alpha = scrimAlpha * enter.value)) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .then(
                if (dismissOnPinchOut) Modifier.pointerInput(Unit) {
                    // 2本指ピンチアウト（広げる）で閉じる（Nova風）
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var startDist = 0f
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val pts = ev.changes.filter { it.pressed }
                            if (pts.isEmpty()) break
                            if (pts.size >= 2) {
                                val d = (pts[0].position - pts[1].position).getDistance().coerceAtLeast(1f)
                                if (startDist == 0f) startDist = d
                                if (d / startDist > 1.25f) {
                                    latestOnDismiss()
                                    break
                                }
                            } else {
                                startDist = 0f
                            }
                        }
                    }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = enter.value
                val s = 0.96f + 0.04f * enter.value
                scaleX = s
                scaleY = s
            },
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
