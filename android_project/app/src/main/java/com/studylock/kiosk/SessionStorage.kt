package com.studylock.kiosk

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * مخزن محلي دائم يعتمد على Device Protected Storage + SharedPreferences بصيغة JSON
 * لضمان بقاء السجل وحالة الجلسة النشطة متاحين حتى أثناء الإقلاع المبكر (LOCKED_BOOT_COMPLETED).
 */
object SessionStorage {

    private const val PREFS_NAME = "studylock_kiosk_prefs"

    private const val KEY_HISTORY_JSON = "history_json"
    private const val KEY_ACTIVE_FLAG = "is_session_active"
    private const val KEY_ACTIVE_SUBJECT = "active_subject"
    private const val KEY_ACTIVE_TOTAL_MINUTES = "active_total_minutes"
    private const val KEY_ACTIVE_START_MILLIS = "active_start_millis"
    private const val KEY_ACTIVE_END_MILLIS = "active_end_millis"

    private fun getPrefs(context: Context): SharedPreferences {
        val safeContext = context.createDeviceProtectedStorageContext()
        return safeContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun startActiveSession(context: Context, subject: String, durationMinutes: Int) {
        val now = System.currentTimeMillis()
        val endTime = now + (durationMinutes.toLong() * 60_000L)
        getPrefs(context).edit()
            .putBoolean(KEY_ACTIVE_FLAG, true)
            .putString(KEY_ACTIVE_SUBJECT, subject.trim())
            .putInt(KEY_ACTIVE_TOTAL_MINUTES, durationMinutes)
            .putLong(KEY_ACTIVE_START_MILLIS, now)
            .putLong(KEY_ACTIVE_END_MILLIS, endTime)
            .commit() // commit متزامن لضمان الحفظ الفوري قبل القفل أو إعادة التشغيل
    }

    fun extendActiveSession(context: Context, extraMinutes: Int): ActiveSessionState {
        val current = getActiveSession(context)
        val newTotalMinutes = current.totalMinutes + extraMinutes
        val baseTime = maxOf(System.currentTimeMillis(), current.endTimeMillis)
        val newEndTime = baseTime + (extraMinutes.toLong() * 60_000L)

        getPrefs(context).edit()
            .putBoolean(KEY_ACTIVE_FLAG, true)
            .putInt(KEY_ACTIVE_TOTAL_MINUTES, newTotalMinutes)
            .putLong(KEY_ACTIVE_END_MILLIS, newEndTime)
            .commit()

        return ActiveSessionState(
            isActive = true,
            subject = current.subject,
            totalMinutes = newTotalMinutes,
            startTimeMillis = current.startTimeMillis,
            endTimeMillis = newEndTime
        )
    }

    fun getActiveSession(context: Context): ActiveSessionState {
        val prefs = getPrefs(context)
        val isActive = prefs.getBoolean(KEY_ACTIVE_FLAG, false)
        return ActiveSessionState(
            isActive = isActive,
            subject = prefs.getString(KEY_ACTIVE_SUBJECT, "") ?: "",
            totalMinutes = prefs.getInt(KEY_ACTIVE_TOTAL_MINUTES, 0),
            startTimeMillis = prefs.getLong(KEY_ACTIVE_START_MILLIS, 0L),
            endTimeMillis = prefs.getLong(KEY_ACTIVE_END_MILLIS, 0L)
        )
    }

    fun isSessionActive(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_ACTIVE_FLAG, false)
    }

    fun clearActiveSession(context: Context) {
        getPrefs(context).edit()
            .putBoolean(KEY_ACTIVE_FLAG, false)
            .remove(KEY_ACTIVE_SUBJECT)
            .remove(KEY_ACTIVE_TOTAL_MINUTES)
            .remove(KEY_ACTIVE_START_MILLIS)
            .remove(KEY_ACTIVE_END_MILLIS)
            .commit()
    }

    fun saveSessionToHistory(context: Context, subject: String, totalMinutes: Int) {
        val now = System.currentTimeMillis()
        val formattedDate = formatArabicTimestamp(now)
        val newRecord = JSONObject().apply {
            put("id", UUID.randomUUID().toString())
            put("subject", subject.trim())
            put("durationMinutes", totalMinutes)
            put("completedAtMillis", now)
            put("formattedDate", formattedDate)
        }

        val prefs = getPrefs(context)
        val existingJson = prefs.getString(KEY_HISTORY_JSON, "[]") ?: "[]"
        val updatedArray = JSONArray()
        // إضافة الجلسة الأحدث في المقدمة
        updatedArray.put(newRecord)

        try {
            val oldArray = JSONArray(existingJson)
            for (i in 0 until oldArray.length()) {
                updatedArray.put(oldArray.getJSONObject(i))
            }
        } catch (_: Exception) {
            // في حال تلف السجل القديم، نحفظ الجلسة الجديدة بأمان
        }

        prefs.edit()
            .putString(KEY_HISTORY_JSON, updatedArray.toString())
            .commit()
    }

    fun getHistory(context: Context): List<StudySession> {
        val raw = getPrefs(context).getString(KEY_HISTORY_JSON, "[]") ?: "[]"
        val list = mutableListOf<StudySession>()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    StudySession(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        subject = obj.optString("subject", "مادة دراسية"),
                        durationMinutes = obj.optInt("durationMinutes", 0),
                        completedAtMillis = obj.optLong("completedAtMillis", 0L),
                        formattedDate = obj.optString("formattedDate", "")
                    )
                )
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return list
    }

    fun formatArabicTimestamp(timeMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd · hh:mm a", Locale("ar"))
        return sdf.format(Date(timeMillis))
    }

    fun formatEndsAtTime(timeMillis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale("ar"))
        return "تنتهي الجلسة في تمام الساعة ${sdf.format(Date(timeMillis))}"
    }
}
