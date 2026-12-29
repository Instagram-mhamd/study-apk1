package com.studylock.kiosk

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var tvAccessibilityState: TextView
    private lateinit var btnEnableAccessibility: Button

    private lateinit var tvOverlayState: TextView
    private lateinit var btnEnableOverlay: Button

    private lateinit var tvHomeLauncherState: TextView
    private lateinit var btnConfigureHome: Button

    private lateinit var etSubject: EditText
    private lateinit var etDuration: EditText
    private lateinit var btnStartStudy: Button

    private lateinit var tvHistorySummary: TextView
    private lateinit var tvEmptyHistory: TextView
    private lateinit var rvHistory: RecyclerView

    private val sessionAdapter = SessionAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // إذا كانت هناك جلسة دراسة نشطة، أعد المستخدم فوراً إلى شاشة القفل
        if (SessionStorage.isSessionActive(this)) {
            openLockActivity()
            return
        }

        setContentView(R.layout.activity_main)
        bindViews()
        setupRecyclerView()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        if (SessionStorage.isSessionActive(this)) {
            openLockActivity()
            return
        }
        refreshPermissionsStatus()
        refreshHistory()
    }

    private fun bindViews() {
        tvAccessibilityState = findViewById(R.id.tvAccessibilityState)
        btnEnableAccessibility = findViewById(R.id.btnEnableAccessibility)

        tvOverlayState = findViewById(R.id.tvOverlayState)
        btnEnableOverlay = findViewById(R.id.btnEnableOverlay)

        tvHomeLauncherState = findViewById(R.id.tvHomeLauncherState)
        btnConfigureHome = findViewById(R.id.btnConfigureHome)

        etSubject = findViewById(R.id.etSubject)
        etDuration = findViewById(R.id.etDuration)
        btnStartStudy = findViewById(R.id.btnStartStudy)

        tvHistorySummary = findViewById(R.id.tvHistorySummary)
        tvEmptyHistory = findViewById(R.id.tvEmptyHistory)
        rvHistory = findViewById(R.id.rvHistory)
    }

    private fun setupRecyclerView() {
        rvHistory.layoutManager = LinearLayoutManager(this)
        rvHistory.adapter = sessionAdapter
    }

    private fun setupListeners() {
        // أزرار فتح صفحات إعدادات الأذونات مباشرة
        btnEnableAccessibility.setOnClickListener {
            Toast.makeText(this, R.string.toast_enable_accessibility, Toast.LENGTH_LONG).show()
            KioskPermissions.openAccessibilitySettings(this)
        }

        btnEnableOverlay.setOnClickListener {
            Toast.makeText(this, R.string.toast_enable_overlay, Toast.LENGTH_LONG).show()
            KioskPermissions.openOverlaySettings(this)
        }

        btnConfigureHome.setOnClickListener {
            KioskPermissions.openHomeLauncherSettings(this)
        }

        // اختصارات المدة السريعة
        findViewById<TextView>(R.id.chip25).setOnClickListener { etDuration.setText("25") }
        findViewById<TextView>(R.id.chip45).setOnClickListener { etDuration.setText("45") }
        findViewById<TextView>(R.id.chip60).setOnClickListener { etDuration.setText("60") }
        findViewById<TextView>(R.id.chip90).setOnClickListener { etDuration.setText("90") }

        // بدء الدراسة: يتحقق فقط من الإذنين الأساسيين (Accessibility + Overlay)
        btnStartStudy.setOnClickListener {
            val subject = etSubject.text?.toString()?.trim() ?: ""
            val durationMinutes = etDuration.text?.toString()?.trim()?.toIntOrNull() ?: 0

            if (subject.isEmpty()) {
                etSubject.error = getString(R.string.error_empty_subject)
                etSubject.requestFocus()
                return@setOnClickListener
            }

            if (durationMinutes < 1 || durationMinutes > 720) {
                etDuration.error = getString(R.string.error_invalid_duration)
                etDuration.requestFocus()
                return@setOnClickListener
            }

            // 1) التحقق من خدمة إمكانية الوصول وفتح إعداداتها مباشرة إن لم تكن مفعّلة
            if (!KioskPermissions.isAccessibilityEnabled(this)) {
                Toast.makeText(this, R.string.toast_enable_accessibility, Toast.LENGTH_LONG).show()
                KioskPermissions.openAccessibilitySettings(this)
                return@setOnClickListener
            }

            // 2) التحقق من صلاحية الظهور فوق التطبيقات وفتح صفحتها مباشرة إن لم تكن مفعّلة
            if (!KioskPermissions.isOverlayEnabled(this)) {
                Toast.makeText(this, R.string.toast_enable_overlay, Toast.LENGTH_LONG).show()
                KioskPermissions.openOverlaySettings(this)
                return@setOnClickListener
            }

            // حفظ الجلسة النشطة والدخول الفوري في وضع القفل الصارم
            SessionStorage.startActiveSession(this, subject, durationMinutes)
            openLockActivity()
        }
    }

    private fun refreshPermissionsStatus() {
        val accessibilityOk = KioskPermissions.isAccessibilityEnabled(this)
        updatePermissionRow(
            tvState = tvAccessibilityState,
            button = btnEnableAccessibility,
            isEnabled = accessibilityOk,
            activeText = getString(R.string.perm_state_enabled),
            inactiveText = getString(R.string.perm_state_disabled),
            enableLabel = getString(R.string.perm_btn_enable)
        )

        val overlayOk = KioskPermissions.isOverlayEnabled(this)
        updatePermissionRow(
            tvState = tvOverlayState,
            button = btnEnableOverlay,
            isEnabled = overlayOk,
            activeText = getString(R.string.perm_state_enabled),
            inactiveText = getString(R.string.perm_state_disabled),
            enableLabel = getString(R.string.perm_btn_enable)
        )

        val homeOk = KioskPermissions.isDefaultHomeLauncher(this)
        tvHomeLauncherState.text = if (homeOk) {
            getString(R.string.perm_state_enabled)
        } else {
            getString(R.string.perm_state_disabled)
        }
        tvHomeLauncherState.setTextColor(
            ContextCompat.getColor(
                this,
                if (homeOk) R.color.accent_emerald else R.color.text_muted
            )
        )
        btnConfigureHome.text = getString(R.string.perm_btn_configure)
    }

    private fun updatePermissionRow(
        tvState: TextView,
        button: Button,
        isEnabled: Boolean,
        activeText: String,
        inactiveText: String,
        enableLabel: String
    ) {
        if (isEnabled) {
            tvState.text = activeText
            tvState.setTextColor(ContextCompat.getColor(this, R.color.accent_emerald))
            button.visibility = View.GONE
        } else {
            tvState.text = inactiveText
            tvState.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
            button.text = enableLabel
            button.visibility = View.VISIBLE
        }
    }

    private fun refreshHistory() {
        val history = SessionStorage.getHistory(this)
        if (history.isEmpty()) {
            tvEmptyHistory.visibility = View.VISIBLE
            rvHistory.visibility = View.GONE
            tvHistorySummary.text = ""
        } else {
            tvEmptyHistory.visibility = View.GONE
            rvHistory.visibility = View.VISIBLE
            val totalMinutes = history.sumOf { it.durationMinutes }
            tvHistorySummary.text = "${history.size} جلسة · $totalMinutes دقيقة"
            sessionAdapter.submitList(history)
        }
    }

    private fun openLockActivity() {
        val intent = Intent(this, LockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
        startActivity(intent)
        finish()
    }
}
