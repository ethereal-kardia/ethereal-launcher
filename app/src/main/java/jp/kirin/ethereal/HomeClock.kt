package jp.kirin.ethereal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatNow(ctx: Context): Pair<String, String> {
    val now = Date()
    val timeFmt = SimpleDateFormat(if (DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm", Locale.getDefault())
    val dateFmt = SimpleDateFormat("M月d日 (E)", Locale.JAPAN)
    return timeFmt.format(now) to dateFmt.format(now)
}

/** システムの TIME_TICK / TIME_CHANGED / TIMEZONE_CHANGED 駆動で更新するホーム時計 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeClock(
    ctx: Context,
    onHideClock: () -> Unit,
    modifier: Modifier = Modifier
) {
    var clockText by remember(ctx) { mutableStateOf(formatNow(ctx)) }
    DisposableEffect(ctx) {
        clockText = formatNow(ctx)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                clockText = formatNow(ctx)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching { ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED) }
        onDispose { runCatching { ctx.unregisterReceiver(receiver) } }
    }
    Column(modifier.combinedClickable(onClick = { openClockApp(ctx) }, onLongClick = onHideClock)) {
        Text(
            clockText.first, fontSize = 40.sp, fontWeight = FontWeight.Light, color = Color.White,
            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), blurRadius = 8f))
        )
        Text(
            clockText.second, fontSize = 14.sp, color = Color.White,
            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1.5f), blurRadius = 4f))
        )
    }
}
