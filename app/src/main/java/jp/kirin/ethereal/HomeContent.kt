package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeContent(
    apps: List<AppEntry>,
    folders: List<AppFolder>,
    linkedDrawerFolders: List<AppFolder> = emptyList(),
    appsByKey: Map<String, AppEntry>,
    ctx: Context,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit = onOpenDrawer,
    onDrawerPull: (Float) -> Unit = {},
    drawerSwipeEnabled: Boolean = true,
    onLongPress: (AppEntry) -> Unit,
    onPinch: () -> Unit,
    onOpenFolder: (String, AppFolder) -> Unit,
    onOpenMenu: () -> Unit,
    onAddHomePage: () -> Unit = {},
    onRemoveHomeApp: (String) -> Unit = {},
    onRemoveHomeFolder: (String, Long) -> Unit = { _, _ -> },
    shortcutTick: Int = 0,
    columns: Int,
    rows: Int,
    pages: Int = 1,
    verticalPages: Int = 1,
    landscape: Boolean = false,
    dockVisible: Boolean = true,
    dockSlots: List<String?> = emptyList(),
    dockRows: Int = 1,
    dockSlotsPerRow: Int = SettingsStore.DEFAULT_DOCK_SLOTS,
    dockThickness: Int = 0,
    dockPosPortrait: Int = SettingsStore.DOCK_BOTTOM,
    dockPosLandscape: Int = SettingsStore.DOCK_LEFT,
    dockScrollWith: Boolean = false,
    dockLabelsVisible: Boolean = true,
    dockBgColor: Int = SettingsStore.DOCK_BG_WHITE,
    dockBgAlpha: Int = SettingsStore.DOCK_ALPHA_LIGHT,
    onDockThicknessPreview: (Int) -> Unit = {},
    onDockThicknessCommit: () -> Unit = {},
    onDockSlotsChange: (List<String?>) -> Unit = {},
    onDockDragOut: (String, Offset) -> Unit = { _, _ -> },
    onAddToDock: (String, Offset) -> Unit = { _, _ -> },
    externalDockHover: Boolean = false,
    onDockBoundsChange: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    onDropOnItem: (String, String) -> Unit = { _, _ -> },
    homeDrop: HomeDropRequest? = null,
    clockVisible: Boolean,
    searchVisible: Boolean,
    navBarVisible: Boolean = false,
    systemBarStyle: Int = SettingsStore.SYSTEM_BAR_LIGHT_ICONS,
    labelsVisible: Boolean,
    iconScale: Int,
    widgetPadding: Int,
    subgridStep: Int,
    onHideClock: () -> Unit,
    onHideSearch: () -> Unit,
    widgetViews: List<AppWidgetHostView>,
    widgetManager: WidgetHostManager,
    pendingNewWidget: Int? = null,
    onNewWidgetPlaced: () -> Unit = {},
    onCancelNewWidget: () -> Unit = {},
    // アイコン配置リセットなどの外部変更を HomeGrid に再計算させるためのキー
    layoutResetTick: Int = 0,
    onAddWidget: () -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onWidgetsChanged: () -> Unit,
    onItemCustomChanged: () -> Unit = {}
) {
    var localShortcutTick by remember { mutableIntStateOf(0) }
    var editingShortcut by remember { mutableStateOf<PinnedShortcut?>(null) }
    val pinnedShortcuts = remember(shortcutTick, localShortcutTick, landscape) { PinnedShortcutStore.list(ctx, landscape) }
    val entries = remember(folders, linkedDrawerFolders, apps, pinnedShortcuts) {
        folders.map { GridItem.FolderItem("home", it) } +
            linkedDrawerFolders.map { GridItem.FolderItem("drawer", it) } +
            apps.map { GridItem.AppItem(it) } +
            pinnedShortcuts.map { GridItem.ShortcutItem(it) }
    }
    // スワイプでドロワーを開くのがOFFなら、スワイプ系のコールバックだけ握りつぶす（ボタン/検索バー/ダブルタップは常に有効）
    val swipeOpenDrawer: () -> Unit = if (drawerSwipeEnabled) onOpenDrawer else ({})
    val swipeDrawerPull: (Float) -> Unit = if (drawerSwipeEnabled) onDrawerPull else ({ _ -> })
    // pointerInput(Unit) のコルーチンは古いラムダを掴み続けるので、最新値を読ませる
    val swipeOpenCb by rememberUpdatedState(swipeOpenDrawer)
    val configuration = LocalConfiguration.current
    val dockPos = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) dockPosLandscape else dockPosPortrait
    val dockIconDp = listOf(22, 28, 36, 44, 52, 62, 72)[(iconScale + 2).coerceIn(0, 6)]
    val dockHorizontal = dockIsHorizontal(dockPos)
    val dockAutoThick = dockAutoThicknessDp(dockHorizontal, dockRows, dockIconDp, dockLabelsVisible)
    val dockInsetDp = dockAutoThick + 12
    val density = LocalDensity.current
    val sysNavBottomDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val navBarHeightDp = maxOf(48.dp, sysNavBottomDp)
    val extraNavPad = if (navBarVisible) (navBarHeightDp - sysNavBottomDp).coerceAtLeast(0.dp) else 0.dp
    val homeScroll = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val pinchScope = rememberCoroutineScope()
    // ドックの画面上の矩形（ホームのアイコンをドックへドラッグして追加する判定用）
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    var dockHover by remember { mutableStateOf(false) }
    LaunchedEffect(dockVisible) {
        if (!dockVisible) {
            dockBounds = null
            dockHover = false
            onDockBoundsChange(null)
        }
    }
    val onPinchCb by rememberUpdatedState(onPinch)
    // 2本指ピンチ中のホーム縮小（1.0→0.84）と拡大中心
    var pinchZoom by remember { mutableFloatStateOf(1f) }
    var pinchOrigin by remember { mutableStateOf(TransformOrigin.Center) }
    var homeBoxSize by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { homeBoxSize = it.size }) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding()
            .then(
                if (!dockVisible) {
                    Modifier.padding(bottom = extraNavPad)
                } else {
                    when (dockPos) {
                        SettingsStore.DOCK_BOTTOM -> Modifier.padding(bottom = dockInsetDp.dp + extraNavPad)
                        SettingsStore.DOCK_TOP -> Modifier.padding(top = dockInsetDp.dp, bottom = extraNavPad)
                        SettingsStore.DOCK_LEFT -> Modifier.padding(start = dockInsetDp.dp, bottom = extraNavPad)
                        else -> Modifier.padding(end = dockInsetDp.dp, bottom = extraNavPad)
                    }
                }
            )
            .graphicsLayer {
                scaleX = pinchZoom
                scaleY = pinchZoom
                transformOrigin = pinchOrigin
                alpha = 0.55f + 0.45f * ((pinchZoom - 0.84f) / 0.16f).coerceIn(0f, 1f)
            }
            .pointerInput(Unit) {
                // 2本指ピンチイン（つまむ）でホームを縮小表示し、離すとホームメニューを開く。
                // ピンチアウト（広げる）や2本指スワイプでは反応しない
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var startDist = 0f
                    var pinching = false
                    var triggered = false
                    var restoreLaunched = false
                    var multiCanceled = false
                    var twoStartMid: Offset? = null
                    var lastMid = Offset.Zero
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pts = event.changes.filter { it.pressed }
                            if (pts.isEmpty()) break
                            if (pts.size == 2 && !multiCanceled) {
                                // 2本指の間は子（アイコン等）にイベントを渡さない（長押し誤爆防止）
                                event.changes.forEach { it.consume() }
                                val a = pts[0].position
                                val b = pts[1].position
                                val mid = (a + b) / 2f
                                if (twoStartMid == null) twoStartMid = mid
                                lastMid = mid
                                val dist = (a - b).getDistance().coerceAtLeast(1f)
                                if (startDist == 0f) startDist = dist
                                val ratio = dist / startDist
                                // 2本指が広がる向きは無視
                                if (!pinching && ratio < 0.94f) pinching = true
                                if (pinching) {
                                    pinchZoom = ratio.coerceIn(0.84f, 1f)
                                    if (homeBoxSize.width > 0 && homeBoxSize.height > 0) {
                                        val midPt = (a + b) / 2f
                                        pinchOrigin = TransformOrigin(
                                            (midPt.x / homeBoxSize.width).coerceIn(0f, 1f),
                                            (midPt.y / homeBoxSize.height).coerceIn(0f, 1f)
                                        )
                                    }
                                    if (!triggered && ratio < 0.87f) {
                                        triggered = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (pts.size > 2) {
                                multiCanceled = true
                                twoStartMid = null
                                if (pinching) break
                            }
                        }
                        if (pinching) {
                            val from = pinchZoom
                            val fire = triggered
                            restoreLaunched = true
                            pinchScope.launch {
                                animate(
                                    initialValue = from,
                                    targetValue = 1f,
                                    animationSpec = tween(140, easing = FastOutSlowInEasing)
                                ) { v, _ -> pinchZoom = v }
                                pinchZoom = 1f
                                pinchOrigin = TransformOrigin.Center
                                if (fire) onPinchCb()
                            }
                        } else if (!multiCanceled) {
                            // ピンチでない2本指は上下スワイプでジェスチャ（Nova風: 下=通知シェード / 上=ドロワー）
                            val sm = twoStartMid
                            val twoSwipeThresh = 48f * density.density
                            if (sm != null) {
                                val dx = lastMid.x - sm.x
                                val dy = lastMid.y - sm.y
                                if (kotlin.math.abs(dy) > kotlin.math.abs(dx) && kotlin.math.abs(dy) > twoSwipeThresh) {
                                    if (dy > 0) expandNotificationPanel(ctx) else swipeOpenCb()
                                }
                            }
                        }
                    } finally {
                        if (pinching && !restoreLaunched) {
                            pinchZoom = 1f
                            pinchOrigin = TransformOrigin.Center
                        }
                    }
                }
            }
    ) {
        if (clockVisible) {
            Column(
                Modifier.fillMaxWidth()
                    .pointerInput(Unit) {
                        // ヘッダー上の上スワイプでドロワー、下スワイプで通知シェード
                        var total = 0f
                        var fired = false
                        val dragThresh = 32f * density.density
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f; fired = false },
                            onDragEnd = {
                                if (!fired) {
                                    if (total < -dragThresh) swipeOpenCb()
                                    else if (total > dragThresh) expandNotificationPanel(ctx)
                                }
                                total = 0f
                            },
                            onDragCancel = { total = 0f }
                        ) { change, dragAmount ->
                            change.consume()
                            total += dragAmount
                            if (!fired && total < -dragThresh) {
                                fired = true
                                swipeOpenCb()
                            } else if (!fired && total > dragThresh) {
                                fired = true
                                expandNotificationPanel(ctx)
                            }
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                // 時計/日付を長押しで非表示（設定「時計を表示」で戻せる）
                HomeClock(ctx = ctx, onHideClock = onHideClock, modifier = Modifier.fillMaxWidth())
            }
        }
        // ウィジェットが無いときだけ追加ボタンを出す（あるときはホーム長押しメニューから追加）
        if (widgetViews.isEmpty()) {
            TextButton(onClick = onAddWidget) {
                Text("＋ ウィジェットを追加", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
            }
        }
        if (searchVisible) {
            Row(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .background(Color.Black.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
                    .combinedClickable(
                        onClick = { onOpenSearch() },
                        onLongClick = { onHideSearch() } // 長押しで非表示（設定「検索バーを表示」で戻せる）
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color.White)
                Text(
                    "アプリを検索", color = Color.White.copy(alpha = 0.95f),
                    style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), blurRadius = 3f)),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null, // アイコンのタップでも親に波及するため全画面リップルを消す
            onClick = {},
            onLongClick = { if (entries.isEmpty() && widgetViews.isEmpty()) onOpenMenu() },
            onDoubleClick = {
                if (SettingsStore.doubleTapLock(ctx)) {
                    // HomeGrid 表示中は HomeGridGestures 側が余白ダブルタップを処理するため二重発火を防ぐ
                    if (entries.isEmpty() && widgetViews.isEmpty()) {
                        if (!ScreenLockService.lock()) {
                            android.widget.Toast.makeText(ctx, "設定 > ユーザー補助 で「Ethereal 画面ロック」を有効にして", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                } else onOpenDrawer()
            }
        )) {
            if (entries.isEmpty() && widgetViews.isEmpty()) {
                Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("ホームは空っぽ", color = Color.White, fontSize = 16.sp)
                    Text(
                        "ドロワーから使うアプリを追加しよう",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    TextButton(onClick = onOpenDrawer) {
                        Text("ドロワーを開く", color = Color.White)
                    }
                }
            } else {
                HomeGrid(
                    entries = entries,
                    appsByKey = appsByKey,
                    ctx = ctx,
                    columns = columns,
                    rowsMin = rows,
                    pages = pages,
                    verticalPages = verticalPages,
                    landscape = landscape,
                    scrollStateIn = homeScroll,
                    labelsVisible = labelsVisible,
                    scale = iconScale,
                    widgetPadding = widgetPadding,
                    subgridStep = subgridStep,
                    widgetViews = widgetViews,
                    widgetManager = widgetManager,
                    pendingNewWidget = pendingNewWidget,
                    onNewWidgetPlaced = onNewWidgetPlaced,
                    onCancelNewWidget = onCancelNewWidget,
                    layoutResetTick = layoutResetTick,
                    onAppClick = { if (AppRepository.isDrawerAction(it)) onOpenDrawer() else AppRepository.launch(ctx, it) },
                    onAppLongPress = onLongPress,
                    onShortcutLongPress = { editingShortcut = it },
                    onFolderClick = { sc, f -> onOpenFolder(sc, f) },
                    onRemoveWidget = onRemoveWidget,
                    onWidgetsChanged = onWidgetsChanged,
                    onOpenDrawer = swipeOpenDrawer,
                    onDrawerPull = swipeDrawerPull,
                    homeDrop = homeDrop,
                    dockBounds = if (dockVisible) dockBounds else null,
                    onAddToDock = onAddToDock,
                    onDropOnItem = onDropOnItem,
                    onDockHover = { dockHover = it },
                    onEmptyLongPress = onOpenMenu,
                    onAddPage = onAddHomePage,
                    maxPages = SettingsStore.MAX_HOME_PAGES,
                    onRemoveHomeApp = onRemoveHomeApp,
                    onRemoveHomeFolder = onRemoveHomeFolder,
                    onRemoveHomeShortcut = { key -> PinnedShortcutStore.remove(ctx, key, landscape); HomeLayoutStore.clear(ctx, "shortcut:$key", landscape); localShortcutTick++ },
                    modifier = Modifier.fillMaxSize().navigationBarsPadding()
                )
            }
        }
    }
    // ドック（片側に配置。設定で無効化可能、縦/横の位置を別々に選べる）
    if (dockVisible) {
        val dockAlign = when (dockPos) {
            SettingsStore.DOCK_BOTTOM -> Alignment.BottomCenter
            SettingsStore.DOCK_TOP -> Alignment.TopCenter
            SettingsStore.DOCK_LEFT -> Alignment.CenterStart
            else -> Alignment.CenterEnd
        }
        val dockEdgePadding = when (dockPos) {
            SettingsStore.DOCK_BOTTOM -> Modifier.navigationBarsPadding().padding(bottom = extraNavPad)
            SettingsStore.DOCK_TOP -> Modifier.statusBarsPadding()
            else -> Modifier.statusBarsPadding().navigationBarsPadding().padding(bottom = extraNavPad)
        }
        HomeDock(
            slots = dockSlots,
            appsByKey = appsByKey,
            position = dockPos,
            rows = dockRows,
            slotsPerRow = dockSlotsPerRow,
            thicknessCustom = dockThickness,
            labelsVisible = dockLabelsVisible,
            scale = iconScale,
            scrollOffsetProvider = { if (dockScrollWith) homeScroll.value else 0 },
            onThicknessPreview = onDockThicknessPreview,
            onThicknessCommit = onDockThicknessCommit,
            onSlotsChange = onDockSlotsChange,
            onDragOut = onDockDragOut,
            onLongPressApp = onLongPress,
            onBoundsChange = { b ->
                // Rect の equals 差異で毎レイアウト更新→再コンポジションのループを避けるため明示比較
                if (b != null) {
                    val cur = dockBounds
                    if (cur == null || cur.left != b.left || cur.top != b.top || cur.right != b.right || cur.bottom != b.bottom) {
                        dockBounds = b
                        onDockBoundsChange(b)
                    }
                }
            },
            highlight = dockHover || externalDockHover,
            bgColor = dockBgColor,
            bgAlpha = dockBgAlpha,
            onLaunch = { if (AppRepository.isDrawerAction(it)) onOpenDrawer() else AppRepository.launch(ctx, it) },
            onOpenDrawer = swipeOpenDrawer,
            onDrawerPull = swipeDrawerPull,
            modifier = Modifier
                .align(dockAlign)
                .then(dockEdgePadding)
                .padding(8.dp)
        )
    }
    if (navBarVisible) {
        val darkNavIcons = when (SettingsStore.sanitizeSystemBarStyle(systemBarStyle)) {
            SettingsStore.SYSTEM_BAR_DARK_ICONS -> true
            SettingsStore.SYSTEM_BAR_AUTO -> !isSystemInDarkTheme()
            else -> false
        }
        HomeNavigationBar(
            ctx = ctx,
            barHeight = navBarHeightDp,
            darkIcons = darkNavIcons,
            onHomeFallback = { HomeOverviewBus.jumpRequest = 0; HomeOverviewBus.verticalJumpRequest = 0 },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
    editingShortcut?.let { sc ->
        PinnedShortcutDialog(
            shortcut = sc,
            ctx = ctx,
            onSave = { newLabel, labelMode ->
                PinnedShortcutStore.rename(ctx, sc.key, newLabel, landscape)
                ItemCustomStore.setLabelMode(ctx, "shortcut:${sc.key}", labelMode)
                localShortcutTick++
                onItemCustomChanged()
                editingShortcut = null
            },
            onRemove = {
                PinnedShortcutStore.remove(ctx, sc.key, landscape)
                HomeLayoutStore.clear(ctx, "shortcut:${sc.key}", landscape)
                localShortcutTick++
                editingShortcut = null
            },
            onDismiss = { editingShortcut = null }
        )
    }
    }
}


internal fun openClockApp(ctx: Context) {
    val candidates = listOfNotNull(
        ctx.packageManager.getLaunchIntentForPackage("com.google.android.deskclock"),
        ctx.packageManager.getLaunchIntentForPackage("com.android.deskclock"),
        Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
    )
    for (intent in candidates) {
        if (runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)) return
    }
}
