package com.silkworm.rule

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object RuleParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun parseSubscription(rawJson: String): Result<RuleSubscription> {
        return runCatching {
            val subscription = json.decodeFromString<RuleSubscription>(rawJson)
            validateSubscription(subscription)
            subscription
        }
    }

    fun serializeSubscription(subscription: RuleSubscription): String {
        return json.encodeToString(subscription)
    }

    private fun validateSubscription(subscription: RuleSubscription) {
        require(subscription.id.isNotBlank()) { "订阅 id 不能为空" }
        require(subscription.name.isNotBlank()) { "订阅名称不能为空" }
        require(subscription.version >= 1) { "订阅版本号必须 >= 1" }

        subscription.apps.forEach { app ->
            require(app.packageName.isNotBlank()) { "规则项 packageName 不能为空" }
            app.rules.forEach { rule ->
                require(rule.key.isNotBlank()) { "${app.packageName} 下存在空 key 规则" }
                rule.textRegex?.let { Regex(it) }
                rule.descRegex?.let { Regex(it) }
                rule.coordinate?.let { coord ->
                    require(coord.xRatio in 0f..1f && coord.yRatio in 0f..1f) {
                        "规则 ${rule.key} 的相对坐标必须在 0.0..1.0 范围内"
                    }
                }
                if (rule.matchType == MatchType.COORDINATE) {
                    require(rule.coordinate != null) { "坐标规则 ${rule.key} 必须配置 coordinate" }
                    require(rule.activityIds.isNotEmpty()) {
                        "坐标规则 ${rule.key} 必须显式指定 activityIds 以防误触"
                    }
                }
            }
        }
    }
}
