package jp.kirin.ethereal

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.widget.Toast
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.security.MessageDigest

/** Edge/Chrome 等からホームへピン留めされたショートカット */
data class PinnedShortcut(
    val packageName: String,
    val shortcutId: String,
    val label: String,
    val intentUri: String = ""
) {
    val key: String get() = "$packageName/$shortcutId"
}

object PinnedShortcutStore {
    private const val PREFS = "ethereal_pinned_shortcuts"
    private const val KEY_ITEMS = "items"
    private const val KEY_ITEMS_LANDSCAPE = "items_landscape"
    private const val KEY_DISMISSED = "dismissed"
    private const val KEY_DISMISSED_LANDSCAPE = "dismissed_landscape"

    internal fun itemsKey(landscape: Boolean): String = if (landscape) KEY_ITEMS_LANDSCAPE else KEY_ITEMS
    internal fun dismissedKey(landscape: Boolean): String = if (landscape) KEY_DISMISSED_LANDSCAPE else KEY_DISMISSED

    private fun isContextLandscape(ctx: Context): Boolean =
        ctx.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    private fun cleanField(s: String): String = s.replace("\t", " ").replace("\n", " ").replace("\r", " ").trim()

    internal fun mergeSystemPinned(
        existing: List<PinnedShortcut>,
        systemPinned: List<PinnedShortcut>,
        dismissed: Set<String>
    ): List<PinnedShortcut> {
        val existingKeys = existing.mapTo(HashSet()) { it.key }
        val added = systemPinned.filter { it.key !in existingKeys && it.key !in dismissed }.distinctBy { it.key }
        return if (added.isEmpty()) existing else existing + added
    }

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
                val intentUri = parts.getOrNull(3)?.trim().orEmpty()
                PinnedShortcut(pkg, id, label, intentUri)
            }
            .distinctBy { it.key }
            .toList()
    }

    internal fun serializeItems(items: List<PinnedShortcut>): String =
        items.mapNotNull { item ->
            val pkg = cleanField(item.packageName)
            val id = cleanField(item.shortcutId)
            if (pkg.isEmpty() || id.isEmpty()) return@mapNotNull null
            val label = cleanField(item.label).ifEmpty { id }
            val uri = cleanField(item.intentUri)
            Triple("$pkg/$id", if (uri.isEmpty()) "$pkg\t$id\t$label" else "$pkg\t$id\t$label\t$uri", Unit)
        }.distinctBy { it.first }.joinToString("\n") { it.second }

    fun list(ctx: Context, landscape: Boolean = false): List<PinnedShortcut> {
        val raw = runCatching {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(itemsKey(landscape), "")
        }.getOrNull() ?: ""
        return parseItems(raw)
    }

    private fun save(ctx: Context, items: List<PinnedShortcut>, landscape: Boolean = false) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(itemsKey(landscape), serializeItems(items)).apply()
    }

    private fun dismissedKeys(ctx: Context, landscape: Boolean = false): Set<String> = runCatching {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(dismissedKey(landscape), emptySet())
            ?.toSet()
            ?: emptySet()
    }.getOrDefault(emptySet())

    private fun saveDismissed(ctx: Context, keys: Set<String>, landscape: Boolean = false) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(dismissedKey(landscape), keys.toSet()).apply()
    }

    fun add(ctx: Context, item: PinnedShortcut, landscape: Boolean = isContextLandscape(ctx)) {
        if (item.packageName.isBlank() || item.shortcutId.isBlank()) return
        val cur = list(ctx, landscape).filterNot { it.key == item.key }
        save(ctx, cur + item, landscape)
        val dismissed = dismissedKeys(ctx, landscape)
        if (item.key in dismissed) saveDismissed(ctx, dismissed - item.key, landscape)
    }

    /** OS 側の FLAG_MATCH_PINNED と同期し、縦横どちらにも未登録かつ未削除のショートカットだけ現在の向きへ取り込みする */
    fun syncFromSystem(ctx: Context): Boolean = runCatching {
        val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return@runCatching false
        if (!la.hasShortcutHostPermission()) return@runCatching false
        val q = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
        val infos = la.getShortcuts(q, Process.myUserHandle()).orEmpty()
        val sysItems = infos.mapNotNull { info ->
            if (!info.isPinned || !info.isEnabled) return@mapNotNull null
            val label = (info.shortLabel ?: info.longLabel ?: info.id).toString().trim().ifEmpty { info.id }
            PinnedShortcut(info.`package`, info.id, label)
        }
        val landscape = isContextLandscape(ctx)
        val existingHere = list(ctx, landscape)
        val existingOther = list(ctx, !landscape)
        val allExistingKeys = (existingHere + existingOther).mapTo(HashSet()) { it.key }
        val allDismissed = dismissedKeys(ctx, false) + dismissedKeys(ctx, true)
        val added = sysItems.filter { it.key !in allExistingKeys && it.key !in allDismissed }.distinctBy { it.key }
        if (added.isEmpty()) return@runCatching false
        save(ctx, existingHere + added, landscape)
        true
    }.getOrDefault(false)

    private fun iconFile(ctx: Context, key: String): File {
        val dir = File(ctx.filesDir, "shortcut_icons").apply { mkdirs() }
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
            .take(8)
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.png")
    }

    fun saveIcon(ctx: Context, key: String, bitmap: Bitmap) {
        runCatching {
            iconFile(ctx, key).outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        }
    }

    fun remove(ctx: Context, key: String, landscape: Boolean = false) {
        val cur = list(ctx, landscape)
        val removed = cur.firstOrNull { it.key == key }
        val next = cur.filterNot { it.key == key }
        save(ctx, next, landscape)
        saveDismissed(ctx, dismissedKeys(ctx, landscape) + key, landscape)
        val otherItems = list(ctx, !landscape)
        val stillUsedInOther = otherItems.any { it.key == key }
        if (!stillUsedInOther) {
            runCatching { iconFile(ctx, key).delete() }
        }
        if (removed != null && removed.intentUri.isEmpty() && !stillUsedInOther) {
            // 縦横どちらにも残っていないときだけシステム側のピン留め状態を解除する
            runCatching {
                val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return@runCatching
                if (!la.hasShortcutHostPermission()) return@runCatching
                val remainingIds = (next + otherItems)
                    .filter { it.packageName == removed.packageName && it.intentUri.isEmpty() }
                    .map { it.shortcutId }
                    .distinct()
                la.pinShortcuts(removed.packageName, remainingIds, Process.myUserHandle())
            }
        }
    }

    fun resolveIcon(ctx: Context, item: PinnedShortcut): Drawable? = runCatching {
        val f = iconFile(ctx, item.key)
        if (f.exists()) {
            BitmapFactory.decodeFile(f.absolutePath)?.let { return@runCatching BitmapDrawable(ctx.resources, it) }
        }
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

    fun launch(ctx: Context, item: PinnedShortcut): Boolean {
        if (item.intentUri.isNotEmpty()) {
            val ok = runCatching {
                val intent = Intent.parseUri(item.intentUri, Intent.URI_INTENT_SCHEME)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
                true
            }.getOrDefault(false)
            if (!ok) Toast.makeText(ctx, "ショートカットを開けなかった", Toast.LENGTH_SHORT).show()
            return ok
        }
        return ShortcutsHelper.launch(ctx, item.packageName, item.shortcutId)
    }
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
    val bmp by produceState<ImageBitmap?>(initialValue = null, shortcut.key) {
        value = withContext(Dispatchers.IO) {
            runCatching { PinnedShortcutStore.resolveIcon(ctx, shortcut)?.toBitmap(128, 128)?.asImageBitmap() }.getOrNull()
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = padV),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val loadedBmp = bmp
        if (loadedBmp != null) {
            Image(bitmap = loadedBmp, contentDescription = shortcut.label, modifier = Modifier.size(iconDp.dp))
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
        .trim().ifEmpty { info?.id?.takeIf { it.isNotBlank() } ?: "ショートカット" }
    val pkg = info?.`package` ?: ""
    var accepting by remember { mutableStateOf(false) }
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
            DialogTextButton("キャンセル", enabled = !accepting, onClick = onDismiss)
            DialogPrimaryButton("追加", enabled = !accepting) {
                accepting = true
                val ok = runCatching { request.accept() }.getOrDefault(false)
                if (ok && info != null) {
                    val sc = PinnedShortcut(info.`package`, info.id, label)
                    runCatching {
                        val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                        val d = la?.getShortcutIconDrawable(info, ctx.resources.displayMetrics.densityDpi)
                        if (d != null) PinnedShortcutStore.saveIcon(ctx, sc.key, d.toBitmap(128, 128))
                    }
                    onAccept(sc)
                } else {
                    Toast.makeText(ctx, "ショートカットを追加できなかった", Toast.LENGTH_SHORT).show()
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