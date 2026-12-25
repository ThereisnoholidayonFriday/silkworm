package com.silkworm.rule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleParserTest {

    @Test
    fun parsesValidSubscriptionJson() {
        val raw = """
            {
              "id": "demo-sub",
              "name": "示例订阅",
              "version": 2,
              "apps": [
                {
                  "packageName": "com.example.demo",
                  "rules": [
                    {
                      "key": "splash_1",
                      "matchType": "NODE",
                      "viewId": "com.example.demo:id/skip",
                      "textRegex": "^跳过.*$"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = RuleParser.parseSubscription(raw)
        assertTrue(result.isSuccess)
        val sub = result.getOrThrow()
        assertEquals("demo-sub", sub.id)
        assertEquals(1, sub.apps.size)
        assertEquals("splash_1", sub.apps.first().rules.first().key)
    }

    @Test
    fun rejectsCoordinateRuleWithoutActivityIds() {
        val invalid = """
            {
              "id": "bad-sub",
              "name": "非法坐标规则",
              "version": 1,
              "apps": [
                {
                  "packageName": "com.example.game",
                  "rules": [
                    {
                      "key": "unsafe_coord",
                      "matchType": "COORDINATE",
                      "coordinate": { "xRatio": 0.9, "yRatio": 0.1 }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = RuleParser.parseSubscription(invalid)
        assertTrue(result.isFailure)
    }
}
