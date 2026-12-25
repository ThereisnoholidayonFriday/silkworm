package com.silkworm.demosplash

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class HomeResultActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scenario = intent.getStringExtra("scenario") ?: "标准开屏广告"
        val result = intent.getStringExtra("result") ?: "UNKNOWN"
        val elapsedMs = intent.getLongExtra("elapsedMs", -1L)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F5F8F6"))
            setPadding(dp(24), dp(48), dp(24), dp(24))
        }

        val statusText = when (result) {
            "SKIPPED_BY_CLICK" -> "已成功自动跳过（节点点击）"
            "SKIPPED_BY_GESTURE" -> "已成功自动跳过（手势降级）"
            "TIMEOUT_5S" -> "未被跳过（5 秒倒计时结束）"
            "MISCLICK_AD_BODY" -> "警告：误触到了广告本体"
            else -> "测试结果：$result"
        }

        val title = TextView(this).apply {
            text = statusText
            setTextColor(
                if (result.startsWith("SKIPPED_")) Color.parseColor("#2F6B4F")
                else Color.parseColor("#B3261E")
            )
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            gravity = Gravity.CENTER
        }

        val detail = TextView(this).apply {
            text = "场景：$scenario\n开屏停留耗时：${elapsedMs} ms"
            setTextColor(Color.parseColor("#33413A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(28))
        }

        val btnStandard = Button(this).apply {
            text = "再次测试：标准 5s 开屏广告"
            setOnClickListener {
                startActivity(Intent(this@HomeResultActivity, SplashAdActivity::class.java))
                finish()
            }
        }

        val btnGesture = Button(this).apply {
            text = "再次测试：强对抗手势降级开屏"
            setOnClickListener {
                startActivity(Intent(this@HomeResultActivity, GestureOnlySplashActivity::class.java))
                finish()
            }
        }

        container.addView(title)
        container.addView(detail)
        container.addView(btnStandard)
        container.addView(btnGesture)
        setContentView(container)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
