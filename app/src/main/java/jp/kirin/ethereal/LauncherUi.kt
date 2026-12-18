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


/** 通知シェードを下ろす（スワイプダウンで通知。EXPAND_STATUS_BAR権限が必要） */
fun expandNotificationPanel(ctx: Context) {
    runCatching {
        val svc = ctx.getSystemService("statusbar")
        svc?.javaClass?.getMethod("expandNotificationsPanel")?.invoke(svc)
    }
}

/** 提供元によってはラベル解決で例外を投げるため安全に取得する */
fun safeWidgetLabel(info: android.appwidget.AppWidgetProviderInfo, pm: android.content.pm.PackageManager): String =
    runCatching { info.loadLabel(pm).toString() }.getOrNull()
        ?: info.provider.className.substringAfterLast('.')

data class SelectedApp(val app: AppEntry, val scope: String)
// ドックから引き出したアイコンの着地リクエスト（itemKey は "app:<flatten>"、pos は指を離したルート座標）
data class HomeDropRequest(val itemKey: String, val pos: Offset, val serial: Int)

sealed interface GridItem {
    data class AppItem(val app: AppEntry) : GridItem
    data class FolderItem(val scope: String, val folder: AppFolder) : GridItem
}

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

/** 保存・並び替え用の安定キー（DrawerOrderStore と共通） */
fun gridItemKey(item: GridItem): String = when (item) {
    is GridItem.AppItem -> "app:" + item.app.component.flattenToString()
    is GridItem.FolderItem -> "folder:" + item.folder.id
}

