package jp.kirin.ethereal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ドックが横置き（下/上）か縦置き（左/右）か */
fun dockIsHorizontal(position: Int): Boolean =
    position == SettingsStore.DOCK_BOTTOM || position == SettingsStore.DOCK_TOP

/** 1段あたりの太さ(横ドック=高さ / 縦ドック=幅) dp */
fun dockRowCellDp(horizontal: Boolean, iconDp: Int, labelsVisible: Boolean): Int =
    if (horizontal) iconDp + if (labelsVisible) 28 else 14
    else iconDp + 16

/** 段数から決まる自動の太さ dp */
fun dockAutoThicknessDp(horizontal: Boolean, rows: Int, iconDp: Int, labelsVisible: Boolean): Int {
    val r = rows.coerceIn(SettingsStore.MIN_DOCK_ROWS, SettingsStore.MAX_DOCK_ROWS)
    return r * dockRowCellDp(horizontal, iconDp, labelsVisible) + 16
}

/** ルート座標のドラッグ移動量からドックの新しい太さ(dp)を計算する（下/右ドックでも振動しない） */
internal fun computeDockResizeThickness(
    position: Int,
    startThicknessDp: Int,
    deltaRootX: Float,
    deltaRootY: Float,
    density: Float
): Int {
    val dPx = when (position) {
        SettingsStore.DOCK_BOTTOM -> -deltaRootY
        SettingsStore.DOCK_TOP -> deltaRootY
        SettingsStore.DOCK_LEFT -> deltaRootX
        else -> -deltaRootX
    }
    return (startThicknessDp + dPx / density.coerceAtLeast(0.5f)).toInt()
        .coerceIn(SettingsStore.MIN_DOCK_THICKNESS, SettingsStore.MAX_DOCK_THICKNESS)
}

/**
 * ホームのドック。指定した辺にアプリを並べる。
 * 長押し→そのままドラッグで太さ（縦幅）を変更できる（離すと保存）。
 */
