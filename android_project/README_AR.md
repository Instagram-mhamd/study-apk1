# StudyLock Kiosk — تطبيق أندرويد القفل الصارم للدراسة (Device Owner)

تطبيق أندرويد أصلي بلغة **Kotlin** يستخدم صلاحيات **Device Owner (`DevicePolicyManager`)** لتفعيل وضع **Enterprise Kiosk Mode** بأقصى صرامة ممكنة أثناء الدراسة، مع إعادة فتح تلقائي بعد إعادة تشغيل الهاتف (`BOOT_COMPLETED`) ونظام تحدي رياضي للطوارئ، وملف **GitHub Actions** لبناء ملف APK تلقائياً.

## 1. بناء ملف APK تلقائياً عبر GitHub Actions
1. ارفع محتويات هذا المجلد بالكامل إلى مستودع GitHub جديد (تأكد أن مجلد `.github/workflows/build_android.yml` في الجذر الرئيسي للمستودع).
2. ادخل إلى تبويب **Actions** في المستودع.
3. سيبدأ سير العمل `Build StudyLock Kiosk Debug APK` تلقائياً (أو يمكنك الضغط على **Run workflow**).
4. بعد اكتمال البناء، افتح آخر Run وستجد في قسم **Artifacts** ملف:
   `StudyLock-Kiosk-Debug-APK`
   قم بتحميله وفك الضغط عنه للحصول على `app-debug.apk`.

## 2. تفعيل صلاحية Device Owner (مطلوب للقفل الصارم الكامل)
لأسباب أمنية في نظام أندرويد، يجب تنفيذ هذا الأمر **مرة واحدة فقط** عبر ADB قبل استخدام التطبيق:
1. ثبّت ملف `app-debug.apk` على الهاتف.
2. **مهم جداً**: اذهب إلى **الإعدادات ← الحسابات** وقم بإزالة جميع حسابات Google / Samsung / Xiaomi مؤقتاً (يمكنك إعادتها بعد نجاح التفعيل).
3. فعّل **خيارات المطور** و **تصحيح أخطاء USB (USB Debugging)**.
4. اربط الهاتف بالكمبيوتر ونفّذ الأمر التالي:
```bash
adb shell dpm set-device-owner com.studylock.kiosk/.MyDeviceAdminReceiver
```
5. يجب أن تظهر رسالة: `Success: Device owner set to package com.studylock.kiosk`.
6. افتح التطبيق الآن، وستلاحظ تحوّل المؤشر العلوي إلى **مفعّل كمدير جهاز (Device Owner)**. يمكنك الآن إعادة إضافة حساباتك بشكل طبيعي.

## 3. إلغاء الصلاحية وحذف التطبيق مستقبلاً
لأن تطبيقات Device Owner محمية من الحذف المباشر، أضفنا زراً داخل الشاشة الرئيسية باسم **«إلغاء صلاحية Device Owner»**:
- عند الضغط عليه وحل مسألة رياضية عشوائية بنجاح، يتم استدعاء `clearDeviceOwnerApp()` تلقائياً.
- بعدها يمكنك حذف التطبيق من الهاتف بالطريقة العادية.

## 4. سياسات القفل المفعّلة أثناء الدراسة
- `setLockTaskPackages` + `startLockTask()` بدون أي رسالة تأكيد من النظام.
- `setLockTaskFeatures(LOCK_TASK_FEATURE_NONE)` لإخفاء أزرار **الرئيسية / الرجوع / التطبيقات الأخيرة / قائمة الطاقة / الإشعارات**.
- `setStatusBarDisabled(true)` لمنع سحب شريط الإشعارات.
- `setKeyguardDisabled(true)` لتعطيل شاشة القفل المؤقتة.
- `UserManager.DISALLOW_CREATE_WINDOWS` لمنع النوافذ المنبثقة ومكالمات Overlay فوق التطبيق.
- `UserManager.DISALLOW_SAFE_BOOT` لمنع تجاوز القفل عبر الوضع الآمن.
- `UserManager.DISALLOW_APPS_CONTROL` لمنع إيقاف التطبيق إجبارياً أو مسح بياناته.
- `BootReceiver` يدعم `BOOT_COMPLETED` و `LOCKED_BOOT_COMPLETED` لإعادة فتح `LockActivity` فوراً عند إعادة تشغيل الهاتف واستكمال العد التنازلي المتبقي.
