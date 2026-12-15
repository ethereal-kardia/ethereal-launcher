package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.text.format.DateFormat
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EtherealApp(apps: List<AppEntry>, homeReset: Int, resumeTick: Int, activity: Context, widgetManager: WidgetHostManager) {
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<AppEntry?>(null) }
    var widgetTick by remember { mutableIntStateOf(0) }
    // widgetTick が変わるたびにホストビュー一覧を取り直す
    val widgetViews = remember(widgetTick) { widgetManager.views() }
    var pickerOpen by remember { mutableStateOf(false) }
    var pendingId by remember { mutableStateOf(-1) }
    // 設定（SettingsStore に永続化）
    var settingsOpen by remember { mutableStateOf(false) }
    var columns by remember { mutableIntStateOf(SettingsStore.gridColumns(activity)) }
    var drawerColumns by remember { mutableIntStateOf(SettingsStore.drawerColumns(activity)) }
    var clockVisible by remember { mutableStateOf(SettingsStore.clockVisible(activity)) }
    var labelsVisible by remember { mutableStateOf(SettingsStore.labelsVisible(activity)) }
    var iconScale by remember { mutableIntStateOf(SettingsStore.iconScale(activity)) }

    // 設定Activityの結果待ち: OKならビュー追加、キャンセルならID破棄
    val configureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = pendingId
        pendingId = -1
        if (id >= 0) {
            if (res.resultCode == android.app.Activity.RESULT_OK) {
                widgetManager.addView(id)
                widgetTick++
            } else {
                widgetManager.discard(id)
            }
        }
    }

    // ウィジェットbind許可ダイアログの結果待ち
    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = pendingId
        if (id >= 0) {
            if (res.resultCode != android.app.Activity.RESULT_OK) {
                widgetManager.discard(id)
                pendingId = -1
            } else {
                val ci = widgetManager.configureIntent(id)
                if (ci != null) {
                    configureLauncher.launch(ci)
                } else {
                    widgetManager.addView(id)
                    widgetTick++
                    pendingId = -1
                }
            }
        }
    }

    // 提供元を選んだ後のバインド〜追加フロー
    fun startBind(info: AppWidgetProviderInfo) {
        val id = widgetManager.allocate()
        if (widgetManager.tryBind(id, info)) {
            val ci = widgetManager.configureIntent(id)
            if (ci != null) {
                pendingId = id
                configureLauncher.launch(ci)
            } else {
                widgetManager.addView(id)
                widgetTick++
            }
        } else {
            // 許可ダイアログ(ACTION_APPWIDGET_BIND)を出す
            pendingId = id
            bindLauncher.launch(widgetManager.bindIntent(id, info))
        }
    }

    // 非表示アプリ（AppVisibility の保存集合でフィルタ）
    var refreshTick by remember { mutableIntStateOf(0) }
    val hidden = remember(refreshTick) { AppVisibility.hiddenKeys(activity) }
    val visibleApps = remember(apps, hidden) { apps.filter { !hidden.contains(it.component.flattenToString()) } }
    var hiddenDialogOpen by remember { mutableStateOf(false) }
    var homeMenuOpen by remember { mutableStateOf(false) }

    // 最近使ったアプリ（ドロワーを開くたびに読み直す）
    var recentKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) recentKeys = RecentStore.list(activity)
    }
    val recentApps = remember(apps, recentKeys) {
        recentKeys.mapNotNull { k -> apps.firstOrNull { it.component.flattenToString() == k } }
    }

    // ホーム固定アプリ（空ならホームは全アプリを表示）
    var favTick by remember { mutableIntStateOf(0) }
    val favKeys = remember(favTick) { Favorites.list(activity) }
    val homeApps = remember(visibleApps, favKeys) {
        if (favKeys.isEmpty()) visibleApps
        else favKeys.mapNotNull { k -> visibleApps.firstOrNull { it.component.flattenToString() == k } }
    }

    // Backキー: 一番上のレイヤーから順に閉じる（ドロワーを開いたままアプリから出ないように）
    BackHandler(enabled = settingsOpen || pickerOpen || hiddenDialogOpen || homeMenuOpen || selected != null || drawerOpen) {
        when {
            settingsOpen -> settingsOpen = false
            pickerOpen -> pickerOpen = false
            hiddenDialogOpen -> hiddenDialogOpen = false
            homeMenuOpen -> homeMenuOpen = false
            selected != null -> selected = null
            else -> {
                drawerOpen = false
                query = ""
            }
        }
    }

    // 自動アップデート: 起動時に GitHub Releases を確認
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(resumeTick) {
        val ver = runCatching {
            activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: ""
        }.getOrDefault("")
        updateInfo = withContext(Dispatchers.IO) { UpdateChecker.checkUpdate(ver) }
            ?.takeIf { it.version != SettingsStore.dismissedUpdateVersion(activity) }
        // すでに最新版へ更新済みなら残留バナーを消す
        if (updateInfo == null) updateMsg = null
    }

    LaunchedEffect(homeReset) {
        if (homeReset > 0) {
            drawerOpen = false
            query = ""
            selected = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (drawerOpen) DrawerContent(
            apps = visibleApps,
            query = query,
            onQueryChange = { query = it },
            onClose = { drawerOpen = false },
            onLongPress = { selected = it },
            ctx = activity,
            hiddenCount = hidden.size,
            onManageHidden = { hiddenDialogOpen = true },
            onOpenSettings = { settingsOpen = true },
            columns = drawerColumns,
            labelsVisible = labelsVisible,
            recentApps = recentApps,
            iconScale = iconScale
        ) else HomeContent(
            apps = homeApps,
            ctx = activity,
            onOpenDrawer = { drawerOpen = true },
            onLongPress = { selected = it },
            columns = columns,
            clockVisible = clockVisible,
            labelsVisible = labelsVisible,
            iconScale = iconScale,
            onOpenMenu = { homeMenuOpen = true },
            widgetViews = widgetViews,
            widgetManager = widgetManager,
            onAddWidget = { pickerOpen = true },
            onRemoveWidget = { id ->
                widgetManager.remove(id)
                widgetTick++
            },
            updateVersion = updateInfo?.version,
            updateBusy = updateBusy,
            updateMsg = updateMsg,
            onUpdate = {
                val info = updateInfo
                if (info != null && !updateBusy) {
                    updateBusy = true
                    updateMsg = null
                    scope.launch {
                        val file = withContext(Dispatchers.IO) { UpdateChecker.download(activity, info.url) }
                        updateBusy = false
                        if (file != null) {
                            val ok = runCatching { activity.startActivity(UpdateChecker.installIntent(activity, file)) }.isSuccess
                            updateMsg = if (ok) "インストーラを開いた" else "インストーラを開けなかった"
                        } else {
                            updateMsg = "ダウンロード失敗"
                        }
                    }
                }
            },
            onDismissUpdate = {
                updateInfo?.version?.let { SettingsStore.setDismissedUpdateVersion(activity, it) }
                updateInfo = null
                updateMsg = null
            }
        )
    }

    selected?.let {
        val key = it.component.flattenToString()
        AppDialog(
            app = it,
            onDismiss = { selected = null },
            ctx = activity,
            onHide = {
                AppVisibility.setHidden(activity, key, true)
                refreshTick++
                selected = null
            },
            isFavorite = favKeys.contains(key),
            onToggleFavorite = {
                Favorites.setFavorite(activity, key, !favKeys.contains(key))
                favTick++
                selected = null
            }
        )
    }

    // 非表示アプリの管理ダイアログ（ここから表示に戻せる）
    if (hiddenDialogOpen) {
        val hiddenApps = apps.filter { hidden.contains(it.component.flattenToString()) }
        AlertDialog(
            onDismissRequest = { hiddenDialogOpen = false },
            title = { Text("非表示のアプリ") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    if (hiddenApps.isEmpty()) Text("なし")
                    if (hiddenApps.isNotEmpty()) {
                        TextButton(onClick = {
                            hiddenApps.forEach { AppVisibility.setHidden(activity, it.component.flattenToString(), false) }
                            refreshTick++
                        }) {
                            Text("すべて戻す")
                        }
                    }
                    hiddenApps.forEach { app ->
                        val key = app.component.flattenToString()
                        TextButton(onClick = {
                            AppVisibility.setHidden(activity, key, false)
                            refreshTick++
                        }) {
                            Text(app.label + "  （戻す）")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { hiddenDialogOpen = false }) { Text("閉じる") }
            }
        )
    }

    if (homeMenuOpen) {
        HomeMenu(
            onOpenSettings = { homeMenuOpen = false; settingsOpen = true },
            onAddWidget = { homeMenuOpen = false; pickerOpen = true },
            onManageHidden = { homeMenuOpen = false; hiddenDialogOpen = true },
            onDismiss = { homeMenuOpen = false }
        )
    }

    if (settingsOpen) {
        SettingsDialog(
            columns = columns,
            drawerColumns = drawerColumns,
            clockVisible = clockVisible,
            labelsVisible = labelsVisible,
            iconScale = iconScale,
            onColumnsChange = { columns = it; SettingsStore.setGridColumns(activity, it) },
            onDrawerColumnsChange = { drawerColumns = it; SettingsStore.setDrawerColumns(activity, it) },
            onClockVisibleChange = { clockVisible = it; SettingsStore.setClockVisible(activity, it) },
            onLabelsVisibleChange = { labelsVisible = it; SettingsStore.setLabelsVisible(activity, it) },
            onIconScaleChange = { iconScale = it; SettingsStore.setIconScale(activity, it) },
            onDismiss = { settingsOpen = false }
        )
    }

    if (pickerOpen) {
        val pm = activity.packageManager
        val providers = widgetManager.providers().sortedBy { it.loadLabel(pm).toString() }
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text("ウィジェットを追加") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    if (providers.isEmpty()) Text("ウィジェットが見つからなかった")
                    providers.forEach { info ->
                        TextButton(onClick = {
                            pickerOpen = false
                            startBind(info)
                        }) {
                            Text(
                                info.loadLabel(pm).toString() + "  (" + info.provider.packageName + ")",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickerOpen = false }) { Text("キャンセル") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeContent(
    apps: List<AppEntry>,
    ctx: Context,
    onOpenDrawer: () -> Unit,
    onLongPress: (AppEntry) -> Unit,
    onOpenMenu: () -> Unit,
    columns: Int,
    clockVisible: Boolean,
    labelsVisible: Boolean,
    iconScale: Int,
    widgetViews: List<AppWidgetHostView>,
    widgetManager: WidgetHostManager,
    onAddWidget: () -> Unit,
    onRemoveWidget: (Int) -> Unit,
    updateVersion: String?,
    updateBusy: Boolean,
    updateMsg: String?,
    onUpdate: () -> Unit,
    onDismissUpdate: () -> Unit
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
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
                    updateMsg ?: if (updateBusy) "ダウンロード中…" else "新しいバージョン v$updateVersion が利用可能",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                if (!updateBusy && updateMsg == null) {
                    TextButton(onClick = onUpdate) { Text("更新", color = Color.White) }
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
                    // ヘッダー上の上スワイプでドロワーを開く
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total < -60f) onOpenDrawer()
                            total = 0f
                        },
                        onDragCancel = { total = 0f }
                    ) { change, dragAmount ->
                        change.consume()
                        total += dragAmount
                        if (total < -60f) {
                            onOpenDrawer()
                            total = 0f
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
            if (clockVisible) {
                Text(time, fontSize = 40.sp, fontWeight = FontWeight.Light, color = Color.White)
                Text(SimpleDateFormat("M月d日 (E)", Locale.JAPAN).format(Date()), fontSize = 14.sp, color = Color.White)
            }
        }
        // ウィジェット領域（ホストビューをそのまま埋め込む）
        widgetViews.forEach { hv ->
            key(hv.appWidgetId) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    AndroidView(
                        factory = { _ ->
                            // Composeの再利用時に親が残っていることがあるので外してから渡す
                            (hv.parent as? ViewGroup)?.removeView(hv)
                            hv
                        },
                        modifier = Modifier.fillMaxWidth().height(widgetManager.heightDp(hv.appWidgetId).dp)
                    )
                    IconButton(
                        onClick = { onRemoveWidget(hv.appWidgetId) },
                        modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "ウィジェットを削除", tint = Color.White)
                    }
                }
            }
        }
        // ウィジェットが無いときだけ追加ボタンを出す（あるときはホーム長押しメニューから追加）
        if (widgetViews.isEmpty()) {
            TextButton(onClick = onAddWidget) {
                Text("＋ ウィジェットを追加", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(Color.White.copy(alpha = 0.20f), RoundedCornerShape(24.dp))
                .clickable { onOpenDrawer() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = Color.White)
            Text("アプリを検索", color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(start = 8.dp))
        }
        Box(Modifier.fillMaxWidth().weight(1f).combinedClickable(onClick = {}, onLongClick = onOpenMenu, onDoubleClick = onOpenDrawer)) {
            AppGrid(apps, onLongPress, onLaunch = { AppRepository.launch(ctx, it) }, columns = columns, labelsVisible = labelsVisible, bottomPadding = 88, scale = iconScale, modifier = Modifier.fillMaxSize().navigationBarsPadding())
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
}

@Composable
fun DrawerContent(apps: List<AppEntry>, query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit, onLongPress: (AppEntry) -> Unit, ctx: Context, hiddenCount: Int, onManageHidden: () -> Unit, onOpenSettings: () -> Unit, columns: Int, labelsVisible: Boolean, recentApps: List<AppEntry>, iconScale: Int) {
    Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).statusBarsPadding()) {
        val focusRequester = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
        val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val filtered = if (tokens.isEmpty()) apps else apps.filter { app ->
            tokens.all { app.label.contains(it, ignoreCase = true) }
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
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    // 検索キーで先頭候補をそのまま起動
                    filtered.firstOrNull()?.let { AppRepository.launch(ctx, it); onClose() }
                }),
                modifier = Modifier.weight(1f).focusRequester(focusRequester)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "閉じる", tint = Color.White)
            }
        }
        if (query.isBlank() && recentApps.isNotEmpty()) {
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
                        AppCell(app, onLongPress, onLaunch = { AppRepository.launch(ctx, app); onClose() }, scale = iconScale)
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("見つからなかった", color = Color.White)
            }
        } else {
            AppGrid(filtered, onLongPress, onLaunch = { AppRepository.launch(ctx, it); onClose() }, columns = columns, labelsVisible = labelsVisible, scale = iconScale, modifier = Modifier.fillMaxWidth().weight(1f))
        }
        // フッター: 非表示アプリの管理 / 設定
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onManageHidden) {
                Text("非表示のアプリ ($hiddenCount)", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
            }
            TextButton(onClick = onOpenSettings) {
                Text("設定", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun AppGrid(apps: List<AppEntry>, onLongPress: (AppEntry) -> Unit, onLaunch: (AppEntry) -> Unit, modifier: Modifier = Modifier, columns: Int = 4, labelsVisible: Boolean = true, bottomPadding: Int = 8, scale: Int = 1) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        contentPadding = PaddingValues(start = 8.dp, top = 8.dp, end = 8.dp, bottom = bottomPadding.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(apps, key = { it.component.flattenToString() + "/" + it.label }) { app ->
            AppCell(app, onLongPress, onLaunch, showLabel = labelsVisible, scale = scale)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCell(app: AppEntry, onLongPress: (AppEntry) -> Unit, onLaunch: (AppEntry) -> Unit, showLabel: Boolean = true, scale: Int = 1) {
    val s = scale.coerceIn(0, 2)
    val iconDp = listOf(44, 52, 62)[s]
    val labelSp = listOf(10, 11, 12)[s]
    Column(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { onLongPress(app) })
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val bmp = remember(app.icon) { app.icon.toBitmap(128, 128).asImageBitmap() }
        Image(bitmap = bmp, contentDescription = app.label, modifier = Modifier.size(iconDp.dp))
        if (showLabel) {
            Text(app.label, color = Color.White, fontSize = labelSp.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun AppDialog(app: AppEntry, onDismiss: () -> Unit, ctx: Context, onHide: () -> Unit, isFavorite: Boolean, onToggleFavorite: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label) },
        text = {
            Column {
                TextButton(onClick = { AppRepository.openAppInfo(ctx, app); onDismiss() }) {
                    Text("アプリ情報")
                }
                TextButton(onClick = { AppRepository.uninstall(ctx, app); onDismiss() }) {
                    Text("アンインストール")
                }
                TextButton(onClick = onToggleFavorite) {
                    Text(if (isFavorite) "ホームから外す" else "ホームに固定")
                }
                TextButton(onClick = onHide) {
                    Text("非表示にする")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        }
    )
}