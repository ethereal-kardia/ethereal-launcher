package jp.kirin.ethereal

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 未捕捉例外のスタックトレースをアプリ内部ファイルへ同期保存し、
 * 次回起動後に設定画面からコピーできるようにする軽量クラッシュ記録器。
 */
internal object CrashLogger {
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_BYTES = 64 * 1024
    private val installed = AtomicBoolean(false)

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(appCtx, thread, throwable) }
            prev?.uncaughtException(thread, throwable)
        }
    }

    internal fun formatReport(
        versionName: String,
        versionCode: Long,
        threadName: String,
        stackTrace: String,
        timestamp: String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())
    ): String {
        val header = buildString {
            appendLine("=== EtherealLauncher Crash Report ===")
            appendLine("Time: $timestamp")
            appendLine("App: v$versionName ($versionCode)")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Thread: $threadName")
            appendLine("---")
        }
        val body = header + stackTrace
        return if (body.length > MAX_BYTES) body.take(MAX_BYTES) else body
    }

    private fun write(ctx: Context, thread: Thread, throwable: Throwable) {
        val pi = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
        val vName = pi?.versionName ?: "unknown"
        val vCode = if (pi != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        } else 0L
        val trace = Log.getStackTraceString(throwable).ifBlank { throwable.toString() }
        val report = formatReport(vName, vCode, thread.name, trace)
        File(ctx.filesDir, FILE_NAME).writeText(report, Charsets.UTF_8)
    }

    fun read(ctx: Context): String? = runCatching {
        val f = File(ctx.filesDir, FILE_NAME)
        if (!f.exists()) null else f.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
    }.getOrNull()

    fun clear(ctx: Context) {
        runCatching { File(ctx.filesDir, FILE_NAME).delete() }
    }
}