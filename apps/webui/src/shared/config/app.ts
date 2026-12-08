import { i18n } from "@/shared/i18n";

export const APP = {
  get name() {
    return i18n.global.t("app.name") as string;
  },
  id: "QSC-Battery",
  moduleId: "QSC_Battery",
} as const;

export const STATUS_INTERVAL_MS = 8000;
