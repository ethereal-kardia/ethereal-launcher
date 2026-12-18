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

/** 1セルを4サブ単位に分割した座標系（1/4グリッド配置用）。WidgetGrid の col/row/spanX/spanY はこの単位。 */
const val GRID_SUB = 4

data class WidgetGrid(val col: Int, val row: Int, val spanX: Int, val spanY: Int)


class WidgetHostManager(private val context: Context) {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)
    private val prefs: SharedPreferences = context.getSharedPreferences("ethereal_widgets", Context.MODE_PRIVATE)

    private val ids = mutableListOf<Int>()
    private val hostViews = mutableListOf<AppWidgetHostView>()

    companion object {
        const val HOST_ID = 0x4574
        const val MIN_WIDTH_DP = 80
        const val MIN_HEIGHT_DP = 40
        const val MAX_HEIGHT_DP = 1200
    }

    fun start() {
        host.startListening()
    }

    fun stop() {
        host.stopListening()
    }

    fun providers(): List<AppWidgetProviderInfo> = manager.getInstalledProviders()

    fun allocate(): Int = host.allocateAppWidgetId()

    fun tryBind(id: Int, info: AppWidgetProviderInfo): Boolean =
        manager.bindAppWidgetIdIfAllowed(id, info.provider, options(defaultWidthDp(), defaultHeightDp(info)))

    fun bindIntent(id: Int, info: AppWidgetProviderInfo): Intent {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        return intent
    }

    fun configureIntent(id: Int): Intent? {
        val info = manager.getAppWidgetInfo(id) ?: return null
        val c = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(c).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }

    fun addView(id: Int): Boolean {
        if (id in ids) return false

        val info = manager.getAppWidgetInfo(id) ?: return false
        if (!prefs.contains(sizeKey(id))) {
            saveSize(id, defaultWidthDp(), defaultHeightDp(info))
        }
        val (w, h) = sizeOf(id)
        // 提供元ウィジェットのRemoteViewsインフレ等で例外を投げるアプリがあるため、
        // ここで捕まえてIDを破棄する（ランチャー本体を落とさない）
        val v = try {
            manager.updateAppWidgetOptions(id, options(w, h))
            val view = host.createView(context, id, info)
            view.setAppWidget(id, info)
            view
        } catch (t: Throwable) {
            android.util.Log.w("EtherealWidget", "createView failed for $id (${info.provider})", t)
            discard(id)
            return false
        }
        ids.add(id)
        hostViews.add(v)
        save()
        return true
    }

    fun restore(): List<AppWidgetHostView> {
        ids.clear()
        hostViews.clear()
        hidden.clear()
        // 前回セッションでUndo待ちのまま残った隠しIDは、Undo猶予が切れているので破棄する
        val staleHidden = (prefs.getString("hidden_ids", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        staleHidden.forEach { hid ->
            runCatching { host.deleteAppWidgetId(hid) }
            prefs.edit().remove(sizeKey(hid)).remove(gridKey(hid, false)).remove(gridKey(hid, true)).remove(lockKey(hid)).apply()
        }
        prefs.edit().remove("hidden_ids").apply()
        val idsStr = prefs.getString("ids", "") ?: ""
        val staleSet = staleHidden.toSet()
        // 再起動直後は提供元の情報が一時的に取れない/生成に失敗することがある。
        // その時にIDを捨てるとウィジェットが永久に消えるので、復元できたIDだけで上書きし、
        // 失敗したIDは次回起動の再試行に回す。
        val keptIds = mutableListOf<Int>()
        idsStr.split(",").map { it.toIntOrNull() }.filterNotNull().filter { it !in staleSet }.forEach { id ->
            val info = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()
            if (info == null) {
                android.util.Log.w("EtherealWidget", "restore: provider info null for $id (keep id for retry)")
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
                v.setAppWidget(id, info)
                ids.add(id)
                hostViews.add(v)
                keptIds.add(id)
            } catch (t: Throwable) {
                android.util.Log.w("EtherealWidget", "restore: createView failed for $id (${info.provider})", t)
                keptIds.add(id)
            }
        }
        prefs.edit().putString("ids", keptIds.joinToString(",")).apply()
        return hostViews.toList()
    }

    /** 再起動直後に復元しきれなかったIDが残っていれば true（onResumeで再試行する用） */
    fun hasPendingRestore(): Boolean {
        val stored = (prefs.getString("ids", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        return stored.any { it !in ids }
    }

    fun views(): List<AppWidgetHostView> = hostViews.filter { it.appWidgetId !in hidden }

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
        if (id !in ids) return
        hidden.remove(id)
        persistHidden()
        ids.remove(id)
        hostViews.removeIf { it.appWidgetId == id }
        try {
            host.deleteAppWidgetId(id)
        } catch (e: Exception) {}
        prefs.edit().remove(sizeKey(id)).remove(gridKey(id, false)).remove(gridKey(id, true)).remove(lockKey(id)).apply()
        save()
    }

    fun discard(id: Int) {
        ids.remove(id)
        hostViews.removeIf { it.appWidgetId == id }
        try {
            host.deleteAppWidgetId(id)
        } catch (e: Exception) {}
        prefs.edit().remove(sizeKey(id)).remove(gridKey(id, false)).remove(gridKey(id, true)).remove(lockKey(id)).apply()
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
    fun gridRect(id: Int, landscape: Boolean = false): WidgetGrid? {
        val raw = prefs.getString(gridKey(id, landscape), null) ?: return null
        val p = raw.split(",")
        if (p.size == 5 && p[0] == "u") {
            // 現行形式 "u,col,row,spanX,spanY"（サブ単位）
            val c = p[1].toIntOrNull() ?: return null
            val r = p[2].toIntOrNull() ?: return null
            val sx = p[3].toIntOrNull() ?: return null
            val sy = p[4].toIntOrNull() ?: return null
            return WidgetGrid(c, r, sx, sy)
        }
        if (p.size == 4) {
            // 旧形式（セル単位）→ サブ単位へ移行
            val c = p[0].toIntOrNull() ?: return null
            val r = p[1].toIntOrNull() ?: return null
            val sx = p[2].toIntOrNull() ?: return null
            val sy = p[3].toIntOrNull() ?: return null
            return WidgetGrid(c * GRID_SUB, r * GRID_SUB, sx * GRID_SUB, sy * GRID_SUB)
        }
        return null
    }

    fun setGridRect(id: Int, g: WidgetGrid, landscape: Boolean = false) {
        prefs.edit().putString(gridKey(id, landscape), "u,${g.col},${g.row},${g.spanX},${g.spanY}").apply()
    }

    /** 提供元の最小サイズ(dp) */
    fun infoMinSizeDp(id: Int): Pair<Int, Int> {
        val info = manager.getAppWidgetInfo(id) ?: return Pair(100, 100)
        val d = context.resources.displayMetrics.density
        return Pair((info.minWidth / d).toInt(), (info.minHeight / d).toInt())
    }

    /** レイアウト上の実サイズをウィジェットへ通知 */
    fun updateWidgetOptions(id: Int, widthDp: Int, heightDp: Int) {
        val opts = options(widthDp.coerceAtLeast(40), heightDp.coerceAtLeast(20))
        manager.updateAppWidgetOptions(id, opts)
        hostViews.firstOrNull { it.appWidgetId == id }?.updateAppWidgetOptions(opts)
    }

    fun screenWidthDp(): Int = context.resources.configuration.screenWidthDp.let { if (it <= 0) 360 else it }

    fun defaultWidthDp(): Int = max(MIN_WIDTH_DP, screenWidthDp() - 24)

    fun defaultHeightDp(info: AppWidgetProviderInfo): Int {
        val density = context.resources.displayMetrics.density
        val h = (info.minHeight / density).toInt()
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
        val info = manager.getAppWidgetInfo(id)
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
        val opts = options(w, h)
        manager.updateAppWidgetOptions(id, opts)
        hostViews.firstOrNull { it.appWidgetId == id }?.updateAppWidgetOptions(opts)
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
        prefs.edit().putString("ids", ids.joinToString(",")).apply()
    }
}
