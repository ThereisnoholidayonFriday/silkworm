package com.silkworm.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.silkworm.app.SilkwormApp
import com.silkworm.app.data.SkipRecord
import com.silkworm.rule.CooldownTracker
import com.silkworm.rule.MatchTier
import com.silkworm.rule.ScreenMetrics
import com.silkworm.rule.SkipMatchResult
import com.silkworm.rule.SkipMatcherEngine
import com.silkworm.rule.SplashWindowTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SilkwormAccessibilityService : AccessibilityService() {

    private val splashTracker = SplashWindowTracker()
    private val cooldownTracker = CooldownTracker()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastScanElapsedMs: Long = 0L
    private var cachedLauncherPackages: Set<String> = emptySet()

    private val appInstance: SilkwormApp
        get() = application as SilkwormApp

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isConnected.value = true
        cachedLauncherPackages = resolveLauncherPackages()
        // 用户在系统设置中刚打开无障碍权限时，自动激活主开关，无需再点第二次
        appInstance.settingsRepository.setMasterEnabled(true)
        appInstance.syncEngineFromSettings()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val settings = appInstance.settingsRepository.state.value
        if (!settings.masterEnabled) return

        val eventPkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        val nowMs = SystemClock.elapsedRealtime()

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val className = event.className?.toString()
            val activityCandidate = className?.takeIf { looksLikeActivity(it) }
            splashTracker.onWindowStateChanged(eventPkg, activityCandidate, nowMs)
        }

        val currentPkg = splashTracker.currentPackageName ?: eventPkg
        val currentActivity = splashTracker.currentActivityName
        val excludedPackages = buildExcludedPackages(settings.whitelistedPackages)
        if (currentPkg in excludedPackages) return

        val inSplashWindow = splashTracker.isInSplashWindow(nowMs, settings.splashWindowMs)
        val preciseViewIds = appInstance.matcherEngine.getPreciseViewIdsForPackage(currentPkg)

        // 不在开屏窗且无该应用精准规则时直接返回，保持极低后台功耗
        if (!inSplashWindow && preciseViewIds.isEmpty()) return

        // 轻量节流，防止密集 content_changed 风暴
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            (nowMs - lastScanElapsedMs) < CONTENT_SCAN_THROTTLE_MS
        ) {
            return
        }
        lastScanElapsedMs = nowMs

        if (!cooldownTracker.canTrigger(
                packageName = currentPkg,
                activityName = currentActivity,
                launchSessionId = splashTracker.launchSessionId,
                nowMs = nowMs,
                cdMs = settings.actionCdMs,
                maxTriggersPerLaunch = appInstance.matcherEngine.config.maxTriggersPerLaunch
            )
        ) {
            return
        }

        val root = rootInActiveWindow ?: return
        val metrics = ScreenMetrics(
            widthPx = resources.displayMetrics.widthPixels,
            heightPx = resources.displayMetrics.heightPixels
        )

        // 第一轮：系统级快速检索（viewId + 关键词）
        val fastCollected = NodeAdapter.collectFastCandidates(
            root = root,
            preciseViewIds = preciseViewIds,
            searchKeywords = if (settings.heuristicEnabled && inSplashWindow) {
                SkipMatcherEngine.HEURISTIC_SEARCH_KEYWORDS
            } else {
                emptyList()
            }
        )
        try {
            val fastMatch = appInstance.matcherEngine.findMatch(
                packageName = currentPkg,
                activityName = currentActivity,
                nodes = fastCollected.snapshots,
                screen = metrics,
                isInSplashWindow = inSplashWindow,
                excludedPackages = excludedPackages
            )
            if (fastMatch != null) {
                dispatchMatch(
                    match = fastMatch,
                    targetNode = fastMatch.targetNodeKey?.let { fastCollected.nodeMap[it] },
                    packageName = currentPkg,
                    activityName = currentActivity,
                    sessionId = splashTracker.launchSessionId,
                    metrics = metrics,
                    showToast = settings.showSkipToast
                )
                return
            }
        } finally {
            fastCollected.release()
        }

        // 第二轮：仅在开屏窗内做有界浅层扫描，捕获 contentDescription 等非常规节点
        if (inSplashWindow) {
            val treeCollected = NodeAdapter.collectBoundedTree(root)
            try {
                val fallbackMatch = appInstance.matcherEngine.findMatch(
                    packageName = currentPkg,
                    activityName = currentActivity,
                    nodes = treeCollected.snapshots,
                    screen = metrics,
                    isInSplashWindow = true,
                    excludedPackages = excludedPackages
                )
                if (fallbackMatch != null) {
                    dispatchMatch(
                        match = fallbackMatch,
                        targetNode = fallbackMatch.targetNodeKey?.let { treeCollected.nodeMap[it] },
                        packageName = currentPkg,
                        activityName = currentActivity,
                        sessionId = splashTracker.launchSessionId,
                        metrics = metrics,
                        showToast = settings.showSkipToast
                    )
                }
            } finally {
                treeCollected.release()
            }
        }
    }

    private fun dispatchMatch(
        match: SkipMatchResult,
        targetNode: android.view.accessibility.AccessibilityNodeInfo?,
        packageName: String,
        activityName: String?,
        sessionId: Long,
        metrics: ScreenMetrics,
        showToast: Boolean
    ) {
        val nowMs = SystemClock.elapsedRealtime()
        cooldownTracker.recordTrigger(packageName, activityName, sessionId, nowMs)

        if (match.delayMs > 0L && match.tier == MatchTier.L3_COORDINATE_FALLBACK) {
            mainHandler.postDelayed({
                if (splashTracker.currentPackageName == packageName &&
                    splashTracker.launchSessionId == sessionId
                ) {
                    val outcome = ClickExecutor.execute(this, match, null, metrics.widthPx, metrics.heightPx)
                    if (outcome != ExecutionOutcome.FAILED) {
                        recordSuccessfulSkip(packageName, match, outcome, showToast)
                    }
                }
            }, match.delayMs)
            return
        }

        val outcome = ClickExecutor.execute(this, match, targetNode, metrics.widthPx, metrics.heightPx)
        if (outcome != ExecutionOutcome.FAILED) {
            recordSuccessfulSkip(packageName, match, outcome, showToast)
        }
    }

    private fun recordSuccessfulSkip(
        packageName: String,
        match: SkipMatchResult,
        outcome: ExecutionOutcome,
        showToast: Boolean
    ) {
        appInstance.settingsRepository.incrementSkipCount()
        val appLabel = resolveAppLabel(packageName)
        val tierLabel = when (match.tier) {
            MatchTier.L1_PRECISE_NODE -> "L1 精准规则"
            MatchTier.L2_HEURISTIC_TEXT -> "L2 通用识别"
            MatchTier.L3_COORDINATE_FALLBACK -> "L3 坐标兜底"
        }
        appInstance.skipLogStore.append(
            SkipRecord(
                timestampMs = System.currentTimeMillis(),
                packageName = packageName,
                appLabel = appLabel,
                tierLabel = tierLabel,
                matchedLabel = match.matchedLabel,
                executionMethod = outcome.displayLabel
            )
        )
        if (showToast) {
            mainHandler.post {
                Toast.makeText(
                    applicationContext,
                    "Silkworm 已跳过（${match.matchedLabel}）",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun buildExcludedPackages(userWhitelist: Set<String>): Set<String> {
        return buildSet {
            add(packageName)
            add("android")
            add("com.android.systemui")
            add("com.android.settings")
            add("com.android.packageinstaller")
            add("com.google.android.packageinstaller")
            addAll(cachedLauncherPackages)
            addAll(userWhitelist)
        }
    }

    private fun resolveLauncherPackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())
        return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
    }

    private fun looksLikeActivity(className: String): Boolean {
        if (className.startsWith("android.widget.") || className.startsWith("android.view.")) {
            return false
        }
        return className.contains(".")
    }

    override fun onInterrupt() {
        // 无障碍服务被打断，保持状态待系统恢复
    }

    override fun onUnbind(intent: Intent?): Boolean {
        _isConnected.value = false
        splashTracker.reset()
        cooldownTracker.clear()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isConnected.value = false
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val CONTENT_SCAN_THROTTLE_MS = 65L

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
