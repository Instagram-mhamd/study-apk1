package com.studylock.kiosk

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class LockActivity : AppCompatActivity() {

    private lateinit var tvLockBadge: TextView
    private lateinit var btnEmergencyUnlock: Button

    private lateinit var layoutCountdownContainer: LinearLayout
    private lateinit var tvLockedSubject: TextView
    private lateinit var tvTotalMinutesMeta: TextView
    private lateinit var tvTimerDisplay: TextView
    private lateinit var progressTimer: ProgressBar
    private lateinit var tvEndsAt: TextView

    private lateinit var layoutTimeUpContainer: LinearLayout
    private lateinit var tvTimeUpSubjectSummary: TextView
    private lateinit var etExtraMinutes: EditText
    private lateinit var btnExtendSession: Button
    private lateinit var btnFinishAndSave: Button

    private var countDownTimer: CountDownTimer? = null
    private var alarmRingtone: Ringtone? = null
    private var isTimeUp = false
    private var sessionReleased = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionStorage.isSessionActive(this)) {
            navigateBackToMain()
            return
        }

        configureLockWindowFlags()
        setContentView(R.layout.activity_lock)

        bindViews()
        setupListeners()
        blockBackButton()
        hideSystemBars()

        // تفعيل القفل الصارم فوراً
        KioskPolicyManager.applyStrictLockPolicies(this)
        updateLockStatusBadge()
        syncWithActiveSession()
    }

    override fun onResume() {
        super.onResume()
        if (sessionReleased || !SessionStorage.isSessionActive(this)) {
            navigateBackToMain()
            return
        }
        hideSystemBars()
        KioskPolicyManager.applyStrictLockPolicies(this)
        updateLockStatusBadge()
        syncWithActiveSession()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !sessionReleased) {
            hideSystemBars()
        } else if (!hasFocus && !sessionReleased && SessionStorage.isSessionActive(this)) {
            // محاولة إعادة الواجهة للمقدمة إذا حاول أي عنصر آخر سحب التركيز
            try {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                am.moveTaskToFront(taskId, ActivityManager.MOVE_TASK_WITH_HOME)
            } catch (_: Exception) {
                // تجاهل في حال عدم الحاجة
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // حظر أزرار الرجوع والقائمة والبحث والمساعد
        return when (keyCode) {
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_SEARCH,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_HOME -> true
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onDestroy() {
        stopTimer()
        stopAlarm()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun configureLockWindowFlags() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun blockBackButton() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // ممنوع الرجوع أثناء جلسة الدراسة
            }
        })
    }

    private fun bindViews() {
        tvLockBadge = findViewById(R.id.tvLockBadge)
        btnEmergencyUnlock = findViewById(R.id.btnEmergencyUnlock)

        layoutCountdownContainer = findViewById(R.id.layoutCountdownContainer)
        tvLockedSubject = findViewById(R.id.tvLockedSubject)
        tvTotalMinutesMeta = findViewById(R.id.tvTotalMinutesMeta)
        tvTimerDisplay = findViewById(R.id.tvTimerDisplay)
        progressTimer = findViewById(R.id.progressTimer)
        tvEndsAt = findViewById(R.id.tvEndsAt)

        layoutTimeUpContainer = findViewById(R.id.layoutTimeUpContainer)
        tvTimeUpSubjectSummary = findViewById(R.id.tvTimeUpSubjectSummary)
        etExtraMinutes = findViewById(R.id.etExtraMinutes)
        btnExtendSession = findViewById(R.id.btnExtendSession)
        btnFinishAndSave = findViewById(R.id.btnFinishAndSave)
    }

    private fun setupListeners() {
        // زر فك القفل الطارئ -> تحدي رياضي عشوائي إلزامي
        btnEmergencyUnlock.setOnClickListener {
            MathChallengeDialog.show(
                activity = this,
                purpose = MathChallengeDialog.Purpose.EMERGENCY_UNLOCK
            ) {
                releaseAndExit(saveSession = false)
            }
        }

        // خيار 1 عند انتهاء الوقت: إضافة وقت إضافي مع بقاء القفل الصارم مفعلاً
        btnExtendSession.setOnClickListener {
            val extra = etExtraMinutes.text?.toString()?.trim()?.toIntOrNull() ?: 0
            if (extra < 1 || extra > 360) {
                etExtraMinutes.error = "أدخل عدداً صحيحاً من 1 إلى 360 دقيقة"
                return@setOnClickListener
            }

            stopAlarm()
            val updated = SessionStorage.extendActiveSession(this, extra)
            Toast.makeText(this, "تم تمديد الجلسة بمقدار $extra دقيقة", Toast.LENGTH_SHORT).show()
            showCountdownState(updated)
        }

        // خيار 2 عند انتهاء الوقت: إنهاء وحفظ الجلسة وفك القفل
        btnFinishAndSave.setOnClickListener {
            releaseAndExit(saveSession = true)
        }
    }

    private fun updateLockStatusBadge() {
        if (KioskPolicyManager.isDeviceOwner(this)) {
            tvLockBadge.setText(R.string.lock_mode_active)
            tvLockBadge.setTextColor(ContextCompat.getColor(this, R.color.accent_emerald))
        } else {
            tvLockBadge.setText(R.string.lock_mode_limited)
            tvLockBadge.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
        }
    }

    private fun syncWithActiveSession() {
        val session = SessionStorage.getActiveSession(this)
        if (!session.isActive) {
            navigateBackToMain()
            return
        }

        val remainingMillis = session.endTimeMillis - System.currentTimeMillis()
        if (remainingMillis <= 0L) {
            showTimeUpState(session)
        } else {
            showCountdownState(session)
        }
    }

    private fun showCountdownState(session: ActiveSessionState) {
        isTimeUp = false
        layoutTimeUpContainer.visibility = View.GONE
        layoutCountdownContainer.visibility = View.VISIBLE

        tvLockedSubject.text = session.subject
        tvTotalMinutesMeta.text = "المدة الإجمالية للجلسة: ${session.totalMinutes} دقيقة"
        tvEndsAt.text = SessionStorage.formatEndsAtTime(session.endTimeMillis)

        val totalSpanMillis = (session.endTimeMillis - session.startTimeMillis).coerceAtLeast(1_000L)
        val remainingMillis = (session.endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)

        stopTimer()
        countDownTimer = object : CountDownTimer(remainingMillis, 500L) {
            override fun onTick(millisUntilFinished: Long) {
                val realRemaining = (session.endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                tvTimerDisplay.text = formatDurationClock(realRemaining)
                val progress = ((realRemaining.toDouble() / totalSpanMillis.toDouble()) * 1000.0)
                    .toInt()
                    .coerceIn(0, 1000)
                progressTimer.progress = progress
            }

            override fun onFinish() {
                tvTimerDisplay.text = "00:00"
                progressTimer.progress = 0
                showTimeUpState(SessionStorage.getActiveSession(this@LockActivity))
            }
        }.start()
    }

    private fun showTimeUpState(session: ActiveSessionState) {
        stopTimer()
        if (!isTimeUp) {
            isTimeUp = true
            playAlarmAndVibrate()
        }
        layoutCountdownContainer.visibility = View.GONE
        layoutTimeUpContainer.visibility = View.VISIBLE
        tvTimeUpSubjectSummary.text =
            "المادة: ${session.subject} · المدة الإجمالية: ${session.totalMinutes} دقيقة"
    }

    private fun releaseAndExit(saveSession: Boolean) {
        sessionReleased = true
        stopTimer()
        stopAlarm()

        val active = SessionStorage.getActiveSession(this)
        if (saveSession && active.isActive) {
            SessionStorage.saveSessionToHistory(
                context = this,
                subject = active.subject,
                totalMinutes = active.totalMinutes
            )
        }

        SessionStorage.clearActiveSession(this)
        KioskPolicyManager.releaseStrictLockPolicies(this)
        navigateBackToMain()
    }

    private fun navigateBackToMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        startActivity(intent)
        finish()
    }

    private fun stopTimer() {
        countDownTimer?.cancel()
        countDownTimer = null
    }

    private fun playAlarmAndVibrate() {
        // تشغيل صوت التنبيه
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            alarmRingtone = RingtoneManager.getRingtone(applicationContext, uri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                play()
            }
        } catch (_: Exception) {
            // حماية في حال كتم الصوت أو عدم توفر نغمة
        }

        // اهتزاز تنبيهي
        try {
            val pattern = longArrayOf(0, 500, 300, 500, 300, 500)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        } catch (_: Exception) {
            // تجاهل إذا لم يدعم الجهاز الاهتزاز
        }
    }

    private fun stopAlarm() {
        try {
            alarmRingtone?.stop()
            alarmRingtone = null
        } catch (_: Exception) {
            // تجاهل
        }
    }

    private fun formatDurationClock(millis: Long): String {
        val totalSeconds = (millis + 999L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }
}
