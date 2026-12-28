package com.studylock.kiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * يعيد فتح شاشة القفل الصارم تلقائياً وفوراً عند إعادة تشغيل الهاتف (BOOT_COMPLETED)
 * طالما أن هناك جلسة دراسة نشطة لم يتم إنهاؤها وحفظها بعد.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return

        val isBootEvent = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED

        if (!isBootEvent) return

        if (SessionStorage.isSessionActive(context)) {
            val lockIntent = Intent(context, LockActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
            try {
                context.startActivity(lockIntent)
            } catch (_: Exception) {
                // قد يُحظر التشغيل قبل فك التشفير الكامل على بعض الواجهات، وسيُعاد المحاولة في BOOT_COMPLETED
            }
        }
    }
}
