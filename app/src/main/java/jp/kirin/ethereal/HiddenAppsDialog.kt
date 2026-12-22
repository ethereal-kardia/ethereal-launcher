package jp.kirin.ethereal

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun HiddenAppRow(
    app: AppEntry,
    displayLabel: String = app.label,
    isDisabled: Boolean,
    hidden: Boolean,
    busy: Boolean,
    manageable: Boolean = true,
    selecting: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onToggleHidden: (Boolean) -> Unit,
    onSetEnabled: () -> Unit,
    onUninstall: () -> Unit
) {
    val bmp = remember(app.component) {
        runCatching { AppRepository.iconBitmap(app, 72) }.getOrNull()
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (selecting && manageable) Modifier.clickable { onToggleSelect() } else Modifier)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selecting) {
            Checkbox(checked = selected, enabled = manageable, onCheckedChange = { if (manageable) onToggleSelect() }, colors = DarkCheckboxColors)
        }
        if (bmp != null) {
            Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(30.dp))
        }
        Text(
            displayLabel,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f).padding(start = 8.dp)
                .then(if (!selecting && !isDisabled && manageable) Modifier.clickable { onToggleHidden(!hidden) } else Modifier)
        )
        if (isDisabled) {
            Text("無効", fontSize = 10.sp, color = DDanger, modifier = Modifier.padding(end = 4.dp))
        }
        if (!selecting) {
            if (manageable) {
                TextButton(
                    onClick = onSetEnabled,
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.height(30.dp)
                ) { Text(if (isDisabled) "有効化" else "無効化", color = DAccent, fontSize = 11.sp, maxLines = 1) }
                TextButton(
                    onClick = onUninstall,
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.height(30.dp)
                ) { Text("アンインストール", color = if (busy) DDanger.copy(alpha = 0.4f) else DDanger, fontSize = 11.sp, maxLines = 1) }
            }
            if (!isDisabled && manageable) {
                Checkbox(checked = hidden, onCheckedChange = onToggleHidden, colors = DarkCheckboxColors)
            }
        }
    }
}

