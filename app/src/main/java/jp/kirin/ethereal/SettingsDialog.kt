package jp.kirin.ethereal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 共通デザイントークン
private val SAccent = Color(0xFF3FB8C9)   // アクセント(シアン)
private val SOnAccent = Color(0xFF0B1A1E) // アクセント上の文字
private val SCard = Color(0xFFFFFFFF).copy(alpha = 0.06f)
private val SDim = Color.White.copy(alpha = 0.62f)
private val SSheet = Color(0xFF12171C)    // ダイアログ地色
private val SDivider = Color.White.copy(alpha = 0.07f)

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
    homePages: Int = SettingsStore.DEFAULT_HOME_PAGES,
    homeVerticalPages: Int = SettingsStore.DEFAULT_HOME_VERTICAL_PAGES,
    dockVisible: Boolean = true,
    dockRows: Int = SettingsStore.DEFAULT_DOCK_ROWS,
    dockSlots: Int = SettingsStore.DEFAULT_DOCK_SLOTS,
    dockThickness: Int = 0,
    dockPosPortrait: Int = SettingsStore.DOCK_BOTTOM,
    dockPosLandscape: Int = SettingsStore.DOCK_LEFT,
    dockScrollWith: Boolean = false,
    dockLabelsVisible: Boolean = homeLabelsVisible,
    dockBgColor: Int = SettingsStore.DOCK_BG_WHITE,
    dockBgAlpha: Int = SettingsStore.DOCK_ALPHA_LIGHT,
    doubleTapLock: Boolean = false,
    navBarVisible: Boolean = false,
    systemBarStyle: Int = SettingsStore.SYSTEM_BAR_LIGHT_ICONS,
    onSystemBarStyleChange: (Int) -> Unit = {},
    drawerSwipeEnabled: Boolean = true,
    onDrawerSwipeEnabledChange: (Boolean) -> Unit = {},
    drawerSortAlpha: Boolean = false,
    onDrawerSortAlphaChange: (Boolean) -> Unit = {},
    drawerRecent: Boolean = true,
    onDrawerRecentChange: (Boolean) -> Unit = {},
    onDoubleTapLockChange: (Boolean) -> Unit = {},
    onNavBarVisibleChange: (Boolean) -> Unit = {},
    onHomePagesChange: (Int) -> Unit = {},
    onHomeVerticalPagesChange: (Int) -> Unit = {},
    onDockVisibleChange: (Boolean) -> Unit = {},
    onDockRowsChange: (Int) -> Unit = {},
    onDockSlotsChange: (Int) -> Unit = {},
    onDockThicknessReset: () -> Unit = {},
    onDockPosPortraitChange: (Int) -> Unit = {},
    onDockPosLandscapeChange: (Int) -> Unit = {},
    onDockScrollWithChange: (Boolean) -> Unit = {},
    onDockLabelsVisibleChange: (Boolean) -> Unit = {},
    onDockBgColorChange: (Int) -> Unit = {},
    onDockBgAlphaChange: (Int) -> Unit = {},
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
    missingPermissions: List<MissingPermission> = emptyList(),
    onOpenPermissionSetting: (MissingPermission) -> Unit = {},
    landscape: Boolean = false,
    currentVersion: String = "",
    onDismiss: () -> Unit
) {
    ScrimDialog(onDismiss = onDismiss) {
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp), contentAlignment = Alignment.Center) {
            Surface(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight(0.94f)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                shape = RoundedCornerShape(28.dp),
                color = SSheet,
                contentColor = Color.White,
                shadowElevation = 16.dp
            ) {
                Column(Modifier.fillMaxSize()) {
                    // ヘッダー
                    Row(
                        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("設定", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (landscape) "横画面" else "縦画面",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SAccent,
                            modifier = Modifier
                                .background(SAccent.copy(alpha = 0.16f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onDismiss) { 
                            Icon(Icons.Default.Close, contentDescription = "閉じる", tint = Color.White.copy(alpha = 0.7f)) 
                        }
                    }
                    
                    // 本体(縦スクロール)
                    Column(
                        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp)
                    ) {
                        // 不足している権限の警告カード（許可済みなら非表示）
                        if (missingPermissions.isNotEmpty()) {
                            Section("権限の案内") {
                                SettingCard {
                                    missingPermissions.forEachIndexed { i, perm ->
                                        if (i > 0) HorizontalDivider(color = SDivider)
                                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                                            Text(perm.title, color = Color(0xFFFFB74D), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Spacer(Modifier.height(4.dp))
                                            Text(perm.message, color = SDim, fontSize = 12.sp, lineHeight = 16.sp)
                                            Spacer(Modifier.height(8.dp))
                                            Button(
                                                onClick = { onOpenPermissionSetting(perm) },
                                                colors = ButtonDefaults.buttonColors(containerColor = SAccent, contentColor = SOnAccent),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Text(perm.actionLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        // ホーム
                        Section("ホーム") {
                            Text("列数・行数・ページ数・アイコン大きさ・ドック・配置は縦向きと横向きで完全に別々に保存される", color = SDim, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                            SettingCard {
                                StepperRow("列数", "$columns", columns > SettingsStore.MIN_COLUMNS, columns < SettingsStore.MAX_COLUMNS, { onColumnsChange(columns - 1) }, { onColumnsChange(columns + 1) }, SettingsStore.MIN_COLUMNS..SettingsStore.MAX_COLUMNS, onColumnsChange)
                                StepperRow("行数", "$gridRows", gridRows > SettingsStore.MIN_ROWS, gridRows < SettingsStore.MAX_ROWS, { onGridRowsChange(gridRows - 1) }, { onGridRowsChange(gridRows + 1) }, SettingsStore.MIN_ROWS..SettingsStore.MAX_ROWS, onGridRowsChange)
                                StepperRow("横ページ数", "$homePages", homePages > SettingsStore.MIN_HOME_PAGES, homePages < SettingsStore.MAX_HOME_PAGES, { onHomePagesChange(homePages - 1) }, { onHomePagesChange(homePages + 1) }, SettingsStore.MIN_HOME_PAGES..SettingsStore.MAX_HOME_PAGES, onHomePagesChange)
                                StepperRow("縦ページ数", "$homeVerticalPages", homeVerticalPages > SettingsStore.MIN_HOME_PAGES, homeVerticalPages < SettingsStore.MAX_HOME_PAGES, { onHomeVerticalPagesChange(homeVerticalPages - 1) }, { onHomeVerticalPagesChange(homeVerticalPages + 1) }, SettingsStore.MIN_HOME_PAGES..SettingsStore.MAX_HOME_PAGES, onHomeVerticalPagesChange)
                                ToggleRow("時計を表示", checked = clockVisible, onCheckedChange = onClockVisibleChange)
                                ToggleRow("検索バーを表示", checked = searchVisible, onCheckedChange = onSearchVisibleChange)
                                ToggleRow("アプリ名を表示", checked = homeLabelsVisible, onCheckedChange = onHomeLabelsVisibleChange)
                                val lockReady = ScreenLockService.isEnabled()
                                ToggleRow("ダブルタップで画面をオフ", sub = if (lockReady) "サービス稼働中（ユーザー補助ON）" else "ユーザー補助で「Ethereal 画面ロック」を有効にして", checked = doubleTapLock, onCheckedChange = onDoubleTapLockChange)
                                ToggleRow(
                                    "ナビゲーションボタンを表示",
                                    sub = if (lockReady) "戻る・ホーム・履歴（ジェスチャー操作端末向け）" else "ユーザー補助で「Ethereal 画面ロック」を有効にして",
                                    checked = navBarVisible,
                                    onCheckedChange = onNavBarVisibleChange
                                )
                                ChoiceField("ステータスバーの文字色", listOf("白", "黒", "自動"), selected = SettingsStore.sanitizeSystemBarStyle(systemBarStyle)) { onSystemBarStyleChange(it) }
                            }
                        }
                        
                        // アイコンとドロワー
                        Section("アイコンとドロワー") {
                            SettingCard {
                                val iconLabels = listOf("極小(PC)", "超小", "小", "中", "大", "特大", "最大")
                                val iconDps = listOf(22, 28, 36, 44, 52, 62, 72)
                                val idx = (iconScale - SettingsStore.MIN_ICON_SCALE).coerceIn(0, iconLabels.lastIndex)
                                StepperRow(
                                    "アイコンの大きさ",
                                    "${iconLabels[idx]} (${iconDps[idx]}dp)",
                                    iconScale > SettingsStore.MIN_ICON_SCALE,
                                    iconScale < SettingsStore.MAX_ICON_SCALE,
                                    { onIconScaleChange(iconScale - 1) },
                                    { onIconScaleChange(iconScale + 1) }
                                )
                                StepperRow("ドロワーの列数", "$drawerColumns", drawerColumns > SettingsStore.MIN_COLUMNS, drawerColumns < SettingsStore.MAX_DRAWER_COLUMNS, { onDrawerColumnsChange(drawerColumns - 1) }, { onDrawerColumnsChange(drawerColumns + 1) }, SettingsStore.MIN_COLUMNS..SettingsStore.MAX_DRAWER_COLUMNS, onDrawerColumnsChange)
                                ToggleRow("ドロワーでアプリ名を表示", checked = drawerLabelsVisible, onCheckedChange = onDrawerLabelsVisibleChange)
                                ToggleRow("スワイプでドロワーを開く", sub = "上スワイプ・2本指スワイプ（ボタンとダブルタップは常に有効）", checked = drawerSwipeEnabled, onCheckedChange = onDrawerSwipeEnabledChange)
                                ToggleRow("ドロワーを名前順に並べる", sub = "OFFなら保存した並び順（長押しドラッグで並び替え）", checked = drawerSortAlpha, onCheckedChange = onDrawerSortAlphaChange)
                                ToggleRow("最近使ったアプリを表示", sub = "ドロワー上部の行", checked = drawerRecent, onCheckedChange = onDrawerRecentChange)
                            }
                        }
                        
                        // ドック
                        Section("ドック") {
                            SettingCard {
                                ToggleRow("ドックを表示", sub = "OFFにするとドックを非表示にしてホームを広く使える", checked = dockVisible, onCheckedChange = onDockVisibleChange)
                                if (dockVisible) {
                                    StepperRow("段数", "$dockRows", dockRows > SettingsStore.MIN_DOCK_ROWS, dockRows < SettingsStore.MAX_DOCK_ROWS, { onDockRowsChange(dockRows - 1) }, { onDockRowsChange(dockRows + 1) })
                                    StepperRow("1段のアイコン数", "$dockSlots", dockSlots > SettingsStore.MIN_DOCK_SLOTS, dockSlots < SettingsStore.MAX_DOCK_SLOTS, { onDockSlotsChange(dockSlots - 1) }, { onDockSlotsChange(dockSlots + 1) }, SettingsStore.MIN_DOCK_SLOTS..SettingsStore.MAX_DOCK_SLOTS, onDockSlotsChange)
                                    ToggleRow("アプリ名を表示", checked = dockLabelsVisible, onCheckedChange = onDockLabelsVisibleChange)
                                    ChoiceField("背景色", listOf("白","黒","濃紺","シアン","透明"), selected = SettingsStore.sanitizeDockBgColor(dockBgColor)) { onDockBgColorChange(it) }
                                    if (SettingsStore.sanitizeDockBgColor(dockBgColor) != SettingsStore.DOCK_BG_NONE) {
                                        ChoiceField("背景の濃さ", listOf("薄め","中","濃め","不透明"), selected = SettingsStore.sanitizeDockBgAlpha(dockBgAlpha)) { onDockBgAlphaChange(it) }
                                    }
                                    ChoiceField("縦画面の位置", listOf("下","上","左","右"), selected = SettingsStore.sanitizeDockPos(dockPosPortrait)) { onDockPosPortraitChange(it) }
                                    ChoiceField("横画面の位置", listOf("下","上","左","右"), selected = SettingsStore.sanitizeDockPos(dockPosLandscape, SettingsStore.DOCK_LEFT)) { onDockPosLandscapeChange(it) }
                                    ChoiceField("スクロール", listOf("固定","ドックごと追従"), selected = if (dockScrollWith) 1 else 0) { onDockScrollWithChange(it == 1) }
                                }
                            }
                        }
                        
                        // ウィジェット
                        Section("ウィジェット") {
                            SettingCard {
                                val padSteps = listOf(0, 8, 16, 24, 32)
                                val padIdx = padSteps.indices.minByOrNull { kotlin.math.abs(padSteps[it] - widgetPadding) } ?: 0
                                ChoiceField("余白", listOf("隙間なく","8dp","16dp","24dp","32dp"), selected = padIdx) { onWidgetPaddingChange(padSteps[it]) }
                                ChoiceField("配置の細かさ", listOf("1セル","1/2","1/4"), selected = listOf(4,2,1).indexOf(subgridStep).coerceAtLeast(0)) { onSubgridStepChange(listOf(4,2,1)[it]) }
                            }
                        }
                        
                        // アップデート
                        Section("アップデート") {
                            SettingCard {
                                if (currentVersion.isNotEmpty()) {
                                    Text("現在のバージョン: v$currentVersion", fontSize = 12.sp, color = SDim, modifier = Modifier.padding(top = 10.dp))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                                    if (updateVersion != null) {
                                        Button(
                                            onClick = onUpdate, 
                                            enabled = !updateBusy && !updateChecking,
                                            colors = ButtonDefaults.buttonColors(containerColor = SAccent, contentColor = SOnAccent)
                                        ) { 
                                            Text(if (updateBusy) "ダウンロード中…" else "v$updateVersion に更新する") 
                                        }
                                    }
                                    val canCheck = !updateBusy && !updateChecking
                                    OutlinedButton(onClick = onCheckUpdate, enabled = canCheck) { 
                                        Text(if (updateChecking) "確認中…" else "更新を確認", color = if (canCheck) Color.White else SDim) 
                                    }
                                }
                                if (updateStatusMsg != null) {
                                    Text(updateStatusMsg, fontSize = 12.sp, color = SDim, modifier = Modifier.padding(bottom = 8.dp))
                                }
                            }
                        }
                        
                        // バックアップと復元
                        Section("バックアップと復元") {
                            SettingCard {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                                ) {
                                    OutlinedButton(onClick = onBackup) { Text("バックアップ", color=Color.White) }
                                    OutlinedButton(onClick = onRestore) { Text("復元", color=Color.White) }
                                }
                                if (backupMsg != null) {
                                    Text(backupMsg, fontSize = 12.sp, color = SDim)
                                }
                                Text("配置・フォルダ・非表示・設定をJSONに保存/復元（ウィジェット本体は対象外）", fontSize = 11.sp, color = SDim, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
                            }
                        }

                        // 診断（クラッシュログ＋OSプロセス終了履歴）
                        Section("診断") {
                            val diagCtx = LocalContext.current
                            var crashLog by remember { mutableStateOf(CrashLogger.read(diagCtx)) }
                            val exitSummary = remember(crashLog) { CrashLogger.readExitHistory(diagCtx, maxNum = 3) }
                            SettingCard {
                                val preview = crashLog?.lines()?.take(5)?.joinToString("\n")
                                    ?: exitSummary.lines().take(5).joinToString("\n")
                                Text(
                                    preview,
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(bottom = 10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val report = CrashLogger.buildDiagnosticsReport(diagCtx)
                                            val cm = diagCtx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("EtherealDiagnostics", report))
                                            Toast.makeText(diagCtx, "診断ログをコピーした", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SAccent, contentColor = SOnAccent)
                                    ) {
                                        Text("診断ログをコピー")
                                    }
                                    if (crashLog != null) {
                                        OutlinedButton(onClick = {
                                            CrashLogger.clear(diagCtx)
                                            crashLog = null
                                        }) {
                                            Text("消去", color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Section(title: String, content: @Composable () -> Unit) {
    Text(title, color = SAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 6.dp))
    content()
}

@Composable private fun SettingCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(SCard, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 4.dp),
        content = content
    )
}

@Composable private fun RowDivider() { 
    HorizontalDivider(color = SDivider, modifier = Modifier.fillMaxWidth()) 
}

@Composable private fun StepperRow(
    label: String,
    value: String,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    directRange: IntRange? = null,
    onDirectValue: ((Int) -> Unit)? = null
) {
    var inputOpen by remember { mutableStateOf(false) }
    var draft by remember(value) { mutableStateOf(value) }
    val canDirect = directRange != null && onDirectValue != null
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Row(
            Modifier.background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(50)).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMinus, enabled = canMinus, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Remove, contentDescription = "減らす", tint = if (canMinus) SAccent else Color.White.copy(alpha = 0.25f), modifier = Modifier.size(18.dp))
            }
            Text(
                value,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = if (canDirect) SAccent else Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(min = 40.dp)
                    .then(
                        if (canDirect) Modifier.clip(RoundedCornerShape(8.dp)).clickable { draft = value; inputOpen = true }.padding(vertical = 4.dp)
                        else Modifier
                    )
            )
            IconButton(onClick = onPlus, enabled = canPlus, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Add, contentDescription = "増やす", tint = if (canPlus) SAccent else Color.White.copy(alpha = 0.25f), modifier = Modifier.size(18.dp))
            }
        }
    }
    if (inputOpen && directRange != null && onDirectValue != null) {
        AlertDialog(
            onDismissRequest = { inputOpen = false },
            containerColor = SSheet,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("$label (${directRange.first}〜${directRange.last})", fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { s -> draft = s.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = SAccent,
                        unfocusedBorderColor = SDim,
                        cursorColor = SAccent
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    draft.toIntOrNull()?.let { onDirectValue(it.coerceIn(directRange.first, directRange.last)) }
                    inputOpen = false
                }) { Text("決定", color = SAccent) }
            },
            dismissButton = {
                TextButton(onClick = { inputOpen = false }) { Text("キャンセル", color = SDim) }
            }
        )
    }
    RowDivider()
}

@Composable private fun ToggleRow(label: String, sub: String? = null, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Color.White, fontSize = 15.sp)
            if (sub != null) Text(sub, color = SDim, fontSize = 11.sp)
        }
        Switch(
            checked = checked, 
            onCheckedChange = onCheckedChange, 
            colors = SwitchDefaults.colors(
                checkedThumbColor = SOnAccent, 
                checkedTrackColor = SAccent,
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f), 
                uncheckedTrackColor = Color.White.copy(alpha = 0.18f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
    RowDivider()
}

@Composable private fun ChoiceField(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(label, color = Color.White, fontSize = 15.sp)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(12.dp)).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEachIndexed { i, opt ->
                val on = i == selected
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) SAccent else Color.Transparent)
                        .clickable { onSelect(i) }.padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(opt, color = if (on) SOnAccent else SDim, fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    RowDivider()
}