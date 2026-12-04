package com.qsc.battery.xposed

/**
 * 从 [QscXposedModule] 迁出的无实例状态反射辅助（ActivityRecord / PowerManager / 字段查找）。
 */

internal fun isActivityCurrentlyResumed(ar: Any): Boolean {
    runCatching {
        val m = ar.javaClass.methods.firstOrNull { it.name == "getState" && it.parameterCount == 0 }
        val state = m?.invoke(ar) ?: return@runCatching
        return isResumedState(state)
    }
    for (name in arrayOf("mState", "state", "mActivityState")) {
        runCatching {
            val f = findField(ar.javaClass, name) ?: return@runCatching
            f.isAccessible = true
            val state = f.get(ar) ?: return@runCatching
            return isResumedState(state)
        }
    }
    // 读不到状态就别当 RESUMED，避免 setState(任意态) 刷屏写边沿
    return false
}

internal fun isResumedState(state: Any): Boolean {
    val name = runCatching { (state as? Enum<*>)?.name ?: state.toString() }.getOrNull() ?: return false
    return name.contains("RESUMED", ignoreCase = true)
}

internal fun activityPackage(ar: Any?): String? {
    if (ar == null) return null
    runCatching {
        val f = findField(ar.javaClass, "packageName") ?: return@runCatching
        f.isAccessible = true
        val v = f.get(ar) as? String
        if (!v.isNullOrBlank()) return v
    }
    runCatching {
        val f = findField(ar.javaClass, "mActivityComponent") ?: return@runCatching
        f.isAccessible = true
        val comp = f.get(ar) ?: return@runCatching
        val pkg = runCatching {
            comp.javaClass.getMethod("getPackageName").invoke(comp) as? String
        }.getOrNull()
        if (!pkg.isNullOrBlank()) return pkg
    }
    runCatching {
        val f = findField(ar.javaClass, "intent") ?: return@runCatching
        f.isAccessible = true
        val intent = f.get(ar) ?: return@runCatching
        val comp = intent.javaClass.getMethod("getComponent").invoke(intent) ?: return@runCatching
        val pkg = comp.javaClass.getMethod("getPackageName").invoke(comp) as? String
        if (!pkg.isNullOrBlank()) return pkg
    }
    runCatching {
        val f = findField(ar.javaClass, "info") ?: return@runCatching
        f.isAccessible = true
        val info = f.get(ar) ?: return@runCatching
        val pkgField = findField(info.javaClass, "packageName") ?: return@runCatching
        pkgField.isAccessible = true
        val v = pkgField.get(info) as? String
        if (!v.isNullOrBlank()) return v
    }
    return null
}

internal fun isInteractive(): Boolean {
    return runCatching {
        val pmClass = Class.forName("android.os.PowerManager")
        // system_server: ActivityManagerService 等同进程可读 PowerManagerService 内部；
        // 更稳：通过 Context 拿 PowerManager（XposedModule 可能无 app context）
        val ctx = runCatching {
            val at = Class.forName("android.app.ActivityThread")
            val cur = at.getMethod("currentActivityThread").invoke(null)
            at.getMethod("getSystemContext").invoke(cur)
        }.getOrNull() ?: return@runCatching true
        val pm = ctx.javaClass.getMethod("getSystemService", String::class.java)
            .invoke(ctx, "power") ?: return@runCatching true
        val m = pm.javaClass.methods.firstOrNull {
            it.name == "isInteractive" && it.parameterCount == 0
        } ?: pm.javaClass.methods.firstOrNull {
            it.name == "isScreenOn" && it.parameterCount == 0
        }
        (m?.invoke(pm) as? Boolean) ?: true
    }.getOrDefault(true)
}

internal fun findField(cls: Class<*>, name: String): java.lang.reflect.Field? {
    var c: Class<*>? = cls
    while (c != null) {
        runCatching { return c.getDeclaredField(name) }
        c = c.superclass
    }
    return null
}