@Composable
fun HiddenAppsDialog(
    apps: List<AppEntry>,
    hiddenKeys: Set<String>,
    ctx: android.content.Context,
    onToggle: (String, Boolean) -> Unit,
    onChanged: () -> Unit,
    onShowAll: () -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmUninstall by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // tick 更新で無効化中アプリをIOスレッドで取り直す（メインスレッドフリーズ防止）
    var disabledApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    LaunchedEffect(tick) {
        disabledApps = withContext(Dispatchers.IO) {
            runCatching { AppRepository.loadDisabled(ctx) }.getOrDefault(emptyList())
        }
    }
    val itemCustom = LocalItemCustom.current
    val tokens = remember(query) { SearchUtil.tokens(query) }
    val disabledKeys = remember(disabledApps) { disabledApps.mapTo(HashSet()) { it.component.flattenToString() } }
    val disabledFiltered = remember(disabledApps, tokens, itemCustom) {
        if (tokens.isEmpty()) disabledApps else disabledApps.filter { a ->
            val display = itemCustom.displayName(a.component.flattenToString(), a.label)
            SearchUtil.matches(display, tokens) || SearchUtil.matches(a.label, tokens)
        }
    }
    // 無効化済みは上の「無効化中」セクションに出すので通常一覧からは外す
    val filtered = remember(apps, disabledKeys, tokens, itemCustom) {
        val base = apps.filter { !disabledKeys.contains(it.component.flattenToString()) }
        if (tokens.isEmpty()) base else base.filter { a ->
            val display = itemCustom.displayName(a.component.flattenToString(), a.label)
            SearchUtil.matches(display, tokens) || SearchUtil.matches(a.label, tokens)
        }
    }
    val listState = rememberLazyListState()
    // 無効化で先頭に項目が増えるとLazyColumnがキー維持でスクロールされ先頭が隠れる → 毎回先頭へ
    LaunchedEffect(tick) { if (tick > 0) listState.scrollToItem(0) }

    // 自ランチャー自身と仮想アクションアイコンは誤って無効化・アンインストールできないよう保護する
    fun canManagePackage(app: AppEntry): Boolean =
        !AppRepository.isVirtualAction(app) && app.component.packageName != ctx.packageName

    // 無効化/有効化はIOスレッドで実行（Magiskの許可ダイアログ待ちでUIを止めない）
    val setEnabled: (AppEntry, Boolean) -> Unit = { app, enable ->
        if (!busy && canManagePackage(app)) {
            busy = true
            scope.launch {
                val ok = try {
                    withContext(Dispatchers.IO) { AppAdmin.setEnabled(app.component.packageName, enable) }
                } finally {
                    busy = false
                }
                if (ok) {
                    val key = app.component.flattenToString()
                    // 無効化したら非表示フラグを落とす（復活時の二重管理を防ぐ）
                    if (!enable && hiddenKeys.contains(key)) onToggle(key, false)
                    tick++
                    onChanged()
                    Toast.makeText(
                        ctx,
                        if (enable) "「${app.label}」を有効化した" else "「${app.label}」を無効化した",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(ctx, "できなかった（Magiskのroot許可が必要かも）", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // 選択中のアプリに一括適用（無効化は有効アプリのみ、アンインストールは全選択対象）
    val batch: (Boolean) -> Unit = { disable ->
        val source = if (disable) filtered else (disabledFiltered + filtered)
        val target = source.filter { canManagePackage(it) && selected.contains(it.component.flattenToString()) }
        if (!busy && target.isNotEmpty()) {
            busy = true
            scope.launch {
                var okCount = 0
                var failCount = 0
                val hiddenToDrop = mutableListOf<String>()
                try {
                    withContext(Dispatchers.IO) {
                        for (a in target) {
                            val pkg = a.component.packageName
                            val ok = if (disable) {
                                AppAdmin.setEnabled(pkg, false)
                            } else {
                                AppAdmin.uninstall(pkg)
                            }
                            if (ok) {
                                okCount++
                                if (disable) {
                                    val key = a.component.flattenToString()
                                    if (hiddenKeys.contains(key)) hiddenToDrop.add(key)
                                }
                            } else failCount++
                        }
                    }
                    hiddenToDrop.forEach { onToggle(it, false) }
                    selected = emptySet()
                    selecting = false
                    tick++
                    onChanged()
                    val verb = if (disable) "無効化" else "アンインストール"
                    Toast.makeText(
                        ctx,
                        if (failCount == 0) "${okCount}件を${verb}した" else "${okCount}件を${verb}、${failCount}件はできなかった",
                        Toast.LENGTH_SHORT
                    ).show()
                } finally {
                    busy = false
                }
            }
        }
    }

    if (confirmUninstall) {
        val names = (disabledFiltered + filtered)
            .filter { canManagePackage(it) && selected.contains(it.component.flattenToString()) }
            .map { itemCustom.displayName(it.component.flattenToString(), it.label) }
        DarkDialog(
            title = "まとめてアンインストール",
            onDismiss = { confirmUninstall = false },
            buttons = {
                DialogTextButton("キャンセル", color = DDim, onClick = { confirmUninstall = false })
                DialogTextButton("アンインストール", color = DDanger, onClick = {
                    confirmUninstall = false
                    batch(false)
                })
            }
        ) {
            Text(
                "${names.size}件をアンインストールする。元には戻せない。\n\n" + names.joinToString("、"),
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        return
    }

    DarkDialog(
        title = "非表示・無効化・アンインストール",
        onDismiss = { if (!busy) onClose() },
        buttons = {
            DialogTextButton("閉じる", color = if (busy) DDim else DAccent, onClick = { if (!busy) onClose() })
        }
    ) {
        DarkSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "アプリを検索",
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (selecting) "選択中: ${selected.size}件" else "非表示: ${apps.count { hiddenKeys.contains(it.component.flattenToString()) }}件",
                color = DDim, fontSize = 12.sp, modifier = Modifier.weight(1f)
            )
            if (selecting) {
                val allKeys = (disabledFiltered + filtered).filter { canManagePackage(it) }.map { it.component.flattenToString() }.toSet()
                TextButton(onClick = {
                    selected = if (allKeys.isNotEmpty() && selected.containsAll(allKeys)) emptySet() else allKeys
                }) { Text(if (allKeys.isNotEmpty() && selected.containsAll(allKeys)) "全解除" else "すべて選択", color = DAccent, fontSize = 12.sp) }
                TextButton(onClick = { selecting = false; selected = emptySet() }) {
                    Text("終了", color = DAccent, fontSize = 12.sp)
                }
            } else {
                TextButton(enabled = !busy, onClick = { selecting = true; selected = emptySet() }) {
                    Text("選択", color = if (busy) DDim else DAccent, fontSize = 12.sp)
                }
                TextButton(enabled = !busy, onClick = onShowAll) { Text("すべて戻す", color = if (busy) DDim else DAccent, fontSize = 12.sp) }
            }
        }
        if (selecting) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = { batch(true) },
                    enabled = selected.isNotEmpty() && !busy,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.height(32.dp)
                ) { Text("無効化", color = if (selected.isNotEmpty() && !busy) DAccent else DDim, fontSize = 12.sp) }
                TextButton(
                    onClick = { confirmUninstall = true },
                    enabled = selected.isNotEmpty() && !busy,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.height(32.dp)
                ) { Text("アンインストール", color = if (selected.isNotEmpty() && !busy) DDanger else DDim, fontSize = 12.sp) }
                if (busy) Text("処理中…", color = DDim, fontSize = 12.sp)
            }
        }
        if (disabledFiltered.isNotEmpty()) {
            Text(
                "無効化中: ${disabledFiltered.size}件",
                fontSize = 12.sp,
                color = DDanger,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
        if (tokens.isNotEmpty() && disabledFiltered.isEmpty() && filtered.isEmpty()) {
            Text(
                "一致するアプリがない",
                fontSize = 13.sp,
                color = DDim,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
            items(disabledFiltered, key = { "d_" + it.component.flattenToString() }) { app ->
                val key = app.component.flattenToString()
                HiddenAppRow(
                    app = app,
                    displayLabel = itemCustom.displayName(key, app.label),
                    isDisabled = true,
                    hidden = false,
                    busy = busy,
                    selecting = selecting,
                    selected = selected.contains(key),
                    onToggleSelect = { selected = if (selected.contains(key)) selected - key else selected + key },
                    onToggleHidden = {},
                    onSetEnabled = { setEnabled(app, true) },
                    onUninstall = { AppRepository.uninstall(ctx, app) }
                )
            }
            items(filtered, key = { it.component.flattenToString() }) { app ->
                val key = app.component.flattenToString()
                val manageable = canManagePackage(app)
                HiddenAppRow(
                    app = app,
                    displayLabel = itemCustom.displayName(key, app.label),
                    isDisabled = false,
                    hidden = hiddenKeys.contains(key),
                    busy = busy,
                    manageable = manageable,
                    selecting = selecting,
                    selected = selected.contains(key),
                    onToggleSelect = { selected = if (selected.contains(key)) selected - key else selected + key },
                    onToggleHidden = { onToggle(key, it) },
                    onSetEnabled = { setEnabled(app, false) },
                    onUninstall = { AppRepository.uninstall(ctx, app) }
                )
            }
        }
    }
}
