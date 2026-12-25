package com.silkworm.rule

import kotlinx.serialization.Serializable

@Serializable
data class RuleSubscription(
    val id: String,
    val name: String,
    val version: Int = 1,
    val author: String = "",
    val globalDefaults: GlobalDefaults = GlobalDefaults(),
    val apps: List<AppRuleConfig> = emptyList()
)

@Serializable
data class GlobalDefaults(
    val splashWindowMs: Long = 5_000L,
    val actionCdMs: Long = 800L,
    val maxTriggersPerLaunch: Int = 2
)

@Serializable
data class AppRuleConfig(
    val packageName: String,
    val name: String = "",
    val enabled: Boolean = true,
    val rules: List<SkipRule> = emptyList()
)

@Serializable
enum class MatchType {
    NODE,
    COORDINATE
}

@Serializable
enum class ClickMode {
    NODE_ONLY,
    GESTURE_ONLY,
    AUTO_FALLBACK_GESTURE
}

@Serializable
data class ScreenRegion(
    val minX: Float = 0f,
    val maxX: Float = 1f,
    val minY: Float = 0f,
    val maxY: Float = 1f
) {
    fun containsNormalized(normX: Float, normY: Float): Boolean {
        return normX in minX..maxX && normY in minY..maxY
    }
}

@Serializable
data class CoordinatePoint(
    val xRatio: Float,
    val yRatio: Float
)

@Serializable
data class SkipRule(
    val key: String,
    val name: String = "",
    val enabled: Boolean = true,
    val activityIds: List<String> = emptyList(),
    val matchType: MatchType = MatchType.NODE,
    val viewId: String? = null,
    val textRegex: String? = null,
    val descRegex: String? = null,
    val maxTextLength: Int = 12,
    val region: ScreenRegion? = null,
    val coordinate: CoordinatePoint? = null,
    val clickMode: ClickMode = ClickMode.AUTO_FALLBACK_GESTURE,
    val delayMs: Long = 0L
)
