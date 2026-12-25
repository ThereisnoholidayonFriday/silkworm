package com.silkworm.rule

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashWindowTrackerTest {

    @Test
    fun opensWindowOnlyOnAppSwitchAndExpiresAfterDuration() {
        val tracker = SplashWindowTracker()

        assertTrue(tracker.onWindowStateChanged("com.app.a", ".SplashActivity", 1_000L))
        assertTrue(tracker.isInSplashWindow(nowMs = 3_500L, windowDurationMs = 5_000L))

        // 同应用内部切换页面不应重置开屏窗口
        assertFalse(tracker.onWindowStateChanged("com.app.a", ".HomeActivity", 6_500L))
        assertFalse(tracker.isInSplashWindow(nowMs = 6_500L, windowDurationMs = 5_000L))

        // 切换到新应用后重新开启时间窗
        assertTrue(tracker.onWindowStateChanged("com.app.b", ".SplashActivity", 8_000L))
        assertTrue(tracker.isInSplashWindow(nowMs = 10_000L, windowDurationMs = 5_000L))
    }

    @Test
    fun cooldownPreventsRapidDoubleClicksAndRespectsSessionLimit() {
        val cd = CooldownTracker()

        assertTrue(cd.canTrigger("com.app.a", ".Splash", 1L, 1_000L, 800L, 2))
        cd.recordTrigger("com.app.a", ".Splash", 1L, 1_000L)

        // 冷却期内禁止重复触发
        assertFalse(cd.canTrigger("com.app.a", ".Splash", 1L, 1_500L, 800L, 2))

        // 冷却期后允许第 2 次
        assertTrue(cd.canTrigger("com.app.a", ".Splash", 1L, 2_000L, 800L, 2))
        cd.recordTrigger("com.app.a", ".Splash", 1L, 2_000L)

        // 达到单次启动上限后拒绝第 3 次
        assertFalse(cd.canTrigger("com.app.a", ".Splash", 1L, 3_500L, 800L, 2))

        // 下一次新启动 session 重置计数
        assertTrue(cd.canTrigger("com.app.a", ".Splash", 2L, 3_500L, 800L, 2))
    }
}
