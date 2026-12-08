<script setup lang="ts">
import { useI18n } from "@/shared/i18n";
import { computed, onMounted, ref } from "vue";
import { showConfirmDialog, showToast, showSuccessToast } from "vant";
import SectionHead from "@/shared/ui/SectionHead.vue";
import ThemedCard from "@/shared/ui/ThemedCard.vue";
import * as api from "@/shared/api";
import { useAppStore } from "@/stores";
import { looksLikePolicySwitch } from "@/shared/lib/policySwitch";
import {
  filterPresetsByModel,
  loadLocalDevicePresets,
  loadRepoPresetCache,
  resolveRepoPresetsForDisplay,
  saveLocalDevicePresets,
  updateRepoPresetsFromRemote,
  type DevicePreset,
  type RepoPresetCacheMeta,
} from "@/shared/data/devicePresets";
import {
  readDeviceReportConsent,
  setDeviceReportConsent,
  submitDeviceReport,
} from "@/shared/api/deviceReport";
import { loadDeviceProfileExport } from "@/shared/api/deviceProfile";
import { LINKS } from "@/shared/config/links";

const { t } = useI18n();

interface CommunitySharePayload {
  v: 1;
  model?: string;
  device_profile?: api.DeviceProfileExport | null;
}

const store = useAppStore();

const shareText = ref("");
const sharePlaceholder = t("webui.more.community.share_placeholder", {
  example:
    '{"v":1,"model":"Xiaomi","device_profile":{"preferred_switch":"...","preferred_start":"1","preferred_stop":"0","reassert":"1"}}',
});
const parsedShare = ref<CommunitySharePayload | null>(null);
const parseError = ref<string | null>(null);
const shareLoading = ref(false);
const repoUpdating = ref(false);

const localPresets = ref<DevicePreset[]>([]);
const repoPresets = ref<DevicePreset[]>([]);
const repoMeta = ref<RepoPresetCacheMeta>({});
const presetNameDraft = ref("");
const reportConsent = ref(true);
const adaptBusy = ref(false);
const reportBusy = ref(false);
const preferredPath = ref("");
const anyReportBusy = computed(() => adaptBusy.value || reportBusy.value);

const adaptSummary = computed(() =>
  preferredPath.value
    ? t("webui.more.community.adapt_with_preferred", { path: preferredPath.value })
    : t("webui.more.community.adapt_without_preferred"),
);

function extractModelFromDeviceName(deviceName: string): string {
  const first = String(deviceName || "")
    .split(" · ")[0]
    ?.trim();
  return first || "Android";
}

const currentModel = computed(() => extractModelFromDeviceName(store.deviceName));

const modelMatchDraft = computed(() => {
  const m = parsedShare.value?.model || currentModel.value;
  return String(m || "Android").trim();
});

const repoDisplayPresets = computed(() =>
  resolveRepoPresetsForDisplay(repoPresets.value),
);

const matchingRepo = computed(() =>
  filterPresetsByModel(repoDisplayPresets.value, modelMatchDraft.value),
);

const matchingLocal = computed(() =>
  filterPresetsByModel(localPresets.value, modelMatchDraft.value),
);

const repoStatusLabel = computed(() => {
  const m = repoMeta.value;
  if (!repoPresets.value.length) {
    return t("webui.more.community.repo_not_synced");
  }
  const when = m.fetched_at
    ? m.fetched_at.replace("T", " ").slice(0, 19)
    : m.updated_at || t("webui.more.community.unknown_time");
  return t("webui.more.community.repo_cached", {
    count: repoPresets.value.length,
    when,
  });
});

function reloadPresetCaches() {
  localPresets.value = loadLocalDevicePresets();
  const cached = loadRepoPresetCache();
  repoPresets.value = cached.presets;
  repoMeta.value = cached.meta;
}

async function loadCurrentShareText(): Promise<void> {
  shareLoading.value = true;
  parseError.value = null;
  try {
    const model = currentModel.value;
    const profile = await api.loadDeviceProfileExport();
    if (!profile) {
      shareText.value = "";
      parsedShare.value = null;
      return;
    }
    const payload: CommunitySharePayload = {
      v: 1,
      model,
      device_profile: profile,
    };
    shareText.value = JSON.stringify(payload, null, 2);
    parsedShare.value = payload;
  } catch (e: unknown) {
    parseError.value = String(
      (e as Error)?.message || e || t("webui.more.community.read_failed"),
    );
  } finally {
    shareLoading.value = false;
  }
}

