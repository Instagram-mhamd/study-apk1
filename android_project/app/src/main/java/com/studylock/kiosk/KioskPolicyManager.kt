package com.studylock.kiosk

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.UserManager

/**
 * مدير سياسات القفل الفائق الصرامة (Enterprise Kiosk Mode) المعتمد على DevicePolicyManager.
 */
object KioskPolicyManager {

    private fun getDpm(context: Context): DevicePolicyManager {
        return context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    }

    private fun getAdminComponent(context: Context): ComponentName {
        return ComponentName(context, MyDeviceAdminReceiver::class.java)
    }

    fun isDeviceOwner(context: Context): Boolean {
        return try {
            getDpm(context).isDeviceOwnerApp(context.packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun isInLockTaskMode(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    /**
     * تطبيق أقصى درجات القفل الممكنة في نظام أندرويد:
     * - إضافة التطبيق لقائمة LockTask المسموح بها
     * - تعطيل جميع ميزات LockTask (إخفاء Home / Recents / Power Menu / Notifications)
     * - تعطيل شريط الحالة وشاشة القفل المؤقتة
     * - تفعيل قيود المستخدم لمنع الوضع الآمن والنوافذ المنبثقة فوق التطبيق وإيقافه إجبارياً
     * - تعيين LockActivity كتطبيق افتراضي أثناء النشاط
     * - استدعاء startLockTask() الفوري بدون أي نافذة تأكيد
     */
    fun applyStrictLockPolicies(activity: Activity) {
        val dpm = getDpm(activity)
        val admin = getAdminComponent(activity)

        if (isDeviceOwner(activity)) {
            try {
                // 1) السماح للتطبيق فقط بالدخول في وضع Lock Task بدون تأكيد المستخدم
                dpm.setLockTaskPackages(admin, arrayOf(activity.packageName))

                // 2) إخفاء جميع أزرار وميزات النظام (الهوم، التطبيقات الأخيرة، الإشعارات، قائمة الطاقة)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
                }

                // 3) تعطيل شريط الحالة وسحب الإشعارات تماماً
                dpm.setStatusBarDisabled(admin, true)

                // 4) تعطيل شاشة القفل المؤقتة (Keyguard)
                dpm.setKeyguardDisabled(admin, true)

                // 5) قيود صارمة لمنع الهروب أو ظهور نوافذ المكالمات فوق شاشة القفل
                dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
                dpm.addUserRestriction(admin, UserManager.DISALLOW_CREATE_WINDOWS)
                dpm.addUserRestriction(admin, UserManager.DISALLOW_APPS_CONTROL)
                dpm.addUserRestriction(admin, UserManager.DISALLOW_ADD_USER)

                // 6) تثبيت شاشة القفل كـ Persistent Home Activity أثناء الجلسة النشطة
                val homeFilter = IntentFilter(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    addCategory(Intent.CATEGORY_DEFAULT)
                }
                val lockComponent = ComponentName(activity, LockActivity::class.java)
                dpm.addPersistentPreferredActivity(admin, homeFilter, lockComponent)
            } catch (_: SecurityException) {
                // يتجاهل الخطأ في حال تعارض السياسة مع إصدار مخصص من النظام
            } catch (_: Exception) {
                // حماية إضافية لضمان استمرارية القفل قدر الإمكان
            }
        }

        // 7) الدخول الفوري في وضع Lock Task Mode
        try {
            if (!isInLockTaskMode(activity)) {
                activity.startLockTask()
            }
        } catch (_: Exception) {
            // قد يحدث في حال تشغيل التطبيق بدون Device Owner في بعض الأنظمة
        }
    }

    /**
     * فك جميع قيود القفل وإعادة شريط الإشعارات وأزرار النظام لحالتها الطبيعية.
     */
    fun releaseStrictLockPolicies(activity: Activity) {
        // 1) إيقاف وضع Lock Task أولاً
        try {
            if (isInLockTaskMode(activity)) {
                activity.stopLockTask()
            }
        } catch (_: Exception) {
            // تجاهل إذا لم يكن نشطاً بالفعل
        }

        val dpm = getDpm(activity)
        val admin = getAdminComponent(activity)

        if (isDeviceOwner(activity)) {
            try {
                // 2) إعادة شريط الحالة وشاشة القفل المؤقتة
                dpm.setStatusBarDisabled(admin, false)
                dpm.setKeyguardDisabled(admin, false)

                // 3) إزالة قيود المستخدم
                dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
                dpm.clearUserRestriction(admin, UserManager.DISALLOW_CREATE_WINDOWS)
                dpm.clearUserRestriction(admin, UserManager.DISALLOW_APPS_CONTROL)
                dpm.clearUserRestriction(admin, UserManager.DISALLOW_ADD_USER)

                // 4) إلغاء تعيين LockActivity كـ Home افتراضي
                dpm.clearPackagePersistentPreferredActivities(admin, activity.packageName)

                // 5) إفراغ قائمة Lock Task Packages
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dpm.setLockTaskFeatures(
                        admin,
                        DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO or
                            DevicePolicyManager.LOCK_TASK_FEATURE_HOME or
                            DevicePolicyManager.LOCK_TASK_FEATURE_OVERVIEW or
                            DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS or
                            DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS
                    )
                }
                dpm.setLockTaskPackages(admin, emptyArray())
            } catch (_: Exception) {
                // حماية آمنة عند استعادة السياسات
            }
        }
    }

    /**
     * إلغاء صلاحية Device Owner بالكامل من داخل التطبيق حتى يتمكن المستخدم من حذفه مستقبلاً.
     */
    @Suppress("DEPRECATION")
    fun revokeDeviceOwner(activity: Activity): Boolean {
        val dpm = getDpm(activity)
        if (!isDeviceOwner(activity)) return false

        return try {
            releaseStrictLockPolicies(activity)
            dpm.clearDeviceOwnerApp(activity.packageName)
            true
        } catch (_: Exception) {
            false
        }
    }
}
