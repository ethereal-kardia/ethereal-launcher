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


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeContent(
    apps: List<AppEntry>,
    folders: List<AppFolder>,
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
    onRemoveHomeFolder: (Long) -> Unit = {},
    columns: Int,
    rows: Int,
    pages: Int = 1,
    landscape: Boolean = false,
    dockKeys: List<String> = emptyList(),
    dockRows: Int = 1,
    dockThickness: Int = 0,
    dockPosPortrait: Int = SettingsStore.DOCK_BOTTOM,
    dockPosLandscape: Int = SettingsStore.DOCK_LEFT,
    dockScrollWith: Boolean = false,
    onDockThicknessPreview: (Int) -> Unit = {},
    onDockThicknessCommit: () -> Unit = {},
    onDockReorder: (List<String>) -> Unit = {},
    onDockDragOut: (String, Offset) -> Unit = { _, _ -> },
    onAddToDock: (String) -> Unit = {},
    onDropOnItem: (String, String) -> Unit = { _, _ -> },
    homeDrop: HomeDropRequest? = null,
    clockVisible: Boolean,
    searchVisible: Boolean,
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
    updateVersion: String?,
    updateBusy: Boolean,
    updateMsg: String?,
    onUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val entries = remember(folders, apps) {
        folders.map { GridItem.FolderItem("home", it) } + apps.map { GridItem.AppItem(it) }
    }
    // スワイプでドロワーを開くのがOFFなら、スワイプ系のコールバックだけ握りつぶす（ボタン/検索バー/ダブルタップは常に有効）
    val swipeOpenDrawer: () -> Unit = if (drawerSwipeEnabled) onOpenDrawer else ({})
    val swipeDrawerPull: (Float) -> Unit = if (drawerSwipeEnabled) onDrawerPull else ({ _ -> })
    // pointerInput(Unit) のコルーチンは古いラムダを掴み続けるので、最新値を読ませる
    val swipeOpenCb by rememberUpdatedState(swipeOpenDrawer)
    val configuration = LocalConfiguration.current
    val dockPos = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) dockPosLandscape else dockPosPortrait
    val dockIconDp = listOf(36, 44, 52, 62, 72)[iconScale.coerceIn(0, 4)]
    val dockHorizontal = dockIsHorizontal(dockPos)
    val dockAutoThick = dockAutoThicknessDp(dockHorizontal, dockRows, dockIconDp, labelsVisible)
    val dockEffThick = if (dockThickness > 0) dockThickness else dockAutoThick
    val dockInsetDp = dockEffThick + 12
    val homeScroll = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val pinchScope = rememberCoroutineScope()
    // ドックの画面上の矩形（ホームのアイコンをドックへドラッグして追加する判定用）
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    var dockHover by remember { mutableStateOf(false) }
    val onPinchCb by rememberUpdatedState(onPinch)
    // 2本指ピンチ中のホーム縮小（1.0→0.84）と拡大中心
    var pinchZoom by remember { mutableStateOf(1f) }
    var pinchOrigin by remember { mutableStateOf(TransformOrigin.Center) }
    var homeBoxSize by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { homeBoxSize = it.size }) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding()
            .then(
                when (dockPos) {
                    SettingsStore.DOCK_BOTTOM -> Modifier.padding(bottom = dockInsetDp.dp)
                    SettingsStore.DOCK_TOP -> Modifier.padding(top = dockInsetDp.dp)
                    SettingsStore.DOCK_LEFT -> Modifier.padding(start = dockInsetDp.dp)
                    else -> Modifier.padding(end = dockInsetDp.dp)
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
                    var twoStartMid: Offset? = null
                    var lastMid = Offset.Zero
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pts = event.changes.filter { it.pressed }
                        if (pts.isEmpty()) break
                        if (pts.size == 2) {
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
                                    val mid = (a + b) / 2f
                                    pinchOrigin = TransformOrigin(
                                        (mid.x / homeBoxSize.width).coerceIn(0f, 1f),
                                        (mid.y / homeBoxSize.height).coerceIn(0f, 1f)
                                    )
                                }
                                if (!triggered && ratio < 0.87f) {
                                    triggered = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } else if (pts.size > 2 && pinching) {
                            break
                        }
                    }
                    if (pinching) {
                        val from = pinchZoom
                        val fire = triggered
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
                    } else {
                        // ピンチでない2本指は上下スワイプでジェスチャ（Nova風: 下=通知シェード / 上=ドロワー）
                        val sm = twoStartMid
                        if (sm != null) {
                            val dx = lastMid.x - sm.x
                            val dy = lastMid.y - sm.y
                            if (kotlin.math.abs(dy) > kotlin.math.abs(dx) && kotlin.math.abs(dy) > 90f) {
                                if (dy > 0) expandNotificationPanel(ctx) else swipeOpenCb()
                            }
                        }
                    }
                }
            }
    ) {
        // 自動アップデート通知（新しいリリースがあるときだけ表示）
        if (updateVersion != null) {
            Row(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .background(Color.White.copy(alpha = 0.20f), RoundedCornerShape(16.dp))
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    updateMsg ?: if (updateBusy) "ダウンロード中…" else "新しいバージョン v$updateVersion があります",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                if (!updateBusy) {
                    TextButton(onClick = onUpdate) { Text(if (updateMsg == null) "更新する" else "もう一度試す", color = Color.White) }
                }
                IconButton(onClick = onDismissUpdate, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "更新通知を閉じる", tint = Color.White)
                }
            }
        }
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 60.dp)
                .pointerInput(Unit) {
                    // ヘッダー上の上スワイプでドロワー、下スワイプで通知シェード
                    var total = 0f
                    var fired = false
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f; fired = false },
                        onDragEnd = {
                            if (!fired) {
                                if (total < -60f) swipeOpenCb()
                                else if (total > 60f) expandNotificationPanel(ctx)
                            }
                            total = 0f
                        },
                        onDragCancel = { total = 0f }
                    ) { change, dragAmount ->
                        change.consume()
                        total += dragAmount
                        if (!fired && total < -60f) {
                            fired = true
                            swipeOpenCb()
                        } else if (!fired && total > 60f) {
                            fired = true
                            expandNotificationPanel(ctx)
                        }
                    }
                }
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            val time by produceState(initialValue = "") {
                val pattern = if (DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm"
                while (true) {
                    val now = Date()
                    value = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
                    // 次の分境界で更新（1秒ごとの再コンポーズを避ける）
                    delay(60_000L - (now.time % 60_000L))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                if (clockVisible) {
                    // 時計/日付を長押しで非表示（設定「時計を表示」で戻せる）
                    Column(Modifier.weight(1f).combinedClickable(onClick = { openClockApp(ctx) }, onLongClick = onHideClock)) {
                        Text(
                            time, fontSize = 40.sp, fontWeight = FontWeight.Light, color = Color.White,
                            // 明るい壁紙でも読めるよう影を付ける
                            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), blurRadius = 8f))
                        )
                        Text(
                            SimpleDateFormat("M月d日 (E)", Locale.JAPAN).format(Date()), fontSize = 14.sp, color = Color.White,
                            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1.5f), blurRadius = 4f))
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "設定", tint = Color.White.copy(alpha = 0.85f))
                }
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
            onDoubleClick = onOpenDrawer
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
                    onAppClick = { AppRepository.launch(ctx, it) },
                    onAppLongPress = onLongPress,
                    onFolderClick = { sc, f -> onOpenFolder(sc, f) },
                    onRemoveWidget = onRemoveWidget,
                    onWidgetsChanged = onWidgetsChanged,
                    onOpenDrawer = swipeOpenDrawer,
                    onDrawerPull = swipeDrawerPull,
                    homeDrop = homeDrop,
                    dockBounds = dockBounds,
                    onAddToDock = onAddToDock,
                    onDropOnItem = onDropOnItem,
                    onDockHover = { dockHover = it },
                    onEmptyLongPress = onOpenMenu,
                    onAddPage = onAddHomePage,
                    maxPages = SettingsStore.MAX_HOME_PAGES,
                    onRemoveHomeApp = onRemoveHomeApp,
                    onRemoveHomeFolder = onRemoveHomeFolder,
                    modifier = Modifier.fillMaxSize().navigationBarsPadding()
                )
            }
            // ドロワーを開くボタン（右下・スワイプに気づかなくても押せる）
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .size(52.dp)
                    .background(Color.White.copy(alpha = 0.22f), CircleShape)
            ) {
                Icon(Icons.Default.Apps, contentDescription = "アプリ一覧", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
    }
    // ドック（片側に配置。長押しドラッグで太さ変更、設定で縦/横の位置を別々に選べる）
    val dockAlign = when (dockPos) {
        SettingsStore.DOCK_BOTTOM -> Alignment.BottomCenter
        SettingsStore.DOCK_TOP -> Alignment.TopCenter
        SettingsStore.DOCK_LEFT -> Alignment.CenterStart
        else -> Alignment.CenterEnd
    }
    val dockEdgePadding = when (dockPos) {
        SettingsStore.DOCK_BOTTOM -> Modifier.navigationBarsPadding()
        SettingsStore.DOCK_TOP -> Modifier.statusBarsPadding()
        else -> Modifier.statusBarsPadding().navigationBarsPadding()
    }
    HomeDock(
        keys = dockKeys,
        appsByKey = appsByKey,
        position = dockPos,
        rows = dockRows,
        thicknessCustom = dockThickness,
        labelsVisible = labelsVisible,
        scale = iconScale,
        scrollOffsetPx = if (dockScrollWith) homeScroll.value else 0,
        onThicknessPreview = onDockThicknessPreview,
        onThicknessCommit = onDockThicknessCommit,
        onReorder = onDockReorder,
        onDragOut = onDockDragOut,
        onLongPressApp = onLongPress,
        onBoundsChange = { b ->
            // Rect の equals 差異で毎レイアウト更新→再コンポジションのループを避けるため明示比較
            if (b != null) {
                val cur = dockBounds
                if (cur == null || cur.left != b.left || cur.top != b.top || cur.right != b.right || cur.bottom != b.bottom) dockBounds = b
            }
        },
        highlight = dockHover,
        onLaunch = { AppRepository.launch(ctx, it) },
        onOpenDrawer = swipeOpenDrawer,
        onDrawerPull = swipeDrawerPull,
        modifier = Modifier
            .align(dockAlign)
            .then(dockEdgePadding)
            .padding(8.dp)
    )
    }
}


private fun openClockApp(ctx: Context) {
    val launch = ctx.packageManager.getLaunchIntentForPackage("com.android.deskclock")
        ?: Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
    runCatching { ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
