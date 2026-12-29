package com.studylock.kiosk

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.Locale

class LockActivity : AppCompatActivity() {

    companion object {
        private const val URL_GEMINI = "https://gemini.google.com/"
        private const val URL_NOTEBOOK_LM = "https://notebooklm.google.com/"
        private const val URL_AI_STUDIO = "https://aistudio.google.com/"

        // النطاقات المسموح بها فقط داخل المتصفح الدراسي المقفل
        private val ALLOWED_EXACT_HOSTS = setOf(
            "gemini.google.com",
            "notebooklm.google.com",
            "aistudio.google.com",
            "accounts.google.com"
        )

        private val ALLOWED_DOMAIN_SUFFIXES = listOf(
            ".gemini.google.com",
            ".notebooklm.google.com",
            ".aistudio.google.com",
            ".accounts.google.com",
            "gstatic.com",
            ".gstatic.com",
            "googleusercontent.com",
            ".googleusercontent.com"
        )

        private const val BLOCKED_TOAST_MESSAGE = "هذا الموقع محظور أثناء الدراسة!"
    }

    private lateinit var lockRootLayout: View
    private lateinit var tvLockBadge: TextView
    private lateinit var tvLockedSubject: TextView
    private lateinit var tvTimerDisplay: TextView
    private lateinit var progressTimer: ProgressBar
    private lateinit var btnEmergencyUnlock: Button

    private lateinit var btnNavGemini: Button
    private lateinit var btnNavNotebookLm: Button
    private lateinit var btnNavAiStudio: Button

    private lateinit var progressWebView: ProgressBar
    private lateinit var webViewStudy: WebView

    private lateinit var layoutTimeUpContainer: FrameLayout
    private lateinit var tvTimeUpSubjectSummary: TextView
    private lateinit var etExtraMinutes: EditText
    private lateinit var btnExtendSession: Button
    private lateinit var btnFinishAndSave: Button

    private var countDownTimer: CountDownTimer? = null
    private var alarmRingtone: Ringtone? = null
    private var statusBarBlockerView: View? = null
    private var isTimeUp = false
    private var sessionReleased = false
    private var lastAllowedUrl = URL_GEMINI

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // إذا تم فتح LockActivity كـ Home Launcher خارج وقت الدراسة، اعرض MainActivity فوراً
        if (!SessionStorage.isSessionActive(this)) {
            navigateBackToMain()
            return
        }

        configureLockWindowFlags()
        setContentView(R.layout.activity_lock)

        bindViews()
        applyKeyboardInsets()
        setupLockedWebView()
        setupListeners()
        blockBackButton()
        hideSystemBars()

        attachStatusBarOverlayBlocker()
        tryStartLockTask()
        updateLockStatusBadge()
        syncWithActiveSession()

