package jp.kirin.ethereal

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun EtherealApp(apps: List<AppEntry>, homeReset: Int, activity: Context) {
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<AppEntry?>(null) }

    LaunchedEffect(homeReset) {
        if (homeReset > 0) {
            drawerOpen = false
            query = ""
            selected = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (drawerOpen) DrawerContent(
            apps = apps,
            query = query,
            onQueryChange = { query = it },
            onClose = { drawerOpen = false },
            onLongPress = { selected = it },
            ctx = activity
        ) else HomeContent(
            apps = apps,
            ctx = activity,
            onOpenDrawer = { drawerOpen = true },
            onLongPress = { selected = it }
        )
    }

    selected?.let { AppDialog(app = it, onDismiss = { selected = null }, ctx = activity) }
}

@Composable
fun HomeContent(apps: List<AppEntry>, ctx: Context, onOpenDrawer: () -> Unit, onLongPress: (AppEntry) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            Modifier.fillMaxWidth()
                .pointerInput(Unit) {
                    // ヘッダー上の上スワイプでドロワーを開く
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total < -60f) onOpenDrawer()
                            total = 0f
                        },
                        onDragCancel = { total = 0f }
                    ) { change, dragAmount ->
                        change.consume()
                        total += dragAmount
                        if (total < -60f) {
                            onOpenDrawer()
                            total = 0f
                        }
                    }
                }
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            val time by produceState(initialValue = "") {
                while (true) {
                    value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    delay(10000)
                }
            }
            Text(time, fontSize = 40.sp, fontWeight = FontWeight.Light, color = Color.White)
            Text(SimpleDateFormat("M月d日 (E)", Locale.JAPAN).format(Date()), fontSize = 14.sp, color = Color.White)
        }
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(Color.White.copy(alpha = 0.20f), RoundedCornerShape(24.dp))
                .clickable { onOpenDrawer() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = Color.White)
            Text("アプリを検索", color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(start = 8.dp))
        }
        AppGrid(apps, onLongPress, onLaunch = { AppRepository.launch(ctx, it) }, modifier = Modifier.weight(1f).navigationBarsPadding())
    }
}

@Composable
fun DrawerContent(apps: List<AppEntry>, query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit, onLongPress: (AppEntry) -> Unit, ctx: Context) {
    Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).statusBarsPadding()) {
        val focusRequester = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("アプリを検索", color = Color.White.copy(alpha = 0.7f)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.weight(1f).focusRequester(focusRequester)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "閉じる", tint = Color.White)
            }
        }
        val filtered = if (query.isBlank()) apps else apps.filter { it.label.contains(query, ignoreCase = true) }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("見つからなかった", color = Color.White)
            }
        } else {
            AppGrid(filtered, onLongPress, onLaunch = { AppRepository.launch(ctx, it); onClose() }, modifier = Modifier.fillMaxSize().navigationBarsPadding())
        }
    }
}

@Composable
fun AppGrid(apps: List<AppEntry>, onLongPress: (AppEntry) -> Unit, onLaunch: (AppEntry) -> Unit, modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = modifier,
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(apps, key = { it.component.flattenToString() + "/" + it.label }) { app ->
            AppCell(app, onLongPress, onLaunch)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCell(app: AppEntry, onLongPress: (AppEntry) -> Unit, onLaunch: (AppEntry) -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { onLongPress(app) })
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val bmp = remember(app.icon) { app.icon.toBitmap(128, 128).asImageBitmap() }
        Image(bitmap = bmp, contentDescription = app.label, modifier = Modifier.size(52.dp))
        Text(app.label, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun AppDialog(app: AppEntry, onDismiss: () -> Unit, ctx: Context) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label) },
        text = {
            Column {
                TextButton(onClick = { AppRepository.openAppInfo(ctx, app); onDismiss() }) {
                    Text("アプリ情報")
                }
                TextButton(onClick = { AppRepository.uninstall(ctx, app); onDismiss() }) {
                    Text("アンインストール")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        }
    )
}