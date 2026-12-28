package com.studylock.kiosk

data class StudySession(
    val id: String,
    val subject: String,
    val durationMinutes: Int,
    val completedAtMillis: Long,
    val formattedDate: String
)

data class ActiveSessionState(
    val isActive: Boolean,
    val subject: String,
    val totalMinutes: Int,
    val startTimeMillis: Long,
    val endTimeMillis: Long
)
