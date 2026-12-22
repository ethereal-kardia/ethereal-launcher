package jp.kirin.ethereal

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeoutOrNull


/** ドロワーのセル状態に応じたスケール値（押下=凹み / 長押し成立=浮き上がり / ドラッグ中=元セル控えめ） */
internal fun drawerCellScale(pressed: Boolean, longPressed: Boolean, draggingOut: Boolean): Float = when {
    draggingOut -> 0.92f
    longPressed -> 1.14f
    pressed -> 0.88f
    else -> 1f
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
    onAppDragOut: ((AppEntry, Offset) -> Unit)? = null,
    onFolderDragOut: ((AppFolder, Offset) -> Unit)? = null,
    onDragOutState: ((DrawerDragGhost?) -> Unit)? = null
) {
    val boundsMap = remember { mutableStateMapOf<String, Rect>() }
    val coordsMap = remember { mutableStateMapOf<String, LayoutCoordinates>() }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var overKey by remember { mutableStateOf<String?>(null) }
    val currentEntries by rememberUpdatedState(entries)
    val haptic = LocalHapticFeedback.current
    // ドロワーからホームへドラッグ中のゴースト・押下/長押し視覚フィードバック状態
    var pressedKey by remember { mutableStateOf<String?>(null) }
    var longPressedKey by remember { mutableStateOf<String?>(null) }
    var draggingOutKey by remember { mutableStateOf<String?>(null) }
    var dragOutApp by remember { mutableStateOf<AppEntry?>(null) }
    var dragOutFolder by remember { mutableStateOf<AppFolder?>(null) }
    var dragOutPos by remember { mutableStateOf(Offset.Zero) }
    var dragOutExternal by remember { mutableStateOf(false) }
    var gridOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(modifier.onGloballyPositioned { gridOrigin = it.boundsInRoot().topLeft }) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns.coerceAtLeast(1)),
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
                            scale = scale,
                            interactive = !(dragOutEnabled && onFolderDragOut != null && !reorderable && !selectable)
                        )
                    }
                    is GridItem.ShortcutItem -> {}
                }
            }
            val onReorderLatest by rememberUpdatedState(onReorder)
            val onAppClickLatest by rememberUpdatedState(onAppClick)
            val onAppLongPressLatest by rememberUpdatedState(onAppLongPress)
            val onAppDragOutLatest by rememberUpdatedState(onAppDragOut)
            val onFolderClickLatest by rememberUpdatedState(onFolderClick)
            val onFolderDragOutLatest by rememberUpdatedState(onFolderDragOut)
            val onDragOutStateLatest by rememberUpdatedState(onDragOutState)
            if (reorderable && onReorder != null) {
                androidx.compose.runtime.DisposableEffect(key) {
                    onDispose { boundsMap.remove(key); coordsMap.remove(key) }
                }
                Box(
                    Modifier.fillMaxWidth()
                        .animateItem(
                            placementSpec = spring(stiffness = 900f, dampingRatio = 0.8f)
                        )
                        .graphicsLayer {
                            val d = dragKey == key || overKey == key && dragKey != null
                            scaleX = if (d) 1.07f else 1f
                            scaleY = if (d) 1.07f else 1f
                        }
                        .onGloballyPositioned { boundsMap[key] = it.boundsInRoot(); coordsMap[key] = it }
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
                                var target: String? = null
                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!c.pressed) break
                                        c.consume()
                                        val g = coordsMap[key]?.takeIf { it.isAttached }?.localToRoot(c.position)
                                            ?: ((boundsMap[key]?.topLeft ?: continue) + c.position)
                                        val hit = boundsMap.entries.firstOrNull { (k, r) -> k != key && r.contains(g) }?.key
                                        overKey = hit
                                    }
                                    target = overKey
                                } finally {
                                    if (dragKey == key) dragKey = null
                                    overKey = null
                                }
                                if (target != null && target != key) {
                                    val list = currentEntries.map { gridItemKey(it) }.toMutableList()
                                    val from = list.indexOf(key)
                                    val to = list.indexOf(target)
                                    if (from >= 0 && to >= 0 && from != to) {
                                        list.removeAt(from)
                                        list.add(to, key)
                                        onReorderLatest?.invoke(list)
                                    }
                                }
                            }
                        }
                ) { cell() }
            } else {
                val dragAppItem = (item as? GridItem.AppItem)?.app
                val dragFolderItem = (item as? GridItem.FolderItem)?.folder
                val dragFolderScope = (item as? GridItem.FolderItem)?.scope ?: "drawer"
                val dragAppLatest by rememberUpdatedState(dragAppItem)
                val dragFolderLatest by rememberUpdatedState(dragFolderItem)
                if (dragOutEnabled && dragAppItem != null && !selectable) {
                    val isPressed = pressedKey == key
                    val isLongPressed = longPressedKey == key
                    val isDraggingOut = draggingOutKey == key
                    val cellScale by animateFloatAsState(
                        targetValue = drawerCellScale(isPressed, isLongPressed, isDraggingOut),
                        animationSpec = spring(
                            stiffness = if (isLongPressed) 700f else 1200f,
                            dampingRatio = if (isLongPressed) 0.55f else 0.78f
                        ),
                        label = "drawerAppScale"
                    )
                    val cellAlpha by animateFloatAsState(
                        targetValue = if (isDraggingOut) 0.30f else 1f,
                        label = "drawerAppAlpha"
                    )
                    val cellShape = RoundedCornerShape(16.dp)
                    androidx.compose.runtime.DisposableEffect(key) {
                        onDispose { boundsMap.remove(key); coordsMap.remove(key) }
                    }
                    Box(
                        Modifier.fillMaxWidth()
                            .animateItem(placementSpec = spring(stiffness = 900f, dampingRatio = 0.8f))
                            .graphicsLayer {
                                scaleX = cellScale
                                scaleY = cellScale
                                alpha = cellAlpha
                            }
                            .onGloballyPositioned { boundsMap[key] = it.boundsInRoot(); coordsMap[key] = it }
                            .then(
                                when {
                                    isLongPressed && !isDraggingOut -> Modifier
                                        .background(Color(0xFF3FB8C9).copy(alpha = 0.18f), cellShape)
                                        .border(1.5.dp, Color(0xFF3FB8C9).copy(alpha = 0.85f), cellShape)
                                    isPressed && !isDraggingOut -> Modifier
                                        .background(Color.White.copy(alpha = 0.10f), cellShape)
                                    else -> Modifier
                                }
                            )
                            .pointerInput(key, dragOutEnabled) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val startOrigin = boundsMap[key]?.topLeft ?: Offset.Zero
                                    pressedKey = key
                                    // 0=長押し成立（タイムアウトで抜けたらこれ） / 1=タップ / -1=スクロール等
                                    var outcome = 0
                                    try {
                                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val c = ev.changes.firstOrNull { it.id == down.id }
                                                if (c == null || c.isConsumed) { outcome = -1; return@withTimeoutOrNull }
                                                if (!c.pressed) { outcome = 1; return@withTimeoutOrNull }
                                                if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                                    outcome = -1
                                                    return@withTimeoutOrNull
                                                }
                                            }
                                            @Suppress("UNREACHABLE_CODE")
                                            Unit
                                        }
                                        val curApp = dragAppLatest ?: dragAppItem
                                        when (outcome) {
                                            1 -> onAppClickLatest(curApp)
                                            0 -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                longPressedKey = key
                                                dragOutPos = coordsMap[key]?.takeIf { it.isAttached }?.localToRoot(down.position) ?: (startOrigin + down.position)
                                                var moved = false
                                                var completed = false
                                                try {
                                                    while (true) {
                                                        val ev = awaitPointerEvent()
                                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                        c.consume()
                                                        dragOutPos = coordsMap[key]?.takeIf { it.isAttached }?.localToRoot(c.position) ?: (startOrigin + c.position)
                                                        if (!moved && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                                            moved = true
                                                            draggingOutKey = key
                                                            dragOutApp = curApp
                                                        }
                                                        if (moved && onDragOutStateLatest != null) {
                                                            dragOutExternal = true
                                                            onDragOutStateLatest?.invoke(DrawerDragGhost(app = curApp, pos = dragOutPos))
                                                        }
                                                        if (!c.pressed) {
                                                            completed = true
                                                            break
                                                        }
                                                    }
                                                } finally {
                                                    if (dragOutApp == curApp) dragOutApp = null
                                                    if (dragOutExternal) {
                                                        dragOutExternal = false
                                                        onDragOutStateLatest?.invoke(null)
                                                    }
                                                }
                                                if (completed) {
                                                    if (moved) onAppDragOutLatest?.invoke(curApp, dragOutPos) else onAppLongPressLatest(curApp)
                                                }
                                            }
                                            else -> {}
                                        }
                                    } finally {
                                        if (pressedKey == key) pressedKey = null
                                        if (longPressedKey == key) longPressedKey = null
                                        if (draggingOutKey == key) draggingOutKey = null
                                    }
                                }
                            }
                    ) { cell() }
                } else if (dragOutEnabled && dragFolderItem != null && onFolderDragOut != null && !selectable) {
                    val isPressed = pressedKey == key
                    val isLongPressed = longPressedKey == key
                    val isDraggingOut = draggingOutKey == key
                    val cellScale by animateFloatAsState(
                        targetValue = drawerCellScale(isPressed, isLongPressed, isDraggingOut),
                        animationSpec = spring(
                            stiffness = if (isLongPressed) 700f else 1200f,
                            dampingRatio = if (isLongPressed) 0.55f else 0.78f
                        ),
                        label = "drawerFolderScale"
                    )
                    val cellAlpha by animateFloatAsState(
                        targetValue = if (isDraggingOut) 0.30f else 1f,
                        label = "drawerFolderAlpha"
                    )
                    val cellShape = RoundedCornerShape(16.dp)
                    androidx.compose.runtime.DisposableEffect(key) {
                        onDispose { boundsMap.remove(key); coordsMap.remove(key) }
                    }
                    Box(
                        Modifier.fillMaxWidth()
                            .animateItem(placementSpec = spring(stiffness = 900f, dampingRatio = 0.8f))
                            .graphicsLayer {
                                scaleX = cellScale
                                scaleY = cellScale
                                alpha = cellAlpha
                            }
                            .onGloballyPositioned { boundsMap[key] = it.boundsInRoot(); coordsMap[key] = it }
                            .then(
                                when {
                                    isLongPressed && !isDraggingOut -> Modifier
                                        .background(Color(0xFF3FB8C9).copy(alpha = 0.18f), cellShape)
                                        .border(1.5.dp, Color(0xFF3FB8C9).copy(alpha = 0.85f), cellShape)
                                    isPressed && !isDraggingOut -> Modifier
                                        .background(Color.White.copy(alpha = 0.10f), cellShape)
                                    else -> Modifier
                                }
                            )
                            .pointerInput(key, dragOutEnabled) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val startOrigin = boundsMap[key]?.topLeft ?: Offset.Zero
                                    pressedKey = key
                                    // 0=長押し成立（タイムアウトで抜けたらこれ） / 1=タップ / -1=スクロール等
                                    var outcome = 0
                                    try {
                                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val c = ev.changes.firstOrNull { it.id == down.id }
                                                if (c == null || c.isConsumed) { outcome = -1; return@withTimeoutOrNull }
                                                if (!c.pressed) { outcome = 1; return@withTimeoutOrNull }
                                                if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                                    outcome = -1
                                                    return@withTimeoutOrNull
                                                }
                                            }
                                            @Suppress("UNREACHABLE_CODE")
                                            Unit
                                        }
                                        val curFolder = dragFolderLatest ?: dragFolderItem
                                        when (outcome) {
                                            1 -> onFolderClickLatest(dragFolderScope, curFolder)
                                            0 -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                longPressedKey = key
                                                dragOutPos = coordsMap[key]?.takeIf { it.isAttached }?.localToRoot(down.position) ?: (startOrigin + down.position)
                                                var moved = false
                                                var completed = false
                                                try {
                                                    while (true) {
                                                        val ev = awaitPointerEvent()
                                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                        c.consume()
                                                        dragOutPos = coordsMap[key]?.takeIf { it.isAttached }?.localToRoot(c.position) ?: (startOrigin + c.position)
                                                        if (!moved && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                                            moved = true
                                                            draggingOutKey = key
                                                            dragOutFolder = curFolder
                                                        }
                                                        if (moved && onDragOutStateLatest != null) {
                                                            dragOutExternal = true
                                                            onDragOutStateLatest?.invoke(DrawerDragGhost(folder = curFolder, pos = dragOutPos))
                                                        }
                                                        if (!c.pressed) {
                                                            completed = true
                                                            break
                                                        }
                                                    }
                                                } finally {
                                                    if (dragOutFolder == curFolder) dragOutFolder = null
                                                    if (dragOutExternal) {
                                                        dragOutExternal = false
                                                        onDragOutStateLatest?.invoke(null)
                                                    }
                                                }
                                                if (completed) {
                                                    if (moved) onFolderDragOutLatest?.invoke(curFolder, dragOutPos) else onFolderClickLatest(dragFolderScope, curFolder)
                                                }
                                            }
                                            else -> {}
                                        }
                                    } finally {
                                        if (pressedKey == key) pressedKey = null
                                        if (longPressedKey == key) longPressedKey = null
                                        if (draggingOutKey == key) draggingOutKey = null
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
    // 指に追従するゴーストアイコン（外部オーバーレイ描画中は重複させない）
    if (!dragOutExternal) dragOutApp?.let { app ->
        val bmp = remember(app.component) { runCatching { AppRepository.iconBitmap(app, 128) }.getOrNull() } ?: return@let
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (dragOutPos.x - gridOrigin.x - 32.dp.toPx()).toInt(),
                        (dragOutPos.y - gridOrigin.y - 44.dp.toPx()).toInt()
                    )
                }
                .size(64.dp)
                .graphicsLayer { alpha = 0.92f; scaleX = 1.18f; scaleY = 1.18f },
            contentAlignment = Alignment.Center
        ) {
            Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(52.dp))
        }
    }
    // 指に追従するゴーストフォルダ（外部オーバーレイ描画中は重複させない）
    if (!dragOutExternal) dragOutFolder?.let { folder ->
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (dragOutPos.x - gridOrigin.x - 32.dp.toPx()).toInt(),
                        (dragOutPos.y - gridOrigin.y - 44.dp.toPx()).toInt()
                    )
                }
                .size(64.dp)
                .graphicsLayer(alpha = 0.92f, scaleX = 1.18f, scaleY = 1.18f),
            contentAlignment = Alignment.Center
        ) {
            FolderCell(folder, appsByKey, onOpen = {}, showLabel = false, scale = scale, interactive = false)
        }
    }
    }
}

