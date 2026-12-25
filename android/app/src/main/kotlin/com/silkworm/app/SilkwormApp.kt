package com.silkworm.app

import android.app.Application
import com.silkworm.app.data.SettingsRepository
import com.silkworm.app.data.SkipLogStore
import com.silkworm.rule.SkipMatcherEngine

class SilkwormApp : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var skipLogStore: SkipLogStore
        private set

    lateinit var matcherEngine: SkipMatcherEngine
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        skipLogStore = SkipLogStore(this)
        matcherEngine = SkipMatcherEngine(settingsRepository.buildEngineConfig())
        matcherEngine.loadSubscriptions(settingsRepository.state.value.subscriptions)
    }

    fun syncEngineFromSettings() {
        val snapshot = settingsRepository.state.value
        matcherEngine.updateConfig(settingsRepository.buildEngineConfig())
        matcherEngine.loadSubscriptions(snapshot.subscriptions)
    }
}
