package jp.kirin.ethereal

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch



/**
 * ウィジェットのバインド許可・configure Activity 起動・追加失敗ガードをまとめたコントローラ。
 */
@Composable
internal fun rememberWidgetBindStarter(
    activity: Context,
    widgetManager: WidgetHostManager,
    pendingIdState: androidx.compose.runtime.MutableState<Int>,
    pendingNewWidgetState: androidx.compose.runtime.MutableState<Int?>,
    widgetTickState: androidx.compose.runtime.MutableIntState
): (AppWidgetProviderInfo) -> Unit {
    var pendingId by pendingIdState
    var pendingNewWidget by pendingNewWidgetState
    var widgetTick by widgetTickState

    // ウィジェット追加の失敗通知と、configure画面起動の安全ラッパー
    // (提供元の configure Activity が無い/起動できない場合に ActivityNotFoundException で落ちるのを防ぐ)
    fun widgetToast(msg: String) {
        android.widget.Toast.makeText(activity, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    fun addWidgetOrToast(id: Int) {
        // 配置先を決めていないウィジェットが浮いている間に別のを追加すると、先のやつが勝手に自動配置されてしまう
        if (pendingNewWidget != null) {
            widgetManager.discard(id)
            widgetToast("先に配置中のウィジェットを置いてください")
            return
        }
        if (widgetManager.addView(id)) {
            pendingNewWidget = id
            widgetTick++
        } else {
            widgetToast("このウィジェットは追加できなかった")
        }
    }

    // 設定Activityの結果待ち: OKならビュー追加、キャンセルならID破棄
    val configureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = pendingId
        pendingId = -1
        if (id >= 0) {
            if (res.resultCode == android.app.Activity.RESULT_OK) {
                addWidgetOrToast(id)
            } else {
                widgetManager.discard(id)
            }
        }
    }

    // 起動できたら true。起動できなければIDは残したまま false
    fun launchConfigureOrFalse(id: Int): Boolean {
        val ci = widgetManager.configureIntent(id) ?: return false
        return runCatching { configureLauncher.launch(ci) }.isSuccess
    }

    // ウィジェットbind許可ダイアログの結果待ち
    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = pendingId
        if (id >= 0) {
            if (res.resultCode != android.app.Activity.RESULT_OK) {
                widgetManager.discard(id)
                pendingId = -1
                widgetToast("ウィジェットを追加できなかった")
            } else if (!launchConfigureOrFalse(id)) {
                pendingId = -1
                addWidgetOrToast(id)
            }
        }
    }

    // 提供元を選んだ後のバインド〜追加フロー
    fun startBind(info: AppWidgetProviderInfo) {
        val id = widgetManager.allocate()
        if (id < 0) {
            widgetToast("このウィジェットは追加できなかった")
            return
        }
        val bound = runCatching { widgetManager.tryBind(id, info) }.getOrDefault(false)
        if (bound) {
            if (!launchConfigureOrFalse(id)) {
                addWidgetOrToast(id)
            } else {
                pendingId = id
            }
        } else {
            // 許可ダイアログ(ACTION_APPWIDGET_BIND)を出す
            pendingId = id
            val launched = runCatching { bindLauncher.launch(widgetManager.bindIntent(id, info)) }.isSuccess
            if (!launched) {
                pendingId = -1
                runCatching { widgetManager.discard(id) }
                widgetToast("このウィジェットは追加できなかった")
            }
        }
    }

    return ::startBind
}
