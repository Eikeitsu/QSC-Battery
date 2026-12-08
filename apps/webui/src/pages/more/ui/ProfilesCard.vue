<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { onMounted, ref } from "vue";
import { showConfirmDialog, showToast, showSuccessToast } from "vant";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import * as api from "@/shared/api";
import { useAppStore } from "@/stores";
import { useAboutActions } from "../composables/useAboutActions";

const store = useAppStore();
const { resetConfig } = useAboutActions();
const profiles = ref<api.NamedProfile[]>([]);
const saving = ref(false);
const nameDraft = ref("");

async function reloadProfiles() {
  profiles.value = await api.loadProfiles();
}

async function saveAsProfile() {
  const name = String(nameDraft.value || "").trim();
  if (!name) {
    showToast(t("webui.more.profiles.enter_name"));
    return;
  }
  saving.value = true;
  try {
    const list = [...profiles.value];
    const id = `${Date.now()}`;
    const bundle = await store.snapshotBundleAsync();
    list.push({
      ...bundle,
      id,
      name,
    });
    if (!(await api.saveProfiles(list))) {
      showToast(t("webui.more.profiles.save_failed"));
      return;
    }
    nameDraft.value = "";
    showSuccessToast(t("webui.more.profiles.saved", { name }));
    await reloadProfiles();
  } finally {
    saving.value = false;
  }
}

async function applyProfile(p: api.NamedProfile) {
  try {
    await showConfirmDialog({
      title: t("webui.more.profiles.apply_title"),
      message: t("webui.more.profiles.apply_message", { name: p.name }),
    });
  } catch {
    return;
  }
  await store.applyBundle(p);
}

async function removeProfile(p: api.NamedProfile) {
  try {
    await showConfirmDialog({
      title: t("webui.more.profiles.delete_title"),
      message: t("webui.more.profiles.delete_message", { name: p.name }),
    });
  } catch {
    return;
  }
  const list = profiles.value.filter((x) => x.id !== p.id);
  if (!(await api.saveProfiles(list))) {
    showToast(t("webui.common.delete_failed"));
    return;
  }
  showSuccessToast(t("webui.common.deleted"));
  await reloadProfiles();
}

async function onExport() {
  await store.exportConfig();
}

async function onImport() {
  try {
    await showConfirmDialog({
      title: t("webui.more.profiles.import_title"),
      message: t("webui.more.profiles.import_message"),
    });
  } catch {
    return;
  }
  await store.importConfig();
}

onMounted(() => {
  void reloadProfiles();
});

defineExpose({
  reload: () => {
    void reloadProfiles();
  },
});

const { t } = useI18n();
</script>

<template>
  <SectionHead
    :title="t('webui.more.profiles.title')"
    :hint="t('webui.more.profiles.hint')"
  />
  <ThemedCard>
    <van-field
      v-model="nameDraft"
      :label="t('webui.more.profiles.new')"
      :placeholder="t('webui.more.profiles.name_hint')"
      input-align="right"
    />
    <van-cell
      :title="t('webui.more.profiles.save_current')"
      is-link
      :disabled="saving"
      @click="saveAsProfile"
    />
    <van-cell
      v-for="p in profiles"
      :key="p.id"
      :title="p.name"
      :label="t('webui.more.profiles.tap_apply')"
      is-link
      @click="applyProfile(p)"
    >
      <template #right-icon>
        <button type="button" class="del" @click.stop="removeProfile(p)">
          {{ t("webui.common.delete_short") }}
        </button>
      </template>
    </van-cell>
    <van-cell
      :title="t('webui.more.profiles.export')"
      :label="t('webui.more.profiles.export_label')"
      is-link
      @click="onExport"
    />
    <van-cell
      :title="t('webui.more.profiles.import')"
      label="← Download/qsc_battery_config.json"
      is-link
      @click="onImport"
    />
    <van-cell
      :title="t('webui.more.profiles.reset')"
      :label="t('webui.more.profiles.reset_hint')"
      is-link
      @click="resetConfig"
    />
  </ThemedCard>
</template>

<style scoped lang="scss">
.del {
  border: none;
  background: transparent;
  color: var(--van-danger-color, #ee0a24);
  font-size: 13px;
  padding: 8px 4px;
}
</style>
