package jp.kirin.ethereal

/**
 * アプリ管理ヘルパー（Play プロテクト誤検知切り分けのため特権コマンド実行を無効化中）
 */
object AppAdmin {
    private val PKG = Regex("^[A-Za-z0-9_.]+$")

    /** コマンド出力を行単位で判定し、パッケージ名中の "error" 等による誤爆を防ぐ純粋関数 */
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

    /** 特権アンインストールは無効化中（Play プロテクト誤検知対策） */
    fun uninstall(pkg: String): Boolean {
        if (!PKG.matches(pkg)) return false
        return false
    }

    /** 特権無効化/有効化は無効化中（Play プロテクト誤検知対策） */
    fun setEnabled(pkg: String, enabled: Boolean): Boolean {
        if (!PKG.matches(pkg)) return false
        return false
    }
}
