<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { onMounted, ref } from "vue";
import { showConfirmDialog, showToast, showSuccessToast } from "vant";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import * as api from "@/shared/api";
import type { DeviceArchiveItem } from "@/shared/api/deviceArchive";
import { useAppStore } from "@/stores";

const archives = ref<DeviceArchiveItem[]>([]);
const archiveNameDraft = ref("");
const archiveBusy = ref(false);
const archiveLoading = ref(false);
const store = useAppStore();

async function reloadArchives() {
  archiveLoading.value = true;
  try {
    archives.value = await api.listDeviceArchives();
  } finally {
    archiveLoading.value = false;
  }
}

async function saveArchive() {
  const slug = String(archiveNameDraft.value || "").trim();
  if (!slug) {
    showToast(t("webui.more.archive.enter_name"));
    return;
  }
  archiveBusy.value = true;
  try {
    const ok = await api.saveDeviceArchive(slug);
    if (!ok) {
      showToast(t("webui.more.archive.save_failed"));
      return;
    }
    archiveNameDraft.value = "";
    showSuccessToast(t("webui.more.archive.saved"));
    await reloadArchives();
  } finally {
    archiveBusy.value = false;
  }
}

async function applyArchive(a: DeviceArchiveItem) {
  try {
    await showConfirmDialog({
      title: t("webui.more.archive.apply_title"),
      message: t("webui.more.archive.apply_message", { name: a.name }),
    });
  } catch {
    return;
  }
  archiveBusy.value = true;
  try {
    const ok = await api.applyDeviceArchive(a.id);
    if (!ok) {
      showToast(t("webui.common.apply_failed"));
      return;
    }
    showSuccessToast(t("webui.more.archive.applied"));
    await store.refreshStatus(true);
  } finally {
    archiveBusy.value = false;
  }
}

async function deleteArchive(a: DeviceArchiveItem) {
  try {
    await showConfirmDialog({
      title: t("webui.more.archive.delete_title"),
      message: t("webui.more.archive.delete_message", { name: a.name }),
    });
  } catch {
    return;
  }
  archiveBusy.value = true;
  try {
    const ok = await api.deleteDeviceArchive(a.id);
    if (!ok) {
      showToast(t("webui.common.delete_failed"));
      return;
    }
    showSuccessToast(t("webui.common.deleted"));
    await reloadArchives();
  } finally {
    archiveBusy.value = false;
  }
}

function archiveSubtitle(a: DeviceArchiveItem): string {
  const parts: string[] = [];
  if (a.model) parts.push(a.model);
  if (a.marketName) parts.push(a.marketName);
  if (a.mca) parts.push(t("webui.more.archive.mca"));
  if (a.preferredSwitch) parts.push(t("webui.more.archive.preferred"));
  if (a.savedAt) parts.push(a.savedAt);
  return parts.join(" · ");
}

onMounted(() => {
  void reloadArchives();
});

defineExpose({
  reload: () => {
    void reloadArchives();
  },
});

const { t } = useI18n();
</script>

<template>
  <SectionHead
    :title="t('webui.more.archive.title')"
    :hint="
      archiveLoading
        ? t('webui.common.reading')
        : t('webui.more.archive.count', { count: archives.length })
    "
  />
  <ThemedCard>
    <van-field
      v-model="archiveNameDraft"
      :label="t('webui.more.archive.name')"
      :placeholder="t('webui.more.archive.name_hint')"
      input-align="right"
    />
    <van-cell
      :title="t('webui.more.archive.save_current')"
      :label="t('webui.more.archive.contents')"
      is-link
      :disabled="archiveBusy"
      @click="saveArchive"
    />
    <van-cell
      v-for="a in archives"
      :key="a.id"
      :title="a.name"
      :label="archiveSubtitle(a)"
      is-link
      :disabled="archiveBusy"
      @click="applyArchive(a)"
    >
      <template #right-icon>
        <button type="button" class="del" @click.stop="deleteArchive(a)">
          {{ t("webui.common.delete_short") }}
        </button>
      </template>
    </van-cell>
    <div v-if="!archives.length" class="archive-empty">
      {{ t("webui.more.archive.empty") }}
    </div>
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

.archive-empty {
  padding: 16px 16px 12px;
  font-size: 13px;
  color: var(--qsc-text-3);
  line-height: 1.5;
}
</style>
