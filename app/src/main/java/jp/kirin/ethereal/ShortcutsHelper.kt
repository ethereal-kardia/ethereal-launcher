package jp.kirin.ethereal

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Process

data class AppShortcut(val id: String, val label: String, val icon: Drawable?)

/** アプリの長押しショートカット（LauncherApps 経由。既定ランチャーでないと空になる場合あり） */
object ShortcutsHelper {
    fun shortcuts(ctx: Context, packageName: String): List<AppShortcut> = runCatching {
        val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        if (la == null) return@runCatching emptyList<AppShortcut>()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(packageName)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
        val list = la.getShortcuts(query, Process.myUserHandle()) ?: emptyList()
        val density = ctx.resources.displayMetrics.densityDpi
        list.filter { it.isEnabled }
            .sortedBy { it.rank }
            .mapNotNull { s ->
                val label = (s.shortLabel ?: s.longLabel ?: "").toString()
                if (label.isEmpty()) return@mapNotNull null
                val icon = runCatching { la.getShortcutIconDrawable(s, density) }.getOrNull()
                AppShortcut(s.id, label, icon)
            }
            .take(6)
    }.getOrDefault(emptyList())

    fun launch(ctx: Context, packageName: String, shortcutId: String) {
        runCatching {
            val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return
            la.startShortcut(packageName, shortcutId, null as Rect?, null as Bundle?, Process.myUserHandle())
        }
    }
}
