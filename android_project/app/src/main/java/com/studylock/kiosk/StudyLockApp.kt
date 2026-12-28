package com.studylock.kiosk

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class StudyLockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // فرض الوضع الداكن دائماً في كامل التطبيق
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
    }
}
