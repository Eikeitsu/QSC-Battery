package com.qsc.battery.data.model

enum class UpdateChannel(val wire: String, val labelKey: String) {
    Stable("stable", "android.updates.channel.stable"),
    Prerelease("prerelease", "android.updates.channel.prerelease"),
    Ci("ci", "android.updates.channel.ci"),
    ;

    companion object {
        fun fromWire(raw: String?): UpdateChannel = entries.firstOrNull { it.wire == raw } ?: Stable
    }
}
