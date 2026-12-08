package com.qsc.battery.tile

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.qsc.battery.QscApp
import com.qsc.battery.R
import com.qsc.battery.core.ModulePaths
import com.qsc.battery.core.RootBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 快捷设置磁贴：切换 module_off 软开关（模块总开关）。
 * 不常驻后台；仅磁贴可见/点击时执行。
 */
class ChargeControlTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val root = RootBridge()
    private fun t(key: String) =
        (application as? QscApp)?.container?.localeRepository?.messages?.value?.t(key) ?: key

    override fun onStartListening() {
        scope.launch { refresh() }
    }

    override fun onClick() {
        scope.launch {
            if (!root.isRootAvailable() || !root.exists(ModulePaths.MODULE_PROP)) {
                qsTile?.apply {
                    state = Tile.STATE_UNAVAILABLE
                    subtitle = t("android.tile.module_root_required")
                    updateTile()
                }
                return@launch
            }
            val off = root.exists(ModulePaths.MODULE_OFF_FLAG)
            if (off) root.rm(ModulePaths.MODULE_OFF_FLAG) else root.touch(ModulePaths.MODULE_OFF_FLAG)
            refresh()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun refresh() {
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_tile)
        if (!root.isRootAvailable()) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = t("android.tile.no_root")
            tile.updateTile()
            return
        }
        if (!root.exists(ModulePaths.MODULE_PROP)) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = t("android.tile.module_missing")
            tile.updateTile()
            return
        }
        val off = root.exists(ModulePaths.MODULE_OFF_FLAG)
        tile.state = if (off) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.subtitle = t(if (off) "android.tile.disabled" else "android.tile.running")
        tile.updateTile()
    }
}
