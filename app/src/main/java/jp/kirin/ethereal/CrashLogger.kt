package jp.kirin.ethereal

import android.app.ActivityManager
import android.app.ApplicationExitInfo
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
 * Android 11+ の ApplicationExitInfo（ネイティブクラッシュ/OOM/ANR等の終了理由）と合わせて
 * 設定画面からコピーできるようにする軽量クラッシュ・診断記録器。
 */
internal object CrashLogger {
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_BYTES = 64 * 1024
    private const val MAX_TRACE_CHARS = 4096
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

    private fun appVersionInfo(ctx: Context): Pair<String, Long> {
        val pi = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
        val vName = pi?.versionName ?: "unknown"
        val vCode = if (pi != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        } else 0L
        return vName to vCode
    }

    private fun write(ctx: Context, thread: Thread, throwable: Throwable) {
        val (vName, vCode) = appVersionInfo(ctx)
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

    private fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_OTHER -> "OTHER"
        else -> "UNKNOWN($reason)"
    }

    /** Android 11+ の直近プロセス終了履歴（ネイティブクラッシュ・OOM・ANR 等）を取得する */
    fun readExitHistory(ctx: Context, maxNum: Int = 5): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return "(Android 10以前のため終了履歴API非対応)"
        }
        return runCatching {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return@runCatching "(ActivityManager取得不可)"
            val list = am.getHistoricalProcessExitReasons(ctx.packageName, 0, maxNum)
            if (list.isEmpty()) return@runCatching "(終了履歴なし)"
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
            buildString {
                list.forEachIndexed { idx, info ->
                    val ts = fmt.format(Date(info.timestamp))
                    appendLine("#${idx + 1} [$ts] reason=${exitReasonName(info.reason)}(${info.reason}) status=${info.status} pss=${info.pss}KB rss=${info.rss}KB")
                    val desc = info.description?.trim()
                    if (!desc.isNullOrEmpty()) appendLine("   desc: $desc")
                    val trace = runCatching {
                        info.traceInputStream?.bufferedReader(Charsets.UTF_8)?.use { r ->
                            val buf = CharArray(MAX_TRACE_CHARS)
                            val n = r.read(buf)
                            if (n > 0) String(buf, 0, n).trim() else null
                        }
                    }.getOrNull()
                    if (!trace.isNullOrEmpty()) {
                        appendLine("   trace:")
                        appendLine(trace)
                    }
                }
            }.trimEnd()
        }.getOrElse { "(取得失敗: ${it.javaClass.simpleName}: ${it.message})" }
    }

    /** 端末・アプリ情報 + Javaクラッシュログ + OS終了履歴を1つにまとめた診断レポートを生成する */
    fun buildDiagnosticsReport(ctx: Context): String {
        val (vName, vCode) = appVersionInfo(ctx)
        val javaCrash = read(ctx)
        val exits = readExitHistory(ctx)
        return buildString {
            appendLine("=== EtherealLauncher Diagnostics ===")
            appendLine("App: v$vName ($vCode)")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("--- OS Exit History (ApplicationExitInfo) ---")
            appendLine(exits)
            appendLine("--- Last Java Crash ---")
            appendLine(javaCrash ?: "(なし)")
        }.trimEnd()
    }
}
