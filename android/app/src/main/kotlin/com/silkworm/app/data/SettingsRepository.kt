package com.silkworm.app.data

import android.content.Context
import com.silkworm.rule.EngineConfig
import com.silkworm.rule.RuleParser
import com.silkworm.rule.RuleSubscription
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class SilkwormSettings(
    val masterEnabled: Boolean = true,
    val heuristicEnabled: Boolean = true,
    val showSkipToast: Boolean = false,
    val splashWindowMs: Long = 5_000L,
    val actionCdMs: Long = 800L,
    val whitelistedPackages: Set<String> = emptySet(),
    val subscriptions: List<RuleSubscription> = emptyList(),
    val totalSkipCount: Int = 0
) {
    /** 粗略估算每次跳过节省约 3.5 秒开屏等待 */
    val estimatedSavedSeconds: Int
        get() = (totalSkipCount * 3.5f).toInt()
}

class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<SilkwormSettings> = _state.asStateFlow()

    fun setMasterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
        _state.value = _state.value.copy(masterEnabled = enabled)
    }

    fun setHeuristicEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HEURISTIC_ENABLED, enabled).apply()
        _state.value = _state.value.copy(heuristicEnabled = enabled)
    }

    fun setShowSkipToast(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_TOAST, enabled).apply()
        _state.value = _state.value.copy(showSkipToast = enabled)
    }

    fun setSplashWindowMs(windowMs: Long) {
        val clamped = windowMs.coerceIn(2_000L, 12_000L)
        prefs.edit().putLong(KEY_SPLASH_WINDOW_MS, clamped).apply()
        _state.value = _state.value.copy(splashWindowMs = clamped)
    }

    fun toggleWhitelist(packageName: String) {
        val updated = _state.value.whitelistedPackages.toMutableSet().apply {
            if (!add(packageName)) remove(packageName)
        }
        prefs.edit().putStringSet(KEY_WHITELIST, updated).apply()
        _state.value = _state.value.copy(whitelistedPackages = updated)
    }

    fun upsertSubscription(subscription: RuleSubscription) {
        val current = _state.value.subscriptions.filterNot { it.id == subscription.id } + subscription
        saveSubscriptions(current)
    }

    fun removeSubscription(subscriptionId: String) {
        val current = _state.value.subscriptions.filterNot { it.id == subscriptionId }
        saveSubscriptions(current)
    }

    fun importSubscriptionJson(rawJson: String): Result<RuleSubscription> {
        return RuleParser.parseSubscription(rawJson).onSuccess { parsed ->
            upsertSubscription(parsed)
        }
    }

    fun incrementSkipCount() {
        val next = _state.value.totalSkipCount + 1
        prefs.edit().putInt(KEY_TOTAL_SKIP_COUNT, next).apply()
        _state.value = _state.value.copy(totalSkipCount = next)
    }

    fun resetSkipCount() {
        prefs.edit().putInt(KEY_TOTAL_SKIP_COUNT, 0).apply()
        _state.value = _state.value.copy(totalSkipCount = 0)
    }

    fun buildEngineConfig(): EngineConfig {
        val current = _state.value
        return EngineConfig(
            heuristicEnabled = current.heuristicEnabled,
            splashWindowMs = current.splashWindowMs,
            actionCdMs = current.actionCdMs
        )
    }

    private fun saveSubscriptions(list: List<RuleSubscription>) {
        val encoded = json.encodeToString(list)
        prefs.edit().putString(KEY_SUBSCRIPTIONS_JSON, encoded).apply()
        _state.value = _state.value.copy(subscriptions = list)
    }

    private fun loadInitialState(): SilkwormSettings {
        val subsJson = prefs.getString(KEY_SUBSCRIPTIONS_JSON, null)
        val subs = if (subsJson.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<RuleSubscription>>(subsJson) }
                .getOrDefault(emptyList())
        }
        return SilkwormSettings(
            masterEnabled = prefs.getBoolean(KEY_MASTER_ENABLED, true),
            heuristicEnabled = prefs.getBoolean(KEY_HEURISTIC_ENABLED, true),
            showSkipToast = prefs.getBoolean(KEY_SHOW_TOAST, false),
            splashWindowMs = prefs.getLong(KEY_SPLASH_WINDOW_MS, 5_000L),
            actionCdMs = prefs.getLong(KEY_ACTION_CD_MS, 800L),
            whitelistedPackages = prefs.getStringSet(KEY_WHITELIST, emptySet()).orEmpty().toSet(),
            subscriptions = subs,
            totalSkipCount = prefs.getInt(KEY_TOTAL_SKIP_COUNT, 0)
        )
    }

    companion object {
        private const val PREFS_NAME = "silkworm_settings"
        private const val KEY_MASTER_ENABLED = "master_enabled"
        private const val KEY_HEURISTIC_ENABLED = "heuristic_enabled"
        private const val KEY_SHOW_TOAST = "show_toast"
        private const val KEY_SPLASH_WINDOW_MS = "splash_window_ms"
        private const val KEY_ACTION_CD_MS = "action_cd_ms"
        private const val KEY_WHITELIST = "whitelisted_packages"
        private const val KEY_SUBSCRIPTIONS_JSON = "subscriptions_json"
        private const val KEY_TOTAL_SKIP_COUNT = "total_skip_count"
    }
}
