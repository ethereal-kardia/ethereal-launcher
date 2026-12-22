package jp.kirin.ethereal

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 元のアスペクト比を保ったまま maxW x maxH 以内に収まる描画サイズを返す */
internal fun fitPreviewSize(intrinsicW: Int, intrinsicH: Int, maxW: Int, maxH: Int): Pair<Int, Int> {
    val safeMaxW = maxW.coerceAtLeast(1)
    val safeMaxH = maxH.coerceAtLeast(1)
    if (intrinsicW <= 0 || intrinsicH <= 0) return safeMaxW to safeMaxH
    val scale = minOf(safeMaxW.toFloat() / intrinsicW, safeMaxH.toFloat() / intrinsicH)
    val w = (intrinsicW * scale).toInt().coerceIn(1, safeMaxW)
    val h = (intrinsicH * scale).toInt().coerceIn(1, safeMaxH)
    return w to h
}

/** ウィジェット提供元のプレビュー画像を生成する。previewLayout(API31+) → previewImage → アプリアイコン の順で試す */
object WidgetPreview {
    // 最大 16MB（KB単位）のメモリ上限付きキャッシュ
    private val cache = object : android.util.LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    @android.annotation.SuppressLint("ResourceType")
    suspend fun loadSuspend(ctx: Context, info: AppWidgetProviderInfo, widthDp: Int, heightDp: Int): Bitmap? {
        val cacheKey = "${info.provider.flattenToShortString()}:${widthDp}x${heightDp}"
        cache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val pm = ctx.packageManager
        val pkg = info.provider.packageName
        val density = ctx.resources.displayMetrics.density
        val targetW = (widthDp * density).toInt().coerceIn(64, 1200)
        val targetH = (heightDp * density).toInt().coerceIn(64, 1200)

        // 1) API 31+ の previewLayout は Main スレッドで安全にインフレート・描画する
        if (Build.VERSION.SDK_INT >= 31 && info.previewLayout != 0) {
            val layoutId = info.previewLayout
            val rendered = withContext(Dispatchers.Main) {
                runCatching {
                    val pkgCtx = ctx.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
                    val view = LayoutInflater.from(pkgCtx).inflate(layoutId, null)
                    val wSpec = View.MeasureSpec.makeMeasureSpec(targetW, View.MeasureSpec.EXACTLY)
                    val hSpec = View.MeasureSpec.makeMeasureSpec(targetH, View.MeasureSpec.EXACTLY)
                    view.measure(wSpec, hSpec)
                    view.layout(0, 0, targetW, targetH)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bmp))
                    bmp
                }.getOrNull()
            }
            if (rendered != null) {
                cache.put(cacheKey, rendered)
                return rendered
            }
        }
        // 2) previewImage リソース / 3) アプリアイコン（IOスレッド）
        val fallback = withContext(Dispatchers.IO) {
            if (info.previewImage != 0) {
                runCatching {
                    val pkgCtx = ctx.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
                    val d = pkgCtx.resources.getDrawable(info.previewImage, null)
                    val (w, h) = fitPreviewSize(d.intrinsicWidth, d.intrinsicHeight, targetW, targetH)
                    d.toBitmap(w, h, Bitmap.Config.ARGB_8888)
                }.getOrNull()?.let { return@withContext it }
            }
            runCatching {
                val d = pm.getApplicationIcon(pkg)
                d.toBitmap(192, 192, Bitmap.Config.ARGB_8888)
            }.getOrNull()
        }
        if (fallback != null) cache.put(cacheKey, fallback)
        return fallback
    }
}

@Composable
fun WidgetPreviewCard(info: AppWidgetProviderInfo, ctx: Context, widthDp: Int = 140, heightDp: Int = 90) {
    val bmp by produceState<Bitmap?>(initialValue = null, info.provider, widthDp, heightDp) {
        value = runCatching { WidgetPreview.loadSuspend(ctx, info, widthDp, heightDp) }.getOrNull()
    }
    Box(
        Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp)).padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null && !b.isRecycled) {
            val img = remember(b) { b.asImageBitmap() }
            val label = remember(info.provider) { safeWidgetLabel(info, ctx.packageManager) }
            Image(
                bitmap = img,
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Widgets, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}
