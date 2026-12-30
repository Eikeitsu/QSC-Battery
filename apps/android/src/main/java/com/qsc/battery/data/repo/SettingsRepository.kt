package com.qsc.battery.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.qsc.battery.data.model.UpdateChannel
import com.qsc.battery.icon.LauncherIconController
import com.qsc.battery.ui.theme.BatteryFillStyle
import com.qsc.battery.ui.theme.BatteryOrientation
import com.qsc.battery.ui.theme.BottomBarStyle
import com.qsc.battery.ui.theme.ChargeAnimConfig
import com.qsc.battery.ui.theme.ChargeAnimShape
import com.qsc.battery.ui.theme.ColorMode
import com.qsc.battery.ui.theme.PaletteStyleName
import com.qsc.battery.ui.theme.PredictiveBackController
import com.qsc.battery.ui.theme.RingEffect
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.theme.UiScale
import com.qsc.battery.ui.theme.UiStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore("qsc_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val uiStyle = stringPreferencesKey("ui_style")
        val bottomBarStyle = stringPreferencesKey("bottom_bar_style")
        val themeMode = intPreferencesKey("theme_mode")
        val pureBlack = booleanPreferencesKey("pure_black")
        val keyColor = intPreferencesKey("key_color")
        val colorStyle = stringPreferencesKey("color_style")
        val colorSpec = stringPreferencesKey("color_spec")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val alternativeIcon = booleanPreferencesKey("alternative_icon")
        val uiScale = floatPreferencesKey("ui_scale")
        val homeProfileSwitcher = booleanPreferencesKey("home_profile_switcher")
        val activeConfigProfile = stringPreferencesKey("active_config_profile")
        val chargeAnimShape = stringPreferencesKey("charge_anim_shape")
        val batteryOrient = stringPreferencesKey("battery_orient")
        val batteryFill = stringPreferencesKey("battery_fill")
        val ringEffect = stringPreferencesKey("ring_effect")
        val enableBlur = booleanPreferencesKey("enable_blur")
        val enablePredictiveBack = booleanPreferencesKey("enable_predictive_back")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val updateChannel = stringPreferencesKey("update_channel")

        /** 仅 CI 通道：updates/ci-dist 走 jsDelivr（默认开） */
        val preferCdn = booleanPreferencesKey("prefer_cdn")

        /** 启动更新弹窗「稍后」：同一批远端 versionCode 不再弹 */
        val startupUpdateSnooze = stringPreferencesKey("startup_update_snooze")
    }

    val settings: Flow<ThemeSettings> = context.settingsStore.data.map { prefs ->
        ThemeSettings(
            uiStyle = UiStyle.fromWire(prefs[Keys.uiStyle]),
            bottomBarStyle = BottomBarStyle.fromWire(prefs[Keys.bottomBarStyle]),
            colorMode = ColorMode.fromValue(prefs[Keys.themeMode] ?: ColorMode.SYSTEM.value),
            pureBlack = prefs[Keys.pureBlack] ?: false,
            keyColor = prefs[Keys.keyColor] ?: 0xFF0B6E4F.toInt(),
            paletteStyle = PaletteStyleName.fromWire(prefs[Keys.colorStyle]),
            colorSpec = prefs[Keys.colorSpec] ?: "SPEC_2021",
            dynamicColor = prefs[Keys.dynamicColor] ?: false,
            alternativeIcon = prefs[Keys.alternativeIcon] ?: false,
            uiScale = UiScale.sanitize(prefs[Keys.uiScale]),
            homeProfileSwitcher = prefs[Keys.homeProfileSwitcher] ?: false,
            activeConfigProfile = prefs[Keys.activeConfigProfile].orEmpty(),
            chargeAnim = readChargeAnim(prefs),
            enableBlur = prefs[Keys.enableBlur] ?: true,
            enablePredictiveBack = prefs[Keys.enablePredictiveBack] ?: true,
        )
    }

    private fun readChargeAnim(prefs: Preferences): ChargeAnimConfig = ChargeAnimConfig(
        shape = ChargeAnimShape.fromWire(prefs[Keys.chargeAnimShape]),
        batteryOrientation = BatteryOrientation.fromWire(prefs[Keys.batteryOrient]),
        batteryFill = BatteryFillStyle.fromWire(prefs[Keys.batteryFill]),
        ringEffect = RingEffect.fromWire(prefs[Keys.ringEffect]),
    ).normalized()

    val onboardingDone: Flow<Boolean> = context.settingsStore.data.map {
        it[Keys.onboardingDone] ?: false
    }

    val updateChannel: Flow<UpdateChannel> = context.settingsStore.data.map {
        UpdateChannel.fromWire(it[Keys.updateChannel])
    }

    suspend fun updateChannel(): UpdateChannel = UpdateChannel.fromWire(context.settingsStore.data.first()[Keys.updateChannel])

    suspend fun setUpdateChannel(channel: UpdateChannel) {
        context.settingsStore.edit { it[Keys.updateChannel] = channel.wire }
    }

    val preferCdn: Flow<Boolean> = context.settingsStore.data.map {
        it[Keys.preferCdn] ?: false
    }

    suspend fun preferCdn(): Boolean = context.settingsStore.data.first()[Keys.preferCdn] ?: false

    suspend fun setPreferCdn(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.preferCdn] = enabled }
    }

    suspend fun startupUpdateSnooze(): String = context.settingsStore.data.first()[Keys.startupUpdateSnooze].orEmpty()

    suspend fun setStartupUpdateSnooze(fingerprint: String) {
        context.settingsStore.edit { it[Keys.startupUpdateSnooze] = fingerprint }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.settingsStore.edit { it[Keys.onboardingDone] = done }
    }

    suspend fun setUiStyle(style: UiStyle) {
        context.settingsStore.edit { it[Keys.uiStyle] = style.wire }
    }

    suspend fun setBottomBarStyle(style: BottomBarStyle) {
        context.settingsStore.edit { it[Keys.bottomBarStyle] = style.wire }
    }

    suspend fun setColorMode(mode: ColorMode) {
        context.settingsStore.edit { it[Keys.themeMode] = mode.value }
    }

    suspend fun setPureBlack(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.pureBlack] = enabled }
    }

    /** 选种子色时一步写入颜色并关闭壁纸取色，避免两次 edit 闪烁。 */
    suspend fun selectSeedColor(color: Int) {
        context.settingsStore.edit {
            it[Keys.keyColor] = color
            it[Keys.dynamicColor] = false
        }
    }

    suspend fun setKeyColor(color: Int) {
        context.settingsStore.edit { it[Keys.keyColor] = color }
    }

    suspend fun setPaletteStyle(style: PaletteStyleName) {
        context.settingsStore.edit { it[Keys.colorStyle] = style.wire }
    }

    suspend fun setColorSpec(spec: String) {
        context.settingsStore.edit { it[Keys.colorSpec] = spec }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.dynamicColor] = enabled }
    }

    suspend fun setAlternativeIcon(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.alternativeIcon] = enabled }
        withContext(Dispatchers.IO) { LauncherIconController.apply(context, enabled) }
    }

    /** 启动时把桌面入口与已保存的图标选择对齐（新装或升级后别名回到清单默认状态）。 */
    suspend fun syncLauncherIcon() {
        val alternative = context.settingsStore.data.first()[Keys.alternativeIcon] ?: false
        withContext(Dispatchers.IO) { LauncherIconController.apply(context, alternative) }
    }

    suspend fun setUiScale(scale: Float) {
        context.settingsStore.edit { it[Keys.uiScale] = UiScale.sanitize(scale) }
    }

    suspend fun setHomeProfileSwitcher(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.homeProfileSwitcher] = enabled }
    }

    suspend fun setActiveConfigProfile(name: String) {
        context.settingsStore.edit { it[Keys.activeConfigProfile] = name }
    }

    suspend fun setEnableBlur(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.enableBlur] = enabled }
    }

    suspend fun setEnablePredictiveBack(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.enablePredictiveBack] = enabled }
        PredictiveBackController.persist(context, enabled)
        PredictiveBackController.applyFlag(context, enabled)
    }

    suspend fun syncPredictiveBackMirror() {
        val enabled = context.settingsStore.data.first()[Keys.enablePredictiveBack] ?: true
        PredictiveBackController.persist(context, enabled)
        PredictiveBackController.applyFlag(context, enabled)
    }

    suspend fun setChargeAnim(config: ChargeAnimConfig) {
        val c = config.normalized()
        context.settingsStore.edit {
            it[Keys.chargeAnimShape] = c.shape.wire
            it[Keys.batteryOrient] = c.batteryOrientation.wire
            it[Keys.batteryFill] = c.batteryFill.wire
            it[Keys.ringEffect] = c.ringEffect.wire
        }
    }
}
