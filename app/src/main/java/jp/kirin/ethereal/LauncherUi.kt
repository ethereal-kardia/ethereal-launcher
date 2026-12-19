package jp.kirin.ethereal

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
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
    val drawerPullState = remember { mutableStateOf(0f) }; var drawerPull by drawerPullState
    // ドロワーから長押しドラッグでホーム配置中（ドロワーを透過させつつマウント維持してジェスチャを生かす）
    var drawerDragGhost by remember { mutableStateOf<DrawerDragGhost?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    // ホームの検索バーから開いたときだけ検索欄にフォーカスしてキーボードを出す
    var drawerFocusSearch by remember { mutableStateOf(false) }
    val queryState = rememberSaveable { mutableStateOf("") }; var query by queryState
    val selectedState = remember { mutableStateOf<SelectedApp?>(null) }; var selected by selectedState
    val widgetTickState = remember { mutableIntStateOf(0) }; var widgetTick by widgetTickState
    // widgetTick が変わるたびにホストビュー一覧を取り直す
    val widgetViews = remember(widgetTick, resumeTick) { widgetManager.views() }
    val pickerOpenState = remember { mutableStateOf(false) }; var pickerOpen by pickerOpenState
    val pendingIdState = rememberSaveable { mutableStateOf(-1) }
    // 追加した直後に「長押しドラッグで配置」待ちになっているウィジェットID。
    // 自動配置せず浮かせておき、ユーザーが置き場所を決めるまで他のアイコン/ウィジェットを動かさない。
    val pendingNewWidgetState = rememberSaveable { mutableStateOf<Int?>(null) }; var pendingNewWidget by pendingNewWidgetState
    // 設定（SettingsStore に永続化）
    val settingsOpenState = remember { mutableStateOf(false) }; var settingsOpen by settingsOpenState
    // 縦向き/横向きでレイアウトプロファイル（列数・行数・アイコンサイズ・ページ数・ドック等）を完全独立保存する
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val settings = rememberLauncherSettingsState(activity, landscape)
    // ドロワー表示中は暗背景固定のため白アイコン、ホームではユーザー設定（白/黒/自動）を即反映
    LaunchedEffect(settings.systemBarStyle, drawerOpen, drawerDragGhost != null) {
        val effectiveBar = if (drawerOpen && drawerDragGhost == null) SettingsStore.SYSTEM_BAR_LIGHT_ICONS else settings.systemBarStyle
        (activity as? MainActivity)?.applySystemBarStyle(effectiveBar)
    }
    val dockTickState = remember { mutableIntStateOf(0) }; var dockTick by dockTickState
    val activeDockPos = if (landscape) settings.dockPosLandscape else settings.dockPosPortrait
    val totalDockSlots = settings.dockRows * settings.dockSlots
    val dockSlots = remember(dockTick, totalDockSlots) { DockStore.slots(activity, totalDockSlots) }
    val dockKeys = remember(dockTick) { DockStore.list(activity) }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    val dockPickerOpenState = remember { mutableStateOf(false) }; var dockPickerOpen by dockPickerOpenState
    val startBind = rememberWidgetBindStarter(
        activity = activity,
        widgetManager = widgetManager,
        pendingIdState = pendingIdState,
        pendingNewWidgetState = pendingNewWidgetState,
        widgetTickState = widgetTickState,
        widgetConfigureResult = widgetConfigureResult
    )
    // 非表示アプリ（AppVisibility の保存集合でフィルタ）
    val refreshTickState = remember { mutableIntStateOf(0) }; var refreshTick by refreshTickState
    val hidden = remember(refreshTick) { AppVisibility.hiddenKeys(activity) }
    val visibleApps = remember(apps, hidden) { apps.filter { !hidden.contains(it.component.flattenToString()) } }
    val appsByKey = remember(visibleApps) { visibleApps.associateBy { it.component.flattenToString() } }
    val hiddenDialogOpenState = remember { mutableStateOf(false) }; var hiddenDialogOpen by hiddenDialogOpenState
    val homeMenuOpenState = remember { mutableStateOf(false) }; var homeMenuOpen by homeMenuOpenState
    // 「アイコン配置を自動整列に戻す」の確認ダイアログ（取り消し不可の操作なので確認を挟む）
    val confirmResetLayoutState = remember { mutableStateOf(false) }; var confirmResetLayout by confirmResetLayoutState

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
    val homeFolders = remember(folderTick) { FolderStore.list(activity, "home") }
    val linkedDrawerFolderIds = remember(folderTick) { FolderStore.homeLinkedDrawerIds(activity) }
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
    val favKeys = remember(favTick) { Favorites.list(activity) }
    LaunchedEffect(Unit) {
        if (!SettingsStore.drawerIconSeeded(activity)) {
            SettingsStore.setDrawerIconSeeded(activity, true)
            val key = AppRepository.DRAWER_ACTION_KEY
            if (!Favorites.list(activity).contains(key) && !DockStore.list(activity).contains(key)) {
                Favorites.setFavorite(activity, key, true)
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
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        activity.contentResolver.openOutputStream(uri)?.use { it.write(BackupManager.export(activity).toByteArray()) } != null
                    }.getOrDefault(false)
                }
                backupMsg = if (ok) "バックアップを保存した" else "バックアップ失敗"
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val data = runCatching {
                        activity.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                    data != null && BackupManager.importJson(activity, data)
                }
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
    }

    val homeFolderKeys = remember(homeFolders) { homeFolders.flatMap { it.keys }.toSet() }
    val homeApps = remember(visibleApps, favKeys, homeFolderKeys) {
        favKeys.filter { !homeFolderKeys.contains(it) }
            .mapNotNull { k -> visibleApps.firstOrNull { it.component.flattenToString() == k } }
    }

    // Backキー: 一番上のレイヤーから順に閉じる（ドロワーを開いたままアプリから出ないように）
    BackHandler(enabled = confirmResetLayout || settingsOpen || pickerOpen || hiddenDialogOpen || homeMenuOpen || dockPickerOpen || openFolderRef != null || assignTarget != null || pickAppsForFolder != null || folderNamePending != null || selected != null || drawerEdit || drawerOpen) {
        when {
            confirmResetLayout -> confirmResetLayout = false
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
            else -> { drawerOpen = false; query = "" }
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
            selectedState, hiddenDialogOpenState, homeMenuOpenState, confirmResetLayoutState,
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
    var lastAutoUpdateCheckMs by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(resumeTick) {
        val now = System.currentTimeMillis()
        // 6時間クールダウン（onResumeのたびに未認証GitHub APIの60req/h制限を踏み抜かないため）
        if (now - lastAutoUpdateCheckMs >= 6L * 60L * 60L * 1000L) {
            lastAutoUpdateCheckMs = now
            val ver = currentVersion()
            updateInfo = withContext(Dispatchers.IO) { UpdateChecker.checkUpdate(ver) }
                ?.takeIf { it.version != SettingsStore.dismissedUpdateVersion(activity) }
        }
        // 失敗メッセージは再表示時にリセットして再試行可能に
        updateMsg = null
    }

    LaunchedEffect(homeReset) {
        if (homeReset > 0) {
            drawerOpen = false; drawerDragGhost = null; drawerFocusSearch = false; query = ""; selected = null
            drawerEdit = false; editSelected = emptySet(); settingsOpen = false; homeMenuOpen = false
            pickerOpen = false; hiddenDialogOpen = false; dockPickerOpen = false
            openFolderRef = null; assignTarget = null; pickAppsForFolder = null
            folderNamePending = null; confirmResetLayout = false
        }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.boundsInRoot().topLeft }) {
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
            columns = settings.columns,
            rows = settings.gridRows,
            pages = settings.homePages,
            landscape = landscape,
            dockSlots = dockSlots,
            dockRows = settings.dockRows,
            dockSlotsPerRow = settings.dockSlots,
            dockThickness = settings.dockThickness,
            dockPosPortrait = settings.dockPosPortrait,
            dockPosLandscape = settings.dockPosLandscape,
            dockScrollWith = settings.dockScrollWith,
            onDockThicknessPreview = { settings.previewDockThickness(it) },
            onDockThicknessCommit = { settings.commitDockThickness() },
            onDockSlotsChange = { newSlots -> DockStore.setSlots(activity, newSlots); dockTick++ },
            externalDockHover = drawerDragGhost?.app != null && dockBounds?.contains(drawerDragGhost!!.pos) == true,
            onDockBoundsChange = { dockBounds = it },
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
                    Favorites.setFavorite(activity, draggedKey, true)
                    FolderStore.removeKeyFromAll(activity, "home", draggedKey)
                    if (fid != null) FolderStore.assign(activity, "home", draggedKey, fid)
                } else if (targetItemKey.startsWith("dfolder:")) {
                    val fid = targetItemKey.removePrefix("dfolder:").toLongOrNull()
                    if (fid != null) {
                        FolderStore.assign(activity, "drawer", draggedKey, fid)
                        Favorites.setFavorite(activity, draggedKey, false)
                        HomeLayoutStore.clearBoth(activity, "app:$draggedKey")
                    }
                } else {
                    val targetKey = targetItemKey.removePrefix("app:")
                    if (targetKey.isNotBlank() && targetKey != draggedKey) {
                        // フォルダは重ねた相手（target）の位置を引き継ぐ（左上へ飛ばさない）
                        val posPortrait = HomeLayoutStore.position(activity, "app:$targetKey", false)
                        val posLandscape = HomeLayoutStore.position(activity, "app:$targetKey", true)
                        Favorites.setFavorite(activity, draggedKey, true)
                        Favorites.setFavorite(activity, targetKey, true)
                        val created = FolderStore.create(activity, "home", "フォルダ", listOf(draggedKey, targetKey))
                        // Nova風: 作った直後にフォルダを開いて中身を確認・名前変更できるように
                        openFolderRef = "home" to created.id
                        posPortrait?.let { HomeLayoutStore.setPosition(activity, "folder:${created.id}", it.first, it.second, false) }
                        posLandscape?.let { HomeLayoutStore.setPosition(activity, "folder:${created.id}", it.first, it.second, true) }
                        HomeLayoutStore.clearBoth(activity, "app:$draggedKey")
                        HomeLayoutStore.clearBoth(activity, "app:$targetKey")
                    }
                }
                favTick++
                folderTick++
            },
            onAddToDock = { key, pos ->
                // Drag home icon to dock → remove from home and place in the target slot (no auto-align)
                Favorites.setFavorite(activity, key, false)
                FolderStore.removeKeyFromAll(activity, "home", key)
                val b = dockBounds
                if (b != null) {
                    val slotIdx = dockSlotAtPoint(pos, b, dockIsHorizontal(activeDockPos), settings.dockRows, settings.dockSlots)
                    DockStore.placeAt(activity, key, slotIdx, totalDockSlots)
                } else {
                    DockStore.setInDock(activity, key, true)
                }
                HomeLayoutStore.clearBoth(activity, "app:$key")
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
                Favorites.setFavorite(activity, key, false)
                FolderStore.removeKeyFromAll(activity, "home", key)
                HomeLayoutStore.clearBoth(activity, "app:$key")
                favTick++
                folderTick++
            },
            onRemoveHomeFolder = { sc, id ->
                if (sc == "drawer") {
                    FolderStore.setDrawerFolderOnHome(activity, id, false)
                    HomeLayoutStore.clearBoth(activity, "dfolder:$id")
                } else {
                    FolderStore.delete(activity, "home", id)
                    HomeLayoutStore.clearBoth(activity, "folder:$id")
                }
                folderTick++
            }
        )
        // 下スワイプ中の指追従（Nova風インタラクティブ開き）のため、開閉は進捗値で自前制御
        val drawerVisible = drawerOpen || drawerPull > 0.001f || drawerDragGhost != null
        val drawerProgress by animateFloatAsState(
            targetValue = when {
                drawerDragGhost != null -> 0f
                drawerOpen -> 1f
                else -> drawerPull
            },
            animationSpec = when {
                drawerDragGhost != null -> tween(100)
                drawerOpen -> tween(170)
                drawerPull > 0f -> tween(0)
                else -> tween(120)
            },
            label = "drawerProgress"
        )
        if (drawerVisible || drawerProgress > 0.001f) {
            // 下のホームへタップが抜けないようにクリックを飲む
            Box(Modifier.fillMaxSize().graphicsLayer {
                alpha = drawerProgress
                translationY = if (drawerDragGhost != null) 0f else (1f - drawerProgress) * size.height / 14f
            }.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )) {
                val closeDrawerReset = { drawerOpen = false; drawerPull = 0f; drawerDragGhost = null; drawerFocusSearch = false; query = ""; drawerEdit = false; editSelected = emptySet() }
                DrawerContent(
            apps = visibleApps,
            folders = drawerFolders,
            sortAlpha = settings.drawerSortAlpha,
            orderReloadTick = refreshTick,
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
            hiddenCount = apps.count { hidden.contains(it.component.flattenToString()) },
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
                AppVisibility.setHiddenAll(activity, keys, true)
                refreshTick++
                editSelected = emptySet()
            },
            onOpenFolder = { sc, folder -> openFolderRef = sc to folder.id },
            focusSearch = drawerFocusSearch,
            onFocusConsumed = { drawerFocusSearch = false },
            onAppDragToHome = { app, pos ->
                val key = app.component.flattenToString()
                val b = dockBounds
                if (b != null && b.contains(pos)) {
                    // Direct drop from drawer to dock → place into the target slot as-is (no auto-align)
                    val slotIdx = dockSlotAtPoint(pos, b, dockIsHorizontal(activeDockPos), settings.dockRows, settings.dockSlots)
                    DockStore.placeAt(activity, key, slotIdx, totalDockSlots)
                    dockTick++
                    closeDrawerReset()
                } else {
                    // Long-press drag from drawer to home (Nova-style: lands exactly where you release)
                    Favorites.setFavorite(activity, key, true)
                    FolderStore.removeKeyFromAll(activity, "home", key)
                    // Clear the saved position so it gets placed at the released spot
                    HomeLayoutStore.clearBoth(activity, "app:$key")
                    homeDropSerial += 1
                    homeDrop = HomeDropRequest("app:$key", pos, homeDropSerial)
                    favTick++
                    closeDrawerReset()
                }
            },
            onFolderDragToHome = { folder, pos ->
                FolderStore.setDrawerFolderOnHome(activity, folder.id, true)
                HomeLayoutStore.clearBoth(activity, "dfolder:${folder.id}")
                homeDropSerial += 1
                homeDrop = HomeDropRequest("dfolder:${folder.id}", pos, homeDropSerial)
                folderTick++
                closeDrawerReset()
            },
            onDragOutState = { drawerDragGhost = it }
                )
            }
        }
        drawerDragGhost?.let { ghost ->
            DrawerDragGhostOverlay(
                ghost = ghost,
                rootOrigin = rootOrigin,
                appsByKey = appsByKey,
                iconScale = settings.iconScale
            )
        }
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
        onBackup = { exportLauncher.launch("ethereal-backup.json") },
        onRestore = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
        onStartUpdate = startUpdate
    )
}
