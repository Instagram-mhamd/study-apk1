package com.studylock.kiosk

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.animation.CycleInterpolator
import android.view.animation.TranslateAnimation
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import kotlin.random.Random

/**
 * نافذة تحدي رياضي عشوائي تُستخدم في:
 * 1) فك القفل الطارئ داخل LockActivity
 * 2) إلغاء صلاحية Device Owner داخل MainActivity
 * تتغير المسألة الرياضية فوراً بمسألة جديدة مختلفة عند إدخال أي إجابة خاطئة.
 */
object MathChallengeDialog {

    enum class Purpose {
        EMERGENCY_UNLOCK,
        REVOKE_DEVICE_OWNER
    }

    private data class MathProblem(
        val expression: String,
        val answer: Int
    )

    private fun generateProblem(previousAnswer: Int? = null): MathProblem {
        var problem: MathProblem
        do {
            val a = Random.nextInt(14, 89)      // عدد من خانتين
            val b = Random.nextInt(12, 49)      // عدد من خانتين
            val c = Random.nextInt(120, 899)    // عدد من 3 خانات
            val useSubtraction = Random.nextBoolean() && (a * b) > c + 50

            problem = if (useSubtraction) {
                MathProblem(
                    expression = "($a × $b) - $c = ?",
                    answer = (a * b) - c
                )
            } else {
                MathProblem(
                    expression = "($a × $b) + $c = ?",
                    answer = (a * b) + c
                )
            }
        } while (previousAnswer != null && problem.answer == previousAnswer)
        return problem
    }

    fun show(
        activity: Activity,
        purpose: Purpose,
        onSolved: () -> Unit
    ) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_math_challenge, null)
        val dialog = Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(view)
            setCancelable(false)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window?.setLayout(
                (activity.resources.displayMetrics.widthPixels * 0.92).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val tvTitle = view.findViewById<TextView>(R.id.tvMathTitle)
        val tvSubtitle = view.findViewById<TextView>(R.id.tvMathSubtitle)
        val tvExpression = view.findViewById<TextView>(R.id.tvMathExpression)
        val etAnswer = view.findViewById<EditText>(R.id.etMathAnswer)
        val tvError = view.findViewById<TextView>(R.id.tvMathError)
        val btnCancel = view.findViewById<Button>(R.id.btnMathCancel)
        val btnConfirm = view.findViewById<Button>(R.id.btnMathConfirm)

        when (purpose) {
            Purpose.EMERGENCY_UNLOCK -> {
                tvTitle.setText(R.string.math_title_emergency)
                tvSubtitle.setText(R.string.math_subtitle_emergency)
            }
            Purpose.REVOKE_DEVICE_OWNER -> {
                tvTitle.setText(R.string.math_title_revoke)
                tvSubtitle.setText(R.string.math_subtitle_revoke)
            }
        }

        var currentProblem = generateProblem()
        tvExpression.text = currentProblem.expression

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnConfirm.setOnClickListener {
            val rawInput = etAnswer.text?.toString()?.trim() ?: ""
            if (rawInput.isEmpty()) {
                tvError.setText(R.string.math_error_empty)
                tvError.visibility = View.VISIBLE
                shakeView(etAnswer)
                return@setOnClickListener
            }

            val userAnswer = rawInput.toIntOrNull()
            if (userAnswer == currentProblem.answer) {
                dialog.dismiss()
                onSolved()
            } else {
                // إجابة خاطئة -> تغيير المسألة فوراً بمسألة جديدة مختلفة
                currentProblem = generateProblem(previousAnswer = currentProblem.answer)
                tvExpression.text = currentProblem.expression
                etAnswer.text?.clear()
                tvError.setText(R.string.math_error_wrong)
                tvError.visibility = View.VISIBLE
                shakeView(tvExpression)
                shakeView(etAnswer)
            }
        }

        dialog.show()
    }

    private fun shakeView(view: View) {
        val shake = TranslateAnimation(0f, 14f, 0f, 0f).apply {
            duration = 320
            interpolator = CycleInterpolator(3f)
        }
        view.startAnimation(shake)
    }
}
