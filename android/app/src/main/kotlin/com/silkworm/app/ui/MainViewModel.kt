package com.silkworm.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.silkworm.app.SilkwormApp
import com.silkworm.app.data.SilkwormSettings
import com.silkworm.app.data.SkipRecord
import com.silkworm.app.data.SubscriptionFetcher
import com.silkworm.app.service.SilkwormAccessibilityService
import com.silkworm.app.util.InstalledAppItem
import com.silkworm.app.util.InstalledAppsLoader
import com.silkworm.app.util.SystemSettingsNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PermissionSnapshot(
    val accessibilityConnected: Boolean = false,
    val accessibilitySettingEnabled: Boolean = false,
    val ignoringBatteryOptimization: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app: SilkwormApp = application as SilkwormApp

    val settings: StateFlow<SilkwormSettings> = app.settingsRepository.state
    val skipLogs: StateFlow<List<SkipRecord>> = app.skipLogStore.records
    val serviceConnected: StateFlow<Boolean> = SilkwormAccessibilityService.isConnected

    private val _permissions = MutableStateFlow(PermissionSnapshot())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

    private val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _importingSubscription = MutableStateFlow(false)
    val importingSubscription: StateFlow<Boolean> = _importingSubscription.asStateFlow()

    init {
        refreshPermissions()
        loadInstalledApps()
    }

    fun refreshPermissions() {
        _permissions.value = PermissionSnapshot(
            accessibilityConnected = SilkwormAccessibilityService.isConnected.value,
            accessibilitySettingEnabled = SystemSettingsNavigator.isAccessibilityEnabledInSettings(app),
            ignoringBatteryOptimization = SystemSettingsNavigator.isIgnoringBatteryOptimizations(app)
        )
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _appsLoading.value = true
            _installedApps.value = InstalledAppsLoader.loadLaunchableApps(app)
            _appsLoading.value = false
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        app.settingsRepository.setMasterEnabled(enabled)
    }

    fun setHeuristicEnabled(enabled: Boolean) {
        app.settingsRepository.setHeuristicEnabled(enabled)
        app.syncEngineFromSettings()
    }

    fun setShowSkipToast(enabled: Boolean) {
        app.settingsRepository.setShowSkipToast(enabled)
    }

    fun setSplashWindowMs(windowMs: Long) {
        app.settingsRepository.setSplashWindowMs(windowMs)
        app.syncEngineFromSettings()
    }

    fun toggleWhitelist(packageName: String) {
        app.settingsRepository.toggleWhitelist(packageName)
    }

    fun clearSkipLogs() {
        app.skipLogStore.clear()
        _statusBanner.value = "已清空跳过记录"
    }

    fun resetSkipStats() {
        app.settingsRepository.resetSkipCount()
        _statusBanner.value = "已重置累计统计"
    }

    fun importSubscriptionFromJson(rawJson: String) {
        val result = app.settingsRepository.importSubscriptionJson(rawJson)
        result.onSuccess { parsed ->
            app.syncEngineFromSettings()
            _statusBanner.value = "已导入规则订阅「${parsed.name}」（覆盖 ${parsed.apps.size} 个应用）"
        }.onFailure { err ->
            _statusBanner.value = "规则解析失败：${err.message ?: "JSON 格式有误"}"
        }
    }

    fun importSubscriptionFromUrl(url: String) {
        viewModelScope.launch {
            _importingSubscription.value = true
            val fetchResult = SubscriptionFetcher.fetchRawJson(url)
            fetchResult.onSuccess { rawJson ->
                importSubscriptionFromJson(rawJson)
            }.onFailure { err ->
                _statusBanner.value = "拉取订阅失败：${err.message ?: "网络异常"}"
            }
            _importingSubscription.value = false
        }
    }

    fun removeSubscription(subscriptionId: String) {
        app.settingsRepository.removeSubscription(subscriptionId)
        app.syncEngineFromSettings()
        _statusBanner.value = "已移除订阅"
    }

    fun consumeStatusBanner() {
        _statusBanner.value = null
    }
}
