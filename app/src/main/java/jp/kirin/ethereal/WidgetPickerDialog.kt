package jp.kirin.ethereal

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    // アプリごとにグループ化して見出しを付ける（IOスレッドで非同期ロード）
    // (debug/release 等でパッケージが分かれていても同じアプリ名なら1グループにまとめる)
    val groups by produceState<List<Triple<String, String, List<Pair<AppWidgetProviderInfo, String>>>>?>(initialValue = null, widgetManager) {
        value = withContext(Dispatchers.IO) {
            widgetManager.providers()
                .groupBy { it.provider.packageName }
                .map { (pkg, list) ->
                    val appLabel = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                    val labeled = list
                        .map { it to safeWidgetLabel(it, pm) }
                        .sortedBy { SearchUtil.normalize(it.second) }
                    Triple(pkg, appLabel, labeled)
                }
                .groupBy { it.second }
                .map { (appLabel, members) ->
                    Triple(members.first().first, appLabel, members.flatMap { it.third })
                }
                .sortedBy { SearchUtil.normalize(it.second) }
        }
    }
    val q = pickerQuery.trim()
    val qt = remember(q) { SearchUtil.tokens(q) }
    val loadedGroups = groups
    val filtered = remember(loadedGroups, qt) {
        if (loadedGroups == null) emptyList() else if (qt.isEmpty()) loadedGroups else loadedGroups.mapNotNull { (pkg, appLabel, list) ->
            val l2 = list.filter { (_, wLabel) ->
                SearchUtil.matches("$appLabel $wLabel", qt)
            }
            if (l2.isEmpty()) null else Triple(pkg, appLabel, l2)
        }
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
        if (loadedGroups == null) {
            Text(
                "読み込み中…",
                color = DDim,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else if (filtered.isEmpty()) {
            Text(
                if (qt.isEmpty()) "ウィジェットが見つからなかった" else "「$q」に一致するウィジェットはない",
                color = DDim,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(140.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filtered.forEachIndexed { gi, (pkg, appLabel, list) ->
                    // 同じラベルのウィジェットが複数パッケージにまたがる場合だけパッケージ名を添える
                    val dupLabels = list.groupingBy { it.second }
                        .eachCount().filterValues { it > 1 }.keys
                    item(key = "header/$gi/$pkg", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            "$appLabel (${list.size})",
                            color = DAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    itemsIndexed(list, key = { idx, (info, _) -> "${info.provider.flattenToString()}/${info.profile.hashCode()}/$gi/$idx" }) { _, (info, lbl) ->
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
                                if (lbl in dupLabels) "$lbl (${info.provider.packageName})" else lbl,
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
