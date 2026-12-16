package jp.kirin.ethereal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsDialog(
    columns: Int,
    gridRows: Int,
    drawerColumns: Int,
    clockVisible: Boolean,
    searchVisible: Boolean,
    homeLabelsVisible: Boolean,
    drawerLabelsVisible: Boolean,
    iconScale: Int,
    widgetPadding: Int,
    subgridStep: Int,
    onColumnsChange: (Int) -> Unit,
    onGridRowsChange: (Int) -> Unit,
    onDrawerColumnsChange: (Int) -> Unit,
    onClockVisibleChange: (Boolean) -> Unit,
    onSearchVisibleChange: (Boolean) -> Unit,
    onHomeLabelsVisibleChange: (Boolean) -> Unit,
    onDrawerLabelsVisibleChange: (Boolean) -> Unit,
    onIconScaleChange: (Int) -> Unit,
    onWidgetPaddingChange: (Int) -> Unit,
    onSubgridStepChange: (Int) -> Unit,
    backupMsg: String? = null,
    onBackup: () -> Unit = {},
    onRestore: () -> Unit = {},
    updateVersion: String? = null,
    updateBusy: Boolean = false,
    updateChecking: Boolean = false,
    updateStatusMsg: String? = null,
    onCheckUpdate: () -> Unit = {},
    onUpdate: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val iconLabels = listOf("小", "中", "大", "特大", "最大")
    val iconDps = listOf(36, 44, 52, 62, 72)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("設定") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                StepperRow(
                    label = "ホームの列数",
                    value = "$columns",
                    canMinus = columns > SettingsStore.MIN_COLUMNS,
                    canPlus = columns < SettingsStore.MAX_COLUMNS,
                    onMinus = { onColumnsChange(columns - 1) },
                    onPlus = { onColumnsChange(columns + 1) }
                )
                StepperRow(
                    label = "ホームの行数",
                    value = "$gridRows",
                    canMinus = gridRows > SettingsStore.MIN_ROWS,
                    canPlus = gridRows < SettingsStore.MAX_ROWS,
                    onMinus = { onGridRowsChange(gridRows - 1) },
                    onPlus = { onGridRowsChange(gridRows + 1) }
                )
                StepperRow(
                    label = "ドロワーの列数",
                    value = "$drawerColumns",
                    canMinus = drawerColumns > SettingsStore.MIN_COLUMNS,
                    canPlus = drawerColumns < SettingsStore.MAX_COLUMNS,
                    onMinus = { onDrawerColumnsChange(drawerColumns - 1) },
                    onPlus = { onDrawerColumnsChange(drawerColumns + 1) }
                )
                StepperRow(
                    label = "アイコンの大きさ",
                    value = "${iconLabels[iconScale.coerceIn(0, 4)]} (${iconDps[iconScale.coerceIn(0, 4)]}dp)",
                    canMinus = iconScale > 0,
                    canPlus = iconScale < 4,
                    onMinus = { onIconScaleChange(iconScale - 1) },
                    onPlus = { onIconScaleChange(iconScale + 1) }
                )

                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("時計を表示", modifier = Modifier.weight(1f))
                    Switch(
                        checked = clockVisible,
                        onCheckedChange = onClockVisibleChange
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("検索バーを表示", modifier = Modifier.weight(1f))
                    Switch(
                        checked = searchVisible,
                        onCheckedChange = onSearchVisibleChange
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ホームでアプリ名を表示", modifier = Modifier.weight(1f))
                    Switch(
                        checked = homeLabelsVisible,
                        onCheckedChange = onHomeLabelsVisibleChange
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ドロワーでアプリ名を表示", modifier = Modifier.weight(1f))
                    Switch(
                        checked = drawerLabelsVisible,
                        onCheckedChange = onDrawerLabelsVisibleChange
                    )
                }

                Text("ウィジェットの余白", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 8, 16, 24, 32).forEach { pad ->
                        ColumnChoice(
                            label = "${pad}dp",
                            selected = pad == widgetPadding,
                            onClick = { onWidgetPaddingChange(pad) }
                        )
                    }
                }

                Text("配置の細かさ", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4 to "1セル", 2 to "1/2", 1 to "1/4").forEach { (v, label) ->
                        ColumnChoice(
                            label = label,
                            selected = v == subgridStep,
                            onClick = { onSubgridStepChange(v) }
                        )
                    }
                }

                Text("アップデート", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (updateVersion != null) {
                        TextButton(onClick = onUpdate, enabled = !updateBusy && !updateChecking) {
                            Text(if (updateBusy) "ダウンロード中…" else "v$updateVersion に更新")
                        }
                    }
                    TextButton(onClick = onCheckUpdate, enabled = !updateBusy && !updateChecking) {
                        Text(if (updateChecking) "確認中…" else "更新を確認")
                    }
                }
                if (updateStatusMsg != null) {
                    Text(updateStatusMsg, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
                }

                Text("バックアップと復元", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBackup) { Text("バックアップ") }
                    TextButton(onClick = onRestore) { Text("復元") }
                    if (backupMsg != null) {
                        Text(backupMsg, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    }
                }
                Text(
                    "配置・フォルダ・非表示・設定をJSONに保存/復元（ウィジェット本体は対象外）",
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("閉じる")
            }
        }
    )
}

@Composable
private fun StepperRow(
    label: String,
    value: String,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp)
        TextButton(onClick = onMinus, enabled = canMinus) { Text("−", fontSize = 18.sp) }
        Text(value, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        TextButton(onClick = onPlus, enabled = canPlus) { Text("＋", fontSize = 18.sp) }
    }
}

@Composable
private fun ColumnChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.White else Color.Gray,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        fontSize = 15.sp,
        modifier = Modifier
            .background(
                if (selected) Color(0xFF2E7D8A) else Color(0xFFE0E0E0),
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
