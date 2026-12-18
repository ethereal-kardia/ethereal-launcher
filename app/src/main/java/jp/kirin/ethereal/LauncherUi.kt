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
    val settings = rememberLauncherSettingsState(activity, landscape)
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
                settings.reload()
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
            drawerSwipeEnabled = settings.drawerSwipeEnabled,
            homeDrop = homeDrop,
            onLongPress = { selected = SelectedApp(it, "home") },
            columns = settings.columns,
            rows = settings.gridRows,
            pages = settings.homePages,
            landscape = landscape,
            dockKeys = dockKeys,
            dockRows = settings.dockRows,
            dockThickness = settings.dockThickness,
            dockPosPortrait = settings.dockPosPortrait,
            dockPosLandscape = settings.dockPosLandscape,
            dockScrollWith = settings.dockScrollWith,
            onDockThicknessPreview = { settings.previewDockThickness(it) },
            onDockThicknessCommit = { settings.commitDockThickness() },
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
            clockVisible = settings.clockVisible,
            searchVisible = settings.searchVisible,
            labelsVisible = settings.homeLabelsVisible,
            iconScale = settings.iconScale,
            widgetPadding = settings.widgetPadding,
            subgridStep = settings.subgridStep,
            onHideClock = {
                settings.updateClockVisible(false)
                android.widget.Toast.makeText(activity, "時計を非表示にしました（設定のホームから戻せます）", android.widget.Toast.LENGTH_SHORT).show()
            },
            onHideSearch = {
                settings.updateSearchVisible(false)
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
                if (settings.homePages < SettingsStore.MAX_HOME_PAGES) {
                    settings.updateHomePages(settings.homePages + 1)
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
            sortAlpha = settings.drawerSortAlpha,
            showRecent = settings.drawerRecent,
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
            columns = settings.drawerColumns,
            labelsVisible = settings.drawerLabelsVisible,
            recentApps = recentApps,
            iconScale = settings.iconScale,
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
        if (settings.homePages <= 1) return false
        val snap = HomeOverviewBus.snapshot ?: return false
        val last = settings.homePages - 1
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
            homePages = settings.homePages,
            maxHomePages = SettingsStore.MAX_HOME_PAGES,
            onAddHomePage = {
                if (settings.homePages < SettingsStore.MAX_HOME_PAGES) {
                    settings.updateHomePages(settings.homePages + 1)
                    android.widget.Toast.makeText(activity, "ページを追加した (${settings.homePages}/${SettingsStore.MAX_HOME_PAGES})", android.widget.Toast.LENGTH_SHORT).show()
                }
                homeMenuOpen = false
            },
            onRemoveHomePage = {
                if (settings.homePages > 1) {
                    if (lastPageHasItems()) {
                        android.widget.Toast.makeText(activity, "最後のページにアプリかウィジェットがあります。先に移動するか削除してください", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        settings.updateHomePages(settings.homePages - 1)
                        android.widget.Toast.makeText(activity, "最後のページを削除した (${settings.homePages})", android.widget.Toast.LENGTH_SHORT).show()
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
            columns = settings.columns,
            gridRows = settings.gridRows,
            drawerColumns = settings.drawerColumns,
            clockVisible = settings.clockVisible,
            searchVisible = settings.searchVisible,
            homeLabelsVisible = settings.homeLabelsVisible,
            drawerLabelsVisible = settings.drawerLabelsVisible,
            iconScale = settings.iconScale,
            widgetPadding = settings.widgetPadding,
            subgridStep = settings.subgridStep,
            homePages = settings.homePages,
            dockRows = settings.dockRows,
            dockThickness = settings.dockThickness,
            dockPosPortrait = settings.dockPosPortrait,
            dockPosLandscape = settings.dockPosLandscape,
            dockScrollWith = settings.dockScrollWith,
            onHomePagesChange = {
                if (it < settings.homePages && lastPageHasItems()) {
                    android.widget.Toast.makeText(activity, "最後のページにアプリかウィジェットがあります。先に移動するか削除してください", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    settings.updateHomePages(it)
                }
            },
            onDockRowsChange = { settings.updateDockRows(it) },
            onDockThicknessReset = { settings.resetDockThickness() },
            onDockPosPortraitChange = { settings.updateDockPosPortrait(it) },
            onDockPosLandscapeChange = { settings.updateDockPosLandscape(it) },
            onDockScrollWithChange = { settings.updateDockScrollWith(it) },
            drawerSwipeEnabled = settings.drawerSwipeEnabled,
            onDrawerSwipeEnabledChange = { on ->
                settings.updateDrawerSwipeEnabled(on)
                if (!on) drawerPull = 0f
            },
            drawerSortAlpha = settings.drawerSortAlpha,
            onDrawerSortAlphaChange = { settings.updateDrawerSortAlpha(it) },
            drawerRecent = settings.drawerRecent,
            onDrawerRecentChange = { settings.updateDrawerRecent(it) },
            onColumnsChange = { settings.updateColumns(it) },
            onGridRowsChange = { settings.updateGridRows(it) },
            onDrawerColumnsChange = { settings.updateDrawerColumns(it) },
            onClockVisibleChange = { settings.updateClockVisible(it) },
            doubleTapLock = settings.doubleTapLock,
            onDoubleTapLockChange = { on ->
                settings.updateDoubleTapLock(on)
                if (on && !ScreenLockService.isEnabled()) {
                    android.widget.Toast.makeText(activity, "設定 > ユーザー補助 で「Ethereal 画面ロック」を有効にして", android.widget.Toast.LENGTH_LONG).show()
                    runCatching {
                        activity.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        )
                    }
                }
            },
            onSearchVisibleChange = { settings.updateSearchVisible(it) },
            onHomeLabelsVisibleChange = { settings.updateHomeLabelsVisible(it) },
            onDrawerLabelsVisibleChange = { settings.updateDrawerLabelsVisible(it) },
            onIconScaleChange = { settings.updateIconScale(it) },
            onWidgetPaddingChange = { settings.updateWidgetPadding(it) },
            onSubgridStepChange = { settings.updateSubgridStep(it) },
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


