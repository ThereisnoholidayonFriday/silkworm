package com.silkworm.rule

/**
 * 追踪应用切换与开屏活跃时间窗。
 * 仅在进入新应用后的指定时间窗内激活通用启发式检测，避免后台持续遍历视图树造成耗电或误触。
 */
class SplashWindowTracker {
    var currentPackageName: String? = null
        private set
    var currentActivityName: String? = null
        private set
    var launchTimestampMs: Long = 0L
        private set
    var launchSessionId: Long = 0L
        private set

    fun onWindowStateChanged(
        packageName: String,
        activityName: String?,
        nowMs: Long
    ): Boolean {
        if (packageName.isBlank()) return false

        val switchedApp = packageName != currentPackageName
        if (switchedApp) {
            currentPackageName = packageName
            currentActivityName = activityName?.takeIf { it.isNotBlank() }
            launchTimestampMs = nowMs
            launchSessionId += 1
            return true
        }

        if (!activityName.isNullOrBlank()) {
            currentActivityName = activityName
        }
        return false
    }

    fun isInSplashWindow(nowMs: Long, windowDurationMs: Long): Boolean {
        if (currentPackageName == null || windowDurationMs <= 0L) return false
        val elapsed = nowMs - launchTimestampMs
        return elapsed in 0L..windowDurationMs
    }

    fun reset() {
        currentPackageName = null
        currentActivityName = null
        launchTimestampMs = 0L
    }
}
