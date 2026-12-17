package jp.kirin.ethereal

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val appsState = mutableStateOf<List<AppEntry>>(emptyList())
    private var homeResetState by mutableStateOf(0)
    private var resumeTickState by mutableStateOf(0)
    private lateinit var widgetManager: WidgetHostManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetManager = WidgetHostManager(this)
        widgetManager.start()
        widgetManager.restore()
        enableEdgeToEdge()
        setContent {
            EtherealApp(
                apps = appsState.value,
                homeReset = homeResetState,
                resumeTick = resumeTickState,
                activity = this,
                widgetManager = widgetManager,
                onReloadApps = {
                    lifecycleScope.launch {
                        appsState.value = withContext(Dispatchers.IO) { AppRepository.load(this@MainActivity) }
                    }
                }
            )
        }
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