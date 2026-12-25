package com.silkworm.rule

data class EngineConfig(
    val heuristicEnabled: Boolean = true,
    val splashWindowMs: Long = 5_000L,
    val actionCdMs: Long = 800L,
    val maxTriggersPerLaunch: Int = 2,
    val maxHeuristicTextLength: Int = 10,
    val maxWidthRatio: Float = 0.45f,
    val maxHeightRatio: Float = 0.15f
)

/**
 * Silkworm 三级开屏跳过匹配引擎：
 * - L1 精准节点规则（packageName + activityId + viewId/regex/region）
 * - L2 通用启发式跳过（仅限开屏时间窗 + 四重防误触过滤器）
 * - L3 坐标兜底策略（仅限开屏时间窗 + 显式命中精准页面规则）
 */
class SkipMatcherEngine(
    initialConfig: EngineConfig = EngineConfig()
) {
    private data class CompiledRule(
        val raw: SkipRule,
        val textRegex: Regex?,
        val descRegex: Regex?
    )

    @Volatile
    var config: EngineConfig = initialConfig
        private set

    @Volatile
    private var compiledAppRules: Map<String, List<CompiledRule>> = emptyMap()

    fun updateConfig(newConfig: EngineConfig) {
        config = newConfig
    }

    fun loadSubscriptions(subscriptions: List<RuleSubscription>) {
        val grouped = LinkedHashMap<String, MutableList<CompiledRule>>()
        subscriptions.forEach { subscription ->
            subscription.apps.filter { it.enabled }.forEach { appConfig ->
                val list = grouped.getOrPut(appConfig.packageName) { mutableListOf() }
                appConfig.rules.filter { it.enabled }.forEach { rule ->
                    list += CompiledRule(
                        raw = rule,
                        textRegex = rule.textRegex?.let { safeCompileRegex(it) },
                        descRegex = rule.descRegex?.let { safeCompileRegex(it) }
                    )
                }
            }
        }
        compiledAppRules = grouped
    }

    fun getPreciseViewIdsForPackage(packageName: String): List<String> {
        return compiledAppRules[packageName]
            ?.mapNotNull { it.raw.viewId }
            ?.distinct()
            .orEmpty()
    }

    fun findMatch(
        packageName: String,
        activityName: String?,
        nodes: List<NodeSnapshot>,
        screen: ScreenMetrics,
        isInSplashWindow: Boolean,
        excludedPackages: Set<String> = emptySet()
    ): SkipMatchResult? {
        if (packageName.isBlank() || packageName in excludedPackages || !screen.isValid()) {
            return null
        }

        val currentConfig = config
        val appRules = compiledAppRules[packageName].orEmpty()

        // L1: 精准节点规则匹配
        if (appRules.isNotEmpty()) {
            val preciseHit = matchPreciseNodeRules(
                appRules = appRules,
                packageName = packageName,
                activityName = activityName,
                nodes = nodes,
                screen = screen,
                isInSplashWindow = isInSplashWindow
            )
            if (preciseHit != null) return preciseHit
        }

        // L2: 通用启发式匹配（仅在开屏活跃时间窗内生效）
        if (currentConfig.heuristicEnabled && isInSplashWindow) {
            val heuristicHit = matchHeuristicNodes(
                activityName = activityName,
                nodes = nodes,
                screen = screen,
                currentConfig = currentConfig
            )
            if (heuristicHit != null) return heuristicHit
        }

        // L3: 精准页面坐标兜底（仅在开屏活跃时间窗内且显式匹配 activityId 时生效）
        if (isInSplashWindow && appRules.isNotEmpty() && !activityName.isNullOrBlank()) {
            val coordHit = matchCoordinateRules(
                appRules = appRules,
                packageName = packageName,
                activityName = activityName,
                screen = screen
            )
            if (coordHit != null) return coordHit
        }

        return null
    }

    private fun matchPreciseNodeRules(
        appRules: List<CompiledRule>,
        packageName: String,
        activityName: String?,
        nodes: List<NodeSnapshot>,
        screen: ScreenMetrics,
        isInSplashWindow: Boolean
    ): SkipMatchResult? {
        for (compiled in appRules) {
            val rule = compiled.raw
            if (rule.matchType != MatchType.NODE) continue

            // 未指定 activityId 的规则默认只在开屏窗内触发，防止常态误触
            if (rule.activityIds.isEmpty()) {
                if (!isInSplashWindow) continue
            } else {
                if (!matchesActivity(packageName, activityName, rule.activityIds)) continue
            }

            // 规则至少应具备 viewId / textRegex / descRegex 之一
            if (rule.viewId.isNullOrBlank() && compiled.textRegex == null && compiled.descRegex == null) {
                continue
            }

            for (node in nodes) {
                if (!node.isVisibleToUser || !node.isEnabled || !node.bounds.isValid()) continue

                if (!rule.viewId.isNullOrBlank() && node.viewId != rule.viewId) continue

                val trimmedText = node.text?.trim().orEmpty()
                val trimmedDesc = node.contentDescription?.trim().orEmpty()

                if (compiled.textRegex != null) {
                    if (trimmedText.isEmpty() || trimmedText.length > rule.maxTextLength) continue
                    if (!compiled.textRegex.containsMatchIn(trimmedText)) continue
                }
                if (compiled.descRegex != null) {
                    if (trimmedDesc.isEmpty() || trimmedDesc.length > rule.maxTextLength) continue
                    if (!compiled.descRegex.containsMatchIn(trimmedDesc)) continue
                }

                if (rule.region != null) {
                    val normX = node.bounds.centerX / screen.widthPx
                    val normY = node.bounds.centerY / screen.heightPx
                    if (!rule.region.containsNormalized(normX, normY)) continue
                }

                val label = trimmedText.ifEmpty { trimmedDesc.ifEmpty { rule.viewId.orEmpty() } }
                return SkipMatchResult(
                    tier = MatchTier.L1_PRECISE_NODE,
                    ruleKey = rule.key,
                    matchedLabel = label,
                    targetNodeKey = node.nodeKey,
                    targetBounds = node.bounds,
                    clickX = node.bounds.centerX,
                    clickY = node.bounds.centerY,
                    clickMode = rule.clickMode,
                    delayMs = rule.delayMs
                )
            }
        }
        return null
    }

    private fun matchHeuristicNodes(
        activityName: String?,
        nodes: List<NodeSnapshot>,
        screen: ScreenMetrics,
        currentConfig: EngineConfig
    ): SkipMatchResult? {
        if (isExcludedNonSplashActivity(activityName)) return null

        for (node in nodes) {
            if (!node.isVisibleToUser || !node.isEnabled || !node.bounds.isValid()) continue

            val candidateLabel = extractHeuristicLabel(node, currentConfig.maxHeuristicTextLength)
                ?: continue

            // 防误触 Filter 2: 面积比例约束，防止误点整张开屏广告容器
            val widthRatio = node.bounds.width.toFloat() / screen.widthPx
            val heightRatio = node.bounds.height.toFloat() / screen.heightPx
            if (widthRatio > currentConfig.maxWidthRatio || heightRatio > currentConfig.maxHeightRatio) {
                continue
            }

            // 防误触 Filter 3: 边缘区域约束，排除屏幕中央正文内容区
            val normX = node.bounds.centerX / screen.widthPx
            val normY = node.bounds.centerY / screen.heightPx
            if (!isInSafeSkipZone(normX, normY)) {
                continue
            }

            return SkipMatchResult(
                tier = MatchTier.L2_HEURISTIC_TEXT,
                ruleKey = "heuristic_skip",
                matchedLabel = candidateLabel,
                targetNodeKey = node.nodeKey,
                targetBounds = node.bounds,
                clickX = node.bounds.centerX,
                clickY = node.bounds.centerY,
                clickMode = ClickMode.AUTO_FALLBACK_GESTURE,
                delayMs = 0L
            )
        }
        return null
    }

    private fun matchCoordinateRules(
        appRules: List<CompiledRule>,
        packageName: String,
        activityName: String,
        screen: ScreenMetrics
    ): SkipMatchResult? {
        for (compiled in appRules) {
            val rule = compiled.raw
            if (rule.matchType != MatchType.COORDINATE) continue
            val coord = rule.coordinate ?: continue
            if (rule.activityIds.isEmpty()) continue
            if (!matchesActivity(packageName, activityName, rule.activityIds)) continue

            return SkipMatchResult(
                tier = MatchTier.L3_COORDINATE_FALLBACK,
                ruleKey = rule.key,
                matchedLabel = rule.name.ifBlank { "坐标(${coord.xRatio}, ${coord.yRatio})" },
                targetNodeKey = null,
                targetBounds = null,
                clickX = coord.xRatio * screen.widthPx,
                clickY = coord.yRatio * screen.heightPx,
                clickMode = ClickMode.GESTURE_ONLY,
                delayMs = rule.delayMs
            )
        }
        return null
    }

    private fun extractHeuristicLabel(node: NodeSnapshot, maxLength: Int): String? {
        val candidates = listOfNotNull(
            node.text?.trim()?.takeIf { it.isNotEmpty() },
            node.contentDescription?.trim()?.takeIf { it.isNotEmpty() }
        )
        for (raw in candidates) {
            // 防误触 Filter 1: 严格字数限制
            if (raw.length > maxLength) continue
            if (HEURISTIC_SKIP_REGEX.matches(raw)) {
                return raw
            }
        }
        return null
    }

    private fun isInSafeSkipZone(normX: Float, normY: Float): Boolean {
        val inTopBarZone = normY <= 0.26f
        val inBottomBarZone = normY >= 0.78f
        val inCornerShoulder = (normY <= 0.34f || normY >= 0.72f) && (normX >= 0.68f || normX <= 0.32f)
        return inTopBarZone || inBottomBarZone || inCornerShoulder
    }

    private fun isExcludedNonSplashActivity(activityName: String?): Boolean {
        if (activityName.isNullOrBlank()) return false
        return NON_SPLASH_ACTIVITY_KEYWORDS.any { keyword ->
            activityName.contains(keyword, ignoreCase = true)
        }
    }

    private fun matchesActivity(
        packageName: String,
        activityName: String?,
        activityIds: List<String>
    ): Boolean {
        if (activityName.isNullOrBlank()) return false
        return activityIds.any { ruleActivity ->
            when {
                ruleActivity == activityName -> true
                ruleActivity.startsWith(".") -> {
                    activityName == "$packageName$ruleActivity" || activityName.endsWith(ruleActivity)
                }
                else -> activityName.endsWith(".$ruleActivity") || activityName == ruleActivity
            }
        }
    }

    private fun safeCompileRegex(pattern: String): Regex? {
        return runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull()
    }

    companion object {
        /**
         * 常见开屏“跳过”按钮文案正则：
         * 覆盖 "跳过"、"跳过 3s"、"3s 跳过"、"跳过广告"、"关闭广告"、"Skip"、"Skip 5s"、"3 | 跳过" 等。
         */
        val HEURISTIC_SKIP_REGEX = Regex(
            pattern = """^(\d{1,2}\s*[sS秒]?\s*[|｜·•/]?\s*)?(跳过|跳过广告|关闭广告|skip(\s+ad)?|close\s+ad)(\s*[|｜·•/]?\s*\d{1,2}\s*[sS秒]?)?$""",
            option = RegexOption.IGNORE_CASE
        )

        val HEURISTIC_SEARCH_KEYWORDS = listOf("跳过", "Skip", "关闭广告")

        private val NON_SPLASH_ACTIVITY_KEYWORDS = listOf(
            "SettingsActivity",
            "LoginActivity",
            "SearchActivity",
            "ChatActivity",
            "VideoPlayerActivity"
        )
    }
}
