package com.studylock.kiosk

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var tvOwnerStatusTitle: TextView
    private lateinit var tvOwnerStatusDesc: TextView
    private lateinit var btnRevokeOwner: Button
    private lateinit var btnToggleAdb: Button
    private lateinit var layoutAdbBox: LinearLayout
    private lateinit var tvAdbCommand: TextView
    private lateinit var btnCopyAdb: Button

    private lateinit var etSubject: EditText
    private lateinit var etDuration: EditText
    private lateinit var btnStartStudy: Button

    private lateinit var tvHistorySummary: TextView
    private lateinit var tvEmptyHistory: TextView
    private lateinit var rvHistory: RecyclerView

    private val sessionAdapter = SessionAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // إذا كانت هناك جلسة نشطة محفوظة، لا يُسمح بالبقاء في الشاشة الرئيسية إطلاقاً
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
        refreshDeviceOwnerStatus()
        refreshHistory()
    }

    private fun bindViews() {
        tvOwnerStatusTitle = findViewById(R.id.tvOwnerStatusTitle)
        tvOwnerStatusDesc = findViewById(R.id.tvOwnerStatusDesc)
        btnRevokeOwner = findViewById(R.id.btnRevokeOwner)
        btnToggleAdb = findViewById(R.id.btnToggleAdb)
        layoutAdbBox = findViewById(R.id.layoutAdbBox)
        tvAdbCommand = findViewById(R.id.tvAdbCommand)
        btnCopyAdb = findViewById(R.id.btnCopyAdb)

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
        // اختصارات المدة السريعة
        findViewById<TextView>(R.id.chip25).setOnClickListener { etDuration.setText("25") }
        findViewById<TextView>(R.id.chip45).setOnClickListener { etDuration.setText("45") }
        findViewById<TextView>(R.id.chip60).setOnClickListener { etDuration.setText("60") }
        findViewById<TextView>(R.id.chip90).setOnClickListener { etDuration.setText("90") }

        btnToggleAdb.setOnClickListener {
            layoutAdbBox.visibility = if (layoutAdbBox.visibility == View.VISIBLE) {
                View.GONE
            } else {
                View.VISIBLE
            }
        }

        btnCopyAdb.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("ADB Command", tvAdbCommand.text.toString())
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, R.string.adb_copied, Toast.LENGTH_SHORT).show()
        }

        // زر إلغاء صلاحية Device Owner محمي بتحدي رياضي
        btnRevokeOwner.setOnClickListener {
            MathChallengeDialog.show(
                activity = this,
                purpose = MathChallengeDialog.Purpose.REVOKE_DEVICE_OWNER
            ) {
                val revoked = KioskPolicyManager.revokeDeviceOwner(this)
                if (revoked) {
                    Toast.makeText(this, R.string.toast_owner_revoked, Toast.LENGTH_LONG).show()
                }
                refreshDeviceOwnerStatus()
            }
        }

        // زر بدء الدراسة والدخول الفوري في وضع القفل الصارم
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

            // حفظ الجلسة النشطة ووقت الانتهاء في الذاكرة المحلية أولاً
            SessionStorage.startActiveSession(this, subject, durationMinutes)
            openLockActivity()
        }
    }

    private fun refreshDeviceOwnerStatus() {
        val isOwner = KioskPolicyManager.isDeviceOwner(this)
        if (isOwner) {
            tvOwnerStatusTitle.setText(R.string.status_owner_active)
            tvOwnerStatusTitle.setTextColor(ContextCompat.getColor(this, R.color.accent_emerald))
            tvOwnerStatusDesc.setText(R.string.status_owner_active_desc)
            btnRevokeOwner.visibility = View.VISIBLE
            btnToggleAdb.visibility = View.GONE
            layoutAdbBox.visibility = View.GONE
        } else {
            tvOwnerStatusTitle.setText(R.string.status_owner_inactive)
            tvOwnerStatusTitle.setTextColor(ContextCompat.getColor(this, R.color.status_warning))
            tvOwnerStatusDesc.setText(R.string.status_owner_inactive_desc)
            btnRevokeOwner.visibility = View.GONE
            btnToggleAdb.visibility = View.VISIBLE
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
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        startActivity(intent)
        finish()
    }
}
