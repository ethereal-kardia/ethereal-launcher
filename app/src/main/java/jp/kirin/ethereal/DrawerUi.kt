package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.text.format.DateFormat
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.delay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull


/** 名前順インデックス用のグループ（あかさたな…/A-Z/#） */
fun sortGroupKey(label: String): String {
    val n = SearchUtil.normalize(label)
    val c = n.firstOrNull() ?: return "#"
    if (c in 'a'..'z') return c.uppercase()
    if (c.isDigit()) return "#"
    val code = c.code
    return when {
        code in 0x3041..0x304A -> "あ"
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


@Composable
fun DrawerContent(
    apps: List<AppEntry>,
    folders: List<AppFolder>,
    sortAlpha: Boolean = false,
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
    onAppDragToHome: ((AppEntry, Offset) -> Unit)? = null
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
        val orderedEntries = remember(entries, orderTick, sortAlpha) {
            val saved = DrawerOrderStore.list(ctx)
            if (sortAlpha) {
                // 名前順（NFKC・カタカナ→ひらがな正規化で五十音順。ラテン文字も自然に並ぶ）
                entries.sortedBy {
                    when (it) {
                        is GridItem.AppItem -> SearchUtil.normalize(it.app.label)
                        is GridItem.FolderItem -> SearchUtil.normalize(it.folder.name)
                    }
                }
            } else if (saved.isEmpty()) entries else {
                val idx = HashMap<String, Int>()
                saved.forEachIndexed { i, k -> idx[k] = i }
                entries.sortedBy { idx[gridItemKey(it)] ?: Int.MAX_VALUE }
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .pointerInput(Unit) {
                    // 検索バーを下へスワイプでドロワーを閉じる
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total > 60f) onClose(); total = 0f },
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
                    "レイアウト編集: ${editSelected.size}件選択 (長押しドラッグで並び替え)",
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
            val indexGroups = remember(orderedEntries, sortAlpha) {
                if (!sortAlpha) emptyList()
                else orderedEntries.mapIndexedNotNull { i, e ->
                    val label = when (e) {
                        is GridItem.AppItem -> e.app.label
                        is GridItem.FolderItem -> e.folder.name
                    }
                    val g = sortGroupKey(label)
                    if (i == 0 || sortGroupKey(
                            when (orderedEntries[i - 1]) {
                                is GridItem.AppItem -> orderedEntries[i - 1].let { it as GridItem.AppItem }.app.label
                                is GridItem.FolderItem -> (orderedEntries[i - 1] as GridItem.FolderItem).folder.name
                            } ) != g) g to i else null
                }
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
                    reorderable = editMode && tokens.isEmpty(),
                    onReorder = { newKeys ->
                        DrawerOrderStore.save(ctx, newKeys)
                        orderTick++
                    },
                    state = gridState,
                    dragOutEnabled = !editMode && tokens.isEmpty() && onAppDragToHome != null,
                    onAppDragOut = onAppDragToHome,
                    modifier = Modifier.fillMaxSize()
                )
                if (indexGroups.isNotEmpty() && !editMode) {
                    Column(
                        Modifier.align(Alignment.CenterEnd).padding(end = 2.dp)
                            .background(Color(0x99000000), RoundedCornerShape(8.dp))
                            .padding(horizontal = 3.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        indexGroups.forEach { (g, idx) ->
                            Text(
                                g,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                                modifier = Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { scope.launch { gridState.animateScrollToItem(idx) } }
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            )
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

@Composable
fun LauncherGrid(
    entries: List<GridItem>,
    appsByKey: Map<String, AppEntry>,
    onAppClick: (AppEntry) -> Unit,
    onAppLongPress: (AppEntry) -> Unit,
    onFolderClick: (String, AppFolder) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    columns: Int = 4,
    labelsVisible: Boolean = true,
    bottomPadding: Int = 8,
    scale: Int = 1,
    selectable: Boolean = false,
    selectedKeys: Set<String> = emptySet(),
    onToggleSelect: (String) -> Unit = {},
    reorderable: Boolean = false,
    onReorder: ((List<String>) -> Unit)? = null,
    dragOutEnabled: Boolean = false,
    onAppDragOut: ((AppEntry, Offset) -> Unit)? = null
) {
    val boundsMap = remember { mutableStateMapOf<String, Rect>() }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var overKey by remember { mutableStateOf<String?>(null) }
    val currentEntries by rememberUpdatedState(entries)
    val haptic = LocalHapticFeedback.current
    // ドロワーからホームへドラッグ中のゴースト
    var dragOutApp by remember { mutableStateOf<AppEntry?>(null) }
    var dragOutPos by remember { mutableStateOf(Offset.Zero) }
    var gridOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(modifier.onGloballyPositioned { gridOrigin = it.boundsInRoot().topLeft }) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(start = 8.dp, top = 8.dp, end = 8.dp, bottom = bottomPadding.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(entries, key = { item -> gridItemKey(item) }) { item ->
            val key = gridItemKey(item)
            val cell: @Composable () -> Unit = {
                when (item) {
                    is GridItem.AppItem -> {
                        val appKey = item.app.component.flattenToString()
                        AppCell(
                            item.app,
                            onLongPress = onAppLongPress,
                            onLaunch = onAppClick,
                            showLabel = labelsVisible,
                            scale = scale,
                            selectable = selectable,
                            selected = selectedKeys.contains(appKey),
                            onToggleSelect = { onToggleSelect(appKey) },
                            longPressToggles = !reorderable,
                            // ドラッグアウト時はタップ/長押し/ドラッグを下の pointerInput でまとめて扱う
                            interactive = !(dragOutEnabled && !reorderable && !selectable)
                        )
                    }
                    is GridItem.FolderItem -> {
                        FolderCell(
                            folder = item.folder,
                            appsByKey = appsByKey,
                            onOpen = { onFolderClick(item.scope, item.folder) },
                            showLabel = labelsVisible,
                            scale = scale
                        )
                    }
                }
            }
            if (reorderable && onReorder != null) {
                Box(
                    Modifier.fillMaxWidth()
                        .animateItem(
                            placementSpec = spring(stiffness = 900f, dampingRatio = 0.8f)
                        )
                        .onGloballyPositioned { boundsMap[key] = it.boundsInRoot() }
                        .graphicsLayer {
                            val d = dragKey == key || overKey == key && dragKey != null
                            scaleX = if (d) 1.07f else 1f
                            scaleY = if (d) 1.07f else 1f
                        }
                        .background(
                            when {
                                dragKey == key -> Color.White.copy(alpha = 0.30f)
                                overKey == key && dragKey != null -> Color(0xFF7FE3EE).copy(alpha = 0.35f)
                                else -> Color.Transparent
                            },
                            RoundedCornerShape(12.dp)
                        )
                        .pointerInput(key, reorderable) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val lp = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                dragKey = key
                                overKey = null
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!c.pressed) break
                                    c.consume()
                                    val origin = boundsMap[key]?.topLeft ?: continue
                                    val g = origin + c.position
                                    val hit = boundsMap.entries.firstOrNull { (k, r) -> k != key && r.contains(g) }?.key
                                    if (hit != null) overKey = hit
                                }
                                val target = overKey
                                dragKey = null
                                overKey = null
                                if (target != null && target != key) {
                                    val list = currentEntries.map { gridItemKey(it) }.toMutableList()
                                    val from = list.indexOf(key)
                                    val to = list.indexOf(target)
                                    if (from >= 0 && to >= 0 && from != to) {
                                        list.removeAt(from)
                                        list.add(to, key)
                                        onReorder(list)
                                    }
                                }
                            }
                        }
                ) { cell() }
            } else {
                val dragAppItem = (item as? GridItem.AppItem)?.app
                if (dragOutEnabled && dragAppItem != null && !selectable) {
                    Box(
                        Modifier.fillMaxWidth()
                            .animateItem(placementSpec = spring(stiffness = 900f, dampingRatio = 0.8f))
                            .onGloballyPositioned { boundsMap[key] = it.boundsInRoot() }
                            .pointerInput(key, dragOutEnabled) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val startOrigin = boundsMap[key]?.topLeft ?: Offset.Zero
                                    // 0=長押し成立（タイムアウトで抜けたらこれ） / 1=タップ / -1=スクロール等
                                    var outcome = 0
                                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val c = ev.changes.firstOrNull { it.id == down.id }
                                            if (c == null) { outcome = -1; return@withTimeoutOrNull }
                                            if (!c.pressed) { outcome = 1; return@withTimeoutOrNull }
                                            if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                                outcome = -1
                                                return@withTimeoutOrNull
                                            }
                                        }
                                        @Suppress("UNREACHABLE_CODE")
                                        Unit
                                    }
                                    when (outcome) {
                                        1 -> onAppClick(dragAppItem)
                                        0 -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragOutApp = dragAppItem
                                            dragOutPos = startOrigin + down.position
                                            var moved = false
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                c.consume()
                                                dragOutPos = startOrigin + c.position
                                                if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                                if (!c.pressed) break
                                            }
                                            dragOutApp = null
                                            if (moved) onAppDragOut?.invoke(dragAppItem, dragOutPos) else onAppLongPress(dragAppItem)
                                        }
                                        else -> {}
                                    }
                                }
                            }
                    ) { cell() }
                } else {
                    Box(Modifier.fillMaxWidth().animateItem(placementSpec = spring(stiffness = 900f, dampingRatio = 0.8f))) { cell() }
                }
            }
        }
    }
    // 指に追従するゴーストアイコン
    dragOutApp?.let { app ->
        val bmp = remember(app.component) { AppRepository.iconBitmap(app, 128) }
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (dragOutPos.x - gridOrigin.x - 32.dp.toPx()).toInt(),
                        (dragOutPos.y - gridOrigin.y - 32.dp.toPx()).toInt()
                    )
                }
                .size(64.dp)
                .graphicsLayer { alpha = 0.9f; scaleX = 1.1f; scaleY = 1.1f },
            contentAlignment = Alignment.Center
        ) {
            Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(52.dp))
        }
    }
    }
}

