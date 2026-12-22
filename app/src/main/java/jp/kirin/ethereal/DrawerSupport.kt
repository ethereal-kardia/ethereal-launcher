package jp.kirin.ethereal

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** 名前順インデックス用のグループ（あかさたな…/A-Z/#） */
fun sortGroupKey(label: String): String {
    val n = SearchUtil.normalize(label).trimStart()
    val c = n.firstOrNull() ?: return "#"
    if (c in 'a'..'z') return c.uppercase()
    if (c.isDigit()) return "#"
    val code = c.code
    return when {
        code in 0x3041..0x304A || code == 0x3094 -> "あ"
        code in 0x304B..0x3054 -> "か"
        code in 0x3055..0x305E -> "さ"
        code in 0x305F..0x3069 -> "た"
        code in 0x306A..0x306E -> "な"
        code in 0x306F..0x307D -> "は"
        code in 0x307E..0x3082 -> "ま"
        code in 0x3083..0x3088 -> "や"
        code in 0x3089..0x308D -> "ら"
        code in 0x308E..0x3093 -> "わ"
        else -> "他"
    }
}

/** ドロワー表示順を決定する純粋関数（検索中はランク順を保持、通常時は名前順または保存順） */
internal fun <T> orderDrawerItems(
    items: List<T>,
    hasQuery: Boolean,
    sortAlpha: Boolean,
    savedOrder: List<String>,
    keyOf: (T) -> String,
    labelOf: (T) -> String
): List<T> {
    if (hasQuery) return items
    if (sortAlpha) return items.sortedBy { SearchUtil.normalize(labelOf(it)).trimStart() }
    if (savedOrder.isEmpty()) return items
    val idx = HashMap<String, Int>(savedOrder.size)
    savedOrder.forEachIndexed { i, k -> idx[k] = i }
    return items.sortedBy { idx[keyOf(it)] ?: Int.MAX_VALUE }
}

/** 名前順インデックスバー用の (グループ文字, 先頭インデックス) 一覧を構築する純粋関数 */
internal fun <T> buildDrawerIndexGroups(
    ordered: List<T>,
    sortAlpha: Boolean,
    hasQuery: Boolean,
    labelOf: (T) -> String
): List<Pair<String, Int>> {
    if (!sortAlpha || hasQuery) return emptyList()
    val out = ArrayList<Pair<String, Int>>()
    var prev: String? = null
    ordered.forEachIndexed { i, item ->
        val g = sortGroupKey(labelOf(item))
        if (g != prev) {
            out.add(g to i)
            prev = g
        }
    }
    return out
}

/** ドラッグ中の指X座標が画面左右どちらの端ゾーンにあるかを返す（-1=左端, 1=右端, 0=中央） */
internal fun computeEdgeSlideDirection(
    fingerX: Float,
    rootLeft: Float,
    rootWidth: Float,
    edgeZonePx: Float
): Int {
    if (rootWidth <= edgeZonePx * 2f || edgeZonePx <= 0f) return 0
    val localX = fingerX - rootLeft
    return when {
        localX <= edgeZonePx -> -1
        localX >= rootWidth - edgeZonePx -> 1
        else -> 0
    }
}

/** ドロワーを透過させて背後のホーム画面を見せながら指に追従するゴースト */
@Composable
fun DrawerDragGhostOverlay(
    ghost: DrawerDragGhost,
    rootOrigin: Offset,
    appsByKey: Map<String, AppEntry>,
    iconScale: Int
) {
    ghost.app?.let { app ->
        val bmp = remember(app.component) { runCatching { AppRepository.iconBitmap(app, 128) }.getOrNull() } ?: return@let
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (ghost.pos.x - rootOrigin.x - 32.dp.toPx()).toInt(),
                        (ghost.pos.y - rootOrigin.y - 32.dp.toPx()).toInt()
                    )
                }
                .size(64.dp)
                .graphicsLayer { alpha = 0.92f; scaleX = 1.1f; scaleY = 1.1f },
            contentAlignment = Alignment.Center
        ) {
            Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(52.dp))
        }
    }
    ghost.folder?.let { folder ->
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (ghost.pos.x - rootOrigin.x - 32.dp.toPx()).toInt(),
                        (ghost.pos.y - rootOrigin.y - 32.dp.toPx()).toInt()
                    )
                }
                .size(64.dp)
                .graphicsLayer { alpha = 0.92f; scaleX = 1.1f; scaleY = 1.1f },
            contentAlignment = Alignment.Center
        ) {
            FolderCell(folder, appsByKey, onOpen = {}, showLabel = false, scale = iconScale, interactive = false)
        }
    }
}