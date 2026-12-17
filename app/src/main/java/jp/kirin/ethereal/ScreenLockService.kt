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
    }
}
