package jp.kirin.ethereal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
    drawerColumns: Int,
    clockVisible: Boolean,
    labelsVisible: Boolean,
    iconScale: Int,
    widgetPadding: Int,
    onColumnsChange: (Int) -> Unit,
    onDrawerColumnsChange: (Int) -> Unit,
    onClockVisibleChange: (Boolean) -> Unit,
    onLabelsVisibleChange: (Boolean) -> Unit,
    onIconScaleChange: (Int) -> Unit,
    onWidgetPaddingChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("設定") },
        text = {
            Column {
                Text("ホームの列数", fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 5, 6).forEach { num ->
                        ColumnChoice(
                            label = "$num",
                            selected = num == columns,
                            onClick = { onColumnsChange(num) }
                        )
                    }
                }

                Text("ドロワーの列数", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 5, 6).forEach { num ->
                        ColumnChoice(
                            label = "$num",
                            selected = num == drawerColumns,
                            onClick = { onDrawerColumnsChange(num) }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("時計を表示", modifier = Modifier.weight(1f))
                    Switch(
                        checked = clockVisible,
                        onCheckedChange = onClockVisibleChange
                    )
                }

                Text("アイコンの大きさ", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ColumnChoice(
                        label = "小",
                        selected = iconScale == 0,
                        onClick = { onIconScaleChange(0) }
                    )
                    ColumnChoice(
                        label = "中",
                        selected = iconScale == 1,
                        onClick = { onIconScaleChange(1) }
                    )
                    ColumnChoice(
                        label = "大",
                        selected = iconScale == 2,
                        onClick = { onIconScaleChange(2) }
                    )
                }

                Row(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("アプリ名を表示", modifier = Modifier.weight(1f))
                    Switch(
                        checked = labelsVisible,
                        onCheckedChange = onLabelsVisibleChange
                    )
                }

                Text("ウィジェットの余白", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 8, 16, 24).forEach { pad ->
                        ColumnChoice(
                            label = "${pad}dp",
                            selected = pad == widgetPadding,
                            onClick = { onWidgetPaddingChange(pad) }
                        )
                    }
                }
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
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}