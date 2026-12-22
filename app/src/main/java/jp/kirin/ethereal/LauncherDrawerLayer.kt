package jp.kirin.ethereal

import android.content.Context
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** SAF バックアップ/復元ランチャーを組にして返す */
@Composable
internal fun rememberBackupLaunchers(
    activity: Context,
    scope: CoroutineScope,
    onBackupMsg: (String) -> Unit,
    onRestored: () -> Unit
): Pair<() -> Unit, () -> Unit> {
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = runCatching { activity.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                            ?: activity.contentResolver.openOutputStream(uri)
                        stream?.use { it.write(BackupManager.export(activity).toByteArray(Charsets.UTF_8)) } != null
                    }.getOrDefault(false)
                }
                onBackupMsg(if (ok) "バックアップを保存した" else "バックアップ失敗")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val data = runCatching {
                        activity.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                    data != null && BackupManager.importJson(activity, data)
                }
                if (ok) {
                    onRestored()
                    onBackupMsg("復元した")
                } else {
                    onBackupMsg("復元失敗")
                }
            }
        }
    }
    return Pair(
        {
            runCatching { exportLauncher.launch("ethereal-backup.json") }
                .onFailure { onBackupMsg("ファイル選択画面を開けなかった") }
        },
        {
            runCatching { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                .onFailure { onBackupMsg("ファイル選択画面を開けなかった") }
        }
    )
}

/** ドロワーの指追従・透過アニメーション層とドラッグ中ゴーストを描画する */
@Composable
internal fun LauncherDrawerLayer(
    activity: Context,
    apps: List<AppEntry>,
    visibleApps: List<AppEntry>,
    drawerFolders: List<AppFolder>,
    appsByKey: Map<String, AppEntry>,
    hidden: Set<String>,
    recentApps: List<AppEntry>,
    settings: LauncherSettingsState,
    refreshTick: Int,
    drawerOpen: Boolean,
    drawerPull: Float,
    drawerDragGhost: DrawerDragGhost?,
    rootOrigin: Offset,
    rootWidth: Float,
    dockBounds: Rect?,
    onAddHomePage: () -> Unit,
    drawerFocusSearch: Boolean,
    query: String,
    drawerEdit: Boolean,
    editSelected: Set<String>,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onLongPress: (AppEntry) -> Unit,
    onManageHidden: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleEdit: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onCreateFolderClick: () -> Unit,
    onHideApps: (List<String>) -> Unit,
    onOpenFolder: (String, AppFolder) -> Unit,
    onFocusConsumed: () -> Unit,
    onAppDragToHome: (AppEntry, Offset) -> Unit,
    onFolderDragToHome: (AppFolder, Offset) -> Unit,
    onDragOutState: (DrawerDragGhost?) -> Unit
) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    var edgeArmed by remember { mutableStateOf(false) }
    var edgeInitialized by remember { mutableStateOf(false) }
    var addedPage by remember { mutableStateOf(false) }
    val edgeDir = drawerDragGhost?.let { ghost ->
        if (dockBounds?.contains(ghost.pos) == true) 0
        else computeEdgeSlideDirection(ghost.pos.x, rootOrigin.x, rootWidth, EDGE_PAGE_TURN_ZONE_DP * density)
    } ?: 0
    LaunchedEffect(drawerDragGhost != null, edgeDir) {
        if (drawerDragGhost == null) {
            edgeArmed = false
            edgeInitialized = false
            addedPage = false
            return@LaunchedEffect
        }
        // ドラッグ開始時にすでに端ゾーン内にある場合は未武装で開始し、中央へ出てから武装する
        if (!edgeInitialized) {
            edgeInitialized = true
            edgeArmed = edgeDir == 0
        }
        if (edgeDir == 0) {
            edgeArmed = true
            return@LaunchedEffect
        }
        if (!edgeArmed) return@LaunchedEffect
        // 端ゾーンで一定時間ホールドしたときだけ1ページ送り（誤爆防止）
        kotlinx.coroutines.delay(EDGE_PAGE_TURN_HOLD_MS)
        val cur = HomeOverviewBus.snapshot?.currentPage ?: 0
        val pageCount = settings.homePages
        if (edgeDir < 0 && cur > 0) {
            HomeOverviewBus.jumpRequest = cur - 1
            edgeArmed = false
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (edgeDir > 0) {
            if (cur < pageCount - 1) {
                HomeOverviewBus.jumpRequest = cur + 1
                edgeArmed = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else if (!addedPage && pageCount < SettingsStore.MAX_HOME_PAGES) {
                addedPage = true
                edgeArmed = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onAddHomePage()
            }
        }
    }

    // 下スワイプ中の指追従（Nova風インタラクティブ開き）のため、開閉は進捗値で自前制御
    val hiddenCount = remember(apps, hidden) { apps.count { hidden.contains(it.component.flattenToString()) } }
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
            DrawerContent(
                apps = visibleApps,
                folders = drawerFolders,
                sortAlpha = settings.drawerSortAlpha,
                orderReloadTick = refreshTick,
                showRecent = settings.drawerRecent,
                appsByKey = appsByKey,
                query = query,
                onQueryChange = onQueryChange,
                onClose = onClose,
                onLongPress = onLongPress,
                ctx = activity,
                hiddenCount = hiddenCount,
                onManageHidden = onManageHidden,
                onOpenSettings = onOpenSettings,
                columns = settings.drawerColumns,
                labelsVisible = settings.drawerLabelsVisible,
                recentApps = recentApps,
                iconScale = settings.iconScale,
                editMode = drawerEdit,
                editSelected = editSelected,
                onToggleEdit = onToggleEdit,
                onToggleSelect = onToggleSelect,
                onCreateFolderClick = onCreateFolderClick,
                onHideApps = onHideApps,
                onOpenFolder = onOpenFolder,
                focusSearch = drawerFocusSearch,
                onFocusConsumed = onFocusConsumed,
                onAppDragToHome = onAppDragToHome,
                onFolderDragToHome = onFolderDragToHome,
                onDragOutState = onDragOutState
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