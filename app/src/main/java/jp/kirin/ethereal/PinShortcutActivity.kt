package jp.kirin.ethereal

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Android 8+ の CONFIRM_PIN_SHORTCUT を専用で受け取る軽量透明ダイアログ Activity。
 * MainActivity (singleTask) に直接載せると OS の FLAG_ACTIVITY_CLEAR_TASK で
 * ランチャー本体が再生成・破棄されるため、専用 Activity として分離する。
 */
class PinShortcutActivity : ComponentActivity() {
    private var pinRequest by mutableStateOf<LauncherApps.PinItemRequest?>(null)

    private fun loadRequest(intent: Intent?): Boolean {
        if (intent?.action != LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT) return false
        val la = getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return false
        val req = runCatching { la.getPinItemRequest(intent) }.getOrNull() ?: return false
        if (req.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT && req.isValid) {
            pinRequest = req
            return true
        }
        return false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!loadRequest(intent)) {
            Toast.makeText(this, "ショートカットの追加要求を読み込めなかった", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        setContent {
            val req = pinRequest
            if (req != null) {
                PinShortcutConfirmDialog(
                    request = req,
                    ctx = this,
                    onAccept = { sc ->
                        PinnedShortcutStore.add(this, sc)
                        Toast.makeText(this, "「${sc.label}」をホームに追加した", Toast.LENGTH_SHORT).show()
                        pinRequest = null
                        finish()
                    },
                    onDismiss = {
                        pinRequest = null
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!loadRequest(intent)) finish()
    }
}