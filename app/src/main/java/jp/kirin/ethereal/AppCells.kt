package jp.kirin.ethereal

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCell(
    app: AppEntry,
    onLongPress: (AppEntry) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    showLabel: Boolean = true,
    scale: Int = 1,
    selectable: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    maxIconDp: Int = 0,
    interactive: Boolean = true,
    longPressToggles: Boolean = true
) {
    val idx = (scale - SettingsStore.MIN_ICON_SCALE).coerceIn(0, 6)
    val baseIcon = ICON_DP_STEPS[idx]
    val iconDp = if (maxIconDp > 0) baseIcon.coerceAtMost(maxIconDp) else baseIcon
    val compact = iconDp <= 32
    val labelSp = LABEL_SP_STEPS[idx]
    val padV = if (compact) 1.dp else 4.dp
    val labelTopPad = if (compact) 1.dp else 4.dp
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth()) {
        val cellModifier = if (interactive) {
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val pressScale by animateFloatAsState(if (pressed) 0.88f else 1f, label = "appPress")
            Modifier.fillMaxWidth().combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { if (selectable) onToggleSelect() else onLaunch(app) },
                onLongClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    if (selectable) {
                        if (longPressToggles) onToggleSelect()
                    } else onLongPress(app)
                }
            ).padding(vertical = padV).graphicsLayer { scaleX = pressScale; scaleY = pressScale }
        } else {
            Modifier.fillMaxWidth().padding(vertical = padV)
        }
        Column(
            cellModifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val custom = LocalItemCustom.current
            val appKey = app.component.flattenToString()
            val displayLabel = custom.displayName(appKey, app.label)
            val effectiveShowLabel = custom.isLabelVisible(appKey, showLabel)
            val bmp = remember(app.component) { runCatching { AppRepository.iconBitmap(app, 128) }.getOrNull() }
            if (bmp != null) {
                Image(bitmap = bmp, contentDescription = displayLabel, modifier = Modifier.size(iconDp.dp))
            } else {
                Icon(Icons.Default.Apps, contentDescription = displayLabel, tint = Color.White, modifier = Modifier.size(iconDp.dp))
            }
            if (effectiveShowLabel) {
                Text(
                    displayLabel,
                    color = Color.White,
                    fontSize = labelSp.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, 1.5f), blurRadius = 4f)),
                    modifier = Modifier.padding(top = labelTopPad)
                )
            }
        }
        if (selectable) {
            Icon(
                if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (selected) "選択済み" else "未選択",
                tint = if (selected) Color(0xFF7FE3EE) else Color.White.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.TopEnd).size(22.dp)
            )
        }
    }
}

@Composable
fun FolderCell(
    folder: AppFolder,
    appsByKey: Map<String, AppEntry>,
    onOpen: () -> Unit,
    showLabel: Boolean = true,
    scale: Int = 1,
    maxIconDp: Int = 0,
    interactive: Boolean = true
) {
    val idx = (scale - SettingsStore.MIN_ICON_SCALE).coerceIn(0, 6)
    val baseIcon = ICON_DP_STEPS[idx]
    val iconDp = if (maxIconDp > 0) baseIcon.coerceAtMost(maxIconDp) else baseIcon
    val compact = iconDp <= 32
    val labelSp = LABEL_SP_STEPS[idx]
    val rawBoxDp = if (compact) iconDp + 8 else iconDp + 16
    val folderBoxDp = if (maxIconDp > 0) rawBoxDp.coerceAtMost(maxIconDp.coerceAtLeast(iconDp)) else rawBoxDp
    val miniDp = folderMiniIconDp(folderBoxDp, compact)
    val padV = if (compact) 1.dp else 4.dp
    val labelTopPad = if (compact) 1.dp else 4.dp
    val members = remember(folder.keys, appsByKey) { folder.keys.mapNotNull { appsByKey[it] }.take(4) }
    val cellModifier = if (interactive) {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val pressScale by animateFloatAsState(if (pressed) 0.88f else 1f, label = "folderPress")
        Modifier.fillMaxWidth().clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onOpen
        ).padding(vertical = padV).graphicsLayer { scaleX = pressScale; scaleY = pressScale }
    } else {
        Modifier.fillMaxWidth().padding(vertical = padV)
    }
    Column(
        cellModifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(folderBoxDp.dp).background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(if (compact) 8.dp else 14.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (members.isEmpty()) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size((iconDp * 0.7f).dp))
            } else {
                val gap = 1.dp
                Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        members.take(2).forEach { MiniAppIcon(it, miniDp) }
                    }
                    if (members.size > 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            members.drop(2).forEach { MiniAppIcon(it, miniDp) }
                        }
                    }
                }
            }
        }
        if (showLabel) {
            Text(
                folder.name,
                color = Color.White,
                fontSize = labelSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, 1.5f), blurRadius = 4f)),
                modifier = Modifier.padding(top = labelTopPad)
            )
        }
    }
}

/** フォルダ枠サイズに応じて 2x2 ミニアイコンの 1 辺 dp を算出する（1マス枠限界・上限 46dp） */
internal fun folderMiniIconDp(folderBoxDp: Int, compact: Boolean): Int {
    val margin = if (compact) 3 else 4
    return ((folderBoxDp - margin) / 2).coerceIn(11, 46)
}

@Composable
private fun MiniAppIcon(app: AppEntry, sizeDp: Int = 28) {
    val bmp = remember(app.component) { runCatching { AppRepository.iconBitmap(app, 128) }.getOrNull() }
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(sizeDp.dp))
    } else {
        Icon(Icons.Default.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(sizeDp.dp))
    }
}

