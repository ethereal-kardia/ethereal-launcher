package jp.kirin.ethereal

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Process
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

/** Edge/Chrome 等からホームへピン留めされたショートカット */
data class PinnedShortcut(
    val packageName: String,
    val shortcutId: String,
    val label: String
) {
    val key: String get() = "$packageName/$shortcutId"
}

object PinnedShortcutStore {
    private const val PREFS = "ethereal_pinned_shortcuts"
    private const val KEY_ITEMS = "items"

    private fun cleanField(s: String): String = s.replace("\t", " ").replace("\n", " ").replace("\r", " ").trim()

    internal fun parseItems(raw: String): List<PinnedShortcut> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size < 2) return@mapNotNull null
                val pkg = parts[0].trim()
                val id = parts[1].trim()
                if (pkg.isEmpty() || id.isEmpty()) return@mapNotNull null
                val label = parts.getOrNull(2)?.trim().orEmpty().ifEmpty { id }
                PinnedShortcut(pkg, id, label)
            }
            .distinctBy { it.key }
            .toList()
    }

    internal fun serializeItems(items: List<PinnedShortcut>): String =
        items.distinctBy { it.key }.joinToString("\n") { item ->
            "${cleanField(item.packageName)}\t${cleanField(item.shortcutId)}\t${cleanField(item.label).ifEmpty { cleanField(item.shortcutId) }}"
        }

    fun list(ctx: Context): List<PinnedShortcut> {
        val raw = runCatching {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, "")
        }.getOrNull() ?: ""
        return parseItems(raw)
    }

    private fun save(ctx: Context, items: List<PinnedShortcut>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ITEMS, serializeItems(items)).apply()
    }

    fun add(ctx: Context, item: PinnedShortcut) {
        val cur = list(ctx).filterNot { it.key == item.key }
        save(ctx, cur + item)
    }

    fun remove(ctx: Context, key: String) {
        val cur = list(ctx)
        val removed = cur.firstOrNull { it.key == key }
        val next = cur.filterNot { it.key == key }
        save(ctx, next)
        if (removed != null) {
            // システム側のピン留め状態も残存ID一覧で同期解除する
            runCatching {
                val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return@runCatching
                if (!la.hasShortcutHostPermission()) return@runCatching
                val remainingIds = next.filter { it.packageName == removed.packageName }.map { it.shortcutId }
                la.pinShortcuts(removed.packageName, remainingIds, Process.myUserHandle())
            }
        }
    }

    fun resolveIcon(ctx: Context, item: PinnedShortcut): Drawable? = runCatching {
        val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        if (la != null && la.hasShortcutHostPermission()) {
            val q = LauncherApps.ShortcutQuery()
                .setPackage(item.packageName)
                .setShortcutIds(listOf(item.shortcutId))
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                )
            val info = la.getShortcuts(q, Process.myUserHandle())?.firstOrNull()
            if (info != null) {
                la.getShortcutIconDrawable(info, ctx.resources.displayMetrics.densityDpi)?.let { return@runCatching it }
            }
        }
        ctx.packageManager.getApplicationIcon(item.packageName)
    }.getOrNull()

    fun launch(ctx: Context, item: PinnedShortcut): Boolean =
        ShortcutsHelper.launch(ctx, item.packageName, item.shortcutId)
}

@Composable
fun PinnedShortcutCell(
    shortcut: PinnedShortcut,
    ctx: Context,
    showLabel: Boolean = true,
    scale: Int = 1,
    maxIconDp: Int = 0
) {
    val idx = (scale - SettingsStore.MIN_ICON_SCALE).coerceIn(0, 6)
    val baseIcon = ICON_DP_STEPS[idx]
    val iconDp = if (maxIconDp > 0) baseIcon.coerceAtMost(maxIconDp) else baseIcon
    val compact = iconDp <= 32
    val labelSp = LABEL_SP_STEPS[idx]
    val padV = if (compact) 1.dp else 4.dp
    val labelTopPad = if (compact) 1.dp else 4.dp
    val bmp = remember(shortcut.key) {
        runCatching { PinnedShortcutStore.resolveIcon(ctx, shortcut)?.toBitmap(128, 128)?.asImageBitmap() }.getOrNull()
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = padV),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (bmp != null) {
            Image(bitmap = bmp, contentDescription = shortcut.label, modifier = Modifier.size(iconDp.dp))
        } else {
            Box(
                Modifier.size(iconDp.dp).background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Public, contentDescription = shortcut.label, tint = Color.White, modifier = Modifier.size((iconDp * 0.65f).dp))
            }
        }
        if (showLabel) {
            Text(
                text = shortcut.label,
                color = Color.White,
                fontSize = labelSp.sp,
                lineHeight = (labelSp + 2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), blurRadius = 3f)),
                modifier = Modifier.padding(top = labelTopPad, start = 2.dp, end = 2.dp)
            )
        }
    }
}

@Composable
fun PinShortcutConfirmDialog(
    request: LauncherApps.PinItemRequest,
    ctx: Context,
    onAccept: (PinnedShortcut) -> Unit,
    onDismiss: () -> Unit
) {
    val info = request.shortcutInfo
    val label = (info?.shortLabel ?: info?.longLabel ?: info?.id ?: "ショートカット").toString()
    val pkg = info?.`package` ?: ""
    val iconBmp = remember(info?.id, pkg) {
        runCatching {
            val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            val d = if (la != null && info != null) {
                la.getShortcutIconDrawable(info, ctx.resources.displayMetrics.densityDpi)
            } else null
            (d ?: ctx.packageManager.getApplicationIcon(pkg)).toBitmap(128, 128).asImageBitmap()
        }.getOrNull()
    }
    DarkDialog(
        title = "ホーム画面に追加",
        onDismiss = onDismiss,
        buttons = {
            DialogTextButton("キャンセル", onClick = onDismiss)
            DialogPrimaryButton("追加") {
                val ok = runCatching { request.accept() }.getOrDefault(false)
                if (ok && info != null) {
                    onAccept(PinnedShortcut(info.`package`, info.id, label))
                } else {
                    onDismiss()
                }
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            if (iconBmp != null) {
                Image(bitmap = iconBmp, contentDescription = label, modifier = Modifier.size(44.dp))
            } else {
                Icon(Icons.Default.Public, contentDescription = null, tint = DAccent, modifier = Modifier.size(40.dp))
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(label, color = Color.White, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (pkg.isNotEmpty()) {
                    Text(pkg, color = DDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}