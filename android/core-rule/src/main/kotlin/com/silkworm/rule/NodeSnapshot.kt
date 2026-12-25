package com.silkworm.rule

data class NodeRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Float get() = left + width / 2f
    val centerY: Float get() = top + height / 2f

    fun isValid(): Boolean = width > 0 && height > 0 && right > 0 && bottom > 0
}

data class ScreenMetrics(
    val widthPx: Int,
    val heightPx: Int
) {
    fun isValid(): Boolean = widthPx > 0 && heightPx > 0
}

data class NodeSnapshot(
    val nodeKey: Int,
    val viewId: String?,
    val text: String?,
    val contentDescription: String?,
    val className: String?,
    val bounds: NodeRect,
    val isClickable: Boolean,
    val isEnabled: Boolean = true,
    val isVisibleToUser: Boolean = true
)

enum class MatchTier {
    L1_PRECISE_NODE,
    L2_HEURISTIC_TEXT,
    L3_COORDINATE_FALLBACK
}

data class SkipMatchResult(
    val tier: MatchTier,
    val ruleKey: String,
    val matchedLabel: String,
    val targetNodeKey: Int?,
    val targetBounds: NodeRect?,
    val clickX: Float,
    val clickY: Float,
    val clickMode: ClickMode,
    val delayMs: Long = 0L
)
