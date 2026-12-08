export const LINKS = {
  docs: "https://eikeitsu.github.io/QSC-Battery/",
  repo: "https://github.com/Eikeitsu/QSC-Battery",
  /** GitHub 结构化缺陷模板（.github/ISSUE_TEMPLATE/bug_report.yml） */
  bugReport: "https://github.com/Eikeitsu/QSC-Battery/issues/new?template=bug_report.yml",
  origin: "https://github.com/410154425/QuantitativeStopCharging_switch_magisk",
  wxPay:
    "https://payapp.weixin.qq.com/qrpay/order/home2?key=idc_CHNDVI_dHFNbTNZIWMMKIEdzUZtCA--",
  coolapkAuthor: "https://www.coolapk.com/u/1373784",
  coolapkMaintainer: "https://www.coolapk.com/u/7602666",
  /** 社区机型预制档：走 Pages，改仓库即可，不必发模块版 */
  devicePresets: "https://eikeitsu.github.io/QSC-Battery/device-presets.json",
  devicePresetsRaw:
    "https://raw.githubusercontent.com/Eikeitsu/QSC-Battery/main/docs/public/device-presets.json",
  /** 机型资料上报接口（优先 org，失败由 shell 回退 net / workers.dev） */
  deviceReportApi: "https://qsc.angelxyj.dpdns.org/v1/report",
  /** 已审核预设查询（Serving） */
  devicePresetApi: "https://qsc.angelxyj.dpdns.org/v1/preset",
} as const;

/** 上报 URL 优先级：org → net → workers.dev；模块侧也会按此顺序尝试 */
export const DEVICE_REPORT_API_URLS = [
  "https://qsc.angelxyj.dpdns.org/v1/report",
  "https://qsc.angelxyj.ds5.net/v1/report",
  "https://qsc-api.xuxiaomo.workers.dev/v1/report",
] as const;

/** 预设查询 URL 优先级（与上报同域名） */
export const DEVICE_PRESET_API_URLS = [
  "https://qsc.angelxyj.dpdns.org/v1/preset",
  "https://qsc.angelxyj.ds5.net/v1/preset",
  "https://qsc-api.xuxiaomo.workers.dev/v1/preset",
] as const;

export const DEVICE_PRESETS_URLS = [LINKS.devicePresets, LINKS.devicePresetsRaw] as const;

/** i18n Worker API 优先级：org → net → workers.dev。 */
export const I18N_API_URLS = [
  "https://qsc.angelxyj.dpdns.org/v1/i18n",
  "https://qsc.angelxyj.ds5.net/v1/i18n",
  "https://qsc-api.xuxiaomo.workers.dev/v1/i18n",
] as const;

/** 静态语言包回退：Pages → raw → jsDelivr。 */
export const I18N_CATALOG_URLS = [
  "https://eikeitsu.github.io/QSC-Battery/i18n/catalog.json",
  "https://raw.githubusercontent.com/Eikeitsu/QSC-Battery/main/docs/public/i18n/catalog.json",
  "https://cdn.jsdelivr.net/gh/Eikeitsu/QSC-Battery@main/docs/public/i18n/catalog.json",
] as const;

const I18N_DOCUMENT_BASE_URLS = [
  "https://eikeitsu.github.io/QSC-Battery/i18n",
  "https://raw.githubusercontent.com/Eikeitsu/QSC-Battery/main/docs/public/i18n",
  "https://cdn.jsdelivr.net/gh/Eikeitsu/QSC-Battery@main/docs/public/i18n",
] as const;

export function i18nLocaleDocumentUrls(file: string): string[] {
  const safeFile = /^[A-Za-z0-9._-]+\.json$/.test(file) ? file : "";
  if (!safeFile) return [];
  return I18N_DOCUMENT_BASE_URLS.map((base) => `${base}/${safeFile}`);
}

export const ABOUT_NAV_LINKS = [
  {
    titleKey: "webui.more.links.repo_title",
    label: "GitHub · Releases",
    url: LINKS.repo,
  },
  {
    titleKey: "webui.more.links.docs_title",
    labelKey: "webui.more.links.docs_label",
    url: LINKS.docs,
  },
  {
    titleKey: "webui.more.links.origin_title",
    labelKey: "webui.more.links.origin_label",
    url: LINKS.origin,
  },
] as const;

export const CREDITS = [
  {
    name: "top大佬",
    roleKey: "webui.more.credits.author",
    url: LINKS.coolapkAuthor,
  },
  {
    name: "许小墨",
    roleKey: "webui.more.credits.maintainer",
    url: LINKS.coolapkMaintainer,
  },
] as const;

/** 兼容旧导入名 */
export const DOCS_URL = LINKS.docs;
export const REPO_URL = LINKS.repo;
export const ORIGIN_URL = LINKS.origin;
export const WX_PAY_URL = LINKS.wxPay;
