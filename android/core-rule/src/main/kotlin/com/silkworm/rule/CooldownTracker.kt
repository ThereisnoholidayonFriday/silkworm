package com.silkworm.rule

/**
 * 防止同一开屏页被重复连点，或单次启动误触发多次点击。
 */
class CooldownTracker {
    private val lastActionByPage = mutableMapOf<String, Long>()
    private var lastSessionId: Long = -1L
    private var triggersInCurrentSession: Int = 0

    fun canTrigger(
        packageName: String,
        activityName: String?,
        launchSessionId: Long,
        nowMs: Long,
        cdMs: Long,
        maxTriggersPerLaunch: Int
    ): Boolean {
        if (launchSessionId == lastSessionId && triggersInCurrentSession >= maxTriggersPerLaunch) {
            return false
        }
        val pageKey = buildPageKey(packageName, activityName)
        val lastMs = lastActionByPage[pageKey] ?: return true
        return (nowMs - lastMs) >= cdMs
    }

    fun recordTrigger(
        packageName: String,
        activityName: String?,
        launchSessionId: Long,
        nowMs: Long
    ) {
        if (launchSessionId != lastSessionId) {
            lastSessionId = launchSessionId
            triggersInCurrentSession = 1
        } else {
            triggersInCurrentSession += 1
        }
        val pageKey = buildPageKey(packageName, activityName)
        lastActionByPage[pageKey] = nowMs
        if (lastActionByPage.size > 64) {
            val oldestKey = lastActionByPage.entries.minByOrNull { it.value }?.key
            if (oldestKey != null) {
                lastActionByPage.remove(oldestKey)
            }
        }
    }

    fun clear() {
        lastActionByPage.clear()
        lastSessionId = -1L
        triggersInCurrentSession = 0
    }

    private fun buildPageKey(packageName: String, activityName: String?): String {
        return "$packageName|${activityName.orEmpty()}"
    }
}
