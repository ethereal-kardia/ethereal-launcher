package jp.kirin.ethereal

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.withTimeoutOrNull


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
                androidx.compose.runtime.DisposableEffect(key) {
                    onDispose { boundsMap.remove(key) }
                }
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
                                var target: String? = null
                                try {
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
                                        onReorder(list)
                                    }
                                }
                            }
                        }
                ) { cell() }
            } else {
                val dragAppItem = (item as? GridItem.AppItem)?.app
                if (dragOutEnabled && dragAppItem != null && !selectable) {
                    androidx.compose.runtime.DisposableEffect(key) {
                        onDispose { boundsMap.remove(key) }
                    }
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
                                            var completed = false
                                            try {
                                                while (true) {
                                                    val ev = awaitPointerEvent()
                                                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                    c.consume()
                                                    dragOutPos = startOrigin + c.position
                                                    if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                                    if (!c.pressed) break
                                                }
                                                completed = true
                                            } finally {
                                                if (dragOutApp == dragAppItem) dragOutApp = null
                                            }
                                            if (completed) {
                                                if (moved) onAppDragOut?.invoke(dragAppItem, dragOutPos) else onAppLongPress(dragAppItem)
                                            }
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

