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
import kotlin.math.min

class WidgetHostManager(private val context: Context) {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)
    private val prefs: SharedPreferences = context.getSharedPreferences("ethereal_widgets", Context.MODE_PRIVATE)

    private val ids = mutableListOf<Int>()
    private val hostViews = mutableListOf<AppWidgetHostView>()

    companion object {
        const val HOST_ID = 0x4574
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
        manager.bindAppWidgetIdIfAllowed(id, info.provider, options(info))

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
        manager.updateAppWidgetOptions(id, options(info))
        val v = host.createView(context, id, info)
        v.setAppWidget(id, info)
        ids.add(id)
        hostViews.add(v)
        save()
        return true
    }

    fun restore(): List<AppWidgetHostView> {
        ids.clear()
        hostViews.clear()
        val idsStr = prefs.getString("ids", "") ?: ""
        idsStr.split(",").map { it.toIntOrNull() }.filterNotNull().forEach { id ->
            val info = manager.getAppWidgetInfo(id)
            if (info != null) {
                manager.updateAppWidgetOptions(id, options(info))
                val v = host.createView(context, id, info)
                v.setAppWidget(id, info)
                ids.add(id)
                hostViews.add(v)
            }
        }
        save()
        return hostViews.toList()
    }

    fun views(): List<AppWidgetHostView> = hostViews.toList()

    fun remove(id: Int) {
        if (id !in ids) return
        ids.remove(id)
        hostViews.removeIf { it.appWidgetId == id }
        try {
            host.deleteAppWidgetId(id)
        } catch (e: Exception) {}
        save()
    }

    fun discard(id: Int) {
        ids.remove(id)
        hostViews.removeIf { it.appWidgetId == id }
        try {
            host.deleteAppWidgetId(id)
        } catch (e: Exception) {}
        save()
    }

    fun heightDp(id: Int): Int {
        val info = manager.getAppWidgetInfo(id) ?: return 100
        return (info.minHeight / context.resources.displayMetrics.density).toInt().coerceIn(60, 400)
    }

    private fun options(info: AppWidgetProviderInfo): Bundle {
        val widthDp = max(60, min(400, context.resources.configuration.screenWidthDp - 32))
        val heightDp = (info.minHeight / context.resources.displayMetrics.density).toInt().coerceIn(60, 400)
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