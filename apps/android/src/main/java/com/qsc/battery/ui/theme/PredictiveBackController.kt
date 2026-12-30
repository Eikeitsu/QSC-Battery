package com.qsc.battery.ui.theme

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build

/**
 * 预测性返回需在 Application 创建时生效，因此额外镜像到 SharedPreferences，
 * 供进程启动时读取；界面开关仍以 DataStore 为准。
 */
object PredictiveBackController {
    private const val PREFS = "qsc_predictive_back"
    private const val KEY_ENABLED = "enabled"

    fun persist(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun isEnabled(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getBoolean(KEY_ENABLED, true)

    fun apply(app: Application) {
        applyFlag(app, isEnabled(app))
    }

    fun applyFlag(context: Context, enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val appInfo = context.applicationContext.applicationInfo
        runCatching {
            exemptHiddenCallbackSetter()
            val method = ApplicationInfo::class.java.getDeclaredMethod(
                "setEnableOnBackInvokedCallback",
                Boolean::class.javaPrimitiveType,
            )
            method.isAccessible = true
            method.invoke(appInfo, enabled)
        }
    }

    /** 该开关接口未进入公开 SDK，需先放开对应隐藏接口再反射调用。 */
    private fun exemptHiddenCallbackSetter() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val runtimeClass = Class.forName("dalvik.system.VMRuntime")
        val runtime = runtimeClass.getDeclaredMethod("getRuntime").invoke(null)
        runtimeClass.getDeclaredMethod("setHiddenApiExemptions", Array<String>::class.java)
            .invoke(runtime, arrayOf("Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback"))
    }
}