async function onCopy(): Promise<void> {
  const text = String(shareText.value || "");
  if (!text.trim()) {
    showToast(t("webui.more.community.no_share_text"));
    return;
  }
  try {
    await navigator.clipboard.writeText(text);
    showSuccessToast(t("webui.more.community.copied"));
  } catch {
    showToast(t("webui.more.community.copy_failed"));
  }
}

function parseShareText(text: string): CommunitySharePayload | null {
  const raw = String(text || "").trim();
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw) as CommunitySharePayload;
    if (
      parsed &&
      parsed.v === 1 &&
      parsed.device_profile &&
      typeof parsed.device_profile === "object"
    ) {
      return parsed;
    }
    return null;
  } catch {
    try {
      const parsed = api.parseJsonc(raw) as unknown as CommunitySharePayload;
      if (
        parsed &&
        parsed.v === 1 &&
        parsed.device_profile &&
        typeof parsed.device_profile === "object"
      ) {
        return parsed;
      }
      return null;
    } catch {
      return null;
    }
  }
}

async function warnIfPolicyPreferred(preferred: string): Promise<boolean> {
  if (!preferred || !looksLikePolicySwitch(preferred)) return true;
  try {
    await showConfirmDialog({
      title: t("webui.more.community.policy_title"),
      message: t("webui.more.community.policy_message"),
    });
    return true;
  } catch {
    return false;
  }
}

async function onParseAndApply(): Promise<void> {
  const payload = parseShareText(shareText.value);
  if (!payload?.device_profile) {
    showToast(t("webui.more.community.parse_failed"));
    parsedShare.value = null;
    return;
  }

  const preferred = String(payload.device_profile.preferred_switch || "");
  if (!(await warnIfPolicyPreferred(preferred))) return;

  shareLoading.value = true;
  try {
    const ok = await api.applyDeviceProfileExport(payload.device_profile);
    if (!ok) {
      showToast(t("webui.common.apply_failed"));
      return;
    }
    parsedShare.value = payload;
    await store.refreshStatus(true);
    showSuccessToast(t("webui.more.community.applied_share"));
  } finally {
    shareLoading.value = false;
  }
}

async function onApplyPreset(preset: DevicePreset) {
  const preferred = String(preset.profile?.preferred_switch || "");
  if (!(await warnIfPolicyPreferred(preferred))) return;

  shareLoading.value = true;
  try {
    const ok = await api.applyDeviceProfileExport(preset.profile);
    if (!ok) {
      showToast(t("webui.more.community.apply_preset_failed"));
      return;
    }
    await store.refreshStatus(true);
    showSuccessToast(t("webui.more.community.applied_preset", { name: preset.name }));
  } finally {
    shareLoading.value = false;
  }
}

function buildLocalPresetFromParsedShare(
  payload: CommunitySharePayload,
): DevicePreset | null {
  const profile = payload?.device_profile;
  if (!profile || typeof profile !== "object") return null;

  const model =
    String(payload.model || modelMatchDraft.value || "Android").trim() || "Android";
  const name =
    String(presetNameDraft.value || "").trim() ||
    t("webui.more.community.local_preset_name", { model });
  return {
    id: `local_${Date.now()}`,
    name,
    matches: [model],
    profile,
    source: "local",
    note: t("webui.more.community.note_from_share"),
  };
}

async function onSaveAsLocalPreset() {
  const payload = parsedShare.value || parseShareText(shareText.value);
  if (!payload?.device_profile) {
    showToast(t("webui.more.community.enter_valid_share"));
    return;
  }
  parsedShare.value = payload;
  const preferred = String(payload.device_profile.preferred_switch || "");
  if (!(await warnIfPolicyPreferred(preferred))) return;

  const preset = buildLocalPresetFromParsedShare(payload);
  if (!preset) {
    showToast(t("webui.more.community.save_preset_failed"));
    return;
  }
  const next = [...localPresets.value, preset];
  saveLocalDevicePresets(next);
  localPresets.value = next;
  showSuccessToast(t("webui.more.community.saved_local"));
}

async function onRemoveLocalPreset(preset: DevicePreset) {
  try {
    await showConfirmDialog({
      title: t("webui.more.community.delete_local_title"),
      message: t("webui.more.community.delete_local_message", { name: preset.name }),
    });
  } catch {
    return;
  }
  const next = localPresets.value.filter((p) => p.id !== preset.id);
  saveLocalDevicePresets(next);
  localPresets.value = next;
  showSuccessToast(t("webui.common.deleted"));
}

