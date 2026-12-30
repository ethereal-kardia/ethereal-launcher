package jp.kirin.ethereal

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

open class MainActivity : ComponentActivity() {
    companion object {
        const val REQ_WIDGET_CONFIGURE = 0x4575
        const val REQ_WIDGET_RECONFIGURE = 0x4576
        private const val STATE_RECONFIG_WIDGET_ID = "reconfiguring_widget_id"
    }

    private val appsState = mutableStateOf<List<AppEntry>>(emptyList())
    private var homeResetState by mutableIntStateOf(0)
    private var resumeTickState by mutableIntStateOf(0)
    private var widgetConfigureResultSerial = 0
    private var widgetConfigureResultState by mutableStateOf<Pair<Int, Int>?>(null)
    private var reconfiguringWidgetId = -1
    private var shortcutTickState by mutableIntStateOf(0)
    private var resumeLoadJob: Job? = null
    private lateinit var widgetManager: WidgetHostManager

    /** ステータスバー/ナビバーの色スタイルをウィンドウへ即反映する（0=白, 1=黒, 2=自動） */
    fun applySystemBarStyle(style: Int) {
        val bar = when (SettingsStore.sanitizeSystemBarStyle(style)) {
            SettingsStore.SYSTEM_BAR_DARK_ICONS ->
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            SettingsStore.SYSTEM_BAR_AUTO ->
                SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            else ->
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
    }

    /** 編集バーからのウィジェット再設定を起動し、完了後のリフレッシュ対象IDを記録する */
    fun startWidgetReconfigure(widgetId: Int): Boolean {
        val started = widgetManager.startConfigure(this, widgetId, REQ_WIDGET_RECONFIGURE)
        if (started) reconfiguringWidgetId = widgetId
        return started
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLogger.install(applicationContext)
        reconfiguringWidgetId = savedInstanceState?.getInt(STATE_RECONFIG_WIDGET_ID, -1) ?: -1
        widgetManager = WidgetHostManager(this)
        widgetManager.restore()
        applySystemBarStyle(SettingsStore.systemBarStyle(this))
        setContent {
            EtherealApp(
                apps = appsState.value,
                homeReset = homeResetState,
                resumeTick = resumeTickState,
                activity = this,
                widgetManager = widgetManager,
                widgetConfigureResult = widgetConfigureResultState,
                shortcutTick = shortcutTickState,
                onReloadApps = {
                    resumeLoadJob?.cancel()
                    resumeLoadJob = lifecycleScope.launch {
                        appsState.value = withContext(Dispatchers.IO) { AppRepository.load(this@MainActivity) }
                    }
                }
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_RECONFIG_WIDGET_ID, reconfiguringWidgetId)
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_WIDGET_CONFIGURE -> {
                widgetConfigureResultState = (++widgetConfigureResultSerial) to resultCode
            }
            REQ_WIDGET_RECONFIGURE -> {
                val fallbackId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                    ?: AppWidgetManager.INVALID_APPWIDGET_ID
                val id = if (reconfiguringWidgetId >= 0) reconfiguringWidgetId else fallbackId
                reconfiguringWidgetId = -1
                if (id >= 0 && resultCode == RESULT_OK) {
                    widgetManager.refreshWidget(id)
                }
            }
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
        // 起動直後に提供元が未準備で復元できなかったウィジェットのみを非破壊で再試行
        if (widgetManager.hasPendingRestore()) {
            runCatching { widgetManager.retryPendingRestore() }
        }
        resumeTickState++
        // ショートカット同期・アプリ一覧の取得は重いのでIOスレッドで行い、連続復帰時は前のジョブをキャンセル
        resumeLoadJob?.cancel()
        resumeLoadJob = lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) {
                PinnedShortcutStore.syncFromSystem(this@MainActivity)
                AppRepository.load(this@MainActivity)
            }
            shortcutTickState++
            appsState.value = list
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeResetState++
    }
}

/**
 * Samsung DeX やアプリ一覧から通常ウィンドウとして起動するための Activity。
 * ホーム用の MainActivity（壁紙透過・Recents除外）と分離し、
 * DeX タスクバー表示と不透明の黒背景を両立する。
 */
class DexMainActivity : MainActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(android.R.color.black)
    }
}