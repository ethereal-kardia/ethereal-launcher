package jp.kirin.ethereal

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun HomeMenu(
    onOpenSettings: () -> Unit,
    onAddWidget: () -> Unit,
    onManageHidden: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ethereal") },
        text = {
            Column {
                TextButton(onClick = { onOpenSettings() }) { Text("設定") }
                TextButton(onClick = { onAddWidget() }) { Text("ウィジェットを追加") }
                TextButton(onClick = { onManageHidden() }) { Text("非表示のアプリ") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("閉じる") }
        }
    )
}