async function onUpdateFromRepo() {
  repoUpdating.value = true;
  try {
    const r = await updateRepoPresetsFromRemote();
    reloadPresetCaches();
    showSuccessToast(t("webui.more.community.synced_count", { count: r.count }));
  } catch (e: unknown) {
    showToast(
      String((e as Error)?.message || e || t("webui.more.community.sync_failed")),
    );
  } finally {
    repoUpdating.value = false;
  }
}

function sourceLabel(p: DevicePreset): string {
  if (p.source === "local") return t("webui.more.community.source_local");
  if (p.source === "repo") return t("webui.more.community.source_repo");
  return t("webui.more.community.source_builtin");
}

async function refreshReportConsent() {
  reportConsent.value = await readDeviceReportConsent();
}

async function refreshPreferred() {
  const p = await loadDeviceProfileExport().catch(() => null);
  preferredPath.value = String(p?.preferred_switch || "").trim();
}

async function onToggleReportConsent(on: boolean) {
  const ok = await setDeviceReportConsent(on);
  if (!ok) {
    showToast(t("webui.more.community.consent_write_failed"));
    await refreshReportConsent();
    return;
  }
  reportConsent.value = on;
  showSuccessToast(
    on ? t("webui.more.community.consent_on") : t("webui.more.community.consent_off"),
  );
}

async function onFeedbackBug() {
  try {
    await showConfirmDialog({
      title: t("webui.more.community.feedback_title"),
      message: t("webui.more.community.feedback_message"),
      confirmButtonText: t("webui.more.community.open_github"),
    });
  } catch {
    return;
  }
  try {
    await api.openUrl(LINKS.bugReport);
  } catch (e: unknown) {
    showToast(
      String((e as Error)?.message || e || t("webui.more.community.open_failed")),
    );
  }
}

async function onSubmitReport(kind: "device-report" | "device-adapt") {
  if (kind === "device-adapt") {
    await refreshPreferred();
    try {
      if (preferredPath.value) {
        await showConfirmDialog({
          title: t("webui.more.community.adapt_confirm_title"),
          message: t("webui.more.community.adapt_confirm_message", {
            path: preferredPath.value,
          }),
          confirmButtonText: t("webui.more.community.submit"),
        });
      } else {
        await showConfirmDialog({
          title: t("webui.more.community.help_confirm_title"),
          message: t("webui.more.community.help_confirm_message"),
          confirmButtonText: t("webui.more.community.submit_anyway"),
        });
      }
    } catch {
      return;
    }
  }
  if (kind === "device-report" && !reportConsent.value) {
    try {
      await showConfirmDialog({
        title: t("webui.more.community.help_database_title"),
        message: t("webui.more.community.help_database_message"),
      });
    } catch {
      return;
    }
    await onToggleReportConsent(true);
  }
  const busy = kind === "device-adapt" ? adaptBusy : reportBusy;
  if (anyReportBusy.value) return;
  busy.value = true;
  try {
    const r = await submitDeviceReport(kind);
    if (r.ok) showSuccessToast(r.message);
    else showToast(r.message);
    if (kind === "device-adapt") await refreshPreferred();
  } finally {
    busy.value = false;
  }
}

onMounted(async () => {
  reloadPresetCaches();
  presetNameDraft.value = "";
  await Promise.all([loadCurrentShareText(), refreshReportConsent(), refreshPreferred()]);
});
</script>

