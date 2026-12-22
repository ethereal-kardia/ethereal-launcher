package jp.kirin.ethereal

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** フォルダ表示・アプリ割り当て・新規フォルダ作成ダイアログ群 */
@Composable
internal fun LauncherFolderDialogs(
    activity: Context,
    visibleApps: List<AppEntry>,
    homeFolders: List<AppFolder>,
    drawerFolders: List<AppFolder>,
    dState: LauncherDialogHostState
) {
    var selected by dState.selectedState
    var openFolderRef by dState.openFolderRefState
    var assignTarget by dState.assignTargetState
    var pickAppsForFolder by dState.pickAppsForFolderState
    var folderNamePending by dState.folderNamePendingState
    var drawerOpen by dState.drawerOpenState
    var query by dState.queryState
    var drawerEdit by dState.drawerEditState
    var editSelected by dState.editSelectedState
    var favTick by dState.favTickState
    var folderTick by dState.folderTickState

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
                    val beforeIds = FolderStore.list(activity, sc).mapTo(HashSet()) { it.id }
                    FolderStore.setMembers(activity, sc, id, ordered)
                    val afterIds = FolderStore.list(activity, sc).mapTo(HashSet()) { it.id }
                    val prefix = if (sc == "home") "folder:" else "dfolder:"
                    beforeIds.filter { it !in afterIds }.forEach { HomeLayoutStore.clearBoth(activity, "$prefix$it") }
                    if (ordered.isEmpty()) {
                        HomeLayoutStore.clearBoth(activity, "$prefix$id")
                        openFolderRef = null
                    } else if (sc == "home") {
                        keys.forEach { Favorites.setFavorite(activity, it, true) }
                    }
                    favTick++
                    folderTick++
                },
                onReorderMembers = { keys ->
                    val preserved = folder.keys.filter { it !in keys }
                    FolderStore.setMembers(activity, sc, id, keys + preserved)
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
                            editSelected = emptySet()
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
            LaunchedEffect(sc, id) { openFolderRef = null }
        }
    }

    // アプリをフォルダへ割り当てるダイアログ
    assignTarget?.let { sel ->
        val sc = sel.scope
        val key = sel.app.component.flattenToString()
        val folders = if (sc == "home") homeFolders else drawerFolders
        val current = FolderStore.folderOf(folders, key)?.id
        fun clearIfPruned(oldId: Long?) {
            if (oldId != null && FolderStore.list(activity, sc).none { it.id == oldId }) {
                val prefix = if (sc == "home") "folder:" else "dfolder:"
                HomeLayoutStore.clearBoth(activity, "$prefix$oldId")
            }
        }
        FolderAssignDialog(
            scopeLabel = if (sc == "home") "ホーム" else "ドロワー",
            folders = folders,
            currentFolderId = current,
            onAssign = { fid ->
                FolderStore.assign(activity, sc, key, fid)
                clearIfPruned(current)
                if (sc == "home") Favorites.setFavorite(activity, key, true)
                favTick++
                folderTick++
                assignTarget = null
            },
            onCreateNew = { name ->
                if (sc == "home") Favorites.setFavorite(activity, key, true)
                FolderStore.create(activity, sc, name, listOf(key))
                clearIfPruned(current)
                favTick++
                folderTick++
                assignTarget = null
            },
            onRemove = {
                FolderStore.removeKeyFromAll(activity, sc, key)
                clearIfPruned(current)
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
                val beforeIds = FolderStore.list(activity, sc).mapTo(HashSet()) { it.id }
                if (sc == "home") keys.forEach { Favorites.setFavorite(activity, it, true) }
                FolderStore.create(activity, sc, name, keys)
                val afterIds = FolderStore.list(activity, sc).mapTo(HashSet()) { it.id }
                val prefix = if (sc == "home") "folder:" else "dfolder:"
                beforeIds.filter { it !in afterIds }.forEach { HomeLayoutStore.clearBoth(activity, "$prefix$it") }
                favTick++
                folderTick++
                if (sc == "drawer") editSelected = emptySet()
                folderNamePending = null
            },
            onDismiss = { folderNamePending = null }
        )
    }
}