@Composable
fun HomeDock(
    keys: List<String>,
    appsByKey: Map<String, AppEntry>,
    position: Int,
    rows: Int,
    thicknessCustom: Int,
    labelsVisible: Boolean,
    scale: Int,
    scrollOffsetProvider: () -> Int,
    onThicknessPreview: (Int) -> Unit,
    onThicknessCommit: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDrawer: () -> Unit = {},
    onDrawerPull: (Float) -> Unit = {},
    onReorder: (List<String>) -> Unit = {},
    onDragOut: (String, Offset) -> Unit = { _, _ -> },
    // アイコンを長押しして動かさず離したときのメニュー表示
    onLongPressApp: (AppEntry) -> Unit = {},
    onBoundsChange: (Rect?) -> Unit = {},
    highlight: Boolean = false
) {
    val s = scale.coerceIn(SettingsStore.MIN_ICON_SCALE, SettingsStore.MAX_ICON_SCALE)
    val iconDp = listOf(22, 28, 36, 44, 52, 62, 72)[s - SettingsStore.MIN_ICON_SCALE]
    val horizontal = dockIsHorizontal(position)
    val autoThickness = dockAutoThicknessDp(horizontal, rows, iconDp, labelsVisible)
    val effectiveThickness = if (thicknessCustom > 0) thicknessCustom else autoThickness
    val density = LocalDensity.current.density
    val screenPxLatest by rememberUpdatedState(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * density)
    val haptic = LocalHapticFeedback.current
    var resizing by remember { mutableStateOf(false) }
    val curThickness by rememberUpdatedState(effectiveThickness)
    val previewCb by rememberUpdatedState(onThicknessPreview)
    val commitCb by rememberUpdatedState(onThicknessCommit)
    // pointerInput コルーチンに古いラムダを掴ませない（設定OFFの反映に必要）
    val openDrawerCb = rememberUpdatedState(onOpenDrawer)
    val drawerPullCb = rememberUpdatedState(onDrawerPull)

    val validKeys = remember(keys, appsByKey) { keys.filter { it in appsByKey } }
    val apps = remember(validKeys, appsByKey) { validKeys.mapNotNull { appsByKey[it] } }
    // pointerInput(position) 内から常に最新値を参照するため rememberUpdatedState に束ねる
    val appsByKeyLatest by rememberUpdatedState(appsByKey)
    val validKeysLatest by rememberUpdatedState(validKeys)
    val launchCb by rememberUpdatedState(onLaunch)
    val reorderCb by rememberUpdatedState(onReorder)
    val dragOutCb by rememberUpdatedState(onDragOut)
    val longPressAppCb by rememberUpdatedState(onLongPressApp)
    // ドックの並び替え: 長押し→指に追従してドラッグ、離した時に保存（Nova風）
    var localKeys by remember { mutableStateOf(validKeys) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var pressedKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    androidx.compose.runtime.LaunchedEffect(validKeys) {
        if (dragKey == null) localKeys = validKeys
        itemBounds.keys.retainAll(validKeys.toSet())
    }
    var dockRoot by remember { mutableStateOf(Offset.Zero) }
    var dockSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val cellPx = (iconDp + 16) * density.toFloat()
    val outMargin = 10f * density.toFloat()

    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .graphicsLayer { translationY = -scrollOffsetProvider().toFloat() }
            .then(
                if (horizontal) Modifier.fillMaxWidth().height(effectiveThickness.dp)
                else Modifier.fillMaxHeight().width(effectiveThickness.dp)
            )
            .background(Color.White.copy(alpha = if (resizing) 0.26f else if (highlight) 0.30f else 0.16f), shape)
            .then(if (resizing || highlight) Modifier.border(2.dp, Color(0xFF7FE3EE), shape) else Modifier)
            .onGloballyPositioned {
                dockRoot = it.localToRoot(Offset.Zero); dockSize = it.size
                // ホームのアイコンをドックへドラッグできるように、ドックの画面上の矩形を親へ通知
                onBoundsChange(it.boundsInRoot())
            }
            // 長押し→ドラッグ: アイコン上なら並び替え、余白なら太さ変更。通常タップ/スクロールは子へ通す
            .pointerInput(position) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startT = curThickness
                    val downRoot = dockRoot + down.position
                    val edgePx = 16f * density
                    val onResizeEdge = when (position) {
                        SettingsStore.DOCK_BOTTOM -> down.position.y <= edgePx
                        SettingsStore.DOCK_TOP -> down.position.y >= dockSize.height - edgePx
                        SettingsStore.DOCK_LEFT -> down.position.x >= dockSize.width - edgePx
                        else -> down.position.x <= edgePx
                    }
                    val hitHalf = cellPx * 0.55f
                    val hitKey = if (onResizeEdge) null else itemBounds.entries.firstOrNull { (_, b) ->
                        val c = b.center
                        kotlin.math.abs(downRoot.x - c.x) <= hitHalf && kotlin.math.abs(downRoot.y - c.y) <= hitHalf
                    }?.key
                    pressedKey = hitKey
                    try {
                    val lp = if (onResizeEdge) null else awaitLongPressOrCancellation(down.id)
                    if (lp != null && hitKey != null) {
                        // ドックアイコンの並び替え（指に自由に追従し、隣へ近づいたら入れ替え）
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        var curKeys = localKeys
                        dragKey = hitKey
                        dragOffset = Offset.Zero
                        var draggedOut = false
                        var lastFinger = Offset.Zero
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            c.consume()
                            val finger = dockRoot + c.position
                            lastFinger = finger
                            // ドックの外へ引っ張り出したら離した時にドックから外す（Nova風）
                            val inside = finger.x >= dockRoot.x - outMargin && finger.x <= dockRoot.x + dockSize.width + outMargin &&
                                finger.y >= dockRoot.y - outMargin && finger.y <= dockRoot.y + dockSize.height + outMargin
                            draggedOut = !inside
                            val from = curKeys.indexOf(hitKey)
                            if (from >= 0) {
                                val own = itemBounds[hitKey]?.center
                                if (own != null) {
                                    // 1段・多段どちらのドックでも上下左右の最近傍アイテムへ自然に入れ替え
                                    val ownD = (own - finger).getDistance()
                                    var bestIdx = -1
                                    var bestGain = cellPx * 0.35f
                                    for (idx in curKeys.indices) {
                                        if (idx == from) continue
                                        val nb = itemBounds[curKeys[idx]]?.center ?: continue
                                        val gain = ownD - (nb - finger).getDistance()
                                        if (gain > bestGain) {
                                            bestGain = gain
                                            bestIdx = idx
                                        }
                                    }
                                    if (bestIdx >= 0) {
                                        curKeys = curKeys.toMutableList().also {
                                            it.remove(hitKey); it.add(bestIdx, hitKey)
                                        }
                                        localKeys = curKeys
                                    }
                                }
                            }
                            val base = itemBounds[hitKey]?.center
                            if (base != null) dragOffset = finger - base
                            if (!c.pressed) break
                        }
                        dragKey = null
                        dragOffset = Offset.Zero
                        if (draggedOut) {
                            localKeys = validKeysLatest
                            dragOutCb(hitKey, lastFinger)
                        } else if (curKeys != validKeysLatest) {
                            reorderCb(curKeys)
                        } else if (lastFinger == Offset.Zero || (lastFinger - downRoot).getDistance() < 24f * density) {
                            // 動かさず離した＝長押しメニュー（アプリ情報・非表示・ドックから外す）
                            appsByKeyLatest[hitKey]?.let(longPressAppCb)
                        }
                    } else if (lp != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        resizing = true
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            c.consume()
                            val finger = dockRoot + c.position
                            val next = computeDockResizeThickness(
                                position = position,
                                startThicknessDp = startT,
                                deltaRootX = finger.x - downRoot.x,
                                deltaRootY = finger.y - downRoot.y,
                                density = density
                            )
                            previewCb(next)
                            if (!c.pressed) break
                        }
                        resizing = false
                        commitCb()
                    } else if (onResizeEdge) {
                        var active = false
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!active) {
                                if (kotlin.math.abs(c.position.x - down.position.x) +
                                    kotlin.math.abs(c.position.y - down.position.y) < viewConfiguration.touchSlop
                                ) {
                                    if (!c.pressed) break
                                    continue
                                }
                                active = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                resizing = true
                            }
                            c.consume()
                            val finger = dockRoot + c.position
                            previewCb(
                                computeDockResizeThickness(
                                    position = position,
                                    startThicknessDp = startT,
                                    deltaRootX = finger.x - downRoot.x,
                                    deltaRootY = finger.y - downRoot.y,
                                    density = density
                                )
                            )
                            if (!c.pressed) break
                        }
                        if (active) {
                            resizing = false
                            commitCb()
                        }
                    } else {
                        // awaitLongPressOrCancellation が UP で抜けた場合は既に指が離れているので、
                        // awaitPointerEvent に入らず即タップ起動（または高速上フリック）を判定する
                        val lastCh = currentEvent.changes.firstOrNull { it.id == down.id }
                        val stillPressed = lastCh?.pressed == true
                        val initDx = (lastCh?.position?.x ?: down.position.x) - down.position.x
                        val initDy = (lastCh?.position?.y ?: down.position.y) - down.position.y
                        var totalY = initDy
                        var totalMove = kotlin.math.abs(initDx) + kotlin.math.abs(initDy)
                        var pullLast = 0f
                        val screenH = screenPxLatest
                        if (stillPressed) {
                            // ドック起点でも上スワイプでドロワーを開く（Nova風・指に追従）
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                totalY += c.positionChange().y
                                totalMove += kotlin.math.abs(c.positionChange().x) + kotlin.math.abs(c.positionChange().y)
                                if (!c.pressed) break
                                if (totalY < -8f * density) {
                                    val pr = (-totalY / (screenH * 0.30f)).coerceIn(0f, 1f)
                                    if (kotlin.math.abs(pr - pullLast) > 0.02f) {
                                        pullLast = pr
                                        drawerPullCb.value(pr)
                                    }
                                }
                            }
                        }
                        if (totalY < -60f * density) {
                            openDrawerCb.value()
                        } else if (pullLast > 0f) {
                            drawerPullCb.value(0f)
                        } else if (hitKey != null && totalMove < 16f * density) {
                            // 子の combinedClickable を使わないので、タップ起動はここで拾う
                            appsByKeyLatest[hitKey]?.let(launchCb)
                        }
                    }
                    } finally {
                        pressedKey = null
                        dragKey = null
                        dragOffset = Offset.Zero
                        resizing = false
                    }
                }
            }
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (apps.isEmpty()) {
            Text(
                "ドック\n長押しで太さ変更",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        } else {
            if (horizontal) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val cellDp = iconDp + 16
                    val capacity = ((maxWidth.value - 8f) / cellDp).toInt().coerceAtLeast(1)
                    // 段数に合わせて横方向の列数を決める（例: 6個・2段→3列×2段で中央寄せ）
                    val perRow = minOf(capacity, ((apps.size + rows - 1) / rows.coerceAtLeast(1)).coerceAtLeast(1))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(perRow),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(2.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(0.dp),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly
                    ) {
                        items(localKeys, key = { it }) { k ->
                            val app = appsByKey[k]
                            if (app != null) {
                                val dragging = dragKey == k
                                Box(
                                    Modifier
                                        .zIndex(if (dragging) 2f else 0f)
                                        .onGloballyPositioned { itemBounds[k] = it.boundsInRoot() }
                                ) {
                                    Box(
                                        Modifier.graphicsLayer {
                                            if (dragging) {
                                                translationX = dragOffset.x
                                                translationY = dragOffset.y
                                                scaleX = 1.1f
                                                scaleY = 1.1f
                                            } else if (pressedKey == k) {
                                                scaleX = 0.88f
                                                scaleY = 0.88f
                                            }
                                        }
                                    ) {
                                        AppCell(
                                            app,
                                            onLongPress = {},
                                            onLaunch = onLaunch,
                                            showLabel = labelsVisible,
                                            scale = s,
                                            maxIconDp = iconDp,
                                            interactive = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(rows.coerceIn(SettingsStore.MIN_DOCK_ROWS, SettingsStore.MAX_DOCK_ROWS)),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(0.dp)
                ) {
                    items(localKeys, key = { it }) { k ->
                        val app = appsByKey[k]
                        if (app != null) {
                            val dragging = dragKey == k
                            Box(
                                Modifier
                                    .zIndex(if (dragging) 2f else 0f)
                                    .onGloballyPositioned { itemBounds[k] = it.boundsInRoot() }
                            ) {
                                Box(
                                    Modifier.graphicsLayer {
                                        if (dragging) {
                                            translationX = dragOffset.x
                                            translationY = dragOffset.y
                                            scaleX = 1.1f
                                            scaleY = 1.1f
                                        } else if (pressedKey == k) {
                                            scaleX = 0.88f
                                            scaleY = 0.88f
                                        }
                                    }
                                ) {
                                    AppCell(
                                        app,
                                        onLongPress = {},
                                        onLaunch = onLaunch,
                                        showLabel = labelsVisible,
                                        scale = s,
                                        maxIconDp = iconDp,
                                        interactive = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(
            Modifier
                .align(
                    when (position) {
                        SettingsStore.DOCK_BOTTOM -> Alignment.TopCenter
                        SettingsStore.DOCK_TOP -> Alignment.BottomCenter
                        SettingsStore.DOCK_LEFT -> Alignment.CenterEnd
                        else -> Alignment.CenterStart
                    }
                )
                .then(
                    if (horizontal) Modifier.width(44.dp).height(14.dp)
                    else Modifier.width(14.dp).height(44.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .then(
                        if (horizontal) Modifier.width(32.dp).height(3.dp)
                        else Modifier.width(3.dp).height(32.dp)
                    )
                    .background(Color.White.copy(alpha = 0.55f), RoundedCornerShape(2.dp))
            )
        }
    }
}
