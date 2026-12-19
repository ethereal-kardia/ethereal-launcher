package jp.kirin.ethereal

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.geometry.Offset

/** 通知シェードを下ろす（スワイプダウンで通知。EXPAND_STATUS_BAR権限が必要） */
fun expandNotificationPanel(ctx: Context) {
    runCatching {
        val svc = ctx.getSystemService("statusbar")
        svc?.javaClass?.getMethod("expandNotificationsPanel")?.invoke(svc)
    }
}

/** 提供元によってはラベル解決で例外を投げるため安全に取得する */
fun safeWidgetLabel(info: AppWidgetProviderInfo, pm: PackageManager): String =
    runCatching { info.loadLabel(pm).toString() }.getOrNull()
        ?: info.provider.className.substringAfterLast('.')

data class SelectedApp(val app: AppEntry, val scope: String)

// ドックから引き出したアイコンの着地リクエスト（itemKey は "app:<flatten>"、pos は指を離したルート座標）
data class HomeDropRequest(val itemKey: String, val pos: Offset, val serial: Int)

// ドロワーからホームへ長押しドラッグ中のゴースト情報（pos はルート座標）
data class DrawerDragGhost(val app: AppEntry? = null, val folder: AppFolder? = null, val pos: Offset = Offset.Zero)

sealed interface GridItem {
    data class AppItem(val app: AppEntry) : GridItem
    data class FolderItem(val scope: String, val folder: AppFolder) : GridItem
    data class ShortcutItem(val shortcut: PinnedShortcut) : GridItem
}

/** 保存・並び替え用の安定キー（DrawerOrderStore と共通） */
fun gridItemKey(item: GridItem): String = when (item) {
    is GridItem.AppItem -> "app:" + item.app.component.flattenToString()
    is GridItem.FolderItem -> "folder:" + item.folder.id
    is GridItem.ShortcutItem -> "shortcut:" + item.shortcut.key
}