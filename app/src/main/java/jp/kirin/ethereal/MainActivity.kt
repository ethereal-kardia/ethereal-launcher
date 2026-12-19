package jp.kirin.ethereal

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    companion object {
        const val REQ_WIDGET_CONFIGURE = 0x4575
        const val REQ_WIDGET_RECONFIGURE = 0x4576
    }

    private val appsState = mutableStateOf<List<AppEntry>>(emptyList())
    private var homeResetState by mutableStateOf(0)
    private var resumeTickState by mutableStateOf(0)
    private var widgetConfigureResultSerial = 0
    private var widgetConfigureResultState by mutableStateOf<Pair<Int, Int>?>(null)
    private lateinit var widgetManager: WidgetHostManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetManager = WidgetHostManager(this)
        widgetManager.restore()
        // 暗い壁紙やドロワー上でステータスバーが黒文字になって見えなくなるのを防ぐため白アイコン固定にする
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            EtherealApp(
                apps = appsState.value,
                homeReset = homeResetState,
                resumeTick = resumeTickState,
                activity = this,
                widgetManager = widgetManager,
                widgetConfigureResult = widgetConfigureResultState,
                onReloadApps = {
                    lifecycleScope.launch {
                        appsState.value = withContext(Dispatchers.IO) { AppRepository.load(this@MainActivity) }
                    }
                }
            )
        }
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_WIDGET_CONFIGURE) {
            widgetConfigureResultState = (++widgetConfigureResultSerial) to resultCode
        }
    }

    override fun onStart() {
        super.onStart()
        widgetManager.start()
    }

    override fun onStop() {
        widgetManager.stop()
        super.onStop()
    }

    override fun onDestroy() {
        widgetManager.stop()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        // 起動直後に提供元が未準備で復元できなかったウィジェットをここで再試行
        if (widgetManager.hasPendingRestore()) {
            runCatching { widgetManager.restore() }
        }
        resumeTickState++
        // アプリ一覧の取得は重いのでIOスレッドで行い、完了後にCompose状態へ反映
        lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) { AppRepository.load(this@MainActivity) }
            appsState.value = list
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeResetState++
    }
}