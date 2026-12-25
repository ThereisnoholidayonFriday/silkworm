package com.silkworm.app.service

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import com.silkworm.rule.NodeRect
import com.silkworm.rule.NodeSnapshot
import java.util.ArrayDeque

/**
 * 将 Android AccessibilityNodeInfo 转换为与框架解耦的 NodeSnapshot 列表，
 * 并维护本轮扫描期间的节点句柄映射，确保点击后统一安全回收。
 */
class CollectedNodes(
    val snapshots: List<NodeSnapshot>,
    val nodeMap: Map<Int, AccessibilityNodeInfo>,
    private val ownedNodes: List<AccessibilityNodeInfo>
) {
    fun release() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ownedNodes.forEach { node ->
                runCatching {
                    @Suppress("DEPRECATION")
                    node.recycle()
                }
            }
        }
    }
}

object NodeAdapter {

    private const val MAX_BFS_NODES = 160
    private const val MAX_BFS_DEPTH = 14

    fun collectFastCandidates(
        root: AccessibilityNodeInfo,
        preciseViewIds: List<String>,
        searchKeywords: List<String>
    ): CollectedNodes {
        val snapshots = mutableListOf<NodeSnapshot>()
        val nodeMap = LinkedHashMap<Int, AccessibilityNodeInfo>()
        val owned = mutableListOf<AccessibilityNodeInfo>()
        var nextKey = 1

        fun registerNode(node: AccessibilityNodeInfo) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val key = nextKey++
            owned += node
            nodeMap[key] = node
            snapshots += NodeSnapshot(
                nodeKey = key,
                viewId = node.viewIdResourceName,
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
                className = node.className?.toString(),
                bounds = NodeRect(rect.left, rect.top, rect.right, rect.bottom),
                isClickable = node.isClickable,
                isEnabled = node.isEnabled,
                isVisibleToUser = node.isVisibleToUser
            )
        }

        // 1. 系统级 viewId 精准检索（最快）
        for (viewId in preciseViewIds) {
            val found = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull()
            found?.forEach { registerNode(it) }
        }

        // 2. 系统级关键词检索（覆盖绝大多数“跳过 / Skip”按钮）
        for (keyword in searchKeywords) {
            val found = runCatching { root.findAccessibilityNodeInfosByText(keyword) }.getOrNull()
            found?.forEach { registerNode(it) }
        }

        return CollectedNodes(snapshots, nodeMap, owned)
    }

    /**
     * 兜底有界广度优先扫描：仅当快速检索无命中且处于开屏窗时使用，
     * 覆盖 contentDescription 隐藏文案或无 viewId 的精准正则规则。
     */
    fun collectBoundedTree(root: AccessibilityNodeInfo): CollectedNodes {
        val snapshots = mutableListOf<NodeSnapshot>()
        val nodeMap = LinkedHashMap<Int, AccessibilityNodeInfo>()
        val owned = mutableListOf<AccessibilityNodeInfo>()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        var nextKey = 1

        queue.add(root to 0)

        while (queue.isNotEmpty() && snapshots.size < MAX_BFS_NODES) {
            val (node, depth) = queue.removeFirst()
            val text = node.text?.toString()
            val desc = node.contentDescription?.toString()
            val viewId = node.viewIdResourceName

            if (!text.isNullOrBlank() || !desc.isNullOrBlank() || !viewId.isNullOrBlank()) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val key = nextKey++
                nodeMap[key] = node
                snapshots += NodeSnapshot(
                    nodeKey = key,
                    viewId = viewId,
                    text = text,
                    contentDescription = desc,
                    className = node.className?.toString(),
                    bounds = NodeRect(rect.left, rect.top, rect.right, rect.bottom),
                    isClickable = node.isClickable,
                    isEnabled = node.isEnabled,
                    isVisibleToUser = node.isVisibleToUser
                )
            }

            if (depth < MAX_BFS_DEPTH) {
                val childCount = node.childCount
                for (i in 0 until childCount) {
                    val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                    owned += child
                    queue.add(child to (depth + 1))
                }
            }
        }

        return CollectedNodes(snapshots, nodeMap, owned)
    }
}
