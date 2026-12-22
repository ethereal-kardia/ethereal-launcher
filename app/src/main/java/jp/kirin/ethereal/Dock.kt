package jp.kirin.ethereal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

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

/** 画面ルート座標からドック内の対象スロット番号（0..rows*slotsPerRow-1）を算出する */
internal fun dockSlotAtPoint(
    pos: Offset,
    bounds: Rect,
    horizontal: Boolean,
    rows: Int,
    slotsPerRow: Int
): Int {
    val safeRows = rows.coerceIn(SettingsStore.MIN_DOCK_ROWS, SettingsStore.MAX_DOCK_ROWS)
    val safePerRow = slotsPerRow.coerceIn(SettingsStore.MIN_DOCK_SLOTS, SettingsStore.MAX_DOCK_SLOTS)
    val cols = if (horizontal) safePerRow else safeRows
    val gridRows = if (horizontal) safeRows else safePerRow
    val w = bounds.width.coerceAtLeast(1f)
    val h = bounds.height.coerceAtLeast(1f)
    val relX = ((pos.x - bounds.left) / w).coerceIn(0f, 0.9999f)
    val relY = ((pos.y - bounds.top) / h).coerceIn(0f, 0.9999f)
    val c = (relX * cols).toInt().coerceIn(0, cols - 1)
    val r = (relY * gridRows).toInt().coerceIn(0, gridRows - 1)
    return r * cols + c
}

/** ドックの背景色設定（色プリセット + 濃さ）と編集中状態から描画色を算出する */
internal fun resolveDockBackgroundColor(
    bgColor: Int,
    bgAlpha: Int,
    resizing: Boolean,
    highlight: Boolean
): Color {
    val safeColor = SettingsStore.sanitizeDockBgColor(bgColor)
    if (safeColor == SettingsStore.DOCK_BG_NONE) {
        return when {
            highlight -> Color.White.copy(alpha = 0.22f)
            resizing -> Color.White.copy(alpha = 0.16f)
            else -> Color.Transparent
        }
    }
    val base = when (safeColor) {
        SettingsStore.DOCK_BG_BLACK -> Color.Black
        SettingsStore.DOCK_BG_NAVY -> Color(0xFF12171C)
        SettingsStore.DOCK_BG_TEAL -> Color(0xFF1A3A40)
        else -> Color.White
    }
    val baseAlpha = when (SettingsStore.sanitizeDockBgAlpha(bgAlpha)) {
        SettingsStore.DOCK_ALPHA_MEDIUM -> 0.40f
        SettingsStore.DOCK_ALPHA_DARK -> 0.68f
        SettingsStore.DOCK_ALPHA_SOLID -> 0.95f
        else -> 0.16f
    }
    val alpha = when {
        highlight -> maxOf(baseAlpha, 0.30f)
        resizing -> maxOf(baseAlpha, 0.26f)
        else -> baseAlpha
    }
    return base.copy(alpha = alpha)
}

/** ドックの太さ変更ハンドルの色（白の濃い背景では暗色、透明背景では控えめに） */
internal fun resolveDockHandleColor(bgColor: Int, bgAlpha: Int, resizing: Boolean): Color {
    val safeColor = SettingsStore.sanitizeDockBgColor(bgColor)
    val safeAlpha = SettingsStore.sanitizeDockBgAlpha(bgAlpha)
    return when {
        safeColor == SettingsStore.DOCK_BG_NONE && !resizing -> Color.White.copy(alpha = 0.22f)
        safeColor == SettingsStore.DOCK_BG_WHITE && safeAlpha >= SettingsStore.DOCK_ALPHA_DARK -> Color.Black.copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.55f)
    }
}

/**
 * ホームのドック。指定した辺に固定スロットでアプリを並べる（自動整列なし）。
 * 長押し→そのままドラッグで空きスロット移動・入れ替え、余白/内側エッジドラッグで太さ変更。
 */
