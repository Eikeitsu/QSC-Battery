<script setup lang="ts">
import { computed, ref } from "vue";
import { showToast } from "vant";
import ChipGroup from "@/shared/ui/ChipGroup.vue";
import SectionHead from "@/shared/ui/SectionHead.vue";
import SwitchCell from "@/shared/ui/SwitchCell.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import {
  MD3_SEED_PRESETS,
  PACK_PRESETS,
  THEME_DEFAULTS,
  THEME_MODE_PRESETS,
  ThemeMode,
  ThemePack,
} from "@/shared";
import {
  getStoredUiLocale,
  refreshRemoteI18n,
  setUiLocale,
  useI18n,
  type UiLocalePreference,
} from "@/shared/i18n";
import { useAppearanceForm } from "../composables/useAppearanceForm";
import Md3SeedPanel from "./Md3SeedPanel.vue";

const { t } = useI18n();
const localePreference = ref<UiLocalePreference>(getStoredUiLocale());
const refreshingLanguage = ref(false);
const languageOptions = computed(() => [
  { id: "system", l: t("webui.appearance.language.system") },
  { id: "zh-CN", l: t("webui.appearance.language.zh") },
  { id: "en-US", l: t("webui.appearance.language.en") },
]);
const themePackOptions = computed(() =>
  PACK_PRESETS.map((option) => ({ ...option, l: t(option.l) })),
);
const themeModeOptions = computed(() =>
  THEME_MODE_PRESETS.map((option) => ({ ...option, l: t(option.l) })),
);

async function onLocaleChange(value: string | number) {
  const preference = String(value) as UiLocalePreference;
  localePreference.value = preference;
  await setUiLocale(preference);
}

async function refreshLanguagePack() {
  refreshingLanguage.value = true;
  try {
    await refreshRemoteI18n();
    showToast(t("webui.appearance.language.refresh_success"));
  } catch {
    showToast(t("webui.appearance.language.refresh_failed"));
  } finally {
    refreshingLanguage.value = false;
  }
}

const {
  theme,
  packLabel,
  fontDraft,
  md3ChipValue,
  md3CustomSeed,
  seedInput,
  seedHexDraft,
  onMd3Chip,
  openSeedPicker,
  onSeedInput,
  onSeedHexCommit,
  onFontDrag,
  onFontCommit,
} = useAppearanceForm();
</script>

<template>
  <SectionHead
    :title="t('webui.appearance.section_title')"
    :hint="t('webui.appearance.section_hint')"
  />
  <ThemedCard>
    <van-cell :title="t('webui.appearance.language.label')" />
    <div class="pad">
      <ChipGroup
        :options="languageOptions"
        :model-value="localePreference"
        @update:model-value="onLocaleChange"
      />
      <van-button
        class="language-refresh"
        block
        plain
        size="small"
        type="primary"
        :loading="refreshingLanguage"
        @click="refreshLanguagePack"
      >
        {{ t("webui.appearance.language.refresh") }}
      </van-button>
    </div>
    <van-cell :title="t('webui.appearance.theme_pack_label')" :label="packLabel" />
    <div class="pad">
      <ChipGroup
        :options="themePackOptions"
        :model-value="theme.themePack"
        @update:model-value="(id) => theme.setThemePack(id)"
      />
    </div>
    <van-cell
      :title="t('webui.appearance.theme_mode_label')"
      :label="
        theme.themeMode === ThemeMode.System
          ? t('webui.appearance.theme_mode_follow', {
              mode: t(
                theme.resolved === ThemeMode.Dark
                  ? 'webui.appearance.theme_mode.dark'
                  : 'webui.appearance.theme_mode.light',
              ),
            })
          : ''
      "
    />
    <div class="pad">
      <ChipGroup
        :options="themeModeOptions"
        :model-value="theme.themeMode"
        @update:model-value="(id) => theme.setThemeMode(id)"
      />
    </div>

    <SwitchCell
      :title="t('webui.appearance.custom')"
      :label="t('webui.appearance.custom_hint')"
      :model-value="theme.uiCustom"
      @update:model-value="(v) => theme.setUiCustom(v)"
    />

    <template v-if="theme.uiCustom && theme.themePack === ThemePack.Default">
      <van-cell
        :title="t('webui.appearance.color_theme')"
        :label="t('webui.appearance.color_theme_hint')"
      />
      <div class="pad">
        <ChipGroup
          :options="theme.accentOptions"
          :model-value="theme.accentId"
          @update:model-value="(id) => theme.setAccent(id)"
        />
      </div>
    </template>

    <template v-if="theme.uiCustom && theme.themePack === ThemePack.Md3">
      <van-cell :title="t('webui.appearance.md3_seed_label')" :label="theme.md3Seed" />
      <div class="pad">
        <ChipGroup
          :options="MD3_SEED_PRESETS"
          :model-value="md3ChipValue"
          @update:model-value="onMd3Chip"
        />
      </div>
      <Md3SeedPanel
        v-if="md3CustomSeed"
        :seed="theme.md3Seed"
        :seed-hex="seedHexDraft"
        @update:seed-hex="seedHexDraft = $event"
        @pick="openSeedPicker"
        @commit="onSeedHexCommit"
      />
      <input
        v-if="md3CustomSeed"
        ref="seedInput"
        class="seed-input-hidden"
        type="color"
        :value="theme.md3Seed"
        @input="onSeedInput"
        @change="onSeedInput"
      />
    </template>

    <template v-if="theme.uiCustom && theme.themePack === ThemePack.Miuix">
      <SwitchCell
        :title="t('webui.appearance.monet')"
        :label="t('webui.appearance.monet_hint')"
        :model-value="theme.monetOn"
        @update:model-value="(v) => theme.setMonet(v)"
      />
      <SwitchCell
        :title="t('webui.appearance.floating_dock')"
        :label="t('webui.appearance.floating_dock_hint')"
        :model-value="theme.floatDock"
        @update:model-value="(v) => theme.setFloatDock(v)"
      />
      <SwitchCell
        v-if="theme.floatDock"
        :title="t('webui.appearance.glass')"
        :label="t('webui.appearance.glass_hint')"
        :model-value="theme.dockGlass"
        @update:model-value="(v) => theme.setDockGlass(v)"
      />
      <SwitchCell
        :title="t('webui.appearance.bar_blur')"
        :label="t('webui.appearance.bar_blur_hint')"
        :model-value="theme.barBlur"
        @update:model-value="(v) => theme.setBarBlur(v)"
      />
    </template>

    <SwitchCell
      :title="t('webui.appearance.compact')"
      :label="t('webui.appearance.compact_hint')"
      :model-value="theme.compactOn"
      @update:model-value="(v) => theme.setCompact(v)"
    />
    <van-cell
      :title="t('webui.appearance.font_size')"
      :value="`${Math.round(fontDraft * 100)}%`"
    />
    <div class="pad slider">
      <van-slider
        :model-value="fontDraft"
        :min="THEME_DEFAULTS.fontMin"
        :max="THEME_DEFAULTS.fontMax"
        :step="THEME_DEFAULTS.fontStep"
        @update:model-value="onFontDrag"
        @change="onFontCommit"
      />
    </div>
  </ThemedCard>
</template>

<style scoped lang="scss">
.pad {
  padding: 0 16px 10px;
}

.slider {
  padding-bottom: 18px;
}

.language-refresh {
  margin-top: 8px;
}

.seed-input-hidden {
  position: fixed;
  left: -9999px;
  top: 0;
  width: 40px;
  height: 40px;
  opacity: 0;
}
</style>
