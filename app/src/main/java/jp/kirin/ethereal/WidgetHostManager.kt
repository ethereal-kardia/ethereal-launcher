package jp.kirin.ethereal

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import kotlin.math.max

/**
 * システム既定のウィジェット外周パディング（getDefaultPaddingForWidget）を除去し、
 * ランチャー側の widgetPadding 設定だけで正確に余白（0dp＝完全隙間なし）を制御するための HostView。
 */
private class ZeroPaddingAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    override fun setAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        super.setAppWidget(appWidgetId, info)
        setPadding(0, 0, 0, 0)
    }
}

class WidgetHostManager(private val context: Context) {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = object : AppWidgetHost(context, HOST_ID) {
        override fun onCreateView(
            context: Context,
            appWidgetId: Int,
            appWidget: AppWidgetProviderInfo?
        ): AppWidgetHostView = ZeroPaddingAppWidgetHostView(context)
    }
    private val prefs: SharedPreferences = context.getSharedPreferences("ethereal_widgets", Context.MODE_PRIVATE)

    private val ids = mutableListOf<Int>()
    private val pendingRestoreIds = mutableListOf<Int>()
    private val hostViews = mutableListOf<AppWidgetHostView>()

    companion object {
        const val HOST_ID = 0x4574
        const val MIN_WIDTH_DP = 80
        const val MIN_HEIGHT_DP = 40
        const val MAX_HEIGHT_DP = 1200
    }

    fun start() {
        runCatching { host.startListening() }
            .onFailure { android.util.Log.w("EtherealWidget", "startListening failed", it) }
    }

    fun stop() {
        runCatching { host.stopListening() }
            .onFailure { android.util.Log.w("EtherealWidget", "stopListening failed", it) }
    }

    fun providers(): List<AppWidgetProviderInfo> =
        runCatching { manager.getInstalledProviders() }
            .onFailure { android.util.Log.w("EtherealWidget", "getInstalledProviders failed", it) }
            .getOrDefault(emptyList())

    fun allocate(): Int =
        runCatching { host.allocateAppWidgetId() }
            .onFailure { android.util.Log.w("EtherealWidget", "allocateAppWidgetId failed", it) }
            .getOrDefault(-1)

    fun tryBind(id: Int, info: AppWidgetProviderInfo): Boolean =
        runCatching {
            manager.bindAppWidgetIdIfAllowed(id, info.provider, options(defaultWidthDp(), defaultHeightDp(info)))
        }.onFailure { android.util.Log.w("EtherealWidget", "tryBind failed for $id", it) }.getOrDefault(false)

