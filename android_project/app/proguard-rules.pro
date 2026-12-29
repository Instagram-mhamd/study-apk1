# ProGuard rules for StudyLock Kiosk
-keep class com.studylock.kiosk.KioskAccessibilityService { *; }
-keep class com.studylock.kiosk.BootReceiver { *; }
-keep class com.studylock.kiosk.StudySession { *; }
-keep class com.studylock.kiosk.ActiveSessionState { *; }
-keepattributes Signature,InnerClasses
