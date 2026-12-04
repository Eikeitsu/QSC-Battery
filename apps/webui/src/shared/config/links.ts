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
  "https://qsc-device-db.xuxiaomo.workers.dev/v1/report",
] as const;

/** 预设查询 URL 优先级（与上报同域名） */
export const DEVICE_PRESET_API_URLS = [
  "https://qsc.angelxyj.dpdns.org/v1/preset",
  "https://qsc.angelxyj.ds5.net/v1/preset",
  "https://qsc-device-db.xuxiaomo.workers.dev/v1/preset",
] as const;

export const DEVICE_PRESETS_URLS = [LINKS.devicePresets, LINKS.devicePresetsRaw] as const;

export const ABOUT_NAV_LINKS = [
  { title: "本仓库", label: "GitHub · Releases", url: LINKS.repo },
  { title: "使用文档", label: "安装、配置与常见问题", url: LINKS.docs },
  { title: "QSC 定量停充", label: "top大佬 · GitHub", url: LINKS.origin },
] as const;

export const CREDITS = [
  { name: "top大佬", role: "原作者", url: LINKS.coolapkAuthor },
  { name: "许小墨", role: "WebUI 维护", url: LINKS.coolapkMaintainer },
] as const;

/** 兼容旧导入名 */
export const DOCS_URL = LINKS.docs;
export const REPO_URL = LINKS.repo;
export const ORIGIN_URL = LINKS.origin;
export const WX_PAY_URL = LINKS.wxPay;