    fun bindIntent(id: Int, info: AppWidgetProviderInfo): Intent {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options(defaultWidthDp(), defaultHeightDp(info)))
        return intent
    }

    fun hasConfigure(id: Int): Boolean =
        runCatching { manager.getAppWidgetInfo(id)?.configure != null }.getOrDefault(false)

    /**
     * システム正規 API の AppWidgetHost.startAppWidgetConfigureActivityForResult を使って
     * ウィジェットの設定画面を起動する。
     * 提供元アプリの configure Activity が exported="false" や Android 14+ の BAL 制限下でも
     * システム発行の IntentSender 経由で確実に起動できる。
     */
    fun startConfigure(activity: android.app.Activity, id: Int, requestCode: Int): Boolean {
        val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull() ?: return false
        if (info.configure == null) return false
        val opts = when {
            android.os.Build.VERSION.SDK_INT >= 36 ->
                android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                    )
                    .toBundle()
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                @Suppress("DEPRECATION")
                android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
            else -> null
        }
        return runCatching {
            host.startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, opts)
            true
        }.onFailure {
            android.util.Log.w("EtherealWidget", "startConfigure failed for $id (${info.configure})", it)
        }.getOrDefault(false)
    }

    fun configureIntent(id: Int): Intent? {
        val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull() ?: return null
        val c = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(c).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }

    private fun landKey(id: Int) = "land_$id"

    private val pendingCfgIdKey = "pending_cfg_id"
    private val pendingCfgLandKey = "pending_cfg_land"

    /** バインド/設定画面起動前のウィジェットIDと開始時の画面向きを永続化する（回転再生成・縦固定設定画面対策） */
    fun savePendingConfigure(id: Int, landscape: Boolean) {
        prefs.edit()
            .putInt(pendingCfgIdKey, id)
            .putBoolean(pendingCfgLandKey, landscape)
            .apply()
    }

    fun pendingConfigureId(): Int = prefs.getInt(pendingCfgIdKey, -1)

    fun pendingConfigureLandscape(): Boolean? =
        if (prefs.contains(pendingCfgLandKey)) prefs.getBoolean(pendingCfgLandKey, false) else null

    fun clearPendingConfigure() {
        prefs.edit().remove(pendingCfgIdKey).remove(pendingCfgLandKey).apply()
    }

    /** このウィジェットIDが横画面所属か（縦横完全独立） */
    fun isLandscapeWidget(id: Int): Boolean {
        val saved = if (prefs.contains(landKey(id))) prefs.getBoolean(landKey(id), false) else null
        return resolveWidgetLandscape(
            savedLand = saved,
            hasPortraitGrid = prefs.contains(gridKey(id, false)),
            hasLandscapeGrid = prefs.contains(gridKey(id, true))
        )
    }

    fun addView(id: Int, landscape: Boolean = false): Boolean {
        if (id in ids) return false

        val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull() ?: return false
        if (!prefs.contains(sizeKey(id))) {
            saveSize(id, defaultWidthDp(), defaultHeightDp(info))
        }
        val (w, h) = sizeOf(id)
        // 提供元ウィジェットのRemoteViewsインフレ等で例外を投げるアプリがあるため、
        // ここで捕まえてIDを破棄する（ランチャー本体を落とさない）
        val v = try {
            manager.updateAppWidgetOptions(id, options(w, h))
            host.createView(context, id, info)
        } catch (t: Throwable) {
            android.util.Log.w("EtherealWidget", "createView failed for $id (${info.provider})", t)
            discard(id)
            return false
        }
        pendingRestoreIds.remove(id)
        ids.add(id)
        hostViews.add(v)
        prefs.edit().putBoolean(landKey(id), landscape).apply()
        save()
        return true
    }

    fun restore(): List<AppWidgetHostView> {
        ids.clear()
        pendingRestoreIds.clear()
        hostViews.clear()
        hidden.clear()
        // 前回セッションでUndo待ちのまま残った隠しIDは、Undo猶予が切れているので破棄する
        val staleHidden = (prefs.getString("hidden_ids", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        staleHidden.forEach { hid ->
            runCatching { host.deleteAppWidgetId(hid) }
            prefs.edit().remove(sizeKey(hid)).remove(gridKey(hid, false)).remove(gridKey(hid, true)).remove(lockKey(hid)).remove(landKey(hid)).apply()
        }
        prefs.edit().remove("hidden_ids").apply()
        val idsStr = prefs.getString("ids", "") ?: ""
        val staleSet = staleHidden.toSet()
        // 再起動直後は提供元の情報が一時的に取れない/生成に失敗することがある。
        // その時にIDを捨てるとウィジェットが永久に消えるので、復元できたIDだけで上書きし、
        // 失敗したIDは次回起動の再試行に回す。
        val keptIds = mutableListOf<Int>()
        idsStr.split(",").mapNotNull { it.toIntOrNull() }.distinct().filter { it !in staleSet }.forEach { id ->
            val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()
            if (info == null) {
                android.util.Log.w("EtherealWidget", "restore: provider info null for $id (keep id for retry)")
                pendingRestoreIds.add(id)
                keptIds.add(id)
                return@forEach
            }
            try {
                if (!prefs.contains(sizeKey(id))) {
                    saveSize(id, defaultWidthDp(), defaultHeightDp(info))
                }
                val (w, h) = sizeOf(id)
                manager.updateAppWidgetOptions(id, options(w, h))
                val v = host.createView(context, id, info)
                ids.add(id)
                hostViews.add(v)
                keptIds.add(id)
            } catch (t: Throwable) {
                android.util.Log.w("EtherealWidget", "restore: createView failed for $id (${info.provider})", t)
                pendingRestoreIds.add(id)
                keptIds.add(id)
            }
        }
        prefs.edit().putString("ids", keptIds.distinct().joinToString(",")).apply()
        return hostViews.toList()
    }

    /** 再起動直後に復元しきれなかったIDが残っていれば true（onResumeで再試行する用） */
    fun hasPendingRestore(): Boolean = pendingRestoreIds.isNotEmpty()

    /**
     * 未復元ID（pendingRestoreIds）のみを非破壊で再試行する。
     * 既に稼働中の hostViews や Undo 猶予中の hidden を一切破壊しない。
     */
    fun retryPendingRestore(): Boolean {
        if (pendingRestoreIds.isEmpty()) return false
        val remaining = mutableListOf<Int>()
        var restoredAny = false
        for (id in pendingRestoreIds.toList()) {
            if (id in ids) continue
            val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()
            if (info == null) {
                remaining.add(id)
                continue
            }
            try {
                if (!prefs.contains(sizeKey(id))) {
                    saveSize(id, defaultWidthDp(), defaultHeightDp(info))
                }
                val (w, h) = sizeOf(id)
                manager.updateAppWidgetOptions(id, options(w, h))
                val v = host.createView(context, id, info)
                ids.add(id)
                hostViews.add(v)
                restoredAny = true
            } catch (t: Throwable) {
                android.util.Log.w("EtherealWidget", "retryPendingRestore failed for $id (${info.provider})", t)
                remaining.add(id)
            }
        }
        pendingRestoreIds.clear()
        pendingRestoreIds.addAll(remaining)
        if (restoredAny) save()
        return restoredAny
    }

    fun views(): List<AppWidgetHostView> = hostViews.filter { it.appWidgetId !in hidden }

    /** 指定向き（縦または横）に所属するウィジェットのみ返す */
    fun views(landscape: Boolean): List<AppWidgetHostView> =
        hostViews.filter { it.appWidgetId !in hidden && isLandscapeWidget(it.appWidgetId) == landscape }

    // ---- 削除Undo: 6秒間は非表示にするだけで実体とバインドを保持する ----
    private val hidden = mutableSetOf<Int>()

    private fun persistHidden() {
        prefs.edit().putString("hidden_ids", hidden.joinToString(",")).apply()
    }

    /** 見た目上隠す（Undo待ち） */
    fun hide(id: Int) {
        if (id in ids) {
            hidden.add(id)
            persistHidden()
        }
    }

    /** Undoで復帰 */
    fun unhide(id: Int) {
        hidden.remove(id)
        persistHidden()
    }

    fun remove(id: Int) {
        if (id !in ids && id !in pendingRestoreIds) return
        hidden.remove(id)
        persistHidden()
        ids.remove(id)
        pendingRestoreIds.remove(id)
        hostViews.removeIf { it.appWidgetId == id }
        runCatching { host.deleteAppWidgetId(id) }
        prefs.edit().remove(sizeKey(id)).remove(gridKey(id, false)).remove(gridKey(id, true)).remove(lockKey(id)).remove(landKey(id)).apply()
        save()
    }

    fun discard(id: Int) {
        if (hidden.remove(id)) persistHidden()
        ids.remove(id)
        pendingRestoreIds.remove(id)
        hostViews.removeIf { it.appWidgetId == id }
        runCatching { host.deleteAppWidgetId(id) }
        prefs.edit().remove(sizeKey(id)).remove(gridKey(id, false)).remove(gridKey(id, true)).remove(lockKey(id)).remove(landKey(id)).apply()
        save()
    }

    private fun lockKey(id: Int) = "lock_$id"

    /** ウィジェットの位置ロック（ロック中は長押し移動/編集を不可にする） */
    fun isLocked(id: Int): Boolean = prefs.getBoolean(lockKey(id), false)

    fun setLocked(id: Int, locked: Boolean) {
        prefs.edit().putBoolean(lockKey(id), locked).apply()
    }

    private fun sizeKey(id: Int) = "size_$id"
    private fun gridKey(id: Int, landscape: Boolean = false) = if (landscape) "grid_L_$id" else "grid_$id"

    /** グリッド配置（未設定なら null） */
    fun gridRect(id: Int, landscape: Boolean = false): WidgetGrid? =
        parseWidgetGrid(prefs.getString(gridKey(id, landscape), null))

    fun setGridRect(id: Int, g: WidgetGrid, landscape: Boolean = false) {
        val c = g.col.coerceAtLeast(0)
        val r = g.row.coerceAtLeast(0)
        val sx = g.spanX.coerceAtLeast(1)
        val sy = g.spanY.coerceAtLeast(1)
        prefs.edit().putString(gridKey(id, landscape), "u,$c,$r,$sx,$sy").apply()
    }

    /** 指定位置(insertAtPage)に横ページを挿入するため、それ以降のウィジェット列を1ページ分右へシフトする */
    fun insertHorizontalPage(insertAtPage: Int, columns: Int, landscape: Boolean) {
        if (columns <= 0 || insertAtPage < 0) return
        val allIds = (ids + pendingRestoreIds).distinct()
        allIds.forEach { id ->
            if (isLandscapeWidget(id) != landscape) return@forEach
            val g = gridRect(id, landscape) ?: return@forEach
            val shifted = shiftWidgetColForInsertedPage(g, insertAtPage, columns, GRID_SUB)
            if (shifted != g) setGridRect(id, shifted, landscape)
        }
    }

    /** 指定位置(removeAtPage)の横ページ削除に伴い、後ろのページのウィジェット列を1ページ分左へシフトする */
    fun removeHorizontalPage(removeAtPage: Int, columns: Int, landscape: Boolean) {
        if (columns <= 0 || removeAtPage < 0) return
        (ids + pendingRestoreIds).distinct().forEach { id ->
            if (isLandscapeWidget(id) != landscape) return@forEach
            val g = gridRect(id, landscape) ?: return@forEach
            val shifted = shiftWidgetColForRemovedPage(g, removeAtPage, columns, GRID_SUB)
            if (shifted != g) setGridRect(id, shifted, landscape)
        }
    }

    /** 2つの横ページ(pageA, pageB)にあるウィジェット列を入れ替える */
    fun swapHorizontalPages(pageA: Int, pageB: Int, columns: Int, landscape: Boolean) {
        if (columns <= 0 || pageA < 0 || pageB < 0 || pageA == pageB) return
        (ids + pendingRestoreIds).distinct().forEach { id ->
            if (isLandscapeWidget(id) != landscape) return@forEach
            val g = gridRect(id, landscape) ?: return@forEach
            val swapped = shiftWidgetColForSwappedPages(g, pageA, pageB, columns, GRID_SUB)
            if (swapped != g) setGridRect(id, swapped, landscape)
        }
    }

    /** 列数変更時に全ウィジェットの所属ページを保って再配置し、占有セル集合(cellKey)を返す */
    fun remapForColumnChange(oldColumns: Int, newColumns: Int, landscape: Boolean): Set<Long> {
        val occupiedCells = HashSet<Long>()
        if (oldColumns <= 0 || newColumns <= 0 || oldColumns == newColumns) return occupiedCells
        val placed = ArrayList<WidgetGrid>()
        (ids + pendingRestoreIds).distinct().forEach { id ->
            if (isLandscapeWidget(id) != landscape) return@forEach
            val g = gridRect(id, landscape) ?: return@forEach
            val remapped = remapWidgetColForColumnsChange(g, oldColumns, newColumns, GRID_SUB)
            val resolved = resolveWidgetOverlapInPage(remapped, placed, newColumns, GRID_SUB)
            if (resolved != g) setGridRect(id, resolved, landscape)
            placed.add(resolved)
            for (r in (resolved.row / GRID_SUB)..((resolved.row + resolved.spanY - 1) / GRID_SUB)) {
                for (c in (resolved.col / GRID_SUB)..((resolved.col + resolved.spanX - 1) / GRID_SUB)) {
                    occupiedCells.add(cellKey(r, c))
                }
            }
        }
        return occupiedCells
    }

    /** 提供元の最小サイズ(dp) */
    fun infoMinSizeDp(id: Int): Pair<Int, Int> {
        val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull() ?: return Pair(100, 100)
        val d = context.resources.displayMetrics.density
        val tcW = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) info.targetCellWidth else 0
        val tcH = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) info.targetCellHeight else 0
        return resolveWidgetMinSizeDp(info.minWidth, info.minHeight, tcW, tcH, d)
    }

    /** レイアウト上の実サイズをウィジェットへ通知（API 31+ は OPTION_APPWIDGET_SIZES も併せて通知し二重発火を防ぐ） */
    fun updateWidgetOptions(id: Int, widthDp: Int, heightDp: Int) {
        val w = widthDp.coerceAtLeast(40)
        val h = heightDp.coerceAtLeast(20)
        val opts = options(w, h)
        val hv = hostViews.firstOrNull { it.appWidgetId == id }
        if (hv != null) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                runCatching {
                    hv.updateAppWidgetSize(opts, listOf(android.util.SizeF(w.toFloat(), h.toFloat())))
                }.onFailure {
                    runCatching { manager.updateAppWidgetOptions(id, opts) }
                }
            } else {
                runCatching { hv.updateAppWidgetOptions(opts) }
            }
        } else {
            runCatching { manager.updateAppWidgetOptions(id, opts) }
        }
    }

    /** 未配置フローティングからホームへ配置確定した直後に提供元へ更新ブロードキャストを送り、RemoteViewsAdapter の再バインドを促す */
    fun refreshWidget(id: Int) {
        if (id in hidden || id !in ids) return
        val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull() ?: return
        runCatching {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                component = info.provider
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id))
            }
            context.sendBroadcast(intent)
        }.onFailure {
            android.util.Log.w("EtherealWidget", "refreshWidget failed for $id (${info.provider})", it)
        }
    }

    fun screenWidthDp(): Int = context.resources.configuration.screenWidthDp.let { if (it <= 0) 360 else it }

    fun defaultWidthDp(): Int = max(MIN_WIDTH_DP, screenWidthDp() - 24)

    fun defaultHeightDp(info: AppWidgetProviderInfo): Int {
        val density = context.resources.displayMetrics.density
        val tcW = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) info.targetCellWidth else 0
        val tcH = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) info.targetCellHeight else 0
        val h = resolveWidgetMinSizeDp(info.minWidth, info.minHeight, tcW, tcH, density).second
        return h.coerceIn(60, 600)
    }

    /** 保存済みサイズ（無ければ既定値） */
    fun sizeOf(id: Int): Pair<Int, Int> {
        val raw = prefs.getString(sizeKey(id), null)
        if (raw != null) {
            val parts = raw.split(",")
            if (parts.size == 2) {
                val w = parts[0].toIntOrNull()
                val h = parts[1].toIntOrNull()
                if (w != null && h != null) {
                    return Pair(w.coerceIn(MIN_WIDTH_DP, screenWidthDp()), h.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP))
                }
            }
        }
        val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()
        return Pair(defaultWidthDp(), if (info != null) defaultHeightDp(info) else 100)
    }

    private fun saveSize(id: Int, w: Int, h: Int) {
        prefs.edit().putString(sizeKey(id), "$w,$h").apply()
    }

    /** サイズを保存して AppWidgetManager とホストビューへ反映 */
    fun setSize(id: Int, widthDp: Int, heightDp: Int) {
        val w = widthDp.coerceIn(MIN_WIDTH_DP, screenWidthDp())
        val h = heightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)
        saveSize(id, w, h)
        updateWidgetOptions(id, w, h)
    }

    fun heightDp(id: Int): Int = sizeOf(id).second

    private fun options(widthDp: Int, heightDp: Int): Bundle {
        val bundle = Bundle()
        bundle.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
        bundle.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
        bundle.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
        bundle.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        return bundle
    }

    private fun save() {
        prefs.edit().putString("ids", mergePersistedWidgetIds(ids, pendingRestoreIds)).apply()
    }
}

