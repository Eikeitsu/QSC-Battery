import { ref } from "vue";
import { showConfirmDialog, showToast } from "vant";
import { useI18n } from "@/shared/i18n";
import { WX_PAY_URL } from "@/shared";
import { openUrl, openWxPay } from "@/shared/api";
import { useAppStore } from "@/stores";

export function useAboutActions() {
  const { t } = useI18n();
  const store = useAppStore();
  const tipOpen = ref(false);

  async function resetConfig() {
    try {
      await showConfirmDialog({
        title: t("webui.more.profiles.reset_title"),
        message: t("webui.more.profiles.reset_message"),
      });
      await store.resetDefaults();
    } catch {
      /* cancelled */
    }
  }

  async function open(url: string) {
    await openUrl(url);
  }

  async function tipAuthor() {
    showToast(t("webui.more.about.opening_donate"));
    await openWxPay(WX_PAY_URL);
  }

  return { store, tipOpen, resetConfig, open, tipAuthor };
}
