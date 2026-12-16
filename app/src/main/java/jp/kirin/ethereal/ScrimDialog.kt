package jp.kirin.ethereal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * ランチャーのウィンドウ内に重ねて描くスクリム付きオーバーレイ。
 * 別ウィンドウ(Dialog)を使わないので、端末側の dim やウィンドウ透過の影響を受けず
 * ホームと同じ発色で表示される。
 */
@Composable
fun ScrimDialog(
    onDismiss: () -> Unit,
    scrimAlpha: Float = 0.55f,
    content: @Composable BoxScope.() -> Unit
) {
    BackHandler(onBack = onDismiss)
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}
