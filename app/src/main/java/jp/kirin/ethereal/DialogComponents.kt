package jp.kirin.ethereal

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// SettingsDialog と同じダークカードのトークン
internal val DAccent = Color(0xFF3FB8C9)
internal val DOnAccent = Color(0xFF0B1A1E)
internal val DSheet = Color(0xFF12171C)
internal val DDim = Color.White.copy(alpha = 0.62f)
internal val DDanger = Color(0xFFE57373)

/** ダークカードの共通ダイアログ枠（ScrimDialog + 見出し + × + 本文 + ボタン行） */
@Composable
internal fun DarkDialog(
    title: String,
    onDismiss: () -> Unit,
    maxWidth: Dp = 460.dp,
    buttons: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    ScrimDialog(onDismiss = onDismiss) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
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
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { content() }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        content = buttons
                    )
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
    TextButton(onClick = onClick, enabled = enabled) { Text(label, color = color, fontWeight = FontWeight.Medium) }
}

@Composable
internal fun DarkSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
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
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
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
    var selected by remember { mutableStateOf(initialSelected) }
    var query by remember { mutableStateOf("") }
    val tokens = SearchUtil.tokens(query)
    val filtered = if (tokens.isEmpty()) apps else apps.filter { a -> SearchUtil.matches(a.label, tokens) }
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
                    Text(app.label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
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
    onClose: () -> Unit
) {
    var editMembers by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    val memberApps = folder.keys.mapNotNull { k -> allApps.firstOrNull { it.component.flattenToString() == k } }
    DarkDialog(
        title = folder.name,
        onDismiss = onClose,
        buttons = {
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
                onAppLongPress = { },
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

/** 非表示アプリ一覧の1行（アイコン・名前・無効化/有効化・アンインストール・非表示チェック） */
@Composable
private fun HiddenAppRow(
    app: AppEntry,
    isDisabled: Boolean,
    hidden: Boolean,
    busy: Boolean,
    selecting: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onToggleHidden: (Boolean) -> Unit,
    onSetEnabled: () -> Unit,
    onUninstall: () -> Unit
) {
    val bmp = remember(app.component) {
        runCatching { app.icon.toBitmap(72, 72).asImageBitmap() }.getOrNull()
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (selecting) Modifier.clickable { onToggleSelect() } else Modifier)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selecting) {
            Checkbox(checked = selected, onCheckedChange = { onToggleSelect() }, colors = DarkCheckboxColors)
        }
        if (bmp != null) {
            Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(30.dp))
        }
        Text(
            app.label,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f).padding(start = 8.dp)
                .then(if (!selecting && !isDisabled) Modifier.clickable { onToggleHidden(!hidden) } else Modifier)
        )
        if (isDisabled) {
            Text("無効", fontSize = 10.sp, color = DDanger, modifier = Modifier.padding(end = 4.dp))
        }
        if (!selecting) {
            TextButton(
                onClick = onSetEnabled,
                enabled = !busy,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.height(30.dp)
            ) { Text(if (isDisabled) "有効化" else "無効化", color = DAccent, fontSize = 11.sp, maxLines = 1) }
            TextButton(
                onClick = onUninstall,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.height(30.dp)
            ) { Text("アンインストール", color = DDanger, fontSize = 11.sp, maxLines = 1) }
            if (!isDisabled) {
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
    // tick 更新で無効化中アプリを取り直す
    val disabledApps = remember(tick) {
        runCatching { AppRepository.loadDisabled(ctx) }.getOrDefault(emptyList())
    }
    val tokens = SearchUtil.tokens(query)
    val matches = { label: String -> SearchUtil.matches(label, tokens) }
    val disabledFiltered = disabledApps.filter { a -> matches(a.label) }
    val disabledKeys = disabledApps.map { it.component.flattenToString() }.toSet()
    // 無効化済みは上の「無効化中」セクションに出すので通常一覧からは外す
    val filtered = (if (tokens.isEmpty()) apps else apps.filter { a -> matches(a.label) })
        .filter { !disabledKeys.contains(it.component.flattenToString()) }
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

    // 選択中のアプリに一括適用（無効化 or アンインストール）
    val batch: (Boolean) -> Unit = { disable ->
        val target = (disabledFiltered + filtered).filter { selected.contains(it.component.flattenToString()) }
        if (!busy && target.isNotEmpty()) {
            busy = true
            scope.launch {
                var okCount = 0
                var failCount = 0
                val hiddenToDrop = mutableListOf<String>()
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
                busy = false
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
            }
        }
    }

    if (confirmUninstall) {
        val names = (disabledFiltered + filtered)
            .filter { selected.contains(it.component.flattenToString()) }
            .map { it.label }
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
        onDismiss = onClose,
        buttons = {
            DialogTextButton("閉じる", color = DAccent, onClick = onClose)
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
                if (selecting) "選択中: ${selected.size}件" else "非表示: ${hiddenKeys.size}件",
                color = DDim, fontSize = 12.sp, modifier = Modifier.weight(1f)
            )
            if (selecting) {
                val allKeys = (disabledFiltered + filtered).map { it.component.flattenToString() }.toSet()
                TextButton(onClick = {
                    selected = if (allKeys.isNotEmpty() && selected.containsAll(allKeys)) emptySet() else allKeys
                }) { Text(if (allKeys.isNotEmpty() && selected.containsAll(allKeys)) "全解除" else "すべて選択", color = DAccent, fontSize = 12.sp) }
                TextButton(onClick = { selecting = false; selected = emptySet() }) {
                    Text("終了", color = DAccent, fontSize = 12.sp)
                }
            } else {
                TextButton(onClick = { selecting = true; selected = emptySet() }) {
                    Text("選択", color = DAccent, fontSize = 12.sp)
                }
                TextButton(onClick = onShowAll) { Text("すべて戻す", color = DAccent, fontSize = 12.sp) }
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
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
            items(disabledFiltered, key = { "d_" + it.component.flattenToString() }) { app ->
                val key = app.component.flattenToString()
                HiddenAppRow(
                    app = app,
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
                HiddenAppRow(
                    app = app,
                    isDisabled = false,
                    hidden = hiddenKeys.contains(key),
                    busy = busy,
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
