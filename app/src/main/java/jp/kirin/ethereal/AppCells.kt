package jp.kirin.ethereal

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.text.format.DateFormat
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.delay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull


@Composable
fun AppGrid(apps: List<AppEntry>, onLongPress: (AppEntry) -> Unit, onLaunch: (AppEntry) -> Unit, modifier: Modifier = Modifier, columns: Int = 4, labelsVisible: Boolean = true, bottomPadding: Int = 8, scale: Int = 1) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        contentPadding = PaddingValues(start = 8.dp, top = 8.dp, end = 8.dp, bottom = bottomPadding.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(apps, key = { it.component.flattenToString() + "/" + it.label }) { app ->
            AppCell(app, onLongPress, onLaunch, showLabel = labelsVisible, scale = scale)
        }
    }
}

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
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.88f else 1f, label = "appPress")
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth()) {
        val clickModifier = if (interactive) {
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
            )
        } else {
            Modifier.fillMaxWidth()
        }
        Column(
            clickModifier.padding(vertical = padV).graphicsLayer { scaleX = pressScale; scaleY = pressScale },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val bmp = remember(app.component) { runCatching { AppRepository.iconBitmap(app, 128) }.getOrNull() }
            if (bmp != null) {
                Image(bitmap = bmp, contentDescription = app.label, modifier = Modifier.size(iconDp.dp))
            } else {
                Icon(Icons.Default.Apps, contentDescription = app.label, tint = Color.White, modifier = Modifier.size(iconDp.dp))
            }
            if (showLabel) {
                Text(
                    app.label,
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
    val folderBoxDp = if (compact) iconDp + 6 else iconDp + 12
    val miniDp = (folderBoxDp * 0.38f).toInt().coerceIn(8, 20)
    val padV = if (compact) 1.dp else 4.dp
    val labelTopPad = if (compact) 1.dp else 4.dp
    val members = remember(folder.keys, appsByKey) { folder.keys.mapNotNull { appsByKey[it] }.take(4) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.88f else 1f, label = "folderPress")
    Column(
        (if (interactive) Modifier.fillMaxWidth().clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onOpen
        ) else Modifier.fillMaxWidth())
            .padding(vertical = padV).graphicsLayer { scaleX = pressScale; scaleY = pressScale },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(folderBoxDp.dp).background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(if (compact) 8.dp else 14.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (members.isEmpty()) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size((iconDp * 0.7f).dp))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)) {
                        members.take(2).forEach { MiniAppIcon(it, miniDp) }
                    }
                    if (members.size > 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)) {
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

@Composable
private fun MiniAppIcon(app: AppEntry, sizeDp: Int = 20) {
    val bmp = remember(app.component) { runCatching { AppRepository.iconBitmap(app, 64) }.getOrNull() }
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(sizeDp.dp))
    } else {
        Icon(Icons.Default.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(sizeDp.dp))
    }
}

private val ICON_DP_STEPS = intArrayOf(22, 28, 36, 44, 52, 62, 72)
private val LABEL_SP_STEPS = floatArrayOf(8f, 8.5f, 9f, 10f, 11f, 12f, 13f)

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
    scopeLabel: String
) {
    val accent = Color(0xFF3FB8C9)
    ScrimDialog(onDismiss = onDismiss) {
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
                    Text(
                        app.label,
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 14.dp).weight(1f)
                    )
                }
                val shortcuts by produceState(initialValue = emptyList<AppShortcut>(), app.component.packageName) {
                    value = withContext(Dispatchers.IO) {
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
                                modifier = Modifier.padding(start = if (bmp != null) 12.dp else 0.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f), modifier = Modifier.padding(vertical = 4.dp))
                }
                AppDialogRow(Icons.Default.Home, if (isFavorite) "ホームから外す" else "ホームに追加", accent) { onToggleFavorite(); onDismiss() }
                AppDialogRow(Icons.Default.Dock, if (inDock) "ドックから外す" else "ドックに追加", accent) { onToggleDock(); onDismiss() }
                AppDialogRow(Icons.AutoMirrored.Filled.DriveFileMove, "${scopeLabel}のフォルダへ移動", accent) { onMoveFolder(); onDismiss() }
                AppDialogRow(Icons.Default.Info, "アプリ情報", accent) { AppRepository.openAppInfo(ctx, app); onDismiss() }
                AppDialogRow(Icons.Default.VisibilityOff, "非表示にする", accent) { onHide(); onDismiss() }
                AppDialogRow(Icons.Default.Delete, "アンインストール", Color(0xFFE57373)) { AppRepository.uninstall(ctx, app); onDismiss() }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(end = 12.dp)) {
                    Text("閉じる", color = Color.White.copy(alpha = 0.7f))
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

/** 時計/日付タップでシステムの時計アプリを開く（無ければアラーム画面のIntentで代用） */
