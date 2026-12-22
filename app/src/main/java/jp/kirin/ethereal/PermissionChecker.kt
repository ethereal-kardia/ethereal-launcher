package jp.kirin.ethereal

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/** ランチャーの主要機能（ショートカット追加・長押しメニュー等）に必要な不足権限 */
enum class MissingPermission(
    val id: String,
    val title: String,
    val message: String,
    val actionLabel: String
) {
    DEFAULT_HOME(
        id = "default_home",
        title = "既定のホームアプリが未設定",
        message = "アプリアイコン長押しショートカットやブラウザからの「ホーム画面に追加」を使うには、Ethereal Launcher をデフォルトのホームアプリに設定してね。",
        actionLabel = "ホーム設定を開く"
    ),
    MIUI_BG_START(
        id = "miui_bg_start",
        title = "バックグラウンド起動権限が必要（Xiaomi/HyperOS）",
        message = "ブラウザの「ホーム画面に追加」確認ダイアログを開くには、「その他の権限」→「バックグラウンドで実行中に新しいウィンドウを開く」を常に許可にしてね。",
        actionLabel = "権限設定を開く"
    )
}

object PermissionChecker {
    private const val PREFS = "ethereal_settings"
    private const val KEY_DISMISSED = "perm_prompt_dismissed"
    private const val OP_BACKGROUND_START_ACTIVITY = 10021

    /** Xiaomi / MIUI / HyperOS 環境かどうかを判定する純粋関数 */
    internal fun isMiuiEnvironment(
        manufacturer: String,
        brand: String,
        miuiVersionProp: String,
        hyperOsVersionProp: String
    ): Boolean {
        val m = manufacturer.lowercase(java.util.Locale.ROOT)
        val b = brand.lowercase(java.util.Locale.ROOT)
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) return true
        if (b.contains("xiaomi") || b.contains("redmi") || b.contains("poco")) return true
        return miuiVersionProp.isNotBlank() || hyperOsVersionProp.isNotBlank()
    }

    /** 未許可リストから「あとで」で閉じた項目を除外する純粋関数 */
    internal fun filterUndismissed(
        missing: List<MissingPermission>,
        dismissedIds: Set<String>
    ): List<MissingPermission> = missing.filterNot { it.id in dismissedIds }

    private fun readSystemProp(key: String): String = runCatching {
        val clazz = Class.forName("android.os.SystemProperties")
        val method = clazz.getMethod("get", String::class.java, String::class.java)
        (method.invoke(null, key, "") as? String).orEmpty()
    }.getOrDefault("")

    private val miuiDeviceCached: Boolean by lazy {
        isMiuiEnvironment(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            miuiVersionProp = readSystemProp("ro.miui.ui.version.name"),
            hyperOsVersionProp = readSystemProp("ro.mi.os.version.name")
        )
    }

    fun isMiuiDevice(): Boolean = miuiDeviceCached

    /** MIUI/HyperOS 固有の「バックグラウンドで実行中に新しいウィンドウを開く」権限チェック */
    fun isMiuiBackgroundStartAllowed(ctx: Context): Boolean {
        if (!isMiuiDevice()) return true
        return runCatching {
            val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return@runCatching true
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            val result = method.invoke(ops, OP_BACKGROUND_START_ACTIVITY, Process.myUid(), ctx.packageName) as? Int
            result == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(true)
    }

    /** デフォルトのホームアプリ（ショートカットホスト権限あり）か */
    fun hasDefaultHomeShortcutPermission(ctx: Context): Boolean = runCatching {
        val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return@runCatching true
        la.hasShortcutHostPermission()
    }.getOrDefault(true)

    /** 現在不足している権限一覧を返す */
    fun checkMissing(ctx: Context): List<MissingPermission> {
        val out = mutableListOf<MissingPermission>()
        if (!hasDefaultHomeShortcutPermission(ctx)) {
            out += MissingPermission.DEFAULT_HOME
        }
        if (isMiuiDevice() && !isMiuiBackgroundStartAllowed(ctx)) {
            out += MissingPermission.MIUI_BG_START
        }
        return out
    }

    fun dismissedIds(ctx: Context): Set<String> = runCatching {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_DISMISSED, emptySet())
            ?.toSet()
            ?: emptySet()
    }.getOrDefault(emptySet())

    fun dismiss(ctx: Context, perm: MissingPermission) {
        val next = dismissedIds(ctx) + perm.id
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_DISMISSED, next).apply()
    }

    /** 起動時ダイアログで案内すべき最初の未許可権限を返す（全て許可済み/dismiss済みなら null） */
    fun firstPromptTarget(ctx: Context, missing: List<MissingPermission> = checkMissing(ctx)): MissingPermission? =
        filterUndismissed(missing, dismissedIds(ctx)).firstOrNull()

    /** 不足権限に対応する設定画面を開く */
    fun openSetting(ctx: Context, perm: MissingPermission) {
        val intents = when (perm) {
            MissingPermission.DEFAULT_HOME -> listOf(
                Intent(Settings.ACTION_HOME_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            MissingPermission.MIUI_BG_START -> listOf(
                Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    setClassName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.permissions.PermissionsEditorActivity"
                    )
                    putExtra("extra_pkgname", ctx.packageName)
                },
                Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    putExtra("extra_pkgname", ctx.packageName)
                },
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", ctx.packageName, null)
                }
            )
        }
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching { ctx.startActivity(intent); true }.getOrDefault(false)
            if (ok) return
        }
    }
}