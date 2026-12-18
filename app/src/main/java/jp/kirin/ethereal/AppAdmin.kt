package jp.kirin.ethereal

import java.util.concurrent.TimeUnit

/** Magisk root(su) 経由でアプリの無効化/有効化を行う */
object AppAdmin {
    private val PKG = Regex("^[A-Za-z0-9_.]+$")

    private fun runSu(cmd: String): Boolean = runCatching {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        // Magiskの許可ダイアログ待ちを含むので最大60秒。先に待ってから出力を読む
        if (!p.waitFor(60, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            return@runCatching false
        }
        val out = p.inputStream.bufferedReader().use { it.readText() }
        isSuccessOutput(p.exitValue(), out)
    }.getOrDefault(false)

    /** pm/su 出力を行単位で判定し、パッケージ名中の "error" 等による誤爆を防ぐ純粋関数 */
    internal fun isSuccessOutput(exitCode: Int, out: String): Boolean {
        if (exitCode != 0) return false
        return out.lineSequence().none { raw ->
            val line = raw.trim()
            line.startsWith("Failure", ignoreCase = true) ||
                line.startsWith("Error:", ignoreCase = true) ||
                line.startsWith("Error ", ignoreCase = true) ||
                line.contains("Exception", ignoreCase = true) ||
                line.contains("Permission denied", ignoreCase = true)
        }
    }

    /** アプリをアンインストール（root必須・--user 0）。成功で true */
    fun uninstall(pkg: String): Boolean {
        if (!PKG.matches(pkg)) return false
        return runSu("pm uninstall --user 0 $pkg")
    }

    /** アプリを無効/有効化（root必須）。成功で true */
    fun setEnabled(pkg: String, enabled: Boolean): Boolean {
        if (!PKG.matches(pkg)) return false
        val cmd = if (enabled) "pm enable --user 0 $pkg" else "pm disable-user --user 0 $pkg"
        return runSu(cmd)
    }
}