@Composable
fun HomeDock(
    slots: List<String?>,
    appsByKey: Map<String, AppEntry>,
    position: Int,
    rows: Int,
    slotsPerRow: Int,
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
    onSlotsChange: (List<String?>) -> Unit = {},
    onDragOut: (String, Offset) -> Unit = { _, _ -> },
    // アイコンを長押しして動かさず離したときのメニュー表示
    onLongPressApp: (AppEntry) -> Unit = {},
    onBoundsChange: (Rect?) -> Unit = {},
    highlight: Boolean = false,
    bgColor: Int = SettingsStore.DOCK_BG_WHITE,
    bgAlpha: Int = SettingsStore.DOCK_ALPHA_LIGHT
) {
    val s = scale.coerceIn(SettingsStore.MIN_ICON_SCALE, SettingsStore.MAX_ICON_SCALE)
    val iconDp = listOf(22, 28, 36, 44, 52, 62, 72)[s - SettingsStore.MIN_ICON_SCALE]
    val horizontal = dockIsHorizontal(position)
    val safeRows = rows.coerceIn(SettingsStore.MIN_DOCK_ROWS, SettingsStore.MAX_DOCK_ROWS)
    val safePerRow = slotsPerRow.coerceIn(SettingsStore.MIN_DOCK_SLOTS, SettingsStore.MAX_DOCK_SLOTS)
    val cols = if (horizontal) safePerRow else safeRows
    val gridRows = if (horizontal) safeRows else safePerRow
    val totalSlots = safeRows * safePerRow

    val autoThickness = dockAutoThicknessDp(horizontal, safeRows, iconDp, labelsVisible)
    val effectiveThickness = if (thicknessCustom > 0) thicknessCustom else autoThickness
    val density = LocalDensity.current.density
    val screenPxLatest by rememberUpdatedState(LocalConfiguration.current.screenHeightDp * density)
    val haptic = LocalHapticFeedback.current
    var resizing by remember { mutableStateOf(false) }
    val curThickness by rememberUpdatedState(effectiveThickness)
    val previewCb by rememberUpdatedState(onThicknessPreview)
    val commitCb by rememberUpdatedState(onThicknessCommit)
    // pointerInput コルーチンに古いラムダを掴ませない（設定OFFの反映に必要）
    val openDrawerCb = rememberUpdatedState(onOpenDrawer)
    val drawerPullCb = rememberUpdatedState(onDrawerPull)

    val normalizedSlots = remember(slots, appsByKey, totalSlots) {
        List(totalSlots) { idx ->
            val k = slots.getOrNull(idx)
            if (k != null && k in appsByKey) k else null
        }
    }
    val hasAnyApp = remember(normalizedSlots) { normalizedSlots.any { it != null } }

    // pointerInput(position) 内から常に最新値を参照するため rememberUpdatedState に束ねる
    val appsByKeyLatest by rememberUpdatedState(appsByKey)
    val rawSlotsLatest by rememberUpdatedState(remember(slots, totalSlots) { List(totalSlots) { slots.getOrNull(it) } })
    val slotsLatest by rememberUpdatedState(normalizedSlots)
    val rowsLatest by rememberUpdatedState(safeRows)
    val perRowLatest by rememberUpdatedState(safePerRow)
    val launchCb by rememberUpdatedState(onLaunch)
    val slotsChangeCb by rememberUpdatedState(onSlotsChange)
    val dragOutCb by rememberUpdatedState(onDragOut)
    val longPressAppCb by rememberUpdatedState(onLongPressApp)

    var dragFromSlot by remember { mutableStateOf<Int?>(null) }
    var hoverSlot by remember { mutableStateOf<Int?>(null) }
    var pressedSlot by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val slotBounds = remember { mutableStateMapOf<Int, Rect>() }
    LaunchedEffect(totalSlots) {
        slotBounds.keys.retainAll((0 until totalSlots).toSet())
    }
    var dockRoot by remember { mutableStateOf(Offset.Zero) }
    var dockSize by remember { mutableStateOf(IntSize.Zero) }
    var dockRect by remember { mutableStateOf(Rect.Zero) }
    val cellPxLatest by rememberUpdatedState((iconDp + 16) * density)
    val outMargin = 10f * density

    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .graphicsLayer { translationY = -scrollOffsetProvider().toFloat() }
            .then(
                if (horizontal) Modifier.fillMaxWidth().height(effectiveThickness.dp)
                else Modifier.fillMaxHeight().width(effectiveThickness.dp)
            )
            .background(resolveDockBackgroundColor(bgColor, bgAlpha, resizing, highlight), shape)
            .then(if (resizing || highlight) Modifier.border(2.dp, Color(0xFF7FE3EE), shape) else Modifier)
            .onGloballyPositioned {
                dockRoot = it.localToRoot(Offset.Zero)
                dockSize = it.size
                dockRect = it.boundsInRoot()
                // ホーム・ドロワーのアイコンをドックへドラッグできるように、ドックの画面上の矩形を親へ通知
                onBoundsChange(dockRect)
            }
            // 長押し→ドラッグ: アイコン上なら自由スロット移動/入れ替え、余白なら太さ変更。通常タップ/スクロールは子へ通す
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
                    val curSlots = slotsLatest
                    val hitHalf = cellPxLatest * 0.55f
                    val hitSlot = if (onResizeEdge) null else slotBounds.entries.firstOrNull { (idx, b) ->
                        val k = curSlots.getOrNull(idx) ?: return@firstOrNull false
                        if (k !in appsByKeyLatest) return@firstOrNull false
                        val c = b.center
                        kotlin.math.abs(downRoot.x - c.x) <= hitHalf && kotlin.math.abs(downRoot.y - c.y) <= hitHalf
                    }?.key
                    val hitKey = hitSlot?.let { curSlots.getOrNull(it) }
                    pressedSlot = hitSlot
                    var pullActive = false
                    var drawerOpened = false
                    try {
                        val lp = if (onResizeEdge) null else awaitLongPressOrCancellation(down.id)
                        if (lp != null && hitSlot != null && hitKey != null) {
                            // ドックアイコンの自由配置（空きスロット移動・他アイコンと入れ替え・自動整列なし）
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            dragFromSlot = hitSlot
                            hoverSlot = hitSlot
                            dragOffset = Offset.Zero
                            var draggedOut = false; var released = false
                            var lastFinger = downRoot
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                c.consume()
                                val finger = dockRoot + c.position
                                lastFinger = finger
                                val inside = finger.x >= dockRoot.x - outMargin && finger.x <= dockRoot.x + dockSize.width + outMargin &&
                                    finger.y >= dockRoot.y - outMargin && finger.y <= dockRoot.y + dockSize.height + outMargin
                                draggedOut = !inside
                                hoverSlot = if (inside && dockRect.width > 0f && dockRect.height > 0f) {
                                    dockSlotAtPoint(finger, dockRect, dockIsHorizontal(position), rowsLatest, perRowLatest)
                                } else {
                                    null
                                }
                                val base = slotBounds[hitSlot]?.center
                                if (base != null) dragOffset = finger - base
                                if (!c.pressed) { released = true; break }
                            }
                            val targetSlot = hoverSlot
                            dragFromSlot = null; hoverSlot = null; dragOffset = Offset.Zero
                            if (!released) Unit
                            else if (draggedOut) {
                                dragOutCb(hitKey, lastFinger)
                            } else if (targetSlot != null && targetSlot != hitSlot) {
                                slotsChangeCb(moveOrSwapDockSlot(rawSlotsLatest, hitSlot, targetSlot))
                            } else if ((lastFinger - downRoot).getDistance() < 24f * density) {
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
                                        val pr = (-totalY / (screenH * 0.30f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                                        if (kotlin.math.abs(pr - pullLast) > 0.02f) {
                                            pullLast = pr; pullActive = true; drawerPullCb.value(pr)
                                        }
                                    }
                                }
                            }
                            if (totalY < -60f * density) {
                                drawerOpened = true; openDrawerCb.value()
                            } else if (pullLast > 0f) {
                                pullActive = false; drawerPullCb.value(0f)
                            } else if (hitKey != null && totalMove < 16f * density) {
                                appsByKeyLatest[hitKey]?.let(launchCb)
                            }
                        }
                    } finally {
                        if (pullActive && !drawerOpened) drawerPullCb.value(0f)
                        pressedSlot = null; dragFromSlot = null; hoverSlot = null; dragOffset = Offset.Zero; resizing = false
                    }
                }
            }
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!hasAnyApp) {
            Text(
                "ドック\n長押しで太さ変更",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        }
        // 固定スロットグリッド（空きスロットもそのまま維持し、自動整列しない）
        Column(Modifier.fillMaxSize()) {
            for (r in 0 until gridRows) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    for (c in 0 until cols) {
                        val slotIdx = r * cols + c
                        val key = normalizedSlots.getOrNull(slotIdx)
                        val app = key?.let { appsByKey[it] }
                        val dragging = dragFromSlot == slotIdx
                        val isHoverTarget = hoverSlot == slotIdx && dragFromSlot != null && dragFromSlot != slotIdx
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .zIndex(if (dragging) 2f else 0f)
                                .onGloballyPositioned { slotBounds[slotIdx] = it.boundsInRoot() }
                                .then(
                                    if (isHoverTarget) {
                                        Modifier.padding(2.dp).border(1.5.dp, Color(0xFF7FE3EE), RoundedCornerShape(14.dp))
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (app != null) {
                                Box(
                                    Modifier.graphicsLayer {
                                        if (dragging) {
                                            translationX = dragOffset.x
                                            translationY = dragOffset.y
                                            scaleX = 1.1f
                                            scaleY = 1.1f
                                        } else if (pressedSlot == slotIdx) {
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
                    .background(resolveDockHandleColor(bgColor, bgAlpha, resizing), RoundedCornerShape(2.dp))
            )
        }
    }
}