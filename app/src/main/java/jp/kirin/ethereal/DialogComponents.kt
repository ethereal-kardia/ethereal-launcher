package jp.kirin.ethereal

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.width

/** 名前入力などの汎用テキスト入力ダイアログ */
@Composable
fun InputDialog(
    title: String,
    initial: String = "",
    label: String = "名前",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text.trim()) }, enabled = text.isNotBlank()) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}

/** 全アプリから複数選択（検索付き）。フォルダ作成・メンバー編集に使う */
@Composable
fun AppMultiSelectDialog(
    title: String,
    apps: List<AppEntry>,
    initialSelected: Set<String> = emptySet(),
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(initialSelected) }
    var query by remember { mutableStateOf("") }
    val tokens = SearchUtil.tokens(query)
    val filtered = if (tokens.isEmpty()) apps else apps.filter { a -> SearchUtil.matches(a.label, tokens) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("アプリを検索") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "選択: ${selected.size}件",
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(filtered, key = { it.component.flattenToString() }) { app ->
                        val key = app.component.flattenToString()
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    selected = if (selected.contains(key)) selected - key else selected + key
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected.contains(key),
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + key else selected - key
                                }
                            )
                            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) { Text("決定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}

/** フォルダごとの管理ダイアログ（中身表示・メンバー編集・リネーム・削除） */
@Composable
fun FolderDialog(
    folder: AppFolder,
    allApps: List<AppEntry>,
    ctx: android.content.Context,
    onSetMembers: (Set<String>) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onClose: () -> Unit
) {
    var editMembers by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    val memberApps = folder.keys.mapNotNull { k -> allApps.firstOrNull { it.component.flattenToString() == k } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(folder.name) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (memberApps.isEmpty()) {
                    Text("アプリが入ってない")
                } else {
                    AppGrid(
                        memberApps,
                        onLongPress = { },
                        onLaunch = { onLaunch(it) },
                        columns = 4,
                        labelsVisible = true,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = { editMembers = true }) { Text("編集") }
                    TextButton(onClick = { renameOpen = true }) { Text("名前変更") }
                    TextButton(onClick = onDelete) { Text("削除") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("閉じる") }
        }
    )
    if (editMembers) {
        AppMultiSelectDialog(
            title = "「${folder.name}」のアプリ",
            apps = allApps,
            initialSelected = folder.keys.toSet(),
            onConfirm = { onSetMembers(it); editMembers = false },
            onDismiss = { editMembers = false }
        )
    }
    if (renameOpen) {
        InputDialog(
            title = "フォルダ名",
            initial = folder.name,
            onConfirm = { onRename(it); renameOpen = false },
            onDismiss = { renameOpen = false }
        )
    }
}

/** アプリをドロワー/ホームのフォルダへ割り当てるダイアログ */
@Composable
fun FolderAssignDialog(
    scopeLabel: String,
    folders: List<AppFolder>,
    currentFolderId: Long?,
    onAssign: (Long) -> Unit,
    onCreateNew: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var creating by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${scopeLabel}のフォルダへ移動") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                folders.forEach { f ->
                    TextButton(onClick = { onAssign(f.id) }) {
                        Text(if (f.id == currentFolderId) "${f.name}  （現在）" else f.name)
                    }
                }
                TextButton(onClick = { creating = true }) { Text("＋ 新規フォルダを作成") }
                if (currentFolderId != null) {
                    TextButton(onClick = onRemove) { Text("フォルダから外す") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
    if (creating) {
        InputDialog(
            title = "新規フォルダ名",
            label = "フォルダ名",
            onConfirm = { onCreateNew(it); creating = false },
            onDismiss = { creating = false }
        )
    }
}

/** 非表示アプリの選択ダイアログ（全アプリをチェックボックスで切り替え） */
@Composable
private fun HiddenAppRow(
    app: AppEntry,
    isDisabled: Boolean,
    hidden: Boolean,
    busy: Boolean,
    onToggleHidden: (Boolean) -> Unit,
    onSetEnabled: () -> Unit,
    onUninstall: () -> Unit
) {
    val bmp = remember(app.component) {
        runCatching { app.icon.toBitmap(72, 72).asImageBitmap() }.getOrNull()
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (bmp != null) {
            Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(32.dp))
        }
        Column(
            Modifier.weight(1f).padding(start = 8.dp)
                .then(if (!isDisabled) Modifier.clickable { onToggleHidden(!hidden) } else Modifier)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                if (isDisabled) {
                    Text("無効", fontSize = 10.sp, color = Color(0xFFE53935), modifier = Modifier.padding(start = 6.dp))
                }
            }
            Row {
                TextButton(
                    onClick = onSetEnabled,
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.height(28.dp)
                ) { Text(if (isDisabled) "有効化" else "無効化", fontSize = 11.sp, maxLines = 1) }
                TextButton(
                    onClick = onUninstall,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.height(28.dp)
                ) { Text("アンインストール", fontSize = 11.sp, maxLines = 1) }
            }
        }
        if (!isDisabled) {
            Checkbox(checked = hidden, onCheckedChange = onToggleHidden)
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
    val scope = rememberCoroutineScope()
    // tick 更新で無効化中アプリを取り直す
    val disabledApps = remember(tick) {
        runCatching { AppRepository.loadDisabled(ctx) }.getOrDefault(emptyList())
    }
    val tokens = SearchUtil.tokens(query)
    val matches = { label: String -> SearchUtil.matches(label, tokens) }
    val filtered = if (tokens.isEmpty()) apps else apps.filter { a -> matches(a.label) }
    val disabledFiltered = disabledApps.filter { a -> matches(a.label) }
    val listState = rememberLazyListState()
    // 無効化で先頭に項目が増えるとLazyColumnがキー維持でスクロールされ先頭が隠れる → 毎回先頭へ
    LaunchedEffect(tick) { if (tick > 0) listState.scrollToItem(0) }

    // 無効化/有効化はIOスレッドで実行（Magiskの許可ダイアログ待ちでUIを止めない）
    val setEnabled: (AppEntry, Boolean) -> Unit = { app, enable ->
        if (!busy) {
            busy = true
            scope.launch {
                val ok = withContext(Dispatchers.IO) { AppAdmin.setEnabled(app.component.packageName, enable) }
                busy = false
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

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("非表示・無効化・アンインストール") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("アプリを検索") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("非表示: ${hiddenKeys.size}件", fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onShowAll) { Text("すべて戻す") }
                }
                if (disabledFiltered.isNotEmpty()) {
                    Text(
                        "無効化中: ${disabledFiltered.size}件",
                        fontSize = 12.sp,
                        color = Color(0xFFE53935),
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(disabledFiltered, key = { "d_" + it.component.flattenToString() }) { app ->
                        HiddenAppRow(
                            app = app,
                            isDisabled = true,
                            hidden = false,
                            busy = busy,
                            onToggleHidden = {},
                            onSetEnabled = { setEnabled(app, true) },
                            onUninstall = { AppRepository.uninstall(ctx, app) }
                        )
                    }
                    items(filtered, key = { it.component.flattenToString() }) { app ->
                        val key = app.component.flattenToString()
                        HiddenAppRow(
                            app = app,
                            isDisabled = false,
                            hidden = hiddenKeys.contains(key),
                            busy = busy,
                            onToggleHidden = { onToggle(key, it) },
                            onSetEnabled = { setEnabled(app, false) },
                            onUninstall = { AppRepository.uninstall(ctx, app) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("閉じる") }
        }
    )
}
