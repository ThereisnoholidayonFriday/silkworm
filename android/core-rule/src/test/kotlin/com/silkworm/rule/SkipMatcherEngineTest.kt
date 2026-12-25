package com.silkworm.rule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SkipMatcherEngineTest {

    private val screen = ScreenMetrics(widthPx = 1080, heightPx = 2400)

    @Test
    fun heuristicMatchesTopRightSkipButtonInSplashWindow() {
        val engine = SkipMatcherEngine()
        val nodes = listOf(
            NodeSnapshot(
                nodeKey = 1,
                viewId = "com.demo:id/skip_tv",
                text = "跳过 3s",
                contentDescription = null,
                className = "android.widget.TextView",
                bounds = NodeRect(860, 110, 1030, 190),
                isClickable = true
            )
        )

        val hit = engine.findMatch(
            packageName = "com.demo.news",
            activityName = "com.demo.news.SplashActivity",
            nodes = nodes,
            screen = screen,
            isInSplashWindow = true
        )

        assertNotNull(hit)
        assertEquals(MatchTier.L2_HEURISTIC_TEXT, hit?.tier)
        assertEquals("跳过 3s", hit?.matchedLabel)
        assertEquals(1, hit?.targetNodeKey)
    }

    @Test
    fun heuristicRejectsWhenOutsideSplashWindow() {
        val engine = SkipMatcherEngine()
        val nodes = listOf(
            NodeSnapshot(
                nodeKey = 1,
                viewId = null,
                text = "跳过",
                contentDescription = null,
                className = "android.widget.TextView",
                bounds = NodeRect(860, 110, 1030, 190),
                isClickable = true
            )
        )

        val hit = engine.findMatch(
            packageName = "com.demo.news",
            activityName = "com.demo.news.MainActivity",
            nodes = nodes,
            screen = screen,
            isInSplashWindow = false
        )

        assertNull(hit)
    }

    @Test
    fun heuristicRejectsMidScreenContentAndOversizedAdContainers() {
        val engine = SkipMatcherEngine()
        val midScreenNode = NodeSnapshot(
            nodeKey = 1,
            viewId = null,
            text = "跳过",
            contentDescription = null,
            className = "android.widget.TextView",
            bounds = NodeRect(400, 1100, 620, 1180),
            isClickable = true
        )
        val giantBannerNode = NodeSnapshot(
            nodeKey = 2,
            viewId = null,
            text = "Skip",
            contentDescription = null,
            className = "android.widget.FrameLayout",
            bounds = NodeRect(0, 0, 1080, 1800),
            isClickable = true
        )
        val longTextNode = NodeSnapshot(
            nodeKey = 3,
            viewId = null,
            text = "点击这里跳过今日全部精选推荐内容",
            contentDescription = null,
            className = "android.widget.TextView",
            bounds = NodeRect(780, 100, 1050, 180),
            isClickable = true
        )

        val hit = engine.findMatch(
            packageName = "com.demo.feed",
            activityName = "com.demo.feed.SplashActivity",
            nodes = listOf(midScreenNode, giantBannerNode, longTextNode),
            screen = screen,
            isInSplashWindow = true
        )

        assertNull(hit)
    }

    @Test
    fun preciseRuleTakesPriorityAndRespectsRegionAndActivity() {
        val engine = SkipMatcherEngine()
        engine.loadSubscriptions(
            listOf(
                RuleSubscription(
                    id = "sub-1",
                    name = "Test",
                    version = 1,
                    apps = listOf(
                        AppRuleConfig(
                            packageName = "com.example.shop",
                            rules = listOf(
                                SkipRule(
                                    key = "shop_splash",
                                    activityIds = listOf(".SplashActivity"),
                                    matchType = MatchType.NODE,
                                    viewId = "com.example.shop:id/tv_close",
                                    region = ScreenRegion(0.5f, 1.0f, 0.0f, 0.25f),
                                    clickMode = ClickMode.GESTURE_ONLY
                                )
                            )
                        )
                    )
                )
            )
        )

        val targetNode = NodeSnapshot(
            nodeKey = 7,
            viewId = "com.example.shop:id/tv_close",
            text = "关闭",
            contentDescription = null,
            className = "android.widget.TextView",
            bounds = NodeRect(880, 120, 1020, 200),
            isClickable = false
        )

        val hit = engine.findMatch(
            packageName = "com.example.shop",
            activityName = "com.example.shop.SplashActivity",
            nodes = listOf(targetNode),
            screen = screen,
            isInSplashWindow = true
        )

        assertNotNull(hit)
        assertEquals(MatchTier.L1_PRECISE_NODE, hit?.tier)
        assertEquals("shop_splash", hit?.ruleKey)
        assertEquals(ClickMode.GESTURE_ONLY, hit?.clickMode)
    }

    @Test
    fun coordinateFallbackTriggersOnlyWhenActivityExplicitlyMatches() {
        val engine = SkipMatcherEngine()
        engine.loadSubscriptions(
            listOf(
                RuleSubscription(
                    id = "sub-coord",
                    name = "Coord",
                    version = 1,
                    apps = listOf(
                        AppRuleConfig(
                            packageName = "com.example.game",
                            rules = listOf(
                                SkipRule(
                                    key = "game_coord",
                                    activityIds = listOf("com.example.game.LaunchActivity"),
                                    matchType = MatchType.COORDINATE,
                                    coordinate = CoordinatePoint(0.9f, 0.1f),
                                    delayMs = 250L
                                )
                            )
                        )
                    )
                )
            )
        )

        val hit = engine.findMatch(
            packageName = "com.example.game",
            activityName = "com.example.game.LaunchActivity",
            nodes = emptyList(),
            screen = screen,
            isInSplashWindow = true
        )

        assertNotNull(hit)
        assertEquals(MatchTier.L3_COORDINATE_FALLBACK, hit?.tier)
        assertEquals(972f, hit?.clickX ?: 0f, 0.5f)
        assertEquals(240f, hit?.clickY ?: 0f, 0.5f)
        assertEquals(250L, hit?.delayMs)

        val wrongActivityHit = engine.findMatch(
            packageName = "com.example.game",
            activityName = "com.example.game.BattleActivity",
            nodes = emptyList(),
            screen = screen,
            isInSplashWindow = true
        )
        assertNull(wrongActivityHit)
    }

    @Test
    fun excludedPackageNeverMatches() {
        val engine = SkipMatcherEngine()
        val node = NodeSnapshot(
            nodeKey = 1,
            viewId = null,
            text = "跳过",
            contentDescription = null,
            className = "android.widget.TextView",
            bounds = NodeRect(860, 110, 1030, 190),
            isClickable = true
        )

        val hit = engine.findMatch(
            packageName = "com.bank.safe",
            activityName = "com.bank.safe.SplashActivity",
            nodes = listOf(node),
            screen = screen,
            isInSplashWindow = true,
            excludedPackages = setOf("com.bank.safe")
        )

        assertNull(hit)
    }
}
