package com.silkworm.demosplash

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView

/**
 * 模拟屏蔽无障碍 ACTION_CLICK 的强对抗开屏广告：
 * - 右上角“5s | 跳过广告”按钮故意设 isClickable = false，仅响应真实 MotionEvent.ACTION_UP
 * - 用于验证 Silkworm 自动降级为 dispatchGesture 模拟手势点击的能力
 */
class GestureOnlySplashActivity : Activity() {

    private var shownAtMs: Long = 0L
    private var timer: CountDownTimer? = null
    private var finished = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shownAtMs = SystemClock.elapsedRealtime()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#2B1B2E"))
        }

        val banner = TextView(this).apply {
            text = "强对抗开屏广告测试\n（禁用 ACTION_CLICK，仅响应真实手势触摸）"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        root.addView(
            banner,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val skipBtn = TextView(this).apply {
            text = "5s | 跳过广告"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            isClickable = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC000000"))
                cornerRadius = dp(20).toFloat()
            }
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_UP) {
                    navigateHome(result = "SKIPPED_BY_GESTURE")
                }
                true
            }
        }

        val skipParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = dp(48)
            marginEnd = dp(20)
        }
        root.addView(skipBtn, skipParams)

        setContentView(root)

        timer = object : CountDownTimer(5_000L, 1_000L) {
            override fun onTick(millisUntilFinished: Long) {
                val sec = ((millisUntilFinished + 999L) / 1000L).coerceAtLeast(1L)
                skipBtn.text = "${sec}s | 跳过广告"
            }

            override fun onFinish() {
                navigateHome(result = "TIMEOUT_5S")
            }
        }.start()
    }

    private fun navigateHome(result: String) {
        if (finished) return
        finished = true
        timer?.cancel()
        val elapsedMs = SystemClock.elapsedRealtime() - shownAtMs
        startActivity(
            Intent(this, HomeResultActivity::class.java).apply {
                putExtra("scenario", "强对抗开屏广告（手势降级）")
                putExtra("result", result)
                putExtra("elapsedMs", elapsedMs)
            }
        )
        finish()
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
