package com.silkworm.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import com.silkworm.rule.ClickMode
import com.silkworm.rule.NodeRect
import com.silkworm.rule.SkipMatchResult
import kotlin.random.Random

enum class ExecutionOutcome(val displayLabel: String) {
    NODE_CLICK("节点点击"),
    GESTURE_TAP("手势模拟"),
    FAILED("执行失败")
}

object ClickExecutor {

    fun execute(
        service: AccessibilityService,
        match: SkipMatchResult,
        targetNode: AccessibilityNodeInfo?,
        screenWidth: Int,
        screenHeight: Int
    ): ExecutionOutcome {
        return when (match.clickMode) {
            ClickMode.NODE_ONLY -> {
                if (performNodeClick(targetNode)) ExecutionOutcome.NODE_CLICK else ExecutionOutcome.FAILED
            }

            ClickMode.GESTURE_ONLY -> {
                if (performGestureTap(service, match.clickX, match.clickY, match.targetBounds, screenWidth, screenHeight)) {
                    ExecutionOutcome.GESTURE_TAP
                } else {
                    ExecutionOutcome.FAILED
                }
            }

            ClickMode.AUTO_FALLBACK_GESTURE -> {
                if (performNodeClick(targetNode)) {
                    ExecutionOutcome.NODE_CLICK
                } else if (performGestureTap(service, match.clickX, match.clickY, match.targetBounds, screenWidth, screenHeight)) {
                    ExecutionOutcome.GESTURE_TAP
                } else {
                    ExecutionOutcome.FAILED
                }
            }
        }
    }

    private fun performNodeClick(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        var current: AccessibilityNodeInfo? = node
        val visitedParents = mutableListOf<AccessibilityNodeInfo>()
        try {
            repeat(4) { depth ->
                val candidate = current ?: return false
                if (candidate.isClickable && candidate.isEnabled) {
                    if (candidate.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        return true
                    }
                }
                if (depth < 3) {
                    val parent = runCatching { candidate.parent }.getOrNull()
                    if (parent != null) {
                        visitedParents += parent
                    }
                    current = parent
                }
            }
            return false
        } finally {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                visitedParents.forEach { parent ->
                    runCatching {
                        @Suppress("DEPRECATION")
                        parent.recycle()
                    }
                }
            }
        }
    }

    private fun performGestureTap(
        service: AccessibilityService,
        rawX: Float,
        rawY: Float,
        bounds: NodeRect?,
        screenWidth: Int,
        screenHeight: Int
    ): Boolean {
        if (screenWidth <= 0 || screenHeight <= 0) return false

        val jitterX = Random.nextFloat() * 4f - 2f
        val jitterY = Random.nextFloat() * 4f - 2f

        val x = if (bounds != null && bounds.isValid()) {
            (rawX + jitterX).coerceIn(bounds.left + 1f, (bounds.right - 1f).coerceAtLeast(bounds.left + 1f))
        } else {
            (rawX + jitterX).coerceIn(1f, screenWidth - 2f)
        }

        val y = if (bounds != null && bounds.isValid()) {
            (rawY + jitterY).coerceIn(bounds.top + 1f, (bounds.bottom - 1f).coerceAtLeast(bounds.top + 1f))
        } else {
            (rawY + jitterY).coerceIn(1f, screenHeight - 2f)
        }

        val path = Path().apply { moveTo(x, y) }
        val durationMs = Random.nextLong(42L, 68L)
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        return runCatching {
            service.dispatchGesture(gesture, null, null)
        }.getOrDefault(false)
    }
}