@Composable
fun EtherealApp(apps: List<AppEntry>, homeReset: Int, resumeTick: Int, activity: Context, widgetManager: WidgetHostManager, onReloadApps: () -> Unit = {}) {
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    // ホームの上スワイプ中にドロワーを指へ追従させる進捗（0..1）
    var drawerPull by remember { mutableStateOf(0f) }
    // ホームの検索バーから開いたときだけ検索欄にフォーカスしてキーボードを出す
    var drawerFocusSearch by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<SelectedApp?>(null) }
    var widgetTick by remember { mutableIntStateOf(0) }
    // widgetTick が変わるたびにホストビュー一覧を取り直す
    val widgetViews = remember(widgetTick, resumeTick) { widgetManager.views() }
    var pickerOpen by remember { mutableStateOf(false) }
    var pendingId by remember { mutableStateOf(-1) }
    // 追加した直後に「長押しドラッグで配置」待ちになっているウィジェットID。
    // 自動配置せず浮かせておき、ユーザーが置き場所を決めるまで他のアイコン/ウィジェットを動かさない。
    var pendingNewWidget by rememberSaveable { mutableStateOf<Int?>(null) }
    // 設定（SettingsStore に永続化）
    var settingsOpen by remember { mutableStateOf(false) }
    // 縦向き/横向きでレイアウトプロファイル（列数・行数・アイコンサイズ・ページ数・ドック等）を完全独立保存する
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var columns by remember(landscape) { mutableIntStateOf(SettingsStore.gridColumns(activity, landscape)) }
    var drawerColumns by remember(landscape) { mutableIntStateOf(SettingsStore.drawerColumns(activity, landscape)) }
    var clockVisible by remember(landscape) { mutableStateOf(SettingsStore.clockVisible(activity, landscape)) }
    var doubleTapLock by remember { mutableStateOf(SettingsStore.doubleTapLock(activity)) }
    var drawerSwipeEnabled by remember { mutableStateOf(SettingsStore.drawerSwipeEnabled(activity)) }
    var drawerSortAlpha by remember { mutableStateOf(SettingsStore.drawerSortAlpha(activity)) }
    var drawerRecent by remember { mutableStateOf(SettingsStore.drawerRecentVisible(activity)) }
    var homeLabelsVisible by remember(landscape) { mutableStateOf(SettingsStore.homeLabelsVisible(activity, landscape)) }
    var drawerLabelsVisible by remember { mutableStateOf(SettingsStore.drawerLabelsVisible(activity)) }
    var iconScale by remember(landscape) { mutableIntStateOf(SettingsStore.iconScale(activity, landscape)) }
    var widgetPadding by remember(landscape) { mutableIntStateOf(SettingsStore.widgetPadding(activity, landscape)) }
    var subgridStep by remember(landscape) { mutableIntStateOf(SettingsStore.subgridStep(activity, landscape)) }
    var gridRows by remember(landscape) { mutableIntStateOf(SettingsStore.gridRows(activity, landscape)) }
    var searchVisible by remember(landscape) { mutableStateOf(SettingsStore.searchVisible(activity, landscape)) }
    var homePages by remember(landscape) { mutableIntStateOf(SettingsStore.homePages(activity, landscape)) }
    var dockRows by remember(landscape) { mutableIntStateOf(SettingsStore.dockRows(activity, landscape)) }
    var dockThickness by remember(landscape) { mutableIntStateOf(SettingsStore.dockThickness(activity, landscape)) }
    var dockPosPortrait by remember { mutableIntStateOf(SettingsStore.dockPosPortrait(activity)) }
    var dockPosLandscape by remember { mutableIntStateOf(SettingsStore.dockPosLandscape(activity)) }
    var dockScrollWith by remember { mutableStateOf(SettingsStore.dockScrollWithContent(activity)) }
    var dockTick by remember { mutableIntStateOf(0) }
    val dockKeys = remember(dockTick) { DockStore.list(activity) }
    var dockPickerOpen by remember { mutableStateOf(false) }

    // ウィジェット追加の失敗通知と、configure画面起動の安全ラッパー
    // (提供元の configure Activity が無い/起動できない場合に ActivityNotFoundException で落ちるのを防ぐ)
    fun widgetToast(msg: String) {
        android.widget.Toast.makeText(activity, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    fun addWidgetOrToast(id: Int) {
        // 配置先を決めていないウィジェットが浮いている間に別のを追加すると、先のやつが勝手に自動配置されてしまう
        if (pendingNewWidget != null) {
            widgetManager.discard(id)
            widgetToast("先に配置中のウィジェットを置いてください")
            return
        }
        if (widgetManager.addView(id)) {
            pendingNewWidget = id
            widgetTick++
        } else {
            widgetToast("このウィジェットは追加できなかった")
        }
    }

    // 設定Activityの結果待ち: OKならビュー追加、キャンセルならID破棄
    val configureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = pendingId
        pendingId = -1
        if (id >= 0) {
            if (res.resultCode == android.app.Activity.RESULT_OK) {
                addWidgetOrToast(id)
            } else {
                widgetManager.discard(id)
            }
        }
    }

    // 起動できたら true。起動できなければIDは残したまま false
    fun launchConfigureOrFalse(id: Int): Boolean {
        val ci = widgetManager.configureIntent(id) ?: return false
        return runCatching { configureLauncher.launch(ci) }.isSuccess
    }

    // ウィジェットbind許可ダイアログの結果待ち
    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val id = pendingId
        if (id >= 0) {
            if (res.resultCode != android.app.Activity.RESULT_OK) {
                widgetManager.discard(id)
                pendingId = -1
                widgetToast("ウィジェットを追加できなかった")
            } else if (!launchConfigureOrFalse(id)) {
                pendingId = -1
                addWidgetOrToast(id)
            }
        }
    }

    // 提供元を選んだ後のバインド〜追加フロー
    fun startBind(info: AppWidgetProviderInfo) {
        val id = widgetManager.allocate()
        if (id < 0) {
            widgetToast("このウィジェットは追加できなかった")
            return
        }
        val bound = runCatching { widgetManager.tryBind(id, info) }.getOrDefault(false)
        if (bound) {
            if (!launchConfigureOrFalse(id)) {
                addWidgetOrToast(id)
            } else {
                pendingId = id
            }
        } else {
            // 許可ダイアログ(ACTION_APPWIDGET_BIND)を出す
            pendingId = id
            val launched = runCatching { bindLauncher.launch(widgetManager.bindIntent(id, info)) }.isSuccess
            if (!launched) {
                pendingId = -1
                runCatching { widgetManager.discard(id) }
                widgetToast("このウィジェットは追加できなかった")
            }
        }
    }

    // 非表示アプリ（AppVisibility の保存集合でフィルタ）
    var refreshTick by remember { mutableIntStateOf(0) }
    val hidden = remember(refreshTick) { AppVisibility.hiddenKeys(activity) }
    val visibleApps = remember(apps, hidden) { apps.filter { !hidden.contains(it.component.flattenToString()) } }
    val appsByKey = remember(visibleApps) { visibleApps.associateBy { it.component.flattenToString() } }
    var hiddenDialogOpen by remember { mutableStateOf(false) }
    var homeMenuOpen by remember { mutableStateOf(false) }
    // 「アイコン配置を自動整列に戻す」の確認ダイアログ（取り消し不可の操作なので確認を挟む）
    var confirmResetLayout by remember { mutableStateOf(false) }

    // 最近使ったアプリ（ドロワーを開くたびに読み直す）
    var recentKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) recentKeys = RecentStore.list(activity)
    }
    val recentApps = remember(apps, recentKeys) {
        recentKeys.mapNotNull { k -> apps.firstOrNull { it.component.flattenToString() == k } }
    }

    // フォルダ（ドロワー / ホーム）
    var folderTick by remember { mutableIntStateOf(0) }
    val drawerFolders = remember(folderTick) { FolderStore.list(activity, "drawer") }
    val homeFolders = remember(folderTick) { FolderStore.list(activity, "home") }
    var openFolderRef by remember { mutableStateOf<Pair<String, Long>?>(null) }
    var assignTarget by remember { mutableStateOf<SelectedApp?>(null) }
    var pickAppsForFolder by remember { mutableStateOf<String?>(null) }
    var folderNamePending by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var drawerEdit by remember { mutableStateOf(false) }
    var editSelected by remember { mutableStateOf<Set<String>>(emptySet()) }

    // ホーム固定アプリ（初期状態は空。ドロワーから追加したアプリだけ並ぶ）
    var favTick by remember { mutableIntStateOf(0) }
    val favKeys = remember(favTick) { Favorites.list(activity) }
    // ドックから引き出したアイコンの着地リクエスト（ホーム側で指の位置に着地させる）
    var homeDrop by remember { mutableStateOf<HomeDropRequest?>(null) }
    var homeDropSerial by remember { mutableIntStateOf(0) }
    // 設定のバックアップ/復元（SAF）
    var backupMsg by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                activity.contentResolver.openOutputStream(uri)?.use { it.write(BackupManager.export(activity).toByteArray()) } != null
            }.getOrDefault(false)
            backupMsg = if (ok) "バックアップを保存した" else "バックアップ失敗"
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val data = runCatching {
                activity.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            val ok = data != null && BackupManager.importJson(activity, data)
            if (ok) {
                // 画面状態を読み直す
                columns = SettingsStore.gridColumns(activity, landscape)
                drawerColumns = SettingsStore.drawerColumns(activity, landscape)
                clockVisible = SettingsStore.clockVisible(activity, landscape)
                // トグル系も画面状態を読み直す（これが無いと復元後も古いスイッチ状態のまま）
                doubleTapLock = SettingsStore.doubleTapLock(activity)
                drawerSwipeEnabled = SettingsStore.drawerSwipeEnabled(activity)
                drawerSortAlpha = SettingsStore.drawerSortAlpha(activity)
                drawerRecent = SettingsStore.drawerRecentVisible(activity)
                homeLabelsVisible = SettingsStore.homeLabelsVisible(activity, landscape)
                drawerLabelsVisible = SettingsStore.drawerLabelsVisible(activity)
                iconScale = SettingsStore.iconScale(activity, landscape)
                widgetPadding = SettingsStore.widgetPadding(activity, landscape)
                subgridStep = SettingsStore.subgridStep(activity, landscape)
                gridRows = SettingsStore.gridRows(activity, landscape)
                searchVisible = SettingsStore.searchVisible(activity, landscape)
                homePages = SettingsStore.homePages(activity, landscape)
                dockRows = SettingsStore.dockRows(activity, landscape)
                dockThickness = SettingsStore.dockThickness(activity, landscape)
                dockPosPortrait = SettingsStore.dockPosPortrait(activity)
                dockPosLandscape = SettingsStore.dockPosLandscape(activity)
                dockScrollWith = SettingsStore.dockScrollWithContent(activity)
                refreshTick++
                favTick++
                folderTick++
                dockTick++
                backupMsg = "復元した"
            } else {
                backupMsg = "復元失敗"
            }
        }
    }

    val homeFolderKeys = remember(homeFolders) { homeFolders.flatMap { it.keys }.toSet() }
    val homeApps = remember(visibleApps, favKeys, homeFolderKeys) {
        favKeys.filter { !homeFolderKeys.contains(it) }
            .mapNotNull { k -> visibleApps.firstOrNull { it.component.flattenToString() == k } }
    }

    // Backキー: 一番上のレイヤーから順に閉じる（ドロワーを開いたままアプリから出ないように）
    BackHandler(enabled = settingsOpen || pickerOpen || hiddenDialogOpen || homeMenuOpen || dockPickerOpen || openFolderRef != null || assignTarget != null || pickAppsForFolder != null || folderNamePending != null || selected != null || drawerEdit || drawerOpen) {
        when {
            settingsOpen -> settingsOpen = false
            pickerOpen -> pickerOpen = false
            hiddenDialogOpen -> hiddenDialogOpen = false
            homeMenuOpen -> homeMenuOpen = false
            dockPickerOpen -> dockPickerOpen = false
            openFolderRef != null -> openFolderRef = null
            assignTarget != null -> assignTarget = null
            pickAppsForFolder != null -> pickAppsForFolder = null
            folderNamePending != null -> folderNamePending = null
            selected != null -> selected = null
            drawerEdit -> {
                drawerEdit = false
                editSelected = emptySet()
            }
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
    var updateCheckBusy by remember { mutableStateOf(false) }
    var updateCheckMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun currentVersion(): String = runCatching {
        activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: ""
    }.getOrDefault("")
    // バナー/設定ダイアログ共通の更新実行（失敗後も再試行できる）
    val startUpdate: () -> Unit = {
        val info = updateInfo
        if (info != null && !updateBusy) {
            updateBusy = true
            updateMsg = null
            updateCheckMsg = "ダウンロード中…"
            scope.launch {
                val file = withContext(Dispatchers.IO) { UpdateChecker.download(activity, info.url) }
                updateBusy = false
                if (file != null) {
                    val ok = runCatching { activity.startActivity(UpdateChecker.installIntent(activity, file)) }.isSuccess
                    updateMsg = if (ok) "インストール画面を開きました" else "インストール画面を開けませんでした"
                } else {
                    updateMsg = "ダウンロードに失敗しました"
                }
                updateCheckMsg = updateMsg
            }
        }
    }
    LaunchedEffect(resumeTick) {
        val ver = currentVersion()
        updateInfo = withContext(Dispatchers.IO) { UpdateChecker.checkUpdate(ver) }
            ?.takeIf { it.version != SettingsStore.dismissedUpdateVersion(activity) }
        // 既に最新版へ更新済みなら残留バナーを消す。失敗メッセージも再表示時にリセットして再試行可能に
        updateMsg = null
    }

    LaunchedEffect(homeReset) {
        if (homeReset > 0) {
            drawerOpen = false
            query = ""
            selected = null
            drawerEdit = false
            editSelected = emptySet()
        }
    }

    Box(Modifier.fillMaxSize()) {
        // ホームは常に下に置いたままにして、スクロール位置/ページを保持する。
        HomeContent(
            apps = homeApps,
            folders = homeFolders,
            appsByKey = appsByKey,
            ctx = activity,
            onOpenDrawer = { drawerFocusSearch = false; drawerPull = 0f; drawerOpen = true },
            onOpenSearch = { drawerFocusSearch = true; drawerPull = 0f; drawerOpen = true },
            onDrawerPull = { f -> drawerPull = f },
            drawerSwipeEnabled = drawerSwipeEnabled,
            homeDrop = homeDrop,
            onLongPress = { selected = SelectedApp(it, "home") },
            columns = columns,
            rows = gridRows,
            pages = homePages,
            landscape = landscape,
            dockKeys = dockKeys,
            dockRows = dockRows,
            dockThickness = dockThickness,
            dockPosPortrait = dockPosPortrait,
            dockPosLandscape = dockPosLandscape,
            dockScrollWith = dockScrollWith,
            onDockThicknessPreview = { dockThickness = it },
            onDockThicknessCommit = { SettingsStore.setDockThickness(activity, dockThickness) },
            onDockReorder = { newKeys -> DockStore.setList(activity, newKeys); dockTick++ },
            onDockDragOut = { key, pos ->
                // ドックから外してホームへ（Nova風: 指を離した場所にそのまま着地する）
                DockStore.setInDock(activity, key, false)
                Favorites.setFavorite(activity, key, true)
                homeDropSerial += 1
                homeDrop = HomeDropRequest("app:$key", pos, homeDropSerial)
                dockTick++
                favTick++
            },
            onDropOnItem = { draggedKey, targetItemKey ->
                // ホームのアイコンを別のアイコンに重ねたらフォルダ作成、フォルダに重ねたらそのフォルダへ追加（Nova風）
                if (targetItemKey.startsWith("folder:")) {
                    val fid = targetItemKey.removePrefix("folder:").toLongOrNull()
                    Favorites.setFavorite(activity, draggedKey, false)
                    FolderStore.removeKeyFromAll(activity, "home", draggedKey)
                    if (fid != null) FolderStore.assign(activity, "home", draggedKey, fid)
                } else {
                    val targetKey = targetItemKey.removePrefix("app:")
                    if (targetKey.isNotBlank() && targetKey != draggedKey) {
                        // フォルダは重ねた相手（target）の位置を引き継ぐ（左上へ飛ばさない）
                        val posPortrait = HomeLayoutStore.position(activity, "app:$targetKey", false)
                        val posLandscape = HomeLayoutStore.position(activity, "app:$targetKey", true)
                        Favorites.setFavorite(activity, draggedKey, false)
                        Favorites.setFavorite(activity, targetKey, false)
                        val created = FolderStore.create(activity, "home", "フォルダ", listOf(draggedKey, targetKey))
                        // Nova風: 作った直後にフォルダを開いて中身を確認・名前変更できるように
                        openFolderRef = "home" to created.id
                        posPortrait?.let { HomeLayoutStore.setPosition(activity, "folder:${created.id}", it.first, it.second, false) }
                        posLandscape?.let { HomeLayoutStore.setPosition(activity, "folder:${created.id}", it.first, it.second, true) }
                        HomeLayoutStore.clear(activity, "app:$draggedKey", landscape)
                        HomeLayoutStore.clear(activity, "app:$draggedKey", !landscape)
                        HomeLayoutStore.clear(activity, "app:$targetKey", landscape)
                        HomeLayoutStore.clear(activity, "app:$targetKey", !landscape)
                    }
                }
                favTick++
                folderTick++
            },
            onAddToDock = { key ->
                // ホームのアイコンをドックへドラッグ→ホームから外してドックに追加（Nova風）
                Favorites.setFavorite(activity, key, false)
                FolderStore.removeKeyFromAll(activity, "home", key)
                DockStore.setInDock(activity, key, true)
                HomeLayoutStore.clear(activity, "app:$key", landscape)
                HomeLayoutStore.clear(activity, "app:$key", !landscape)
                dockTick++
                favTick++
                folderTick++
            },
            clockVisible = clockVisible,
            searchVisible = searchVisible,
            labelsVisible = homeLabelsVisible,
            iconScale = iconScale,
            widgetPadding = widgetPadding,
            subgridStep = subgridStep,
            onHideClock = {
                clockVisible = false
                SettingsStore.setClockVisible(activity, false)
                android.widget.Toast.makeText(activity, "時計を非表示にしました（設定のホームから戻せます）", android.widget.Toast.LENGTH_SHORT).show()
            },
            onHideSearch = {
                searchVisible = false
                SettingsStore.setSearchVisible(activity, false)
                android.widget.Toast.makeText(activity, "検索バーを非表示にしました（設定のホームから戻せます）", android.widget.Toast.LENGTH_SHORT).show()
            },
            // ピンチでメニュー（設定ボタンあり）を開く
            onPinch = { if (!settingsOpen) homeMenuOpen = true },
            onOpenFolder = { sc, folder -> openFolderRef = sc to folder.id },
            onOpenMenu = { homeMenuOpen = true },
            widgetViews = widgetViews,
            widgetManager = widgetManager,
            pendingNewWidget = pendingNewWidget,
            onNewWidgetPlaced = { pendingNewWidget = null },
            onCancelNewWidget = {
                pendingNewWidget?.let {
                    widgetManager.remove(it)
                    widgetTick++ // widgetViews を再取得して画面からも消す
                }
                pendingNewWidget = null
            },
            layoutResetTick = favTick,
            onAddWidget = { pickerOpen = true },
            onRemoveWidget = { id ->
                widgetManager.remove(id)
                widgetTick++
            },
            onWidgetsChanged = { widgetTick++ },
            updateVersion = updateInfo?.version,
            updateBusy = updateBusy,
            updateMsg = updateMsg,
            onUpdate = startUpdate,
            onDismissUpdate = {
                updateInfo?.version?.let { SettingsStore.setDismissedUpdateVersion(activity, it) }
                updateInfo = null
                updateMsg = null
            },
            onOpenSettings = { settingsOpen = true },
            onAddHomePage = {
                if (homePages < SettingsStore.MAX_HOME_PAGES) {
                    homePages += 1
                    SettingsStore.setHomePages(activity, homePages)
                }
            },
            onRemoveHomeApp = { key ->
                Favorites.setFavorite(activity, key, false)
                FolderStore.removeKeyFromAll(activity, "home", key)
                favTick++
                folderTick++
            },
            onRemoveHomeFolder = { id ->
                FolderStore.delete(activity, "home", id)
                folderTick++
            }
        )
        // 下スワイプ中の指追従（Nova風インタラクティブ開き）のため、開閉は進捗値で自前制御
        val drawerVisible = drawerOpen || drawerPull > 0.001f
        val drawerProgress by animateFloatAsState(
            targetValue = if (drawerOpen) 1f else drawerPull,
            animationSpec = if (drawerOpen) tween(170) else if (drawerPull > 0f) tween(0) else tween(120),
            label = "drawerProgress"
        )
        if (drawerVisible || drawerProgress > 0.001f) {
            // 下のホームへタップが抜けないようにクリックを飲む
            Box(Modifier.fillMaxSize().graphicsLayer {
                alpha = drawerProgress
                translationY = (1f - drawerProgress) * size.height / 14f
            }.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )) {
                DrawerContent(
            apps = visibleApps,
            folders = drawerFolders,
            sortAlpha = drawerSortAlpha,
            showRecent = drawerRecent,
            appsByKey = appsByKey,
            query = query,
            onQueryChange = { query = it },
            onClose = {
                drawerOpen = false
                drawerFocusSearch = false
                query = ""
                drawerEdit = false
                editSelected = emptySet()
            },
            onLongPress = { selected = SelectedApp(it, "drawer") },
            ctx = activity,
            hiddenCount = hidden.size,
            onManageHidden = { hiddenDialogOpen = true },
            onOpenSettings = { settingsOpen = true },
            columns = drawerColumns,
            labelsVisible = drawerLabelsVisible,
            recentApps = recentApps,
            iconScale = iconScale,
            editMode = drawerEdit,
            editSelected = editSelected,
            onToggleEdit = {
                drawerEdit = !drawerEdit
                editSelected = emptySet()
            },
            onToggleSelect = { key ->
                editSelected = if (editSelected.contains(key)) editSelected - key else editSelected + key
            },
            onCreateFolderClick = {
                if (editSelected.isNotEmpty()) folderNamePending = "drawer" to editSelected.toList()
            },
            onHideApps = { keys ->
                keys.forEach { AppVisibility.setHidden(activity, it, true) }
                refreshTick++
                editSelected = emptySet()
            },
            onOpenFolder = { sc, folder -> openFolderRef = sc to folder.id },
            focusSearch = drawerFocusSearch,
            onFocusConsumed = { drawerFocusSearch = false },
            onAppDragToHome = { app, pos ->
                // ドロワーから長押しドラッグでホームへ（Nova風: 離した位置にそのまま着地）
                val key = app.component.flattenToString()
                Favorites.setFavorite(activity, key, true)
                FolderStore.removeKeyFromAll(activity, "home", key)
                // 保存済みの位置を消して、離した位置に置かれるようにする
                HomeLayoutStore.clear(activity, "app:$key", landscape)
                HomeLayoutStore.clear(activity, "app:$key", !landscape)
                homeDropSerial += 1
                homeDrop = HomeDropRequest("app:$key", pos, homeDropSerial)
                favTick++
                drawerOpen = false
                drawerPull = 0f
                drawerFocusSearch = false
                query = ""
                drawerEdit = false
                editSelected = emptySet()
            }
                )
            }
        }
    }

    selected?.let { sel ->
        val app = sel.app
        val key = app.component.flattenToString()
        AppDialog(
            app = app,
            onDismiss = { selected = null },
            ctx = activity,
            onHide = {
                AppVisibility.setHidden(activity, key, true)
                refreshTick++
                selected = null
            },
            isFavorite = favKeys.contains(key),
            onToggleFavorite = {
                val nowFav = !favKeys.contains(key)
                Favorites.setFavorite(activity, key, nowFav)
                if (!nowFav) FolderStore.removeKeyFromAll(activity, "home", key)
                favTick++
                folderTick++
                selected = null
            },
            onMoveFolder = {
                assignTarget = sel
                selected = null
            },
            inDock = dockKeys.contains(key),
            onToggleDock = {
                DockStore.setInDock(activity, key, !dockKeys.contains(key))
                dockTick++
                selected = null
            },
            scopeLabel = if (sel.scope == "home") "ホーム" else "ドロワー"
        )
    }

    // 非表示アプリの選択ダイアログ
    if (hiddenDialogOpen) {
        HiddenAppsDialog(
            apps = apps,
            hiddenKeys = hidden,
            ctx = activity,
            onToggle = { key, hide ->
                AppVisibility.setHidden(activity, key, hide)
                refreshTick++
            },
            onChanged = { refreshTick++; onReloadApps() },
            onShowAll = {
                hidden.forEach { AppVisibility.setHidden(activity, it, false) }
                refreshTick++
            },
            onClose = { hiddenDialogOpen = false }
        )
    }

    // 最後のページにアイコン/フォルダ/ウィジェットが残っているか（ページ削除で見えなくなるのを防ぐ）
    fun lastPageHasItems(): Boolean {
        if (homePages <= 1) return false
        val snap = HomeOverviewBus.snapshot ?: return false
        val last = homePages - 1
        val subCols = snap.columns * snap.sub
        if (snap.items.any { it.col / snap.columns == last }) return true
        if (snap.widgets.any { it.col / subCols >= last }) return true
        return false
    }

    if (homeMenuOpen) {
        HomeMenu(
            onOpenSettings = { homeMenuOpen = false; settingsOpen = true },
            onAddWidget = { homeMenuOpen = false; pickerOpen = true },
            onAddFolder = { homeMenuOpen = false; pickAppsForFolder = "home" },
            onSelectDockApps = { homeMenuOpen = false; dockPickerOpen = true },
            onManageHidden = { homeMenuOpen = false; hiddenDialogOpen = true },
            onResetIconLayout = {
                homeMenuOpen = false
                confirmResetLayout = true
            },
            homePages = homePages,
            maxHomePages = SettingsStore.MAX_HOME_PAGES,
            onAddHomePage = {
                if (homePages < SettingsStore.MAX_HOME_PAGES) {
                    homePages += 1
                    SettingsStore.setHomePages(activity, homePages)
                    android.widget.Toast.makeText(activity, "ページを追加した (${homePages}/${SettingsStore.MAX_HOME_PAGES})", android.widget.Toast.LENGTH_SHORT).show()
                }
                homeMenuOpen = false
            },
            onRemoveHomePage = {
                if (homePages > 1) {
                    if (lastPageHasItems()) {
                        android.widget.Toast.makeText(activity, "最後のページにアプリかウィジェットがあります。先に移動するか削除してください", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        homePages -= 1
                        SettingsStore.setHomePages(activity, homePages)
                        android.widget.Toast.makeText(activity, "最後のページを削除した ($homePages)", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                homeMenuOpen = false
            },
            overview = {
                HomeOverviewStrip(appsByKey = appsByKey, onSelectPage = { p ->
                    homeMenuOpen = false
                    HomeOverviewBus.jumpRequest = p
                })
            },
            onDismiss = { homeMenuOpen = false }
        )
    }

    if (confirmResetLayout) {
        DarkDialog(
            title = "アイコン配置を整列し直す",
            onDismiss = { confirmResetLayout = false },
            buttons = {
                DialogTextButton("キャンセル", onClick = { confirmResetLayout = false })
                DialogTextButton("整列し直す", color = DDanger, onClick = {
                    confirmResetLayout = false
                    HomeLayoutStore.clearAll(activity)
                    favTick++
                    android.widget.Toast.makeText(activity, "アイコン配置を整列し直した", android.widget.Toast.LENGTH_SHORT).show()
                })
            }
        ) {
            Text(
                "ホームのアイコンの位置をすべて初期の並びに戻します。この操作は元に戻せません。",
                color = DDim,
                fontSize = 14.sp
            )
        }
    }

    if (dockPickerOpen) {
        AppMultiSelectDialog(
            title = "ドックに入れるアプリを選択",
            apps = visibleApps,
            initialSelected = dockKeys.toSet(),
            onConfirm = { keys ->
                // 既存の並び順を保ちつつ、新規は選択順（集合なので末尾）
                val ordered = dockKeys.filter { it in keys } + keys.filter { it !in dockKeys }
                DockStore.setList(activity, ordered)
                dockTick++
                dockPickerOpen = false
            },
            onDismiss = { dockPickerOpen = false }
        )
    }

    if (settingsOpen) {
        SettingsDialog(
            columns = columns,
            gridRows = gridRows,
            drawerColumns = drawerColumns,
            clockVisible = clockVisible,
            searchVisible = searchVisible,
            homeLabelsVisible = homeLabelsVisible,
            drawerLabelsVisible = drawerLabelsVisible,
            iconScale = iconScale,
            widgetPadding = widgetPadding,
            subgridStep = subgridStep,
            homePages = homePages,
            dockRows = dockRows,
            dockThickness = dockThickness,
            dockPosPortrait = dockPosPortrait,
            dockPosLandscape = dockPosLandscape,
            dockScrollWith = dockScrollWith,
            onHomePagesChange = {
                if (it < homePages && lastPageHasItems()) {
                    android.widget.Toast.makeText(activity, "最後のページにアプリかウィジェットがあります。先に移動するか削除してください", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    homePages = it
                    SettingsStore.setHomePages(activity, it, landscape)
                }
            },
            onDockRowsChange = {
                dockRows = it
                SettingsStore.setDockRows(activity, it, landscape)
                // 段数を変えたら太さは自動に戻す
                dockThickness = 0
                SettingsStore.setDockThickness(activity, 0, landscape)
            },
            onDockThicknessReset = {
                dockThickness = 0
                SettingsStore.setDockThickness(activity, 0, landscape)
            },
            onDockPosPortraitChange = { dockPosPortrait = it; SettingsStore.setDockPosPortrait(activity, it) },
            onDockPosLandscapeChange = { dockPosLandscape = it; SettingsStore.setDockPosLandscape(activity, it) },
            onDockScrollWithChange = { dockScrollWith = it; SettingsStore.setDockScrollWithContent(activity, it) },
            drawerSwipeEnabled = drawerSwipeEnabled,
            onDrawerSwipeEnabledChange = { on ->
                drawerSwipeEnabled = on
                SettingsStore.setDrawerSwipeEnabled(activity, on)
                if (!on) drawerPull = 0f
            },
            drawerSortAlpha = drawerSortAlpha,
            onDrawerSortAlphaChange = { on ->
                drawerSortAlpha = on
                SettingsStore.setDrawerSortAlpha(activity, on)
            },
            drawerRecent = drawerRecent,
            onDrawerRecentChange = { on ->
                drawerRecent = on
                SettingsStore.setDrawerRecentVisible(activity, on)
            },
            onColumnsChange = { columns = it; SettingsStore.setGridColumns(activity, it, landscape) },
            onGridRowsChange = { gridRows = it; SettingsStore.setGridRows(activity, it, landscape) },
            onDrawerColumnsChange = { drawerColumns = it; SettingsStore.setDrawerColumns(activity, it, landscape) },
            onClockVisibleChange = { clockVisible = it; SettingsStore.setClockVisible(activity, it, landscape) },
            doubleTapLock = doubleTapLock,
            onDoubleTapLockChange = { on ->
                doubleTapLock = on
                SettingsStore.setDoubleTapLock(activity, on)
                if (on && !ScreenLockService.isEnabled()) {
                    android.widget.Toast.makeText(activity, "設定 > ユーザー補助 で「Ethereal 画面ロック」を有効にして", android.widget.Toast.LENGTH_LONG).show()
                    runCatching {
                        activity.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        )
                    }
                }
            },
            onSearchVisibleChange = { searchVisible = it; SettingsStore.setSearchVisible(activity, it, landscape) },
            onHomeLabelsVisibleChange = { homeLabelsVisible = it; SettingsStore.setHomeLabelsVisible(activity, it, landscape) },
            onDrawerLabelsVisibleChange = { drawerLabelsVisible = it; SettingsStore.setDrawerLabelsVisible(activity, it) },
            onIconScaleChange = { iconScale = it; SettingsStore.setIconScale(activity, it, landscape) },
            onWidgetPaddingChange = { widgetPadding = it; SettingsStore.setWidgetPadding(activity, it, landscape) },
            onSubgridStepChange = { subgridStep = it; SettingsStore.setSubgridStep(activity, it, landscape) },
            backupMsg = backupMsg,
            onBackup = { exportLauncher.launch("ethereal-backup.json") },
            onRestore = { importLauncher.launch(arrayOf("application/json")) },
            updateVersion = updateInfo?.version,
            updateBusy = updateBusy,
            updateChecking = updateCheckBusy,
            updateStatusMsg = updateCheckMsg,
            onCheckUpdate = {
                if (!updateCheckBusy) {
                    updateCheckBusy = true
                    updateCheckMsg = null
                    scope.launch {
                        val ver = currentVersion()
                        val res = withContext(Dispatchers.IO) { UpdateChecker.checkDetailed(ver) }
                        updateCheckBusy = false
                        when (res.status) {
                            UpdateStatus.AVAILABLE -> {
                                updateInfo = res.info
                                // 「×」で閉じた後でも設定から再確認したらバナーを復活させる
                                SettingsStore.setDismissedUpdateVersion(activity, "")
                                updateMsg = null
                                updateCheckMsg = "新しいバージョン v${res.info?.version} があります"
                            }
                            UpdateStatus.UP_TO_DATE -> updateCheckMsg = "最新版です (v$ver)"
                            UpdateStatus.FAILED -> updateCheckMsg = "確認失敗（通信エラー）"
                        }
                    }
                }
            },
            onUpdate = startUpdate,
            onDismiss = { settingsOpen = false }
        )
    }

    // ウィジェットピッカー（プレビュー付き）
    if (pickerOpen) {
        val pm = activity.packageManager
        var pickerQuery by remember { mutableStateOf("") }
        // アプリごとにグループ化して見出しを付ける
        // (debug/release 等でパッケージが分かれていても同じアプリ名なら1グループにまとめる)
        val groups = remember(pickerOpen) {
            widgetManager.providers()
                .groupBy { it.provider.packageName }
                .map { (pkg, list) ->
                    val appLabel = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                    Triple(pkg, appLabel, list.sortedBy { safeWidgetLabel(it, pm) })
                }
                .groupBy { it.second }
                .map { (appLabel, members) ->
                    Triple(members.first().first, appLabel, members.flatMap { it.third })
                }
                .sortedBy { it.second.lowercase() }
        }
        val q = pickerQuery.trim()
        val qt = SearchUtil.tokens(q)
        val filtered = if (q.isEmpty()) groups else groups.mapNotNull { (pkg, appLabel, list) ->
            val l2 = list.filter {
                SearchUtil.matches(appLabel, qt) || SearchUtil.matches(safeWidgetLabel(it, pm), qt)
            }
            if (l2.isEmpty()) null else Triple(pkg, appLabel, l2)
        }
        DarkDialog(
            title = "ウィジェットを追加",
            onDismiss = { pickerOpen = false },
            maxWidth = 560.dp,
            buttons = {
                DialogTextButton("キャンセル", onClick = { pickerOpen = false })
            }
        ) {
            DarkSearchField(
                value = pickerQuery,
                onValueChange = { pickerQuery = it },
                placeholder = "アプリ・ウィジェットを検索",
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
            if (filtered.isEmpty()) {
                Text(
                    if (q.isEmpty()) "ウィジェットが見つからなかった" else "「$q」に一致するウィジェットはない",
                    color = DDim,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filtered.forEach { (pkg, appLabel, list) ->
                        // 同じラベルのウィジェットが複数パッケージにまたがる場合だけパッケージ名を添える
                        val dupLabels = list.groupingBy { safeWidgetLabel(it, pm) }
                            .eachCount().filterValues { it > 1 }.keys
                        item(key = "header/$pkg", span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "$appLabel (${list.size})",
                                color = DAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        items(list, key = { it.provider.flattenToString() + "/" + safeWidgetLabel(it, pm) }) { info ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clickable {
                                        pickerOpen = false
                                        startBind(info)
                                    }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(Modifier.fillMaxWidth().height(96.dp)) {
                                    WidgetPreviewCard(info, activity, 140, 90)
                                }
                                Text(
                                    safeWidgetLabel(info, pm).let { lbl ->
                                        if (lbl in dupLabels) "$lbl (${info.provider.packageName})" else lbl
                                    },
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // フォルダの中身ダイアログ
    openFolderRef?.let { (sc, id) ->
        val folders = if (sc == "home") homeFolders else drawerFolders
        val folder = folders.firstOrNull { it.id == id }
        if (folder != null) {
            FolderDialog(
                folder = folder,
                allApps = visibleApps,
                ctx = activity,
                onSetMembers = { keys ->
                    // 既存メンバーの順序を保ち、新しく足された分は末尾へ
                    val ordered = folder.keys.filter { it in keys } + keys.filter { it !in folder.keys }
                    FolderStore.setMembers(activity, sc, id, ordered)
                    if (sc == "home") keys.forEach { Favorites.setFavorite(activity, it, true) }
                    favTick++
                    folderTick++
                },
                onReorderMembers = { keys ->
                    FolderStore.setMembers(activity, sc, id, keys)
                    folderTick++
                },
                onRename = { name ->
                    FolderStore.rename(activity, sc, id, name)
                    folderTick++
                },
                onDelete = {
                    FolderStore.delete(activity, sc, id)
                    folderTick++
                    openFolderRef = null
                },
                onLaunch = { app ->
                    AppRepository.launch(activity, app)
                    openFolderRef = null
                    if (sc == "drawer") {
                        drawerOpen = false
                        query = ""
                        drawerEdit = false
                    }
                },
                onClose = { openFolderRef = null }
            )
        }
    }

    // アプリをフォルダへ割り当てるダイアログ
    assignTarget?.let { sel ->
        val sc = sel.scope
        val key = sel.app.component.flattenToString()
        val folders = if (sc == "home") homeFolders else drawerFolders
        val current = FolderStore.folderOf(folders, key)?.id
        FolderAssignDialog(
            scopeLabel = if (sc == "home") "ホーム" else "ドロワー",
            folders = folders,
            currentFolderId = current,
            onAssign = { fid ->
                FolderStore.assign(activity, sc, key, fid)
                if (sc == "home") Favorites.setFavorite(activity, key, true)
                favTick++
                folderTick++
                assignTarget = null
            },
            onCreateNew = { name ->
                if (sc == "home") Favorites.setFavorite(activity, key, true)
                FolderStore.create(activity, sc, name, listOf(key))
                favTick++
                folderTick++
                assignTarget = null
            },
            onRemove = {
                FolderStore.removeKeyFromAll(activity, sc, key)
                folderTick++
                assignTarget = null
            },
            onDismiss = { assignTarget = null }
        )
    }

    // ホームメニューから「フォルダを作成」→ アプリ選択
    pickAppsForFolder?.let { sc ->
        AppMultiSelectDialog(
            title = "フォルダに入れるアプリを選択",
            apps = visibleApps,
            onConfirm = { keys ->
                pickAppsForFolder = null
                if (keys.isNotEmpty()) folderNamePending = sc to keys.toList()
            },
            onDismiss = { pickAppsForFolder = null }
        )
    }

    // フォルダ名入力 → 作成（ドロワー編集モードの選択アプリからもここへ来る）
    folderNamePending?.let { (sc, keys) ->
        InputDialog(
            title = "新しいフォルダ名",
            label = "フォルダ名",
            onConfirm = { name ->
                if (sc == "home") keys.forEach { Favorites.setFavorite(activity, it, true) }
                FolderStore.create(activity, sc, name, keys)
                favTick++
                folderTick++
                if (sc == "drawer") editSelected = emptySet()
                folderNamePending = null
            },
            onDismiss = { folderNamePending = null }
        )
    }
}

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
fun AppCell(
    app: AppEntry,
    onLongPress: (AppEntry) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    showLabel: Boolean = true,
    scale: Int = 1,
    selectable: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    maxIconDp: Int = 0,
    interactive: Boolean = true,
    longPressToggles: Boolean = true
) {
    val idx = (scale - SettingsStore.MIN_ICON_SCALE).coerceIn(0, 6)
    val baseIcon = listOf(22, 28, 36, 44, 52, 62, 72)[idx]
    val iconDp = if (maxIconDp > 0) baseIcon.coerceAtMost(maxIconDp) else baseIcon
    val compact = iconDp <= 32
    val labelSp = listOf(8, 8.5f, 9, 10, 11, 12, 13)[idx].toFloat()
    val padV = if (compact) 1.dp else 4.dp
    val labelTopPad = if (compact) 1.dp else 4.dp
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.88f else 1f, label = "appPress")
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth()) {
        val clickModifier = if (interactive) {
            Modifier.fillMaxWidth().combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { if (selectable) onToggleSelect() else onLaunch(app) },
                onLongClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    if (selectable) {
                        if (longPressToggles) onToggleSelect()
                    } else onLongPress(app)
                }
            )
        } else {
            Modifier.fillMaxWidth()
        }
        Column(
            clickModifier.padding(vertical = padV).scale(pressScale),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val bmp = remember(app.component) { AppRepository.iconBitmap(app, 128) }
            Image(bitmap = bmp, contentDescription = app.label, modifier = Modifier.size(iconDp.dp))
            if (showLabel) {
                Text(
                    app.label,
                    color = Color.White,
                    fontSize = labelSp.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, 1.5f), blurRadius = 4f)),
                    modifier = Modifier.padding(top = labelTopPad)
                )
            }
        }
        if (selectable) {
            Icon(
                if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (selected) "選択済み" else "未選択",
                tint = if (selected) Color(0xFF7FE3EE) else Color.White.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.TopEnd).size(22.dp)
            )
        }
    }
}

@Composable
fun FolderCell(
    folder: AppFolder,
    appsByKey: Map<String, AppEntry>,
    onOpen: () -> Unit,
    showLabel: Boolean = true,
    scale: Int = 1,
    maxIconDp: Int = 0,
    interactive: Boolean = true
) {
    val idx = (scale - SettingsStore.MIN_ICON_SCALE).coerceIn(0, 6)
    val baseIcon = listOf(22, 28, 36, 44, 52, 62, 72)[idx]
    val iconDp = if (maxIconDp > 0) baseIcon.coerceAtMost(maxIconDp) else baseIcon
    val compact = iconDp <= 32
    val labelSp = listOf(8, 8.5f, 9, 10, 11, 12, 13)[idx].toFloat()
    val folderBoxDp = if (compact) iconDp + 6 else iconDp + 12
    val miniDp = (folderBoxDp * 0.38f).toInt().coerceIn(8, 20)
    val padV = if (compact) 1.dp else 4.dp
    val labelTopPad = if (compact) 1.dp else 4.dp
    val members = folder.keys.mapNotNull { appsByKey[it] }.take(4)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.88f else 1f, label = "folderPress")
    Column(
        (if (interactive) Modifier.fillMaxWidth().clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onOpen
        ) else Modifier.fillMaxWidth())
            .padding(vertical = padV).scale(pressScale),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(folderBoxDp.dp).background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(if (compact) 8.dp else 14.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (members.isEmpty()) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size((iconDp * 0.7f).dp))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)) {
                        members.take(2).forEach { MiniAppIcon(it, miniDp) }
                    }
                    if (members.size > 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)) {
                            members.drop(2).forEach { MiniAppIcon(it, miniDp) }
                        }
                    }
                }
            }
        }
        if (showLabel) {
            Text(
                folder.name,
                color = Color.White,
                fontSize = labelSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, 1.5f), blurRadius = 4f)),
                modifier = Modifier.padding(top = labelTopPad)
            )
        }
    }
}

