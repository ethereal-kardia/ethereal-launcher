package jp.kirin.ethereal

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EtherealApp(
    apps: List<AppEntry>,
    homeReset: Int,
    resumeTick: Int,
    activity: Context,
    widgetManager: WidgetHostManager,
    widgetConfigureResult: Pair<Int, Int>? = null,
    shortcutTick: Int = 0,
    onReloadApps: () -> Unit = {}
) {
    val drawerOpenState = rememberSaveable { mutableStateOf(false) }; var drawerOpen by drawerOpenState
    // ホームの上スワイプ中にドロワーを指へ追従させる進捗（0..1）
    val drawerPullState = remember { mutableFloatStateOf(0f) }; var drawerPull by drawerPullState
    // ドロワーから長押しドラッグでホーム配置中（ドロワーを透過させつつマウント維持してジェスチャを生かす）
    var drawerDragGhost by remember { mutableStateOf<DrawerDragGhost?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootWidth by remember { mutableFloatStateOf(0f) }
    // ホームの検索バーから開いたときだけ検索欄にフォーカスしてキーボードを出す
    var drawerFocusSearch by remember { mutableStateOf(false) }
    val queryState = rememberSaveable { mutableStateOf("") }; var query by queryState
    val selectedState = remember { mutableStateOf<SelectedApp?>(null) }; var selected by selectedState
    // 縦向き/横向きでレイアウトプロファイル（列数・行数・アイコンサイズ・ページ数・ドック・中身すべて）を完全独立保存する
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val settings = rememberLauncherSettingsState(activity, landscape)
    val widgetTickState = remember { mutableIntStateOf(0) }; var widgetTick by widgetTickState
    // widgetTick・向きが変わるたびに該当向きのホストビュー一覧を取り直す
    val widgetViews = remember(widgetTick, resumeTick, landscape) { widgetManager.views(landscape) }
    val pickerOpenState = remember { mutableStateOf(false) }; var pickerOpen by pickerOpenState
    val pendingIdState = rememberSaveable { mutableIntStateOf(-1) }
    // 追加直後に「長押しドラッグで配置」待ちになっているウィジェットID（置き場所確定まで浮かせて他要素を動かさない）
    val pendingNewWidgetState = rememberSaveable { mutableStateOf<Int?>(null) }; var pendingNewWidget by pendingNewWidgetState
    // 設定（SettingsStore に永続化）
    val settingsOpenState = remember { mutableStateOf(false) }; var settingsOpen by settingsOpenState
    // ドロワー表示中は暗背景固定のため白アイコン、ホームではユーザー設定（白/黒/自動）を即反映
    LaunchedEffect(settings.systemBarStyle, drawerOpen, drawerDragGhost != null) {
        val effectiveBar = if (drawerOpen && drawerDragGhost == null) SettingsStore.SYSTEM_BAR_LIGHT_ICONS else settings.systemBarStyle
        (activity as? MainActivity)?.applySystemBarStyle(effectiveBar)
    }
    val dockTickState = remember { mutableIntStateOf(0) }; var dockTick by dockTickState
    val activeDockPos = if (landscape) settings.dockPosLandscape else settings.dockPosPortrait
    val totalDockSlots = settings.dockRows * settings.dockSlots
    val dockSlots = remember(dockTick, totalDockSlots, landscape) { DockStore.slots(activity, totalDockSlots, landscape) }
    val dockKeys = remember(dockTick, landscape) { DockStore.list(activity, landscape) }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    val dockPickerOpenState = remember { mutableStateOf(false) }; var dockPickerOpen by dockPickerOpenState
    val startBind = rememberWidgetBindStarter(
        activity = activity,
        widgetManager = widgetManager,
        pendingIdState = pendingIdState,
        pendingNewWidgetState = pendingNewWidgetState,
        widgetTickState = widgetTickState,
        landscape = landscape,
        widgetConfigureResult = widgetConfigureResult
    )
    // 非表示アプリ（AppVisibility の保存集合でフィルタ）とアイコン個別カスタマイズ
    val refreshTickState = remember { mutableIntStateOf(0) }; var refreshTick by refreshTickState
    val hidden = remember(refreshTick) { AppVisibility.hiddenKeys(activity) }
    val itemCustom = remember(refreshTick) { ItemCustomStore.snapshot(activity) }
    val visibleApps = remember(apps, hidden) { apps.filter { !hidden.contains(it.component.flattenToString()) } }
    val appsByKey = remember(visibleApps) { visibleApps.associateBy { it.component.flattenToString() } }
    val hiddenDialogOpenState = remember { mutableStateOf(false) }; var hiddenDialogOpen by hiddenDialogOpenState
    val homeMenuOpenState = remember { mutableStateOf(false) }; var homeMenuOpen by homeMenuOpenState

    // 最近使ったアプリ（ドロワーを開くたびに読み直す）
    var recentKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) recentKeys = RecentStore.list(activity)
    }
    val recentApps = remember(visibleApps, recentKeys) {
        recentKeys.mapNotNull { k -> visibleApps.firstOrNull { it.component.flattenToString() == k } }
    }

    // フォルダ（ドロワー / ホーム）
    val folderTickState = remember { mutableIntStateOf(0) }; var folderTick by folderTickState
    val drawerFolders = remember(folderTick) { FolderStore.list(activity, "drawer") }
    val homeFolders = remember(folderTick, landscape) { FolderStore.list(activity, FolderStore.homeScope(landscape)) }
    val linkedDrawerFolderIds = remember(folderTick, landscape) { FolderStore.homeLinkedDrawerIds(activity, landscape) }
    val linkedDrawerFolders = remember(drawerFolders, linkedDrawerFolderIds) {
        drawerFolders.filter { it.id in linkedDrawerFolderIds }
    }
    val openFolderRefState = remember { mutableStateOf<Pair<String, Long>?>(null) }; var openFolderRef by openFolderRefState
    val assignTargetState = remember { mutableStateOf<SelectedApp?>(null) }; var assignTarget by assignTargetState
    val pickAppsForFolderState = remember { mutableStateOf<String?>(null) }; var pickAppsForFolder by pickAppsForFolderState
    val folderNamePendingState = remember { mutableStateOf<Pair<String, List<String>>?>(null) }; var folderNamePending by folderNamePendingState
    val drawerEditState = remember { mutableStateOf(false) }; var drawerEdit by drawerEditState
    val editSelectedState = remember { mutableStateOf<Set<String>>(emptySet()) }; var editSelected by editSelectedState

    // ホーム固定アプリ（初期状態は空。ドロワーから追加したアプリだけ並ぶ）
    val favTickState = remember { mutableIntStateOf(0) }; var favTick by favTickState
    val favKeys = remember(favTick, landscape) { Favorites.list(activity, landscape) }
    LaunchedEffect(Unit) {
        if (!SettingsStore.drawerIconSeeded(activity)) {
            SettingsStore.setDrawerIconSeeded(activity, true)
            val key = AppRepository.DRAWER_ACTION_KEY
            if (!Favorites.list(activity, false).contains(key) && !DockStore.list(activity, false).contains(key)) {
                Favorites.setFavorite(activity, key, true, false)
                favTick++
            }
        }
    }
    // ドックから引き出したアイコンの着地リクエスト（ホーム側で指の位置に着地させる）
    var homeDrop by remember { mutableStateOf<HomeDropRequest?>(null) }
    var homeDropSerial by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // 設定のバックアップ/復元（SAF・I/Oはバックグラウンドで実行）
    var backupMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(settingsOpen) { if (!settingsOpen) backupMsg = null }
    val (launchBackup, launchRestore) = rememberBackupLaunchers(
        activity = activity,
        scope = scope,
        onBackupMsg = { backupMsg = it },
        onRestored = {
            settings.reload()
            refreshTick++
            favTick++
            folderTick++
            dockTick++
        }
    )

    val homeFolderKeys = remember(homeFolders) { homeFolders.flatMap { it.keys }.toSet() }
    val homeApps = remember(visibleApps, favKeys, homeFolderKeys) {
        favKeys.filter { !homeFolderKeys.contains(it) }
            .mapNotNull { k -> visibleApps.firstOrNull { it.component.flattenToString() == k } }
    }

    // Backキー: 一番上のレイヤーから順に閉じる。ホーム本体にいるときは消費して MainActivity.finish()（ランチャー終了）を防ぐ
    BackHandler(enabled = true) {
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
            drawerEdit -> { drawerEdit = false; editSelected = emptySet() }
            drawerOpen -> { drawerOpen = false; query = "" }
            else -> { /* ホーム画面ルートでの戻るジェスチャ/Backキーによるランチャー終了を防ぐ */ }
        }
    }

    // 自動アップデート: 起動時に GitHub Releases を確認
    val updateInfoState = remember { mutableStateOf<UpdateInfo?>(null) }; var updateInfo by updateInfoState
    val updateBusyState = remember { mutableStateOf(false) }; var updateBusy by updateBusyState
    val updateMsgState = remember { mutableStateOf<String?>(null) }; var updateMsg by updateMsgState
    val updateCheckBusyState = remember { mutableStateOf(false) }; var updateCheckBusy by updateCheckBusyState
    val updateCheckMsgState = remember { mutableStateOf<String?>(null) }; var updateCheckMsg by updateCheckMsgState
    val dState = remember {
        LauncherDialogHostState(
            selectedState, hiddenDialogOpenState, homeMenuOpenState,
            dockPickerOpenState, settingsOpenState, pickerOpenState, openFolderRefState,
            assignTargetState, pickAppsForFolderState, folderNamePendingState, drawerOpenState,
            drawerPullState, queryState, drawerEditState, editSelectedState,
            refreshTickState, favTickState, folderTickState, dockTickState,
            updateInfoState, updateBusyState, updateMsgState, updateCheckBusyState, updateCheckMsgState
        )
    }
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
                val file = try { withContext(Dispatchers.IO) { UpdateChecker.download(activity, info.url) } } finally { updateBusy = false }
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
    var lastAutoUpdateCheckMs by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(resumeTick) {
        val now = System.currentTimeMillis()
        // 6時間クールダウン（通信失敗時は消費せずオンライン復帰後に再試行）
        if (now - lastAutoUpdateCheckMs >= 6L * 60L * 60L * 1000L) {
            val res = withContext(Dispatchers.IO) { UpdateChecker.checkDetailed(currentVersion()) }
            if (res.status != UpdateStatus.FAILED) {
                lastAutoUpdateCheckMs = now
                updateInfo = res.info?.takeIf { it.version != SettingsStore.dismissedUpdateVersion(activity) }
            }
        }
        // 失敗メッセージは再表示時にリセットして再試行可能に
        updateMsg = null
    }

    LaunchedEffect(homeReset) {
        if (homeReset > 0) {
            val anyOpen = drawerOpen || settingsOpen || homeMenuOpen || pickerOpen || hiddenDialogOpen || dockPickerOpen || openFolderRef != null || selected != null || assignTarget != null || pickAppsForFolder != null || folderNamePending != null
            drawerOpen = false; drawerPull = 0f; drawerDragGhost = null; drawerFocusSearch = false; query = ""; selected = null
            drawerEdit = false; editSelected = emptySet(); settingsOpen = false; homeMenuOpen = false
            pickerOpen = false; hiddenDialogOpen = false; dockPickerOpen = false
            openFolderRef = null; assignTarget = null; pickAppsForFolder = null
            folderNamePending = null
            if (!anyOpen) { HomeOverviewBus.jumpRequest = 0; HomeOverviewBus.verticalJumpRequest = 0 }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalItemCustom provides itemCustom) {
    Box(Modifier.fillMaxSize().onGloballyPositioned {
        rootOrigin = it.boundsInRoot().topLeft
        rootWidth = it.size.width.toFloat()
    }) {
        // ホームは常に下に置いたままにして、スクロール位置/ページを保持する。
        HomeContent(
            apps = homeApps,
            folders = homeFolders,
            linkedDrawerFolders = linkedDrawerFolders,
            appsByKey = appsByKey,
            ctx = activity,
            onOpenDrawer = { drawerFocusSearch = false; drawerPull = 0f; drawerOpen = true },
            onOpenSearch = { drawerFocusSearch = true; drawerPull = 0f; drawerOpen = true },
            onDrawerPull = { f -> drawerPull = f },
            drawerSwipeEnabled = settings.drawerSwipeEnabled,
            homeDrop = homeDrop,
            onLongPress = { selected = SelectedApp(it, "home") },
            onItemCustomChanged = { refreshTick++ },
            columns = settings.columns,
            rows = settings.gridRows,
            pages = settings.homePages,
            verticalPages = settings.homeVerticalPages,
            landscape = landscape,
            dockVisible = settings.dockVisible,
            dockSlots = dockSlots,
            dockRows = settings.dockRows,
            dockSlotsPerRow = settings.dockSlots,
            dockThickness = settings.dockThickness,
            dockPosPortrait = settings.dockPosPortrait,
            dockPosLandscape = settings.dockPosLandscape,
            dockScrollWith = settings.dockScrollWith,
            dockLabelsVisible = settings.dockLabelsVisible,
            dockBgColor = settings.dockBgColor,
            dockBgAlpha = settings.dockBgAlpha,
            onDockThicknessPreview = { settings.previewDockThickness(it) },
            onDockThicknessCommit = { settings.commitDockThickness() },
            onDockSlotsChange = { newSlots -> DockStore.setSlots(activity, newSlots, landscape); dockTick++ },
            externalDockHover = settings.dockVisible && drawerDragGhost?.let { it.app != null && dockBounds?.contains(it.pos) == true } == true,
            onDockBoundsChange = { dockBounds = it },
            onDockDragOut = { key, pos ->
                // ドックから外してホームへ（Nova風: 指を離した場所にそのまま着地する）
                DockStore.setInDock(activity, key, false, landscape)
                Favorites.setFavorite(activity, key, true, landscape)
                FolderStore.removeKeyFromAll(activity, FolderStore.homeScope(landscape), key); HomeLayoutStore.clear(activity, "app:$key", landscape)
                homeDropSerial += 1
                homeDrop = HomeDropRequest("app:$key", pos, homeDropSerial)
                dockTick++; favTick++; folderTick++
            },
            onDropOnItem = { draggedKey, targetItemKey ->
                // ホームのアイコンを別のアイコンに重ねたらフォルダ作成、フォルダに重ねたらそのフォルダへ追加（Nova風）
                val homeScope = FolderStore.homeScope(landscape)
                if (targetItemKey.startsWith("folder:")) {
                    val fid = targetItemKey.removePrefix("folder:").toLongOrNull()
                    Favorites.setFavorite(activity, draggedKey, true, landscape)
                    FolderStore.removeKeyFromAll(activity, homeScope, draggedKey)
                    if (fid != null) FolderStore.assign(activity, homeScope, draggedKey, fid)
                } else if (targetItemKey.startsWith("dfolder:")) {
                    val fid = targetItemKey.removePrefix("dfolder:").toLongOrNull()
                    if (fid != null) {
                        FolderStore.assign(activity, "drawer", draggedKey, fid)
                        Favorites.setFavorite(activity, draggedKey, false, landscape)
                        HomeLayoutStore.clear(activity, "app:$draggedKey", landscape)
                    }
                } else {
                    val targetKey = targetItemKey.removePrefix("app:")
                    if (targetKey.isNotBlank() && targetKey != draggedKey) {
                        // フォルダは重ねた相手（target）の位置を引き継ぐ（左上へ飛ばさない）
                        val pos = HomeLayoutStore.position(activity, "app:$targetKey", landscape)
                        Favorites.setFavorite(activity, draggedKey, true, landscape)
                        Favorites.setFavorite(activity, targetKey, true, landscape)
                        val created = FolderStore.create(activity, homeScope, "フォルダ", listOf(draggedKey, targetKey))
                        // Nova風: 作った直後にフォルダを開いて中身を確認・名前変更できるように
                        openFolderRef = "home" to created.id
                        pos?.let { HomeLayoutStore.setPosition(activity, "folder:${created.id}", it.first, it.second, landscape) }
                        HomeLayoutStore.clear(activity, "app:$draggedKey", landscape)
                        HomeLayoutStore.clear(activity, "app:$targetKey", landscape)
                    }
                }
                favTick++
                folderTick++
            },
            onAddToDock = { key, pos ->
                val b = dockBounds
                val placed = if (b != null) {
                    val slotIdx = dockSlotAtPoint(pos, b, dockIsHorizontal(activeDockPos), settings.dockRows, settings.dockSlots)
                    DockStore.placeAt(activity, key, slotIdx, totalDockSlots, landscape)
                } else { DockStore.setInDock(activity, key, true, landscape); true }
                if (!placed) {
                    android.widget.Toast.makeText(activity, "ドックがいっぱいです", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    Favorites.setFavorite(activity, key, false, landscape); FolderStore.removeKeyFromAll(activity, FolderStore.homeScope(landscape), key)
                    HomeLayoutStore.clear(activity, "app:$key", landscape); dockTick++; favTick++; folderTick++
                }
            },
            clockVisible = settings.clockVisible,
            searchVisible = settings.searchVisible,
            navBarVisible = settings.navBarVisible,
            systemBarStyle = settings.systemBarStyle,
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
            onNewWidgetPlaced = {
                val placedId = pendingNewWidget
                pendingNewWidget = null
                if (placedId != null) widgetManager.refreshWidget(placedId)
            },
            onCancelNewWidget = {
                pendingNewWidget?.let {
                    widgetManager.remove(it)
                    widgetTick++ // widgetViews を再取得して画面からも消す
                }
                pendingNewWidget = null
            },
            layoutResetTick = favTick,
            shortcutTick = shortcutTick,
            onAddWidget = { pickerOpen = true },
            onRemoveWidget = { id ->
                widgetManager.remove(id)
                widgetTick++
            },
            onWidgetsChanged = { widgetTick++ },
            onAddHomePage = {
                if (settings.homePages < SettingsStore.MAX_HOME_PAGES) {
                    settings.updateHomePages(settings.homePages + 1)
                }
            },
            onRemoveHomeApp = { key ->
                Favorites.setFavorite(activity, key, false, landscape)
                FolderStore.removeKeyFromAll(activity, FolderStore.homeScope(landscape), key)
                HomeLayoutStore.clear(activity, "app:$key", landscape)
                favTick++
                folderTick++
            },
            onRemoveHomeFolder = { sc, id ->
                if (sc == "drawer") {
                    FolderStore.setDrawerFolderOnHome(activity, id, false, landscape)
                    HomeLayoutStore.clear(activity, "dfolder:$id", landscape)
                } else {
                    FolderStore.delete(activity, FolderStore.homeScope(landscape), id)
                    HomeLayoutStore.clear(activity, "folder:$id", landscape)
                }
                folderTick++
            }
        )
        val closeDrawerReset = {
            drawerOpen = false; drawerPull = 0f; drawerDragGhost = null; drawerFocusSearch = false
            query = ""; drawerEdit = false; editSelected = emptySet()
        }
        LauncherDrawerLayer(
            activity = activity,
            apps = apps,
            visibleApps = visibleApps,
            drawerFolders = drawerFolders,
            appsByKey = appsByKey,
            hidden = hidden,
            recentApps = recentApps,
            settings = settings,
            refreshTick = refreshTick,
            drawerOpen = drawerOpen,
            drawerPull = drawerPull,
            drawerDragGhost = drawerDragGhost,
            rootOrigin = rootOrigin,
            rootWidth = rootWidth,
            dockBounds = if (settings.dockVisible) dockBounds else null,
            onAddHomePage = {
                if (settings.homePages < SettingsStore.MAX_HOME_PAGES) {
                    settings.updateHomePages(settings.homePages + 1)
                }
            },
            drawerFocusSearch = drawerFocusSearch,
            query = query,
            drawerEdit = drawerEdit,
            editSelected = editSelected,
            onQueryChange = { query = it },
            onClose = {
                drawerOpen = false; drawerFocusSearch = false; query = ""
                drawerEdit = false; editSelected = emptySet()
            },
            onLongPress = { selected = SelectedApp(it, "drawer") },
            onManageHidden = { hiddenDialogOpen = true },
            onOpenSettings = { settingsOpen = true },
            onToggleEdit = { drawerEdit = !drawerEdit; editSelected = emptySet() },
            onToggleSelect = { key -> editSelected = if (editSelected.contains(key)) editSelected - key else editSelected + key },
            onCreateFolderClick = { if (editSelected.isNotEmpty()) folderNamePending = "drawer" to editSelected.toList() },
            onHideApps = { keys ->
                val safe = keys.filter { k -> appsByKey[k]?.let { !AppRepository.isVirtualAction(it) && it.component.packageName != activity.packageName } ?: true }
                AppVisibility.setHiddenAll(activity, safe, true); refreshTick++; editSelected = emptySet()
            },
            onOpenFolder = { sc, folder -> openFolderRef = sc to folder.id },
            onFocusConsumed = { drawerFocusSearch = false },
            onAppDragToHome = { app, pos ->
                val key = app.component.flattenToString()
                val b = if (settings.dockVisible) dockBounds else null
                if (b != null && b.contains(pos)) {
                    val slotIdx = dockSlotAtPoint(pos, b, dockIsHorizontal(activeDockPos), settings.dockRows, settings.dockSlots)
                    if (!DockStore.placeAt(activity, key, slotIdx, totalDockSlots, landscape)) {
                        android.widget.Toast.makeText(activity, "ドックがいっぱいです", android.widget.Toast.LENGTH_SHORT).show()
                    } else { dockTick++; closeDrawerReset() }
                } else {
                    Favorites.setFavorite(activity, key, true, landscape)
                    FolderStore.removeKeyFromAll(activity, FolderStore.homeScope(landscape), key)
                    HomeLayoutStore.clear(activity, "app:$key", landscape)
                    homeDropSerial += 1
                    homeDrop = HomeDropRequest("app:$key", pos, homeDropSerial)
                    favTick++; folderTick++
                    closeDrawerReset()
                }
            },
            onFolderDragToHome = { folder, pos ->
                FolderStore.setDrawerFolderOnHome(activity, folder.id, true, landscape)
                HomeLayoutStore.clear(activity, "dfolder:${folder.id}", landscape)
                homeDropSerial += 1
                homeDrop = HomeDropRequest("dfolder:${folder.id}", pos, homeDropSerial)
                folderTick++
                closeDrawerReset()
            },
            onDragOutState = { drawerDragGhost = it }
        )
    }

    LauncherDialogs(
        activity = activity,
        apps = apps,
        visibleApps = visibleApps,
        appsByKey = appsByKey,
        hidden = hidden,
        favKeys = favKeys,
        dockKeys = dockKeys,
        homeFolders = homeFolders,
        drawerFolders = drawerFolders,
        settings = settings,
        widgetManager = widgetManager,
        backupMsg = backupMsg,
        scope = scope,
        dState = dState,
        currentVersion = ::currentVersion,
        onReloadApps = onReloadApps,
        onStartBind = startBind,
        onBackup = launchBackup,
        onRestore = launchRestore,
        onStartUpdate = startUpdate,
        resumeTick = resumeTick
    )
    }
}
