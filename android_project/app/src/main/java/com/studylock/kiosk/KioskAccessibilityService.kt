package com.studylock.kiosk

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager

/**
 * خدمة إمكانية الوصول (AccessibilityService) التي تعمل كحارس صارم أثناء الدراسة:
 * - تراقب أي تغيير في النوافذ (TYPE_WINDOW_STATE_CHANGED).
 * - إذا حاول المستخدم سحب شريط الإشعارات، أو فتح الإعدادات، أو قائمة التطبيقات الأخيرة،
 *   أو أي تطبيق آخر: تنفّذ performGlobalAction(GLOBAL_ACTION_BACK) ثم تعيد فتح LockActivity فوراً.
 */
class KioskAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastRedirectMillis = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        // لا تتدخل إطلاقاً خارج جلسة الدراسة النشطة
        if (!SessionStorage.isSessionActive(this)) return

        val pkgName = event.packageName?.toString() ?: return
        val className = event.className?.toString() ?: ""

        // السماح لتطبيقنا فقط
        if (pkgName == packageName) return

        // السماح بلوحة المفاتيح النشطة فقط حتى يتمكن المستخدم من كتابة حل المسألة الرياضية أو الدقائق الإضافية
        if (isActiveInputMethod(pkgName)) return

        // تجاهل نافذة الـ Toast الخفيفة العابرة الخاصة بالنظام
        if (className.contains("Toast", ignoreCase = true)) return

        // منع التكرار السريع المتتابع أثناء إرجاع LockActivity للمقدمة
        val now = System.currentTimeMillis()
        if (now - lastRedirectMillis < 220L) return
        lastRedirectMillis = now

        // 1) إغلاق شريط الإشعارات مباشرة على Android 12+ إن كان مفتوحاً
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && pkgName == "com.android.systemui") {
            try {
                performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
            } catch (_: Exception) {
                // تجاهل في حال عدم الدعم
            }
        }

        // 2) تنفيذ زر الرجوع لإغلاق الإعدادات أو القائمة أو التطبيق الخارجي فوراً
        try {
            performGlobalAction(GLOBAL_ACTION_BACK)
        } catch (_: Exception) {
            // تجاهل بأمان
        }

        // 3) إعادة فتح شاشة القفل (LockActivity) فوراً في المقدمة
        handler.post {
            bringLockActivityToFront()
        }
        handler.postDelayed({
            if (SessionStorage.isSessionActive(this)) {
                bringLockActivityToFront()
            }
        }, 160L)
    }

    override fun onInterrupt() {
        // مطلوب من AccessibilityService
    }

    private fun bringLockActivityToFront() {
        val lockIntent = Intent(this, LockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
        try {
            startActivity(lockIntent)
        } catch (_: Exception) {
            // حماية آمنة
        }
    }

    private fun isActiveInputMethod(pkgName: String): Boolean {
        return try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.any { it.packageName == pkgName }
        } catch (_: Exception) {
            pkgName.contains("inputmethod", ignoreCase = true) ||
                pkgName.contains("keyboard", ignoreCase = true)
        }
    }
}