@Composable
private fun MiniAppIcon(app: AppEntry, sizeDp: Int = 20) {
    val bmp = remember(app.component) { AppRepository.iconBitmap(app, 64) }
    Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(sizeDp.dp))
}

@Composable
fun AppDialog(
    app: AppEntry,
    onDismiss: () -> Unit,
    ctx: Context,
    onHide: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMoveFolder: () -> Unit,
    inDock: Boolean = false,
    onToggleDock: () -> Unit = {},
    scopeLabel: String
) {
    val accent = Color(0xFF3FB8C9)
    ScrimDialog(onDismiss = onDismiss) {
        Surface(
            Modifier.widthIn(max = 380.dp).fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF12171C),
            contentColor = Color.White,
            shadowElevation = 16.dp
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                // ヘッダー: アイコン + アプリ名
                Row(
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val iconBmp = remember(app.component) {
                        runCatching { AppRepository.iconBitmap(app, 108) }.getOrNull()
                    }
                    if (iconBmp != null) {
                        Image(
                            bitmap = iconBmp,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Text(
                        app.label,
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 14.dp).weight(1f)
                    )
                }
                val shortcuts by produceState(initialValue = emptyList<AppShortcut>(), app.component.packageName) {
                    value = withContext(Dispatchers.IO) {
                        ShortcutsHelper.shortcuts(ctx, app.component.packageName)
                    }
                }
                if (shortcuts.isNotEmpty()) {
                    Text(
                        "ショートカット",
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                    )
                    shortcuts.forEach { sc ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    ShortcutsHelper.launch(ctx, app.component.packageName, sc.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bmp = remember(sc.id) { sc.icon?.let { runCatching { it.toBitmap(72, 72).asImageBitmap() }.getOrNull() } }
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)))
                            }
                            Text(
                                sc.label,
                                color = Color.White,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(start = if (bmp != null) 12.dp else 0.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f), modifier = Modifier.padding(vertical = 4.dp))
                }
                AppDialogRow(Icons.Default.Home, if (isFavorite) "ホームから外す" else "ホームに追加", accent) { onToggleFavorite(); onDismiss() }
                AppDialogRow(Icons.Default.Dock, if (inDock) "ドックから外す" else "ドックに追加", accent) { onToggleDock(); onDismiss() }
                AppDialogRow(Icons.Default.DriveFileMove, "${scopeLabel}のフォルダへ移動", accent) { onMoveFolder(); onDismiss() }
                AppDialogRow(Icons.Default.Info, "アプリ情報", accent) { AppRepository.openAppInfo(ctx, app); onDismiss() }
                AppDialogRow(Icons.Default.VisibilityOff, "非表示にする", accent) { onHide(); onDismiss() }
                AppDialogRow(Icons.Default.Delete, "アンインストール", Color(0xFFE57373)) { AppRepository.uninstall(ctx, app); onDismiss() }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(end = 12.dp)) {
                    Text("閉じる", color = Color.White.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun AppDialogRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
    }
}

/** 時計/日付タップでシステムの時計アプリを開く（無ければアラーム画面のIntentで代用） */
private fun openClockApp(ctx: Context) {
    val launch = ctx.packageManager.getLaunchIntentForPackage("com.android.deskclock")
        ?: Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
    runCatching { ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
