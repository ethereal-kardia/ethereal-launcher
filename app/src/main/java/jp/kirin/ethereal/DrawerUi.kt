package jp.kirin.ethereal

import android.content.Context
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.delay
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch


/** 名前順インデックス用のグループ（あかさたな…/A-Z/#） */
fun sortGroupKey(label: String): String {
    val n = SearchUtil.normalize(label)
    val c = n.firstOrNull() ?: return "#"
    if (c in 'a'..'z') return c.uppercase()
    if (c.isDigit()) return "#"
    val code = c.code
    return when {
        code in 0x3041..0x304A || code == 0x3094 -> "あ"
        code in 0x304B..0x3054 -> "か"
        code in 0x3055..0x305E -> "さ"
        code in 0x305F..0x3069 -> "た"
        code in 0x306A..0x306E -> "な"
        code in 0x306F..0x307D -> "は"
        code in 0x307E..0x3082 -> "ま"
        code in 0x3083..0x3088 -> "や"
        code in 0x3089..0x308D -> "ら"
        code in 0x308E..0x3093 -> "わ"
        else -> "他"
    }
}

/** ドロワー表示順を決定する純粋関数（検索中はランク順を保持、通常時は名前順または保存順） */
internal fun <T> orderDrawerItems(
    items: List<T>,
    hasQuery: Boolean,
    sortAlpha: Boolean,
    savedOrder: List<String>,
    keyOf: (T) -> String,
    labelOf: (T) -> String
): List<T> {
    if (hasQuery) return items
    if (sortAlpha) return items.sortedBy { SearchUtil.normalize(labelOf(it)) }
    if (savedOrder.isEmpty()) return items
    val idx = HashMap<String, Int>(savedOrder.size)
    savedOrder.forEachIndexed { i, k -> idx[k] = i }
    return items.sortedBy { idx[keyOf(it)] ?: Int.MAX_VALUE }
}

/** 名前順インデックスバー用の (グループ文字, 先頭インデックス) 一覧を構築する純粋関数 */
internal fun <T> buildDrawerIndexGroups(
    ordered: List<T>,
    sortAlpha: Boolean,
    hasQuery: Boolean,
    labelOf: (T) -> String
): List<Pair<String, Int>> {
    if (!sortAlpha || hasQuery) return emptyList()
    val out = ArrayList<Pair<String, Int>>()
    var prev: String? = null
    ordered.forEachIndexed { i, item ->
        val g = sortGroupKey(labelOf(item))
        if (g != prev) {
            out.add(g to i)
            prev = g
        }
    }
    return out
}