internal val ICON_DP_STEPS = intArrayOf(22, 28, 36, 44, 52, 62, 72)
internal val LABEL_SP_STEPS = floatArrayOf(8f, 8.5f, 9f, 10f, 11f, 12f, 13f)

@Composable
fun AppDialog(
    app: AppEntry,
    onDismiss: () -> Unit,
    ctx: Context,
    onHide: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMoveFolder: () -> Unit,
    inDock: Boolean = false,
    onToggleDock: () -> Unit = {},
    onCustomChanged: () -> Unit = {},
    scopeLabel: String
) {
    val accent = Color(0xFF3FB8C9)
    val custom = LocalItemCustom.current
    val appKey = app.component.flattenToString()
    val displayLabel = custom.displayName(appKey, app.label)
    var editingCustom by remember(appKey) { mutableStateOf(false) }
    var nameInput by remember(appKey, displayLabel) { mutableStateOf(custom.customLabel(appKey) ?: "") }
    var modeInput by remember(appKey) { mutableIntStateOf(custom.labelMode(appKey)) }
    val isVirtual = AppRepository.isVirtualAction(app)
    ScrimDialog(onDismiss = onDismiss) {
        BackHandler(enabled = editingCustom) { editingCustom = false }
        Box(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(20.dp),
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
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                // ヘッダー: アイコン + アプリ名
                Row(
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val iconBmp = remember(app.component) {
                        runCatching { AppRepository.iconBitmap(app, 108) }.getOrNull()
                    }
                    if (iconBmp != null) {
                        Image(
                            bitmap = iconBmp,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(
                            displayLabel,
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (displayLabel != app.label) {
                            Text(
                                app.label,
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (editingCustom) {
                    val saveCustom: () -> Unit = {
                        ItemCustomStore.setCustomLabel(ctx, appKey, nameInput)
                        ItemCustomStore.setLabelMode(ctx, appKey, modeInput)
                        onCustomChanged()
                        onDismiss()
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("表示名（空欄で元の名前に戻す）", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            placeholder = { Text(app.label, color = Color.White.copy(alpha = 0.45f)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { saveCustom() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = accent,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                cursorColor = accent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("ラベル表示（このアイコン個別）", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ItemCustomStore.LABEL_DEFAULT to "既定",
                                ItemCustomStore.LABEL_SHOW to "表示",
                                ItemCustomStore.LABEL_HIDE to "非表示"
                            ).forEach { (m, text) ->
                                val sel = modeInput == m
                                OutlinedButton(
                                    onClick = { modeInput = m },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (sel) accent.copy(alpha = 0.25f) else Color.Transparent,
                                        contentColor = if (sel) Color(0xFF7FE3EE) else Color.White.copy(alpha = 0.8f)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) { Text(text, fontSize = 13.sp, maxLines = 1) }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { editingCustom = false }) { Text("戻る", color = Color.White.copy(alpha = 0.7f)) }
                            Button(
                                onClick = saveCustom,
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0B1A1E))
                            ) { Text("保存", fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    return@Column
                }
                val shortcuts by produceState(initialValue = emptyList<AppShortcut>(), app.component.packageName, isVirtual) {
                    value = if (isVirtual) emptyList() else withContext(Dispatchers.IO) {
                        ShortcutsHelper.shortcuts(ctx, app.component.packageName)
                    }
                }
                if (shortcuts.isNotEmpty()) {
                    Text(
                        "ショートカット",
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                    )
                    shortcuts.forEach { sc ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    ShortcutsHelper.launch(ctx, app.component.packageName, sc.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bmp = remember(app.component.packageName, sc.id) { sc.icon?.let { runCatching { it.toBitmap(72, 72).asImageBitmap() }.getOrNull() } }
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)))
                            }
                            Text(
                                sc.label,
                                color = Color.White,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = if (bmp != null) 12.dp else 0.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f), modifier = Modifier.padding(vertical = 4.dp))
                }
                AppDialogRow(Icons.Default.Edit, "表示名・ラベル設定", accent) {
                    nameInput = custom.customLabel(appKey) ?: ""
                    modeInput = custom.labelMode(appKey)
                    editingCustom = true
                }
                AppDialogRow(Icons.Default.Home, if (isFavorite) "ホームから外す" else "ホームに追加", accent) { onToggleFavorite(); onDismiss() }
                AppDialogRow(Icons.Default.Dock, if (inDock) "ドックから外す" else "ドックに追加", accent) { onToggleDock(); onDismiss() }
                AppDialogRow(Icons.AutoMirrored.Filled.DriveFileMove, "${scopeLabel}のフォルダへ移動", accent) { onMoveFolder(); onDismiss() }
                if (!isVirtual) {
                    val isSelf = app.component.packageName == ctx.packageName
                    AppDialogRow(Icons.Default.Info, "アプリ情報", accent) { AppRepository.openAppInfo(ctx, app); onDismiss() }
                    if (!isSelf) {
                        AppDialogRow(Icons.Default.VisibilityOff, "非表示にする", accent) { onHide(); onDismiss() }
                        AppDialogRow(Icons.Default.Delete, "アンインストール", Color(0xFFE57373)) { AppRepository.uninstall(ctx, app); onDismiss() }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(end = 12.dp)) {
                    Text("閉じる", color = Color.White.copy(alpha = 0.7f))
                }
            }
        }
        }
    }
}

@Composable
private fun AppDialogRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
    }
}
