package jp.kirin.ethereal

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** EtherealApp と LauncherDialogs 間で共有するダイアログ・編集・更新状態ホルダー */
@Stable
internal class LauncherDialogHostState(
    val selectedState: MutableState<SelectedApp?>,
    val hiddenDialogOpenState: MutableState<Boolean>,
    val homeMenuOpenState: MutableState<Boolean>,
    val confirmResetLayoutState: MutableState<Boolean>,
    val dockPickerOpenState: MutableState<Boolean>,
    val settingsOpenState: MutableState<Boolean>,
    val pickerOpenState: MutableState<Boolean>,
    val openFolderRefState: MutableState<Pair<String, Long>?>,
    val assignTargetState: MutableState<SelectedApp?>,
    val pickAppsForFolderState: MutableState<String?>,
    val folderNamePendingState: MutableState<Pair<String, List<String>>?>,
    val drawerOpenState: MutableState<Boolean>,
    val drawerPullState: MutableState<Float>,
    val queryState: MutableState<String>,
    val drawerEditState: MutableState<Boolean>,
    val editSelectedState: MutableState<Set<String>>,
    val refreshTickState: MutableIntState,
    val favTickState: MutableIntState,
    val folderTickState: MutableIntState,
    val dockTickState: MutableIntState,
    val updateInfoState: MutableState<UpdateInfo?>,
    val updateBusyState: MutableState<Boolean>,
    val updateMsgState: MutableState<String?>,
    val updateCheckBusyState: MutableState<Boolean>,
    val updateCheckMsgState: MutableState<String?>
)