@Composable
fun DrawerContent(
    apps: List<AppEntry>,
    folders: List<AppFolder>,
    sortAlpha: Boolean = false,
    orderReloadTick: Int = 0,
    showRecent: Boolean = true,
    appsByKey: Map<String, AppEntry>,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onLongPress: (AppEntry) -> Unit,
    ctx: Context,
    hiddenCount: Int,
    onManageHidden: () -> Unit,
    onOpenSettings: () -> Unit,
    columns: Int,
    labelsVisible: Boolean,
    recentApps: List<AppEntry>,
    iconScale: Int,
    editMode: Boolean,
    editSelected: Set<String>,
    onToggleEdit: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onCreateFolderClick: () -> Unit,
    onHideApps: (List<String>) -> Unit,
    onOpenFolder: (String, AppFolder) -> Unit,
    focusSearch: Boolean = false,
    onFocusConsumed: () -> Unit = {},
    // ドロワーのアプリアイコンを長押しドラッグしてホームへ置く（Nova風）
    onAppDragToHome: ((AppEntry, Offset) -> Unit)? = null,
    onFolderDragToHome: ((AppFolder, Offset) -> Unit)? = null,
    onDragOutState: ((DrawerDragGhost?) -> Unit)? = null
) {
    // 上端から下へ引っ張るとドロワーが指に追従して閉じる（下スワイプで閉じる）
    val drawerDensity = LocalDensity.current.density
    val hostView = androidx.compose.ui.platform.LocalView.current
    val closeCb by rememberUpdatedState(onClose)
    var dragDown by remember { mutableStateOf(0f) }
    var dragOffset by remember { mutableStateOf(0f) }
    val closeNested = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f) {
                    dragDown += available.y
                    dragOffset = (dragDown * 0.9f).coerceAtMost(160f * drawerDensity)
                    if (dragDown > 70f * drawerDensity) {
                        dragDown = 0f
                        dragOffset = 0f
                        closeCb()
                    }
                } else if (available.y < 0f) {
                    dragDown = 0f
                    dragOffset = 0f
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                dragDown = 0f
                if (dragOffset > 0f) {
                    val start = dragOffset
                    animate(start, 0f, animationSpec = tween(140)) { v, _ -> dragOffset = v }
                    dragOffset = 0f
                }
                return Velocity.Zero
            }
        }
    }
    Column(
        Modifier.fillMaxSize()
            .graphicsLayer {
                translationY = dragOffset
            }
            .nestedScroll(closeNested)
            .background(Color(0xFF12171C)).statusBarsPadding().imePadding() // ドロワー背景はベタ塗り（透けさせない）
    ) {
        val focusRequester = remember { FocusRequester() }
        val softKb = LocalSoftwareKeyboardController.current
        LaunchedEffect(focusSearch) {
            if (focusSearch) {
                delay(120) // スライドインが始まってからフォーカス
                runCatching { focusRequester.requestFocus() }
                softKb?.show()
                onFocusConsumed()
            }
        }
        val tokens = remember(query) { SearchUtil.tokens(query) }
        // 一致の強い順（先頭一致→区切り直後→部分一致）に並べる
        val filtered = remember(apps, tokens) {
            if (tokens.isEmpty()) apps else apps.filter { app ->
                SearchUtil.matches(app.label, tokens)
            }.sortedBy { SearchUtil.rank(it.label, tokens) }
        }
        val folderMatches = remember(folders, tokens) {
            if (tokens.isEmpty()) emptyList() else folders.filter { SearchUtil.matches(it.name, tokens) }
        }
        val folderKeys = remember(folders) { folders.flatMap { it.keys }.toSet() }
        val ungrouped = remember(apps, filtered, folderKeys, tokens) {
            if (tokens.isEmpty()) apps.filter { !folderKeys.contains(it.component.flattenToString()) } else filtered
        }
        val entries = remember(folders, folderMatches, ungrouped, tokens) {
            if (tokens.isEmpty()) {
                folders.map { GridItem.FolderItem("drawer", it) } + ungrouped.map { GridItem.AppItem(it) }
            } else {
                folderMatches.map { GridItem.FolderItem("drawer", it) } + ungrouped.map { GridItem.AppItem(it) }
            }
        }
        // ドロワーの並び順（保存済みの順序を優先、新規はデフォルト順のまま後ろに付く）
        var orderTick by remember { mutableIntStateOf(0) }
        val orderedEntries = remember(entries, tokens, orderTick, orderReloadTick, sortAlpha) {
            orderDrawerItems(
                items = entries,
                hasQuery = tokens.isNotEmpty(),
                sortAlpha = sortAlpha,
                savedOrder = DrawerOrderStore.list(ctx),
                keyOf = ::gridItemKey,
                labelOf = {
                    when (it) {
                        is GridItem.AppItem -> it.app.label
                        is GridItem.FolderItem -> it.folder.name
                        is GridItem.ShortcutItem -> it.shortcut.label
                    }
                }
            )
        }
        Row(
            Modifier.fillMaxWidth()
                .pointerInput(Unit) {
                    // 検索バーを下へスワイプでドロワーを閉じる
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total > 60f * drawerDensity) closeCb(); total = 0f },
                        onDragCancel = { total = 0f }
                    ) { _, dragAmount -> total += dragAmount }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("アプリを検索", color = Color.White.copy(alpha = 0.7f)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "検索をクリア", tint = Color.White.copy(alpha = 0.7f))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    // 検索キーで先頭候補をそのまま起動
                    if (!editMode) {
                        filtered.firstOrNull()?.let { AppRepository.launch(ctx, it, sourceView = hostView); onClose() }
                    }
                }),
                modifier = Modifier.weight(1f).focusRequester(focusRequester)
            )
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "設定", tint = Color.White)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "閉じる", tint = Color.White)
            }
        }
        if (editMode) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (sortAlpha) "レイアウト編集: ${editSelected.size}件選択 (名前順のため並び替え不可)" else "レイアウト編集: ${editSelected.size}件選択 (長押しドラッグで並び替え)",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onHideApps(editSelected.toList()) },
                    enabled = editSelected.isNotEmpty()
                ) {
                    Text(
                        "非表示",
                        color = if (editSelected.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.4f),
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = onCreateFolderClick, enabled = editSelected.isNotEmpty()) {
                    Text(
                        "フォルダ作成",
                        color = if (editSelected.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.4f),
                        fontSize = 12.sp
                    )
                }
            }
        }
        if (showRecent && tokens.isEmpty() && recentApps.isNotEmpty() && !editMode) {
            Text(
                "最近使ったアプリ",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 20.dp, top = 4.dp)
            )
            LazyRow(
                Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                items(recentApps, key = { "recent/" + it.component.flattenToString() }) { app ->
                    Box(Modifier.width(72.dp)) {
                        AppCell(app, onLongPress, onLaunch = { AppRepository.launch(ctx, app, sourceView = hostView); onClose() }, scale = iconScale)
                    }
                }
            }
        }
        if (orderedEntries.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("見つからなかった", color = Color.White)
            }
        } else {
            val gridState = rememberLazyGridState()
            val scope = rememberCoroutineScope()
            // 名前順のときだけ右端に五十音/ABCのインデックスを出す
            val indexGroups = remember(orderedEntries, tokens, sortAlpha) {
                buildDrawerIndexGroups(
                    ordered = orderedEntries,
                    sortAlpha = sortAlpha,
                    hasQuery = tokens.isNotEmpty(),
                    labelOf = {
                        when (it) {
                            is GridItem.AppItem -> it.app.label
                            is GridItem.FolderItem -> it.folder.name
                            is GridItem.ShortcutItem -> it.shortcut.label
                        }
                    }
                )
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                LauncherGrid(
                    entries = orderedEntries,
                    appsByKey = appsByKey,
                    onAppClick = { app ->
                        if (!editMode) {
                            AppRepository.launch(ctx, app, sourceView = hostView)
                            onClose()
                        }
                    },
                    onAppLongPress = onLongPress,
                    onFolderClick = { sc, f -> onOpenFolder(sc, f) },
                    columns = columns,
                    labelsVisible = labelsVisible,
                    scale = iconScale,
                    selectable = editMode,
                    selectedKeys = editSelected,
                    onToggleSelect = onToggleSelect,
                    reorderable = editMode && tokens.isEmpty() && !sortAlpha,
                    onReorder = { newKeys ->
                        DrawerOrderStore.save(ctx, newKeys)
                        orderTick++
                    },
                    state = gridState,
                    dragOutEnabled = !editMode && (onAppDragToHome != null || onFolderDragToHome != null),
                    onAppDragOut = onAppDragToHome,
                    onFolderDragOut = onFolderDragToHome,
                    onDragOutState = onDragOutState,
                    modifier = Modifier.fillMaxSize()
                )
                if (indexGroups.isNotEmpty() && !editMode) {
                    var activeIndexChar by remember { mutableStateOf<String?>(null) }
                    var indexBarHeight by remember { mutableIntStateOf(1) }
                    Column(
                        Modifier.align(Alignment.CenterEnd).padding(end = 2.dp)
                            .background(Color(0x99000000), RoundedCornerShape(8.dp))
                            .padding(horizontal = 3.dp, vertical = 4.dp)
                            .onSizeChanged { indexBarHeight = it.height.coerceAtLeast(1) }
                            .pointerInput(indexGroups) {
                                fun jumpAt(y: Float) {
                                    val i = ((y / indexBarHeight.toFloat()) * indexGroups.size)
                                        .toInt().coerceIn(0, indexGroups.lastIndex)
                                    val (ch, targetIdx) = indexGroups[i]
                                    if (activeIndexChar != ch) {
                                        activeIndexChar = ch
                                        scope.launch { gridState.scrollToItem(targetIdx) }
                                    }
                                }
                                detectVerticalDragGestures(
                                    onDragStart = { off -> jumpAt(off.y) },
                                    onDragEnd = { activeIndexChar = null },
                                    onDragCancel = { activeIndexChar = null }
                                ) { change, _ ->
                                    change.consume()
                                    jumpAt(change.position.y)
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        indexGroups.forEach { (g, idx) ->
                            Text(
                                g,
                                color = if (activeIndexChar == g) Color(0xFF7FE3EE) else Color.White.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                                modifier = Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { scope.launch { gridState.animateScrollToItem(idx) } }
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }
                    activeIndexChar?.let { ch ->
                        Box(
                            Modifier.align(Alignment.Center)
                                .size(72.dp)
                                .background(Color(0xDD18222A), androidx.compose.foundation.shape.CircleShape)
                                .border(1.5.dp, Color(0xFF3FB8C9), androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(ch, color = Color(0xFF7FE3EE), fontSize = 28.sp)
                        }
                    }
                }
            }
        }
        // フッター: 非表示アプリ / レイアウト編集
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onManageHidden) {
                Text("非表示のアプリ ($hiddenCount)", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onToggleEdit) {
                Text(if (editMode) "完了" else "レイアウト編集", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
            }
        }
    }
}

/** ドロワーを透過させて背後のホーム画面を見せながら指に追従するゴースト */
@Composable
fun DrawerDragGhostOverlay(
    ghost: DrawerDragGhost,
    rootOrigin: Offset,
    appsByKey: Map<String, AppEntry>,
    iconScale: Int
) {
    ghost.app?.let { app ->
        val bmp = remember(app.component) { runCatching { AppRepository.iconBitmap(app, 128) }.getOrNull() } ?: return@let
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (ghost.pos.x - rootOrigin.x - 32.dp.toPx()).toInt(),
                        (ghost.pos.y - rootOrigin.y - 32.dp.toPx()).toInt()
                    )
                }
                .size(64.dp)
                .graphicsLayer { alpha = 0.92f; scaleX = 1.1f; scaleY = 1.1f },
            contentAlignment = Alignment.Center
        ) {
            Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(52.dp))
        }
    }
    ghost.folder?.let { folder ->
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (ghost.pos.x - rootOrigin.x - 32.dp.toPx()).toInt(),
                        (ghost.pos.y - rootOrigin.y - 32.dp.toPx()).toInt()
                    )
                }
                .size(64.dp)
                .graphicsLayer { alpha = 0.92f; scaleX = 1.1f; scaleY = 1.1f },
            contentAlignment = Alignment.Center
        ) {
            FolderCell(folder, appsByKey, onOpen = {}, showLabel = false, scale = iconScale, interactive = false)
        }
    }
}

