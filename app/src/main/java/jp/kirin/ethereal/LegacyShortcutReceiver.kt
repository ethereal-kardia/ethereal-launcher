package jp.kirin.ethereal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.core.graphics.drawable.toBitmap
import java.security.MessageDigest

/**
 * レガシー仕様の com.android.launcher.action.INSTALL_SHORTCUT ブロードキャストを受け取り、
 * ホーム画面のピン留めショートカットとして保存するレシーバー。
 * 一部のブラウザ（「電話に追加」など）や旧方式アプリからのショートカット追加に対応する。
 */
class LegacyShortcutReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_INSTALL_SHORTCUT = "com.android.launcher.action.INSTALL_SHORTCUT"
    }

    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_INSTALL_SHORTCUT) return
        val targetIntent: Intent = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT)
            }
        }.getOrNull() ?: return

        val label = runCatching { intent.getStringExtra(Intent.EXTRA_SHORTCUT_NAME) }.getOrNull()?.trim().orEmpty()
            .ifEmpty { targetIntent.data?.host ?: "ショートカット" }
        val intentUri = runCatching { targetIntent.toUri(Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return
        val pkg = targetIntent.`package`?.takeIf { it.isNotBlank() }
            ?: targetIntent.component?.packageName?.takeIf { it.isNotBlank() }
            ?: "legacy"
        val id = MessageDigest.getInstance("SHA-256")
            .digest(intentUri.toByteArray(Charsets.UTF_8))
            .take(8)
            .joinToString("") { "%02x".format(it) }
        val shortcut = PinnedShortcut(packageName = pkg, shortcutId = "legacy-$id", label = label, intentUri = intentUri)

        // アイコンが同梱されていればローカル PNG として保存する
        val bmp: Bitmap? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON, Bitmap::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON)
            }
        }.getOrNull() ?: runCatching {
            val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE)
            }
            if (res != null) {
                val r = context.packageManager.getResourcesForApplication(res.packageName)
                val resId = r.getIdentifier(res.resourceName, null, null)
                if (resId != 0) r.getDrawable(resId, null)?.toBitmap(128, 128) else null
            } else null
        }.getOrNull()
        if (bmp != null && !bmp.isRecycled) PinnedShortcutStore.saveIcon(context, shortcut.key, bmp)

        PinnedShortcutStore.add(context, shortcut)
        Toast.makeText(context, "「${shortcut.label}」をホームに追加した", Toast.LENGTH_SHORT).show()
    }
}