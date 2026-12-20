package jp.kirin.ethereal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*

@Composable
fun HomeMenu(
    onOpenSettings: () -> Unit,
    onAddWidget: () -> Unit,
    onAddFolder: () -> Unit,
    onAddDrawerIcon: () -> Unit = {},
    onSelectDockApps: () -> Unit,
    onManageHidden: () -> Unit,
    onResetIconLayout: () -> Unit = {},
    homePages: Int = 2,
    homeVerticalPages: Int = 1,
    maxHomePages: Int = 99,
    onAddHomePage: () -> Unit = {},
    onRemoveHomePage: () -> Unit = {},
    onAddVerticalPage: () -> Unit = {},
    onRemoveVerticalPage: () -> Unit = {},
    updateVersion: String? = null,
    updateBusy: Boolean = false,
    updateMsg: String? = null,
    onUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    overview: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit
) {
    ScrimDialog(onDismiss = onDismiss, dismissOnPinchOut = true) {
        Box(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
        Surface(
            Modifier.widthIn(max = 380.dp).fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF12171C),
            contentColor = Color.White,
            shadowElevation = 16.dp
        ) {
            Column(Modifier.padding(vertical = 8.dp).verticalScroll(rememberScrollState())) {
                Text("ホームメニュー", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 8.dp))
                overview?.invoke()
                if (updateVersion != null) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = !updateBusy, onClick = onUpdate)
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color(0xFF7FE3EE), modifier = Modifier.size(22.dp))
                        Text(
                            updateMsg ?: if (updateBusy) "ダウンロード中…" else "v$updateVersion に更新する",
                            color = Color(0xFF7FE3EE),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 16.dp).weight(1f)
                        )
                        IconButton(onClick = onDismissUpdate, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "更新通知を閉じる", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                        }
                    }
                }
                
                // 各項目: MenuRow(icon: ImageVector, label: String, onClick: () -> Unit)
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onOpenSettings).padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                    Text("設定", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                }
                
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onAddWidget).padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Widgets, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                    Text("ウィジェットを追加", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                }
                
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onAddFolder).padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                    Text("ホームにフォルダを作成", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                }

                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onAddDrawerIcon).padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Apps, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                    Text("アプリ一覧アイコンをホームに追加", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                }
                
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onSelectDockApps).padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Apps, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                    Text("ドックのアプリを選択", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                }
                
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onManageHidden).padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                    Text("非表示のアプリを選択", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                }
                
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = homePages < maxHomePages, onClick = onAddHomePage)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = if (homePages < maxHomePages) Color(0xFF3FB8C9) else Color.White.copy(alpha = 0.3f), modifier = Modifier.size(22.dp))
                    Text(
                        if (homePages < maxHomePages) "ページを追加 ($homePages/$maxHomePages)" else "ページを追加 ($homePages/$maxHomePages 上限)",
                        color = if (homePages < maxHomePages) Color.White else Color.White.copy(alpha = 0.4f),
                        fontSize = 15.sp,
                        modifier = Modifier.padding(start = 16.dp).weight(1f)
                    )
                }
                if (homePages > 1) {
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onRemoveHomePage).padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                        Text("最後の横ページを削除 ($homePages)", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                    }
                }
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = homeVerticalPages < maxHomePages, onClick = onAddVerticalPage)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = if (homeVerticalPages < maxHomePages) Color(0xFF3FB8C9) else Color.White.copy(alpha = 0.3f), modifier = Modifier.size(22.dp))
                    Text(
                        if (homeVerticalPages < maxHomePages) "縦ページを追加 ($homeVerticalPages/$maxHomePages)" else "縦ページを追加 ($homeVerticalPages/$maxHomePages 上限)",
                        color = if (homeVerticalPages < maxHomePages) Color.White else Color.White.copy(alpha = 0.4f),
                        fontSize = 15.sp,
                        modifier = Modifier.padding(start = 16.dp).weight(1f)
                    )
                }
                if (homeVerticalPages > 1) {
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onRemoveVerticalPage).padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                        Text("最後の縦ページを削除 ($homeVerticalPages)", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onResetIconLayout).padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFF3FB8C9), modifier = Modifier.size(22.dp))
                    Text("アイコン配置を自動整列に戻す", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                }

                // 最下部に閉じるボタン
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(end = 12.dp)) {
                    Text("閉じる", color = Color.White.copy(alpha = 0.7f))
                }
            }
        }
        }
    }
}