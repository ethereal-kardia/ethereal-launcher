package jp.kirin.ethereal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// SettingsDialog と同じダークカードのトークン
internal val DAccent = Color(0xFF3FB8C9)
internal val DOnAccent = Color(0xFF0B1A1E)
internal val DSheet = Color(0xFF12171C)
internal val DDim = Color.White.copy(alpha = 0.62f)
internal val DDanger = Color(0xFFE57373)

/** ダークカードの共通ダイアログ枠（ScrimDialog + 見出し + × + 本文 + ボタン行） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DarkDialog(
    title: String,
    onDismiss: () -> Unit,
    maxWidth: Dp = 460.dp,
    buttons: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    ScrimDialog(onDismiss = onDismiss) {
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(20.dp), contentAlignment = Alignment.Center) {
            Surface(
                Modifier.widthIn(max = maxWidth).fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                shape = RoundedCornerShape(28.dp),
                color = DSheet,
                contentColor = Color.White,
                shadowElevation = 16.dp
            ) {
                Column(Modifier.padding(top = 6.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            title,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "閉じる", tint = Color.White.copy(alpha = 0.7f))
                        }
                    }
                    Column(Modifier.fillMaxWidth().weight(1f, fill = false).padding(horizontal = 20.dp)) { content() }
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalArrangement = Arrangement.Center
                    ) { buttons() }
                }
            }
        }
    }
}

@Composable
internal fun DialogPrimaryButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = DAccent,
            contentColor = DOnAccent,
            disabledContainerColor = DAccent.copy(alpha = 0.3f),
            disabledContentColor = DOnAccent.copy(alpha = 0.6f)
        ),
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
    ) { Text(label, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun DialogTextButton(label: String, color: Color = DDim, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(label, color = if (enabled) color else color.copy(alpha = 0.4f), fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun DarkSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        placeholder = { Text(placeholder, color = DDim) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "検索をクリア", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                }
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = DAccent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
            cursorColor = DAccent,
            focusedContainerColor = Color.White.copy(alpha = 0.04f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.04f)
        ),
        modifier = modifier
    )
}

internal val DarkCheckboxColors
    @Composable get() = CheckboxDefaults.colors(
        checkedColor = DAccent,
        uncheckedColor = Color.White.copy(alpha = 0.5f),
        checkmarkColor = DOnAccent
    )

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
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    DarkDialog(
        title = title,
        onDismiss = onDismiss,
        buttons = {
            DialogTextButton("キャンセル", onClick = onDismiss)
            DialogPrimaryButton("OK", enabled = text.isNotBlank()) { onConfirm(text.trim()) }
        }
    ) {
        DarkSearchField(
            value = text,
            onValueChange = { text = it },
            placeholder = label,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (text.isNotBlank()) onConfirm(text.trim())
            }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).padding(bottom = 4.dp)
        )
    }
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
    val itemCustom = LocalItemCustom.current
    var selected by remember { mutableStateOf(initialSelected) }
    var query by remember { mutableStateOf("") }
    val tokens = SearchUtil.tokens(query)
    val filtered = if (tokens.isEmpty()) apps else apps.filter { a ->
        val display = itemCustom.displayName(a.component.flattenToString(), a.label)
        SearchUtil.matches(display, tokens) || SearchUtil.matches(a.label, tokens)
    }
    DarkDialog(
        title = title,
        onDismiss = onDismiss,
        buttons = {
            DialogTextButton("キャンセル", onClick = onDismiss)
            DialogPrimaryButton("決定") { onConfirm(selected) }
        }
    ) {
        DarkSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "アプリを検索",
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "選択: ${selected.size}件",
            color = DDim,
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
                        },
                        colors = DarkCheckboxColors
                    )
                    Text(
                        itemCustom.displayName(key, app.label),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

/** フォルダごとの管理ダイアログ（中身表示・メンバー編集・リネーム・削除） */
@Composable
fun FolderDialog(
    folder: AppFolder,
    allApps: List<AppEntry>,
    ctx: android.content.Context,
    onSetMembers: (Set<String>) -> Unit,
    onReorderMembers: (List<String>) -> Unit = {},
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onAppLongPress: (AppEntry) -> Unit = {},
    onClose: () -> Unit,
    onHomeToggleLabel: String? = null,
    onToggleOnHome: (() -> Unit)? = null
) {
    var editMembers by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    val allAppsByKey = remember(allApps) { allApps.associateBy { it.component.flattenToString() } }
    val memberApps = remember(folder.keys, allAppsByKey) { folder.keys.mapNotNull { allAppsByKey[it] } }
    DarkDialog(
        title = folder.name,
        onDismiss = onClose,
        buttons = {
            if (onHomeToggleLabel != null && onToggleOnHome != null) {
                DialogTextButton(onHomeToggleLabel, color = DAccent, onClick = onToggleOnHome)
            }
            DialogTextButton("編集", color = DAccent) { editMembers = true }
            DialogTextButton("名前変更", color = DAccent) { renameOpen = true }
            DialogTextButton("削除", color = DDanger, onClick = onDelete)
        }
    ) {
        if (memberApps.isEmpty()) {
            Text("アプリが入ってない", color = DDim, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            // 長押しドラッグでフォルダ内の並び替え（平書きは AppGrid、位置移動は LauncherGrid 側で処理）
            LauncherGrid(
                entries = memberApps.map { GridItem.AppItem(it) },
                appsByKey = memberApps.associateBy { it.component.flattenToString() },
                onAppClick = { onLaunch(it) },
                onAppLongPress = onAppLongPress,
                onFolderClick = { _, _ -> },
                columns = 4,
                labelsVisible = true,
                reorderable = true,
                onReorder = { newKeys ->
                    onReorderMembers(newKeys.map { it.removePrefix("app:") })
                },
                modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)
            )
        }
    }
    if (editMembers) {
        AppMultiSelectDialog(
            title = "「${folder.name}」のアプリ",
            apps = allApps,
            initialSelected = folder.keys.filter { k -> allApps.any { it.component.flattenToString() == k } }.toSet(),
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
    DarkDialog(
        title = "${scopeLabel}のフォルダへ移動",
        onDismiss = onDismiss,
        buttons = {
            DialogTextButton("キャンセル", onClick = onDismiss)
        }
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
            folders.forEach { f ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { onAssign(f.id) }
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        f.name,
                        color = Color.White,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (f.id == currentFolderId) {
                        Text("現在", color = DAccent, fontSize = 12.sp)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().clickable { creating = true }.padding(horizontal = 4.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("＋ 新規フォルダを作成", color = DAccent, fontSize = 15.sp)
            }
            if (currentFolderId != null) {
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onRemove).padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("フォルダから外す", color = DDanger, fontSize = 15.sp)
                }
            }
        }
    }
    if (creating) {
        InputDialog(
            title = "新規フォルダ名",
            label = "フォルダ名",
            onConfirm = { onCreateNew(it); creating = false },
            onDismiss = { creating = false }
        )
    }
}

