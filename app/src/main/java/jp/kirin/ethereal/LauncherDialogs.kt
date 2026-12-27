package jp.kirin.ethereal

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
    onStartUpdate: () -> Unit,
    resumeTick: Int = 0
) {
    var selected by dState.selectedState
    var hiddenDialogOpen by dState.hiddenDialogOpenState
    var homeMenuOpen by dState.homeMenuOpenState
    var dockPickerOpen by dState.dockPickerOpenState
    var settingsOpen by dState.settingsOpenState
    var pickerOpen by dState.pickerOpenState
    var assignTarget by dState.assignTargetState
    var pickAppsForFolder by dState.pickAppsForFolderState
    var drawerPull by dState.drawerPullState
    var refreshTick by dState.refreshTickState
    var favTick by dState.favTickState
    var folderTick by dState.folderTickState
    var dockTick by dState.dockTickState
    var updateInfo by dState.updateInfoState
    val updateBusy by dState.updateBusyState
    var updateMsg by dState.updateMsgState
    var updateCheckBusy by dState.updateCheckBusyState
    var updateCheckMsg by dState.updateCheckMsgState
    var permDismissTick by remember { mutableIntStateOf(0) }
    val missingPermissions = remember(resumeTick, permDismissTick) { PermissionChecker.checkMissing(activity) }
    val promptPermission = remember(missingPermissions, permDismissTick) {
        PermissionChecker.firstPromptTarget(activity, missingPermissions)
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
                Favorites.setFavorite(activity, key, nowFav, settings.landscape)
                if (!nowFav) {
                    FolderStore.removeKeyFromAll(activity, FolderStore.homeScope(settings.landscape), key)
                    HomeLayoutStore.clear(activity, "app:$key", settings.landscape)
                }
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
                DockStore.setInDock(activity, key, !dockKeys.contains(key), settings.landscape)
                dockTick++
                selected = null
            },
            onCustomChanged = { refreshTick++ },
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

    // 指定ページにアイコン/フォルダ/ウィジェットが残っているか（ページ削除で見えなくなるのを防ぐ）
    fun pageHasItems(page: Int): Boolean {
        if (settings.homePages <= 1 || page !in 0 until settings.homePages) return false
        val snap = HomeOverviewBus.snapshot
        if (snap != null && snap.landscape == settings.landscape) {
            return hasItemsInHorizontalPage(page, snap.columns, snap.sub, snap.items, snap.widgets)
        }
        val pageSubCols = settings.columns * GRID_SUB
        val startSub = page * pageSubCols
        val endSub = startSub + pageSubCols
        return widgetManager.views(settings.landscape).any {
            val r = widgetManager.gridRect(it.appWidgetId, settings.landscape)
            r != null && r.col < endSub && r.col + r.spanX > startSub
        }
    }

    fun lastPageHasItems(): Boolean = pageHasItems(settings.homePages - 1)

    fun lastVerticalPageHasItems(): Boolean {
        if (settings.homeVerticalPages <= 1) return false
        val last = settings.homeVerticalPages - 1
        val snap = HomeOverviewBus.snapshot
        if (snap != null && snap.landscape == settings.landscape) {
            val rpp = if (snap.rowsPerVPage > 0) snap.rowsPerVPage else settings.gridRows.coerceAtLeast(1)
            return hasItemsInVerticalPageFrom(last * rpp, snap.sub, snap.items, snap.widgets)
        }
        val minSubRow = last * settings.gridRows.coerceAtLeast(1) * GRID_SUB
        return widgetManager.views(settings.landscape).any {
            val r = widgetManager.gridRect(it.appWidgetId, settings.landscape)
            r != null && (r.row + r.spanY) > minSubRow
        }
    }

    if (homeMenuOpen) {
        val curHomePage = (HomeOverviewBus.snapshot?.takeIf { it.landscape == settings.landscape }?.currentPage ?: 0)
            .coerceIn(0, (settings.homePages - 1).coerceAtLeast(0))
        val removeHorizontalPageAt: (Int) -> Unit = { removeAt ->
            if (settings.homePages > 1) {
                val clamped = removeAt.coerceIn(0, settings.homePages - 1)
                if (pageHasItems(clamped)) {
                    android.widget.Toast.makeText(activity, "${clamped + 1}ページ目にアプリかウィジェットがあります。先に移動するか削除してください", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    val snap = HomeOverviewBus.snapshot?.takeIf { it.landscape == settings.landscape }
                    val newPages = settings.homePages - 1
                    val nextPage = pageAfterHorizontalRemoval(snap?.currentPage ?: 0, clamped, newPages)
                    if (clamped < settings.homePages - 1) {
                        HomeLayoutStore.removeHorizontalPage(activity, clamped, settings.columns, settings.landscape, snap?.items.orEmpty())
                        widgetManager.removeHorizontalPage(clamped, settings.columns, settings.landscape)
                        favTick++
                    }
                    HomeOverviewBus.jumpRequest = nextPage
                    settings.updateHomePages(newPages)
                    android.widget.Toast.makeText(activity, "${clamped + 1}ページ目を削除した", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            homeMenuOpen = false
        }
        HomeMenu(
            onOpenSettings = { homeMenuOpen = false; settingsOpen = true },
            onAddWidget = { homeMenuOpen = false; pickerOpen = true },
            onAddFolder = { homeMenuOpen = false; pickAppsForFolder = "home" },
            onAddDrawerIcon = {
                val key = AppRepository.DRAWER_ACTION_KEY
                if (key in hidden) { AppVisibility.setHidden(activity, key, false); refreshTick++ }
                if (key in favKeys) {
                    android.widget.Toast.makeText(activity, "「アプリ一覧」はすでにホームにあるよ", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    Favorites.setFavorite(activity, key, true, settings.landscape)
                    HomeLayoutStore.clear(activity, "app:$key", settings.landscape)
                    favTick++
                    android.widget.Toast.makeText(activity, "「アプリ一覧」をホームに追加した", android.widget.Toast.LENGTH_SHORT).show()
                }
                homeMenuOpen = false
            },
            onSelectDockApps = { homeMenuOpen = false; dockPickerOpen = true },
            onManageHidden = { homeMenuOpen = false; hiddenDialogOpen = true },
            homePages = settings.homePages,
            currentPage = curHomePage,
            onRemoveCurrentPage = { removeHorizontalPageAt(curHomePage) },
            homeVerticalPages = settings.homeVerticalPages,
            maxHomePages = SettingsStore.MAX_HOME_PAGES,
            onAddVerticalPage = {
                if (settings.homeVerticalPages < SettingsStore.MAX_HOME_PAGES) {
                    settings.updateHomeVerticalPages(settings.homeVerticalPages + 1)
                    android.widget.Toast.makeText(activity, "縦ページを追加した", android.widget.Toast.LENGTH_SHORT).show()
                }
                homeMenuOpen = false
            },
            onRemoveVerticalPage = {
                if (settings.homeVerticalPages > 1) {
                    if (lastVerticalPageHasItems()) {
                        android.widget.Toast.makeText(activity, "最後の縦ページにアプリかウィジェットがあります。先に移動するか削除してください", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        settings.updateHomeVerticalPages(settings.homeVerticalPages - 1)
                        android.widget.Toast.makeText(activity, "最後の縦ページを削除した", android.widget.Toast.LENGTH_SHORT).show()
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
                HomeOverviewStrip(
                    appsByKey = appsByKey,
                    onSelectPage = { p, vp ->
                        homeMenuOpen = false
                        HomeOverviewBus.jumpRequest = p
                        if (settings.homeVerticalPages > 1) {
                            HomeOverviewBus.verticalJumpRequest = vp
                        }
                    },
                    canAddPage = settings.homePages < SettingsStore.MAX_HOME_PAGES,
                    onInsertPage = { insertAt ->
                        if (settings.homePages < SettingsStore.MAX_HOME_PAGES) {
                            val clamped = insertAt.coerceIn(0, settings.homePages)
                            if (clamped < settings.homePages) {
                                val snapItems = HomeOverviewBus.snapshot
                                    ?.takeIf { it.landscape == settings.landscape }
                                    ?.items.orEmpty()
                                HomeLayoutStore.insertHorizontalPage(
                                    activity, clamped, settings.columns, settings.landscape, snapItems
                                )
                                widgetManager.insertHorizontalPage(clamped, settings.columns, settings.landscape)
                                favTick++
                            }
                            HomeOverviewBus.jumpRequest = clamped
                            settings.updateHomePages(settings.homePages + 1)
                            android.widget.Toast.makeText(activity, "${clamped + 1}ページ目を追加した", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        homeMenuOpen = false
                    },
                    canRemovePage = settings.homePages > 1,
                    onRemovePage = removeHorizontalPageAt,
                    onSwapPages = { fromPage, toPage ->
                        if (fromPage != toPage && fromPage in 0 until settings.homePages && toPage in 0 until settings.homePages) {
                            val snap = HomeOverviewBus.snapshot?.takeIf { it.landscape == settings.landscape }
                            HomeLayoutStore.swapHorizontalPages(activity, fromPage, toPage, settings.columns, settings.landscape, snap?.items.orEmpty())
                            widgetManager.swapHorizontalPages(fromPage, toPage, settings.columns, settings.landscape)
                            HomeOverviewBus.jumpRequest = pageAfterHorizontalSwap(snap?.currentPage ?: 0, fromPage, toPage)
                            favTick++
                        }
                    }
                )
            },
            onDismiss = { homeMenuOpen = false }
        )
    }

    if (dockPickerOpen) {
        AppMultiSelectDialog(
            title = "ドックに入れるアプリを選択",
            apps = visibleApps,
            initialSelected = dockKeys.filter { it in appsByKey }.toSet(),
            onConfirm = { keys ->
                // 既存の並び順を保ちつつ、新規は選択順（集合なので末尾）
                val ordered = dockKeys.filter { it in keys } + keys.filter { it !in dockKeys }
                DockStore.setList(activity, ordered, settings.landscape)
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
            homeVerticalPages = settings.homeVerticalPages,
            dockVisible = settings.dockVisible,
            dockRows = settings.dockRows,
            dockSlots = settings.dockSlots,
            dockThickness = settings.dockThickness,
            dockPosPortrait = settings.dockPosPortrait,
            dockPosLandscape = settings.dockPosLandscape,
            dockScrollWith = settings.dockScrollWith,
            dockLabelsVisible = settings.dockLabelsVisible,
            dockBgColor = settings.dockBgColor,
            dockBgAlpha = settings.dockBgAlpha,
            onHomePagesChange = {
                if (it < settings.homePages && lastPageHasItems()) {
                    android.widget.Toast.makeText(activity, "最後のページにアプリかウィジェットがあります。先に移動するか削除してください", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    settings.updateHomePages(it)
                }
            },
            onHomeVerticalPagesChange = {
                if (it < settings.homeVerticalPages && lastVerticalPageHasItems()) {
                    android.widget.Toast.makeText(activity, "最後の縦ページにアプリかウィジェットがあります。先に移動するか削除してください", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    settings.updateHomeVerticalPages(it)
                }
            },
            onDockVisibleChange = { settings.updateDockVisible(it) },
            onDockRowsChange = { settings.updateDockRows(it) },
            onDockSlotsChange = { settings.updateDockSlots(it) },
            onDockThicknessReset = { settings.resetDockThickness() },
            onDockPosPortraitChange = { settings.updateDockPosPortrait(it) },
            onDockPosLandscapeChange = { settings.updateDockPosLandscape(it) },
            onDockScrollWithChange = { settings.updateDockScrollWith(it) },
            onDockLabelsVisibleChange = { settings.updateDockLabelsVisible(it) },
            onDockBgColorChange = { settings.updateDockBgColor(it) },
            onDockBgAlphaChange = { settings.updateDockBgAlpha(it) },
            drawerSwipeEnabled = settings.drawerSwipeEnabled,
            onDrawerSwipeEnabledChange = { on ->
                settings.updateDrawerSwipeEnabled(on)
                if (!on) drawerPull = 0f
            },
            drawerSortAlpha = settings.drawerSortAlpha,
            onDrawerSortAlphaChange = { settings.updateDrawerSortAlpha(it) },
            drawerRecent = settings.drawerRecent,
            onDrawerRecentChange = { settings.updateDrawerRecent(it) },
            onColumnsChange = { if (applyColumnsChange(activity, settings, widgetManager, it)) favTick++ },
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
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            },
            navBarVisible = settings.navBarVisible,
            onNavBarVisibleChange = { on ->
                settings.updateNavBarVisible(on)
                if (on && !ScreenLockService.isEnabled()) {
                    android.widget.Toast.makeText(activity, "設定 > ユーザー補助 で「Ethereal 画面ロック」を有効にして", android.widget.Toast.LENGTH_LONG).show()
                    runCatching {
                        activity.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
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
                if (!updateCheckBusy && !updateBusy) {
                    updateCheckBusy = true
                    updateCheckMsg = null
                    scope.launch {
                        val ver = currentVersion()
                        val res = try {
                            withContext(Dispatchers.IO) { UpdateChecker.checkDetailed(ver) }
                        } finally {
                            updateCheckBusy = false
                        }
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
            missingPermissions = missingPermissions,
            onOpenPermissionSetting = { perm -> PermissionChecker.openSetting(activity, perm) },
            landscape = settings.landscape,
            currentVersion = currentVersion(),
            onDismiss = { settingsOpen = false }
        )
    }

    // 不足権限の初回案内ダイアログ（設定画面や他ダイアログが開いていないときだけ表示）
    val anyDialogOpen = settingsOpen || homeMenuOpen || pickerOpen || hiddenDialogOpen || dockPickerOpen ||
        selected != null || assignTarget != null || pickAppsForFolder != null || dState.openFolderRefState.value != null || dState.folderNamePendingState.value != null
    if (promptPermission != null && !anyDialogOpen) {
        DarkDialog(
            title = promptPermission.title,
            onDismiss = {
                PermissionChecker.dismiss(activity, promptPermission)
                permDismissTick++
            },
            buttons = {
                DialogTextButton("あとで", onClick = {
                    PermissionChecker.dismiss(activity, promptPermission)
                    permDismissTick++
                })
                DialogPrimaryButton(promptPermission.actionLabel) {
                    PermissionChecker.openSetting(activity, promptPermission)
                }
            }
        ) {
            Text(promptPermission.message, color = DDim, fontSize = 14.sp)
        }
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

    LauncherFolderDialogs(
        activity = activity,
        visibleApps = visibleApps,
        homeFolders = homeFolders,
        drawerFolders = drawerFolders,
        landscape = settings.landscape,
        dState = dState
    )
}
