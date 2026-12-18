package jp.kirin.ethereal

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap



/** ウィジェットピッカーダイアログ（アプリ別グループ化＋検索＋プレビュー付き） */
@Composable
internal fun WidgetPickerDialog(
    activity: Context,
    widgetManager: WidgetHostManager,
    onSelect: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val pm = activity.packageManager
    var pickerQuery by remember { mutableStateOf("") }
    // アプリごとにグループ化して見出しを付ける
    // (debug/release 等でパッケージが分かれていても同じアプリ名なら1グループにまとめる)
    val groups = remember {
        widgetManager.providers()
            .groupBy { it.provider.packageName }
            .map { (pkg, list) ->
                val appLabel = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                Triple(pkg, appLabel, list.sortedBy { safeWidgetLabel(it, pm) })
            }
            .groupBy { it.second }
            .map { (appLabel, members) ->
                Triple(members.first().first, appLabel, members.flatMap { it.third })
            }
            .sortedBy { it.second.lowercase() }
    }
    val q = pickerQuery.trim()
    val qt = SearchUtil.tokens(q)
    val filtered = if (q.isEmpty()) groups else groups.mapNotNull { (pkg, appLabel, list) ->
        val l2 = list.filter {
            SearchUtil.matches(appLabel, qt) || SearchUtil.matches(safeWidgetLabel(it, pm), qt)
        }
        if (l2.isEmpty()) null else Triple(pkg, appLabel, l2)
    }
    DarkDialog(
        title = "ウィジェットを追加",
        onDismiss = { onDismiss() },
        maxWidth = 560.dp,
        buttons = {
            DialogTextButton("キャンセル", onClick = { onDismiss() })
        }
    ) {
        DarkSearchField(
            value = pickerQuery,
            onValueChange = { pickerQuery = it },
            placeholder = "アプリ・ウィジェットを検索",
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        if (filtered.isEmpty()) {
            Text(
                if (q.isEmpty()) "ウィジェットが見つからなかった" else "「$q」に一致するウィジェットはない",
                color = DDim,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filtered.forEach { (pkg, appLabel, list) ->
                    // 同じラベルのウィジェットが複数パッケージにまたがる場合だけパッケージ名を添える
                    val dupLabels = list.groupingBy { safeWidgetLabel(it, pm) }
                        .eachCount().filterValues { it > 1 }.keys
                    item(key = "header/$pkg", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            "$appLabel (${list.size})",
                            color = DAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(list, key = { it.provider.flattenToString() + "/" + safeWidgetLabel(it, pm) }) { info ->
                        Column(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onSelect(info)
                                }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.fillMaxWidth().height(96.dp)) {
                                WidgetPreviewCard(info, activity, 140, 90)
                            }
                            Text(
                                safeWidgetLabel(info, pm).let { lbl ->
                                    if (lbl in dupLabels) "$lbl (${info.provider.packageName})" else lbl
                                },
                                color = Color.White,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
