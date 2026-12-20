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
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: ScreenLockService? = null
            private set

        /** アクセシビリティサービスが有効になっているか */
        fun isEnabled(): Boolean = instance != null

        /** 画面をオフにする。サービス未設定なら false */
        fun lock(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ?: false

        /** 戻る操作を実行する。サービス未設定なら false */
        fun back(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_BACK) ?: false

        /** ホーム操作を実行する。サービス未設定なら false */
        fun home(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_HOME) ?: false

        /** 最近使ったアプリ（履歴）を開く。サービス未設定なら false */
        fun recents(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_RECENTS) ?: false

        /** 通知パネル（通知シェード）を開く。サービス未設定なら false */
        fun openNotifications(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) ?: false

        /** クイック設定（コントロールセンター）を開く。サービス未設定なら false */
        fun openQuickSettings(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) ?: false
    }
}