/** ランチャーの各種ダイアログ（アプリ操作/非表示/ホームメニュー/設定/ピッカー/フォルダ）を描画する */
@Composable
internal fun LauncherDialogs(
    activity: Context,
    apps: List<AppEntry>,
    visibleApps: List<AppEntry>,
    appsByKey: Map<String, AppEntry>,
    hidden: Set<String>,
    favKeys: List<String>,
    dockKeys: List<String>,
    homeFolders: List<AppFolder>,
    drawerFolders: List<AppFolder>,
    settings: LauncherSettingsState,
    widgetManager: WidgetHostManager,
    backupMsg: String?,
    scope: kotlinx.coroutines.CoroutineScope,
    dState: LauncherDialogHostState,
    currentVersion: () -> String,
    onReloadApps: () -> Unit,
    onStartBind: (AppWidgetProviderInfo) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onStartUpdate: () -> Unit
) {
    var selected by dState.selectedState
    var hiddenDialogOpen by dState.hiddenDialogOpenState
    var homeMenuOpen by dState.homeMenuOpenState
    var confirmResetLayout by dState.confirmResetLayoutState
    var dockPickerOpen by dState.dockPickerOpenState
    var settingsOpen by dState.settingsOpenState
    var pickerOpen by dState.pickerOpenState
    var openFolderRef by dState.openFolderRefState
    var assignTarget by dState.assignTargetState
    var pickAppsForFolder by dState.pickAppsForFolderState
    var folderNamePending by dState.folderNamePendingState
    var drawerOpen by dState.drawerOpenState
    var drawerPull by dState.drawerPullState
    var query by dState.queryState
    var drawerEdit by dState.drawerEditState
    var editSelected by dState.editSelectedState
    var refreshTick by dState.refreshTickState
    var favTick by dState.favTickState
    var folderTick by dState.folderTickState
    var dockTick by dState.dockTickState
    var updateInfo by dState.updateInfoState
    val updateBusy by dState.updateBusyState
    var updateMsg by dState.updateMsgState
    var updateCheckBusy by dState.updateCheckBusyState
    var updateCheckMsg by dState.updateCheckMsgState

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
                AppVisibility.clearAll(activity)
                refreshTick++
            },
            onClose = { hiddenDialogOpen = false }
        )
    }

    // 最後のページにアイコン/フォルダ/ウィジェットが残っているか（ページ削除で見えなくなるのを防ぐ）
    fun lastPageHasItems(): Boolean {
        if (settings.homePages <= 1) return false
        val last = settings.homePages - 1
        val snap = HomeOverviewBus.snapshot
        if (snap != null && snap.landscape == settings.landscape) {
            val subCols = snap.columns * snap.sub
            return snap.items.any { it.col / snap.columns == last } || snap.widgets.any { it.col / subCols >= last }
        }
        val subCols = settings.columns * GRID_SUB
        return widgetManager.views().any { (widgetManager.gridRect(it.appWidgetId, settings.landscape)?.col ?: 0) / subCols >= last }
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
            updateVersion = updateInfo?.version,
            updateBusy = updateBusy,
            updateMsg = updateMsg,
            onUpdate = onStartUpdate,
            onDismissUpdate = {
                updateInfo?.version?.let { SettingsStore.setDismissedUpdateVersion(activity, it) }
                updateInfo = null
                updateMsg = null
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
                DialogTextButton(if (settings.landscape) "横のみ" else "縦のみ", color = DAccent, onClick = {
                    confirmResetLayout = false
                    HomeLayoutStore.clearOrientation(activity, settings.landscape)
                    favTick++
                    android.widget.Toast.makeText(activity, if (settings.landscape) "横画面の配置を整列し直した" else "縦画面の配置を整列し直した", android.widget.Toast.LENGTH_SHORT).show()
                })
                DialogTextButton("すべて", color = DDanger, onClick = {
                    confirmResetLayout = false
                    HomeLayoutStore.clearAll(activity)
                    favTick++
                    android.widget.Toast.makeText(activity, "縦横すべての配置を整列し直した", android.widget.Toast.LENGTH_SHORT).show()
                })
            }
        ) {
            Text(
                "ホームのアイコン位置を初期の並びに戻します（元に戻せません）。現在の向きだけか、縦横すべてか選んでね。",
                color = DDim,
                fontSize = 14.sp
            )
        }
    }

    if (dockPickerOpen) {
        AppMultiSelectDialog(
            title = "ドックに入れるアプリを選択",
            apps = visibleApps,
            initialSelected = dockKeys.filter { it in appsByKey }.toSet(),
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
            dockSlots = settings.dockSlots,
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
            onDockSlotsChange = { settings.updateDockSlots(it) },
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
            systemBarStyle = settings.systemBarStyle,
            onSystemBarStyleChange = { settings.updateSystemBarStyle(it) },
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
            onBackup = { onBackup() },
            onRestore = { onRestore() },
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
            onUpdate = onStartUpdate,
            landscape = settings.landscape,
            currentVersion = currentVersion(),
            onDismiss = { settingsOpen = false }
        )
    }

    // ウィジェットピッカー（プレビュー付き）
    if (pickerOpen) {
        WidgetPickerDialog(
            activity = activity,
            widgetManager = widgetManager,
            onSelect = onStartBind,
            onDismiss = { pickerOpen = false }
        )
    }

    // フォルダの中身ダイアログ
    openFolderRef?.let { (sc, id) ->
        val folders = if (sc == "home") homeFolders else drawerFolders
        val folder = folders.firstOrNull { it.id == id }
        if (folder != null) {
            val isLinkedOnHome = sc == "drawer" && FolderStore.homeLinkedDrawerIds(activity).contains(id)
            FolderDialog(
                folder = folder,
                allApps = visibleApps,
                ctx = activity,
                onSetMembers = { keys ->
                    // 既存メンバーの順序を保ち、新しく足された分は末尾へ
                    val ordered = folder.keys.filter { it in keys } + keys.filter { it !in folder.keys }
                    FolderStore.setMembers(activity, sc, id, ordered)
                    if (ordered.isEmpty()) {
                        if (sc == "home") HomeLayoutStore.clearBoth(activity, "folder:$id")
                        openFolderRef = null
                    } else if (sc == "home") {
                        keys.forEach { Favorites.setFavorite(activity, it, true) }
                    }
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
                    if (sc == "home") HomeLayoutStore.clearBoth(activity, "folder:$id")
                    if (sc == "drawer") HomeLayoutStore.clearBoth(activity, "dfolder:$id")
                    folderTick++
                    openFolderRef = null
                },
                onLaunch = { app ->
                    if (AppRepository.isDrawerAction(app)) {
                        openFolderRef = null
                        drawerOpen = true
                    } else {
                        AppRepository.launch(activity, app)
                        if (sc == "drawer") {
                            drawerOpen = false
                            query = ""
                            drawerEdit = false
                        }
                        openFolderRef = null
                    }
                },
                onAppLongPress = { openFolderRef = null; selected = SelectedApp(it, sc) },
                onClose = { openFolderRef = null },
                onHomeToggleLabel = if (sc == "drawer") (if (isLinkedOnHome) "ホーム外す" else "ホームへ") else null,
                onToggleOnHome = if (sc == "drawer") {
                    {
                        FolderStore.setDrawerFolderOnHome(activity, id, !isLinkedOnHome)
                        if (isLinkedOnHome) HomeLayoutStore.clearBoth(activity, "dfolder:$id")
                        folderTick++
                        android.widget.Toast.makeText(activity, if (isLinkedOnHome) "ホームから外した" else "ホームに配置した", android.widget.Toast.LENGTH_SHORT).show()
                        openFolderRef = null
                    }
                } else null
            )
        } else {
            androidx.compose.runtime.LaunchedEffect(sc, id) { openFolderRef = null }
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
