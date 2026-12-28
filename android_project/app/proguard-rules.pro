# ProGuard rules for StudyLock Kiosk
-keep class com.studylock.kiosk.MyDeviceAdminReceiver { *; }
-keep class com.studylock.kiosk.BootReceiver { *; }
-keep class com.studylock.kiosk.SessionModel { *; }
-keepattributes Signature,InnerClasses
