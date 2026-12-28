package jp.kirin.ethereal

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



/**
 * ウィジェットのバインド許可・configure Activity 起動・追加失敗ガードをまとめたコントローラ。
 */
@Composable
internal fun rememberWidgetBindStarter(
    activity: Context,
    widgetManager: WidgetHostManager,
    pendingIdState: androidx.compose.runtime.MutableState<Int>,
    pendingNewWidgetState: androidx.compose.runtime.MutableState<Int?>,
    widgetTickState: androidx.compose.runtime.MutableIntState,
    landscape: Boolean = false,
    widgetConfigureResult: Pair<Int, Int>? = null
): (AppWidgetProviderInfo) -> Unit {
    var pendingId by pendingIdState
    var pendingNewWidget by pendingNewWidgetState
    var widgetTick by widgetTickState
    val currentLandscape by androidx.compose.runtime.rememberUpdatedState(landscape)
    var pendingLandscape by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }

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
        val targetLandscape = resolvePendingWidgetLandscape(
            pendingLandscape ?: widgetManager.pendingConfigureLandscape(),
            currentLandscape
        )
        pendingLandscape = null
        widgetManager.clearPendingConfigure()
        if (widgetManager.addView(id, targetLandscape)) {
            pendingNewWidget = id
            widgetTick++
        } else {
            widgetManager.discard(id)
            widgetToast("このウィジェットは追加できなかった")
        }
    }

    // AppWidgetHost.startAppWidgetConfigureActivityForResult からの結果待ち
    LaunchedEffect(widgetConfigureResult) {
        val res = widgetConfigureResult ?: return@LaunchedEffect
        val id = if (pendingId >= 0) pendingId else widgetManager.pendingConfigureId()
        pendingId = -1
        if (id >= 0) {
            if (res.second == android.app.Activity.RESULT_OK) {
                addWidgetOrToast(id)
            } else {
                pendingLandscape = null
                widgetManager.clearPendingConfigure()
                widgetManager.discard(id)
            }
        }
    }

    // フォールバック用（Activity でない Context や startConfigure 失敗時の直接起動）
    val configureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = if (pendingId >= 0) pendingId else widgetManager.pendingConfigureId()
        pendingId = -1
        if (id >= 0) {
            if (res.resultCode == android.app.Activity.RESULT_OK) {
                addWidgetOrToast(id)
            } else {
                pendingLandscape = null
                widgetManager.clearPendingConfigure()
                widgetManager.discard(id)
            }
        }
    }

    // 起動できたら true（先に pendingId を設定し、失敗時のみ戻す）。起動できなければIDは残したまま false
    fun launchConfigureOrFalse(id: Int): Boolean {
        if (!widgetManager.hasConfigure(id)) return false
        val prev = pendingId
        pendingId = id
        val act = activity as? android.app.Activity
        if (act != null && widgetManager.startConfigure(act, id, MainActivity.REQ_WIDGET_CONFIGURE)) {
            return true
        }
        val ci = widgetManager.configureIntent(id)
        val ok = ci != null && runCatching { configureLauncher.launch(ci) }.isSuccess
        if (!ok) pendingId = prev
        return ok
    }

    // ウィジェットbind許可ダイアログの結果待ち
    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = if (pendingId >= 0) pendingId else widgetManager.pendingConfigureId()
        if (id >= 0) {
            if (res.resultCode != android.app.Activity.RESULT_OK) {
                pendingLandscape = null
                widgetManager.clearPendingConfigure()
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
        if (pendingNewWidget != null) {
            widgetToast("先に配置中のウィジェットを置いてください")
            return
        }
        if (pendingId >= 0) {
            runCatching { widgetManager.discard(pendingId) }
            pendingId = -1
        }
        val id = widgetManager.allocate()
        if (id < 0) {
            widgetToast("このウィジェットは追加できなかった")
            return
        }
        val startLandscape = currentLandscape
        pendingLandscape = startLandscape
        widgetManager.savePendingConfigure(id, startLandscape)
        val bound = runCatching { widgetManager.tryBind(id, info) }.getOrDefault(false)
        if (bound) {
            if (!launchConfigureOrFalse(id)) {
                addWidgetOrToast(id)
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
