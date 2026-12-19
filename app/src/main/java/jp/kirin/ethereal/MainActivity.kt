package jp.kirin.ethereal

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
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
    private var reconfiguringWidgetId = -1
    private var pendingPinRequest by mutableStateOf<LauncherApps.PinItemRequest?>(null)
    private var shortcutTickState by mutableIntStateOf(0)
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

    private fun handlePinShortcutIntent(intent: Intent?) {
        if (intent?.action != LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT) return
        val la = getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return
        val req = runCatching { la.getPinItemRequest(intent) }.getOrNull() ?: return
        if (req.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT && req.isValid) {
            pendingPinRequest = req
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetManager = WidgetHostManager(this)
        widgetManager.restore()
        applySystemBarStyle(SettingsStore.systemBarStyle(this))
        handlePinShortcutIntent(intent)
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
                    lifecycleScope.launch {
                        appsState.value = withContext(Dispatchers.IO) { AppRepository.load(this@MainActivity) }
                    }
                }
            )
            pendingPinRequest?.let { req ->
                PinShortcutConfirmDialog(
                    request = req,
                    ctx = this,
                    onAccept = { sc ->
                        PinnedShortcutStore.add(this, sc)
                        shortcutTickState++
                        pendingPinRequest = null
                        Toast.makeText(this, "「${sc.label}」をホームに追加した", Toast.LENGTH_SHORT).show()
                    },
                    onDismiss = { pendingPinRequest = null }
                )
            }
        }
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
                val id = reconfiguringWidgetId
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
        // アプリ一覧の取得は重いのでIOスレッドで行い、完了後にCompose状態へ反映
        lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) { AppRepository.load(this@MainActivity) }
            appsState.value = list
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handlePinShortcutIntent(intent)
        homeResetState++
    }
}