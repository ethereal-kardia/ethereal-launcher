package jp.kirin.ethereal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
    val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val filtered = if (tokens.isEmpty()) apps else apps.filter { a -> tokens.all { a.label.contains(it, ignoreCase = true) } }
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
fun HiddenAppsDialog(
    apps: List<AppEntry>,
    hiddenKeys: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onShowAll: () -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val filtered = if (tokens.isEmpty()) apps else apps.filter { a -> tokens.all { a.label.contains(it, ignoreCase = true) } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("非表示にするアプリを選択") },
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
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(filtered, key = { it.component.flattenToString() }) { app ->
                        val key = app.component.flattenToString()
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { onToggle(key, !hiddenKeys.contains(key)) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = hiddenKeys.contains(key),
                                onCheckedChange = { checked -> onToggle(key, checked) }
                            )
                            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("閉じる") }
        }
    )
}
