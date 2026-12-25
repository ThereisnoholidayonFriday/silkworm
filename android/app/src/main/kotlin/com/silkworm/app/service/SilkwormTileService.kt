package com.silkworm.app.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.silkworm.app.SilkwormApp

class SilkwormTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val app = application as SilkwormApp
        val current = app.settingsRepository.state.value.masterEnabled
        app.settingsRepository.setMasterEnabled(!current)
        refreshTileState()
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        val app = application as SilkwormApp
        val serviceRunning = SilkwormAccessibilityService.isConnected.value
        val enabled = app.settingsRepository.state.value.masterEnabled

        tile.state = when {
            !serviceRunning -> Tile.STATE_UNAVAILABLE
            enabled -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.label = when {
            !serviceRunning -> "未授无障碍"
            enabled -> "跳过已开启"
            else -> "跳过已暂停"
        }
        tile.updateTile()
    }
}
