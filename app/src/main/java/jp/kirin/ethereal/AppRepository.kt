package jp.kirin.ethereal

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import java.text.Collator
import java.util.Locale

data class AppEntry(
    val label: String,
    val component: ComponentName,
    val icon: Drawable
)

object AppRepository {
    /** 前回の結果。onResume ごとにアイコンを再デコード＆全リスト再コンポーズしないよう使い回す */
    private var cached: List<AppEntry> = emptyList()

    /** MAIN/LAUNCHER な全アプリを取得。自アプリ(jp.kirin.ethereal)は除外。label を Collator(Locale.JAPAN) で昇順ソート */
    fun load(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, 0)
        val old = cached.associateBy { it.component }

        // Filter out self-app and sort by label
        val appEntries = resolveInfos
            .filter { it.activityInfo.packageName != context.packageName }
            .map { ri ->
                val label = ri.loadLabel(pm).toString()
                val component = ComponentName(ri.activityInfo.packageName, ri.activityInfo.name)
                val prev = old[component]
                // 同じアプリなら前回の AppEntry（Drawable インスタンス）を使い回して再デコードを防ぐ
                if (prev != null && prev.label == label) prev
                else AppEntry(label, component, ri.loadIcon(pm))
            }
            .sortedWith(compareBy(Collator.getInstance(Locale.JAPAN)) { it.label })

        cached = appEntries
        return appEntries
    }

    /** 無効化中(DISABLED_USER等)のランチャーアプリ一覧（表示は通常のload()に出てこない） */
    fun loadDisabled(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, PackageManager.MATCH_DISABLED_COMPONENTS)
        return resolveInfos
            .filter { it.activityInfo.packageName != context.packageName }
            .filter { ri ->
                val pkg = ri.activityInfo.packageName
                val ai = ri.activityInfo.applicationInfo
                val setting = pm.getApplicationEnabledSetting(pkg)
                ai != null && (!ai.enabled ||
                    setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
                    setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
            }
            .map { ri ->
                AppEntry(
                    ri.loadLabel(pm).toString(),
                    ComponentName(ri.activityInfo.packageName, ri.activityInfo.name),
                    ri.loadIcon(pm)
                )
            }
            .sortedWith(compareBy(Collator.getInstance(Locale.JAPAN)) { it.label })
    }

    /** アプリを起動。Intent(ACTION_MAIN) + CATEGORY_LAUNCHER + setComponent(entry.component)
     *  + FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_RESET_TASK_IF_NEEDED。startActivity を try/catch で握りつぶす */
    fun launch(context: Context, entry: AppEntry) {
        RecentStore.record(context, entry.component.flattenToString())
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(entry.component)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Ignore exceptions when starting activities
        }
    }

    /** ACTION_APPLICATION_DETAILS_SETTINGS + Uri.fromParts("package", packageName, null) でアプリ情報画面へ */
    fun openAppInfo(context: Context, entry: AppEntry) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.fromParts("package", entry.component.packageName, null)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Ignore exceptions when opening app info
        }
    }

    /** Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null)) でアンインストール確認ダイアログ */
    fun uninstall(context: Context, entry: AppEntry) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = android.net.Uri.fromParts("package", entry.component.packageName, null)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Ignore exceptions when launching uninstall dialog
        }
    }
}