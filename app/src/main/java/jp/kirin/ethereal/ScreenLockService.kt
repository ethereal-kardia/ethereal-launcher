package jp.kirin.ethereal

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * ホーム画面のダブルタップで画面をオフにするための最小構成のアクセシビリティサービス。
 * 実際のロックは performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) に委ねる（API 28+）。
 */
class ScreenLockService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onServiceConnected() {
        instance = this
        super.onServiceConnected()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: ScreenLockService? = null
            private set

        /** アクセシビリティサービスが有効になっているか */
        fun isEnabled(): Boolean = instance != null

        private fun runGlobalAction(action: Int): Boolean =
            runCatching { instance?.performGlobalAction(action) ?: false }.getOrDefault(false)

        /** 画面をオフにする。サービス未設定なら false */
        fun lock(): Boolean = runGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)

        /** 戻る操作を実行する。サービス未設定なら false */
        fun back(): Boolean = runGlobalAction(GLOBAL_ACTION_BACK)

        /** ホーム操作を実行する。サービス未設定なら false */
        fun home(): Boolean = runGlobalAction(GLOBAL_ACTION_HOME)

        /** 最近使ったアプリ（履歴）を開く。サービス未設定なら false */
        fun recents(): Boolean = runGlobalAction(GLOBAL_ACTION_RECENTS)

        /** 通知パネル（通知シェード）を開く。サービス未設定なら false */
        fun openNotifications(): Boolean = runGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

        /** クイック設定（コントロールセンター）を開く。サービス未設定なら false */
        fun openQuickSettings(): Boolean = runGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
    }
}
