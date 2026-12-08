/** Stable identity — must not import i18n (i18n → remote → paths → app). */
export const APP = {
  get name() {
    return appNameResolver();
  },
  id: "QSC-Battery",
  moduleId: "QSC_Battery",
} as const;

export const STATUS_INTERVAL_MS = 8000;

let appNameResolver: () => string = () => "QSC Battery";

/** Wired from i18n after createI18n — keeps APP.name localized without an import cycle. */
export function bindAppNameResolver(resolve: () => string): void {
  appNameResolver = resolve;
}