        // تحميل Gemini كصفحة افتراضية عند بدء الجلسة
        if (savedInstanceState != null) {
            webViewStudy.restoreState(savedInstanceState)
        } else {
            openStudySite(URL_GEMINI, activeTab = btnNavGemini)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::webViewStudy.isInitialized) {
            webViewStudy.saveState(outState)
        }
    }

    override fun onResume() {
        super.onResume()
        if (sessionReleased || !SessionStorage.isSessionActive(this)) {
            navigateBackToMain()
            return
        }
        if (::webViewStudy.isInitialized) {
            webViewStudy.onResume()
        }
        hideSystemBars()
        attachStatusBarOverlayBlocker()
        tryStartLockTask()
        updateLockStatusBadge()
        syncWithActiveSession()
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        if (::webViewStudy.isInitialized) {
            webViewStudy.onPause()
        }
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !sessionReleased) {
            hideSystemBars()
        } else if (!hasFocus && !sessionReleased && SessionStorage.isSessionActive(this)) {
            try {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                am.moveTaskToFront(taskId, ActivityManager.MOVE_TASK_WITH_HOME)
            } catch (_: Exception) {
                // حماية آمنة
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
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
        removeStatusBarOverlayBlocker()
        CookieManager.getInstance().flush()
        if (::webViewStudy.isInitialized) {
            webViewStudy.destroy()
        }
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

    private fun applyKeyboardInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(lockRootLayout) { view, insets ->
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            view.setPadding(0, 0, 0, imeBottom)
            insets
        }
    }

    private fun blockBackButton() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // ممنوع الخروج من التطبيق أثناء الدراسة؛ يُسمح فقط بالرجوع داخل صفحات WebView المسموحة
                if (!isTimeUp && ::webViewStudy.isInitialized && webViewStudy.canGoBack()) {
                    webViewStudy.goBack()
                }
            }
        })
    }

    /**
     * إعداد المتصفح الدراسي المقفل (WebView) مع تفعيل JavaScript و DOM Storage وحفظ Cookies لحساب Google.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private fun setupLockedWebView() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webViewStudy, true)

        webViewStudy.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true

            // إزالة علامة "; wv" لتفادي حظر تسجيل دخول Google داخل WebView
            userAgentString = userAgentString.replace("; wv", "")
        }

        webViewStudy.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressWebView.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }

        webViewStudy.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                return handleNavigationFilter(uri)
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                val uri = if (url.isNullOrBlank()) return true else Uri.parse(url)
                return handleNavigationFilter(uri)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank()) {
                    val uri = Uri.parse(url)
                    if (isAllowedUri(uri)) {
                        lastAllowedUrl = url
                    } else {
                        view?.stopLoading()
                        showBlockedToast()
                        view?.loadUrl(lastAllowedUrl)
                    }
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                CookieManager.getInstance().flush()
                progressWebView.visibility = View.GONE
            }
        }
    }

    /**
     * يرجع false للسماح بالتنقل داخل WebView، أو true لحظره وإظهار رسالة التنبيه.
     */
    private fun handleNavigationFilter(uri: Uri): Boolean {
        return if (isAllowedUri(uri)) {
            val urlStr = uri.toString()
            if (urlStr.startsWith("https://") || urlStr.startsWith("http://")) {
                lastAllowedUrl = urlStr
            }
            false
        } else {
            showBlockedToast()
            true
        }
    }

    private fun isAllowedUri(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme == "about") return uri.toString().equals("about:blank", ignoreCase = true)
        if (scheme != "https" && scheme != "http") return false

        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (host in ALLOWED_EXACT_HOSTS) return true

        return ALLOWED_DOMAIN_SUFFIXES.any { suffix ->
            if (suffix.startsWith(".")) {
                host.endsWith(suffix)
            } else {
                host == suffix
            }
        }
    }

    private fun showBlockedToast() {
        runOnUiThread {
            Toast.makeText(this, BLOCKED_TOAST_MESSAGE, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openStudySite(url: String, activeTab: Button) {
        updateActiveTabStyle(activeTab)
        lastAllowedUrl = url
        webViewStudy.loadUrl(url)
    }

    private fun updateActiveTabStyle(activeTab: Button) {
        val tabs = listOf(btnNavGemini, btnNavNotebookLm, btnNavAiStudio)
        val activeBg = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent_emerald_soft))
        val activeText = ContextCompat.getColor(this, R.color.accent_emerald)
        val inactiveBg = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.bg_surface_elevated))
        val inactiveText = ContextCompat.getColor(this, R.color.text_secondary)

        tabs.forEach { button ->
            val isSelected = button == activeTab
            button.backgroundTintList = if (isSelected) activeBg else inactiveBg
            button.setTextColor(if (isSelected) activeText else inactiveText)
        }
    }

    /**
     * تفعيل وضع تثبيت الشاشة (Screen Pinning / Lock Task) لزيادة الحماية وإخفاء أزرار التنقل.
     */
    private fun tryStartLockTask() {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) {
                startLockTask()
            }
        } catch (_: Exception) {
            // يستمر التطبيق بالحماية عبر AccessibilityService و Home Launcher و Overlay
        }
    }

    private fun tryStopLockTask() {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            if (am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) {
                stopLockTask()
            }
        } catch (_: Exception) {
            // تجاهل بأمان
        }
    }

    /**
     * طبقة Overlay شفافة أعلى الشاشة (SYSTEM_ALERT_WINDOW) لاعتراض إيماءة سحب شريط الإشعارات للأسفل.
     */
    private fun attachStatusBarOverlayBlocker() {
        if (statusBarBlockerView != null) return
        if (!KioskPermissions.isOverlayEnabled(this)) return

        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val density = resources.displayMetrics.density
            val blockerHeightPx = (24 * density).toInt()

            val blocker = View(this).apply {
                setOnTouchListener { _, _ -> true }
            }

            val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_ERROR
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                blockerHeightPx,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            }

            wm.addView(blocker, params)
            statusBarBlockerView = blocker
        } catch (_: Exception) {
            statusBarBlockerView = null
        }
    }

    private fun removeStatusBarOverlayBlocker() {
        val blocker = statusBarBlockerView ?: return
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.removeView(blocker)
        } catch (_: Exception) {
            // تجاهل
        } finally {
            statusBarBlockerView = null
        }
    }

    private fun bindViews() {
        lockRootLayout = findViewById(R.id.lockRootLayout)
        tvLockBadge = findViewById(R.id.tvLockBadge)
        tvLockedSubject = findViewById(R.id.tvLockedSubject)
        tvTimerDisplay = findViewById(R.id.tvTimerDisplay)
        progressTimer = findViewById(R.id.progressTimer)
        btnEmergencyUnlock = findViewById(R.id.btnEmergencyUnlock)

        btnNavGemini = findViewById(R.id.btnNavGemini)
        btnNavNotebookLm = findViewById(R.id.btnNavNotebookLm)
        btnNavAiStudio = findViewById(R.id.btnNavAiStudio)

        progressWebView = findViewById(R.id.progressWebView)
        webViewStudy = findViewById(R.id.webViewStudy)

        layoutTimeUpContainer = findViewById(R.id.layoutTimeUpContainer)
        tvTimeUpSubjectSummary = findViewById(R.id.tvTimeUpSubjectSummary)
        etExtraMinutes = findViewById(R.id.etExtraMinutes)
        btnExtendSession = findViewById(R.id.btnExtendSession)
        btnFinishAndSave = findViewById(R.id.btnFinishAndSave)
    }

    private fun setupListeners() {
        // أزرار التنقل السريع بين المواقع الدراسية الثلاثة المسموحة
        btnNavGemini.setOnClickListener {
            openStudySite(URL_GEMINI, activeTab = btnNavGemini)
        }
        btnNavNotebookLm.setOnClickListener {
            openStudySite(URL_NOTEBOOK_LM, activeTab = btnNavNotebookLm)
        }
        btnNavAiStudio.setOnClickListener {
            openStudySite(URL_AI_STUDIO, activeTab = btnNavAiStudio)
        }

        // زر فك القفل الطارئ -> تحدي رياضي عشوائي إلزامي
        btnEmergencyUnlock.setOnClickListener {
            MathChallengeDialog.show(activity = this) {
                releaseAndExit(saveSession = false)
            }
        }

        // خيار 1 عند انتهاء الوقت: إضافة وقت إضافي مع بقاء القفل مفعلاً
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
        val fullProtection = KioskPermissions.isAccessibilityEnabled(this) &&
            KioskPermissions.isOverlayEnabled(this) &&
            KioskPermissions.isDefaultHomeLauncher(this)

        if (fullProtection) {
            tvLockBadge.setText(R.string.lock_mode_active)
            tvLockBadge.setTextColor(ContextCompat.getColor(this, R.color.accent_emerald))
        } else {
            tvLockBadge.setText(R.string.lock_mode_partial)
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

        tvLockedSubject.text = session.subject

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
        tvTimerDisplay.text = "00:00"
        progressTimer.progress = 0
        if (!isTimeUp) {
            isTimeUp = true
            playAlarmAndVibrate()
        }
        layoutTimeUpContainer.visibility = View.VISIBLE
        tvTimeUpSubjectSummary.text =
            "المادة: ${session.subject} · المدة الإجمالية: ${session.totalMinutes} دقيقة"
    }

    private fun releaseAndExit(saveSession: Boolean) {
        sessionReleased = true
        stopTimer()
        stopAlarm()
        removeStatusBarOverlayBlocker()
        CookieManager.getInstance().flush()

        val active = SessionStorage.getActiveSession(this)
        if (saveSession && active.isActive) {
            SessionStorage.saveSessionToHistory(
                context = this,
                subject = active.subject,
                totalMinutes = active.totalMinutes
            )
        }

        SessionStorage.clearActiveSession(this)
        tryStopLockTask()
        navigateBackToMain()
    }

    private fun navigateBackToMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
        startActivity(intent)
        finish()
    }

    private fun stopTimer() {
        countDownTimer?.cancel()
        countDownTimer = null
    }

    private fun playAlarmAndVibrate() {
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
            // حماية آمنة
        }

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
            // تجاهل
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
