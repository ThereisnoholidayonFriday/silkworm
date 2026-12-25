package com.silkworm.demosplash

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 模拟标准 5 秒开屏广告页：
 * - 右上角提供“跳过 5s”按钮（正常可点击，用于验证 Silkworm L2 通用识别 + ACTION_CLICK）
 * - 屏幕中央放置一个大尺寸广告 banner，验证 Silkworm 不会误点广告正文
 */
class SplashAdActivity : Activity() {

    private var shownAtMs: Long = 0L
    private var timer: CountDownTimer? = null
    private var finished = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shownAtMs = SystemClock.elapsedRealtime()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#1A2332"))
        }

        // 中央模拟广告区域（包含诱饵文字，验证四重防误触不会点到广告本体）
        val adBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val adTitle = TextView(this).apply {
            text = "模拟 5 秒开屏广告"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            gravity = Gravity.CENTER
        }

        val adSub = TextView(this).apply {
            text = "若 Silkworm 正常工作，本页面应在毫秒级被自动跳过\n（点击此处会记录为误触广告本体）"
            setTextColor(Color.parseColor("#B5C4DA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        }

        adBody.addView(adTitle)
        adBody.addView(adSub)
        adBody.setOnClickListener {
            navigateHome(result = "MISCLICK_AD_BODY")
        }

        root.addView(
            adBody,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // 右上角标准跳过按钮
        val skipBtn = TextView(this).apply {
            text = "跳过 5s"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#B3000000"))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#66FFFFFF"))
            }
            setOnClickListener {
                navigateHome(result = "SKIPPED_BY_CLICK")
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
                skipBtn.text = "跳过 ${sec}s"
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
                putExtra("scenario", "标准开屏广告（ACTION_CLICK）")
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
