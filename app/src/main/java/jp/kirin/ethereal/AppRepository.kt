package jp.kirin.ethereal

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import android.view.View
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator
import java.util.Locale

data class AppEntry(
    val label: String,
    val component: ComponentName,
    val icon: Drawable
)

object AppRepository {
    /** ホーム・ドック・ドロワーで通常アプリと同じように配置できる「アプリ一覧」仮想アイコン */
    val DRAWER_ACTION_COMPONENT: ComponentName = ComponentName("jp.kirin.ethereal", "action.Drawer")
    val DRAWER_ACTION_KEY: String = DRAWER_ACTION_COMPONENT.flattenToString()

    fun isDrawerAction(entry: AppEntry): Boolean = entry.component == DRAWER_ACTION_COMPONENT
    fun isDrawerActionKey(key: String): Boolean = key == DRAWER_ACTION_KEY

    private val drawerActionDrawable: Drawable by lazy {
        object : Drawable() {
            private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 28, 36, 44)
                style = Paint.Style.FILL
            }
            private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 255, 255, 255)
                style = Paint.Style.STROKE
            }
            private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            override fun draw(canvas: Canvas) {
                val b = bounds
                val w = b.width().toFloat().coerceAtLeast(1f)
                val h = b.height().toFloat().coerceAtLeast(1f)
                val cx = b.exactCenterX()
                val cy = b.exactCenterY()
                val r = minOf(w, h) * 0.46f
                canvas.drawCircle(cx, cy, r, bgPaint)
                ringPaint.strokeWidth = r * 0.06f
                canvas.drawCircle(cx, cy, r - ringPaint.strokeWidth * 0.5f, ringPaint)
                val step = r * 0.42f
                val dotR = r * 0.11f
                for (row in -1..1) {
                    for (col in -1..1) {
                        canvas.drawCircle(cx + col * step, cy + row * step, dotR, dotPaint)
                    }
                }
            }
            override fun setAlpha(alpha: Int) { bgPaint.alpha = alpha; dotPaint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { dotPaint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
            override fun getIntrinsicWidth(): Int = 128
            override fun getIntrinsicHeight(): Int = 128
        }
    }

    /** 前回の結果。onResume ごとにアイコンを再デコード＆全リスト再コンポーズしないよう使い回す */
    private var cached: List<AppEntry> = emptyList()

    /** 全UI（ホーム/ドロワー/ドック/ダイアログ）で共有するアイコン Bitmap キャッシュ */
    private val bitmapCache = LruCache<String, ImageBitmap>(384)

    /** 共有キャッシュ経由で ImageBitmap を取得（重複 toBitmap() を根絶） */
    fun iconBitmap(entry: AppEntry, sizePx: Int = 128): ImageBitmap {
        val key = "${entry.component.flattenToString()}_$sizePx"
        bitmapCache.get(key)?.let { return it }
        val bmp = entry.icon.toBitmap(sizePx, sizePx).asImageBitmap()
        bitmapCache.put(key, bmp)
        return bmp
    }

    /** MAIN/LAUNCHER な全アプリを取得。自アプリ(jp.kirin.ethereal)は除外。label を Collator(Locale.JAPAN) で昇順ソート */
    fun load(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, 0)
        val old = cached.associateBy { it.component }

        val drawerEntry = old[DRAWER_ACTION_COMPONENT]
            ?: AppEntry("アプリ一覧", DRAWER_ACTION_COMPONENT, drawerActionDrawable)

        // Filter out self-app and sort by label
        val appEntries = (resolveInfos
            .filter { it.activityInfo.packageName != context.packageName }
            .map { ri ->
                val label = ri.loadLabel(pm).toString()
                val component = ComponentName(ri.activityInfo.packageName, ri.activityInfo.name)
                val prev = old[component]
                // 同じアプリなら前回の AppEntry（Drawable インスタンス）を使い回して再デコードを防ぐ
                if (prev != null && prev.label == label) prev
                else AppEntry(label, component, ri.loadIcon(pm))
            } + drawerEntry)
            .sortedWith(compareBy(Collator.getInstance(Locale.JAPAN)) { it.label })

        cached = appEntries
        return appEntries
    }

    /** 無効化中(DISABLED_USER等)のランチャーアプリ一覧（表示は通常のload()に出てこない） */
    fun loadDisabled(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, PackageManager.MATCH_DISABLED_COMPONENTS)
        return resolveInfos
            .filter { it.activityInfo.packageName != context.packageName }
            .filter { ri ->
                val pkg = ri.activityInfo.packageName
                val ai = ri.activityInfo.applicationInfo
                val setting = runCatching { pm.getApplicationEnabledSetting(pkg) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
                ai != null && (!ai.enabled ||
                    setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
                    setting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
            }
            .map { ri ->
                AppEntry(
                    ri.loadLabel(pm).toString(),
                    ComponentName(ri.activityInfo.packageName, ri.activityInfo.name),
                    ri.loadIcon(pm)
                )
            }
            .sortedWith(compareBy(Collator.getInstance(Locale.JAPAN)) { it.label })
    }

    /** アプリを起動。sourceView/sourceBounds があればアイコン位置からのスケール展開トランジションを適用する */
    fun launch(context: Context, entry: AppEntry, sourceView: View? = null, sourceBounds: Rect? = null) {
        if (isDrawerAction(entry)) return
        RecentStore.record(context, entry.component.flattenToString())
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(entry.component)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (sourceBounds != null) {
            intent.sourceBounds = sourceBounds
        }
        val options = when {
            sourceView != null && sourceBounds != null -> {
                val loc = IntArray(2)
                sourceView.getLocationOnScreen(loc)
                val sx = (sourceBounds.left - loc[0]).coerceAtLeast(0)
                val sy = (sourceBounds.top - loc[1]).coerceAtLeast(0)
                val sw = sourceBounds.width().coerceAtLeast(1)
                val sh = sourceBounds.height().coerceAtLeast(1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    ActivityOptions.makeClipRevealAnimation(sourceView, sx, sy, sw, sh).toBundle()
                } else {
                    ActivityOptions.makeScaleUpAnimation(sourceView, sx, sy, sw, sh).toBundle()
                }
            }
            sourceView != null -> {
                val cx = sourceView.width / 2
                val cy = sourceView.height / 2
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    ActivityOptions.makeClipRevealAnimation(sourceView, cx, cy, 48, 48).toBundle()
                } else {
                    ActivityOptions.makeScaleUpAnimation(sourceView, cx, cy, 48, 48).toBundle()
                }
            }
            else -> null
        }
        try {
            context.startActivity(intent, options)
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "アプリを開けませんでした", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** ACTION_APPLICATION_DETAILS_SETTINGS + Uri.fromParts("package", packageName, null) でアプリ情報画面へ */
    fun openAppInfo(context: Context, entry: AppEntry) {
        if (isDrawerAction(entry)) return
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.fromParts("package", entry.component.packageName, null)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "アプリ情報を開けませんでした", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null)) でアンインストール確認ダイアログ */
    fun uninstall(context: Context, entry: AppEntry) {
        if (isDrawerAction(entry)) return
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = android.net.Uri.fromParts("package", entry.component.packageName, null)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "アンインストール画面を開けませんでした", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}