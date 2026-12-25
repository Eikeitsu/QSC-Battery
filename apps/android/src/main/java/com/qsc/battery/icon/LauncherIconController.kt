package com.qsc.battery.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * 桌面图标在默认与备用环形两个 activity-alias 间切换。
 *
 * 必须先启用目标入口再禁用另一个：部分桌面在短暂「零启动器入口」时会把图标藏掉。
 */
object LauncherIconController {
    // 不能沿用旧版的 MainActivityDefault：旧版动态电量图标可能已把它持久禁用，升级后会没有桌面入口
    private const val DEFAULT_ALIAS = "com.qsc.battery.LauncherDefault"
    private const val ALT_ALIAS = "com.qsc.battery.LauncherAlt"

    fun apply(context: Context, alternative: Boolean) {
        val app = context.applicationContext
        val pm = app.packageManager
        val active = if (alternative) ALT_ALIAS else DEFAULT_ALIAS
        val inactive = if (alternative) DEFAULT_ALIAS else ALT_ALIAS
        if (isEnabled(pm, app, active) && !isEnabled(pm, app, inactive)) return
        runCatching {
            setEnabled(pm, app, active, enabled = true)
            setEnabled(pm, app, inactive, enabled = false)
        }.onFailure {
            runCatching { setEnabled(pm, app, DEFAULT_ALIAS, enabled = true) }
        }
    }

    private fun setEnabled(pm: PackageManager, app: Context, name: String, enabled: Boolean) {
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        pm.setComponentEnabledSetting(ComponentName(app, name), state, PackageManager.DONT_KILL_APP)
    }

    private fun isEnabled(pm: PackageManager, app: Context, name: String): Boolean {
        val state = pm.getComponentEnabledSetting(ComponentName(app, name))
        return when (state) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            else -> name == DEFAULT_ALIAS
        }
    }
}