<template>
  <SectionHead
    :title="t('webui.more.community.database_title')"
    :hint="t('webui.more.community.database_hint')"
  />
  <ThemedCard>
    <van-cell
      center
      :title="t('webui.more.community.consent')"
      :label="t('webui.more.community.consent_hint')"
    >
      <template #right-icon>
        <van-switch
          :model-value="reportConsent"
          size="20px"
          @update:model-value="onToggleReportConsent"
        />
      </template>
    </van-cell>
    <van-cell
      :title="t('webui.more.community.submit_adaptation')"
      :label="adaptSummary"
    />
    <div class="actions">
      <van-button
        size="small"
        type="primary"
        block
        round
        :loading="adaptBusy"
        :disabled="anyReportBusy && !adaptBusy"
        @click="onSubmitReport('device-adapt')"
      >
        {{
          adaptBusy
            ? t("webui.more.community.submitting_adapt")
            : preferredPath
              ? t("webui.more.community.submit_adaptation")
              : t("webui.more.community.submit_help")
        }}
      </van-button>
      <van-button
        size="small"
        block
        round
        :loading="reportBusy"
        :disabled="anyReportBusy && !reportBusy"
        @click="onSubmitReport('device-report')"
      >
        {{
          reportBusy
            ? t("webui.more.community.reporting")
            : t("webui.more.community.report_device")
        }}
      </van-button>
    </div>
    <van-cell
      :title="t('webui.more.community.feedback')"
      :label="t('webui.more.community.feedback_hint')"
      is-link
      @click="onFeedbackBug"
    />
  </ThemedCard>

  <SectionHead
    :title="t('webui.more.community.share_title')"
    :hint="t('webui.more.community.share_hint')"
  />
  <ThemedCard>
    <van-cell
      :title="t('webui.more.community.generate')"
      :label="t('webui.more.community.generate_hint')"
      is-link
      @click="loadCurrentShareText"
    />
    <div class="pad">
      <van-field
        v-model="shareText"
        type="textarea"
        rows="5"
        autosize
        :placeholder="sharePlaceholder"
        input-align="left"
        :disabled="shareLoading"
      />
      <p v-if="parseError" class="err">{{ parseError }}</p>
    </div>
    <div class="actions">
      <van-button
        size="small"
        type="primary"
        block
        round
        :loading="shareLoading"
        @click="onCopy"
      >
        {{ t("webui.more.community.copy") }}
      </van-button>
      <van-button
        size="small"
        block
        round
        :loading="shareLoading"
        @click="onParseAndApply"
      >
        {{ t("webui.more.community.parse_apply") }}
      </van-button>
    </div>
    <van-field
      v-model="presetNameDraft"
      :label="t('webui.more.community.local_name')"
      :placeholder="t('webui.more.community.local_name_hint')"
      input-align="right"
      :disabled="shareLoading"
    />
    <van-field
      :model-value="modelMatchDraft"
      :label="t('webui.more.community.model_match')"
      :placeholder="t('webui.more.community.model_match_hint')"
      input-align="right"
      disabled
    />
    <div class="actions actions-last">
      <van-button
        size="small"
        plain
        block
        round
        :disabled="shareLoading"
        @click="onSaveAsLocalPreset"
      >
        {{ t("webui.more.community.save_local") }}
      </van-button>
    </div>
  </ThemedCard>

  <SectionHead
    :title="t('webui.more.community.repo_title')"
    :hint="t('webui.more.community.repo_hint')"
  />
  <ThemedCard>
    <van-cell
      :title="t('webui.more.community.repo_update')"
      :label="repoStatusLabel"
      is-link
      :disabled="repoUpdating"
      @click="onUpdateFromRepo"
    />
    <van-cell
      v-if="matchingRepo.length === 0"
      :title="t('webui.more.community.repo_empty')"
      :label="t('webui.more.community.current_model', { model: modelMatchDraft })"
    />
    <van-cell
      v-for="p in matchingRepo"
      :key="`repo-${p.id}`"
      :title="p.name"
      :label="p.note || sourceLabel(p)"
      is-link
      @click="onApplyPreset(p)"
    />
  </ThemedCard>

  <SectionHead
    :title="t('webui.more.community.local_title')"
    :hint="t('webui.more.community.local_hint')"
  />
  <ThemedCard>
    <van-cell
      v-if="matchingLocal.length === 0"
      :title="t('webui.more.community.local_empty')"
      :label="t('webui.more.community.local_empty_hint')"
    />
    <van-cell
      v-for="p in matchingLocal"
      :key="`local-${p.id}`"
      :title="p.name"
      :label="p.note || t('webui.more.community.source_local')"
      is-link
      @click="onApplyPreset(p)"
    >
      <template #right-icon>
        <button type="button" class="del" @click.stop="onRemoveLocalPreset(p)">
          {{ t("webui.common.delete_short") }}
        </button>
      </template>
    </van-cell>
  </ThemedCard>
</template>

<style scoped lang="scss">
.pad {
  padding: 4px 0 0;
}

.err {
  margin: 6px var(--qsc-cell-pad-x, 16px) 0;
  color: var(--van-danger-color, #ee0a24);
  font-size: 12px;
}

.actions {
  display: grid;
  gap: 8px;
  padding: 10px var(--qsc-cell-pad-x, 16px) 12px;
}

.actions-last {
  padding-top: 4px;
  padding-bottom: 14px;
}

.del {
  border: none;
  background: transparent;
  color: var(--van-danger-color, #ee0a24);
  font-size: 13px;
  padding: 8px 4px;
}
</style>
