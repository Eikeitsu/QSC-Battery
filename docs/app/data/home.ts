export type HomeLang = "zh" | "en";
export type HomeTheme = "organic" | "telemetry" | "kawaii";
export type HomeMode = "full" | "compact";

export interface HomeTrustItem {
  value: string;
  label: string;
  sub: string;
  icon: string;
  code: string;
}

export interface HomeBentoItem {
  id: string;
  code: string;
  title: string;
  description: string;
  icon: string;
  to: string;
  tag: string;
  featured?: boolean;
  viz?: "stop-curve" | "bypass-flow";
  highlights?: string[];
}

export interface HomeCompareRow {
  topic: string;
  without: string;
  withQsc: string;
  metric: string;
}

export interface HomeStepItem {
  step: string;
  title: string;
  description: string;
  icon: string;
  to: string;
  action: string;
}

export interface HomeContent {
  dock: {
    themeLabel: string;
    modeLabel: string;
    themes: Record<HomeTheme, { label: string; short: string; icon: string }>;
    modes: Record<HomeMode, { label: string; badge: string; icon: string }>;
  };
  hero: {
    badge: string;
    kawaiiNote: string;
    titlePrefix: string;
    titleHighlight: string;
    titleSuffix: string;
    description: string;
    primaryCta: { label: string; to: string };
    secondaryCta: { label: string; to: string };
    githubLabel: string;
    chips: string[];
  };
  trust: HomeTrustItem[];
  bento: {
    eyebrow: string;
    title: string;
    description: string;
    learnMore: string;
    items: HomeBentoItem[];
  };
  compare: {
    eyebrow: string;
    title: string;
    description: string;
    beforeLabel: string;
    afterLabel: string;
    rows: HomeCompareRow[];
  };
  webui: {
    eyebrow: string;
    title: string;
    description: string;
  };
  steps: {
    eyebrow: string;
    title: string;
    description: string;
    items: HomeStepItem[];
  };
  cta: {
    eyebrow: string;
    title: string;
    description: string;
    primary: { label: string; to: string };
    secondary: { label: string; to: string };
  };
}

export const HOME_CONTENT: Record<HomeLang, HomeContent> = {
  zh: {
    dock: {
      themeLabel: "视觉风格",
      modeLabel: "页面节奏",
      themes: {
        organic: { label: "柔和能量 Bento", short: "能量", icon: "i-lucide-leaf" },
        telemetry: { label: "精密硬件仪表", short: "仪表", icon: "i-lucide-cpu" },
        kawaii: { label: "清爽日系轻盈", short: "轻盈", icon: "i-lucide-sparkles" },
      },
      modes: {
        full: { label: "完整叙事", badge: "7 屏", icon: "i-lucide-layers" },
        compact: { label: "精简转化", badge: "5 屏", icon: "i-lucide-zap" },
      },
    },
    hero: {
      badge: "QSC-Battery · Android Root 充电控制",
      kawaiiNote: "给电池一点温柔照顾",
      titlePrefix: "管好充电，",
      titleHighlight: "少伤电池",
      titleSuffix: "。",
      description:
        "适用于 Magisk / KernelSU / APatch 的充电控制模块。默认策略温和稳妥，支持电量与温度停充、可选旁路供电与限流、分级省电待机，配套 WebUI、伴侣 APP 与快捷磁贴。",
      primaryCta: { label: "快速安装", to: "/zh-cn/guide/install" },
      secondaryCta: { label: "功能介绍", to: "/zh-cn/guide/features" },
      githubLabel: "GitHub",
      chips: ["Magisk / KSU / APatch", "不改系统温控", "开源免费"],
    },
    trust: [
      {
        value: "3 大框架",
        label: "主流 Root 全兼容",
        sub: "Magisk · KernelSU · APatch",
        icon: "i-lucide-shield-check",
        code: "ENV // 01",
      },
      {
        value: "0 侵入",
        label: "仅操作标准内核节点",
        sub: "不改温控文件 · 不刷 DTBO",
        icon: "i-lucide-lock",
        code: "SAFE // 02",
      },
      {
        value: "5 种变体",
        label: "按需选配轻重版本",
        sub: "full · rust · c · sh · lite",
        icon: "i-lucide-package",
        code: "PKG // 03",
      },
      {
        value: "4 端协同",
        label: "随时随地直观掌控",
        sub: "WebUI · APP · 磁贴 · CLI",
        icon: "i-lucide-smartphone",
        code: "CTRL // 04",
      },
    ],
    bento: {
      eyebrow: "CORE CAPABILITIES",
      title: "默认稳妥，进阶按需开启",
      description: "先把最核心的停充保护与旁路降温做到位，再配齐待机省电与多端控制体验。",
      learnMore: "查看详情",
      items: [
        {
          id: "stop-control",
          code: "01 // STOP",
          title: "电量与温度停充",
          description:
            "自定义停充与恢复阈值、过热自动停充、定时段与按 App 停充；无线充电可独立设置策略，整夜插电也不必担心高压满充。",
          icon: "i-lucide-battery-charging",
          to: "/zh-cn/guide/features",
          tag: "核心保护",
          featured: true,
          viz: "stop-curve",
          highlights: ["停充/恢复迟滞", "过热保护", "无线独立策略"],
        },
        {
          id: "current-bypass",
          code: "02 // BYPASS",
          title: "旁路供电与阶梯限流",
          description:
            "安装时按需启用。支持旁路直供主板、慢充、温度阶梯限流、游戏限流与拦截电脑 USB 低速微充，边玩边充不再发烫。",
          icon: "i-lucide-zap",
          to: "/zh-cn/guide/features",
          tag: "进阶可选",
          featured: true,
          viz: "bypass-flow",
          highlights: ["旁路直供", "温度阶梯限流", "游戏模式"],
        },
        {
          id: "idle-sleep",
          code: "03 // SLEEP",
          title: "分级省电待机",
          description:
            "未插电自动进入日常/深度休眠与夜间省电，插拔充电器通过 qscd 即时唤醒，尽量贴近原生待机功耗。",
          icon: "i-lucide-moon",
          to: "/zh-cn/interfaces/qscd",
          tag: "低功耗",
        },
        {
          id: "webui",
          code: "04 // WEBUI",
          title: "管理器内 WebUI",
          description:
            "在 KernelSU / APatch / WebUI-X 开箱即用，实时电量曲线、状态诊断与全部开关一屏掌控。",
          icon: "i-lucide-layout-dashboard",
          to: "/zh-cn/interfaces/webui",
          tag: "可视化",
        },
        {
          id: "app-tiles",
          code: "05 // APP",
          title: "伴侣 APP 与快捷磁贴",
          description:
            "原生 Android 应用与控制中心磁贴，一键暂停模块或临时充满，配置与模块实时同步。",
          icon: "i-lucide-smartphone",
          to: "/zh-cn/interfaces/app",
          tag: "原生体验",
        },
        {
          id: "cli",
          code: "06 // CLI",
          title: "CLI 与自动化联动",
          description:
            "完整命令行接口，可接入 Tasker、MacroDroid 或快捷方式，按电量、时间与场景自动切换策略。",
          icon: "i-lucide-terminal",
          to: "/zh-cn/interfaces/cli",
          tag: "自动化",
        },
      ],
    },
    compare: {
      eyebrow: "WHY QSC-BATTERY",
      title: "日常裸充 vs QSC-Battery 接管",
      description:
        "长期高压满电与高温快充是锂电池衰减的头号元凶，用更轻量的策略把损耗降下来。",
      beforeLabel: "默认裸充",
      afterLabel: "QSC-Battery 接管",
      rows: [
        {
          topic: "整夜插电",
          without: "充至 100% 后整夜维持高压浮充，加速极片老化",
          withQsc: "到达设定阈值（如 80%）自动停充，回落后再补电",
          metric: "高压时长 ↓",
        },
        {
          topic: "边玩边充",
          without: "充放电同时发热叠加，触发系统降频掉帧",
          withQsc: "开启旁路供电或游戏限流，电源直供主板更冷静",
          metric: "体感温度 ↓",
        },
        {
          topic: "常驻功耗",
          without: "传统高频轮询脚本反复唤醒 CPU，拉高待机耗电",
          withQsc: "qscd 事件唤醒 + 分级休眠，未插电几乎零存在感",
          metric: "后台唤醒 ↓",
        },
      ],
    },
    webui: {
      eyebrow: "VISUAL INTERFACE",
      title: "WebUI 界面预览",
      description:
        "在 KernelSU、APatch 或 WebUI-X 中开箱即用，告别手改配置文件，策略与诊断一目了然。",
    },
    steps: {
      eyebrow: "GET STARTED IN 3 STEPS",
      title: "3 步上手，无需折腾",
      description: "从选择安装包到完成配置，全程只需两分钟。",
      items: [
        {
          step: "01",
          title: "按需挑选变体包",
          description:
            "日常推荐 full 或 rust 版本；追求极致精简可选 sh / lite，文档内提供互动选型器。",
          icon: "i-lucide-package-check",
          to: "/zh-cn/guide/install",
          action: "打开选型器",
        },
        {
          step: "02",
          title: "刷入模块并重启",
          description:
            "在 Magisk / KernelSU / APatch 中刷入 zip，安装过程中可按音量键选择是否开启电流控制。",
          icon: "i-lucide-download",
          to: "/zh-cn/guide/install",
          action: "查看安装指南",
        },
        {
          step: "03",
          title: "打开 WebUI 或伴侣 APP",
          description:
            "无需手改文本，直接拖动滑块设定停充阈值、高温上限，或添加快捷磁贴一键控制。",
          icon: "i-lucide-sliders-horizontal",
          to: "/zh-cn/interfaces/webui",
          action: "了解控制方式",
        },
      ],
    },
    cta: {
      eyebrow: "READY TO PROTECT",
      title: "准备好保护你的电池了吗？",
      description:
        "支持绝大多数主流 Android 机型，提供多种变体包与完善文档，按需选择即可上手。",
      primary: { label: "立即安装", to: "/zh-cn/guide/install" },
      secondary: { label: "常见问题", to: "/zh-cn/guide/faq" },
    },
  },
  en: {
    dock: {
      themeLabel: "Visual Style",
      modeLabel: "Page Rhythm",
      themes: {
        organic: { label: "Organic Bento", short: "Organic", icon: "i-lucide-leaf" },
        telemetry: {
          label: "Hardware Telemetry",
          short: "Telemetry",
          icon: "i-lucide-cpu",
        },
        kawaii: { label: "Soft Kawaii", short: "Kawaii", icon: "i-lucide-sparkles" },
      },
      modes: {
        full: { label: "Full Story", badge: "7 sections", icon: "i-lucide-layers" },
        compact: { label: "Compact", badge: "5 sections", icon: "i-lucide-zap" },
      },
    },
    hero: {
      badge: "QSC-Battery · Android Root Charge Control",
      kawaiiNote: "Gentle care for your battery",
      titlePrefix: "Manage charging, ",
      titleHighlight: "protect your battery",
      titleSuffix: ".",
      description:
        "A Root charging control module for Magisk, KernelSU, and APatch. Safe defaults with custom level & temperature stop, optional bypass & current limits, low-drain standby, plus WebUI, Companion App, and Quick Settings Tiles.",
      primaryCta: { label: "Quick Install", to: "/en/guide/install" },
      secondaryCta: { label: "Explore Features", to: "/en/guide/features" },
      githubLabel: "GitHub",
      chips: ["Magisk / KSU / APatch", "No Thermal Mod", "Open Source"],
    },
    trust: [
      {
        value: "3 Frameworks",
        label: "Major Root Solutions",
        sub: "Magisk · KernelSU · APatch",
        icon: "i-lucide-shield-check",
        code: "ENV // 01",
      },
      {
        value: "Zero Patch",
        label: "Standard Kernel Nodes",
        sub: "No thermal mod · No DTBO",
        icon: "i-lucide-lock",
        code: "SAFE // 02",
      },
      {
        value: "5 Variants",
        label: "Tailored Build Sizes",
        sub: "full · rust · c · sh · lite",
        icon: "i-lucide-package",
        code: "PKG // 03",
      },
      {
        value: "4 Interfaces",
        label: "Control Anywhere",
        sub: "WebUI · App · Tiles · CLI",
        icon: "i-lucide-smartphone",
        code: "CTRL // 04",
      },
    ],
    bento: {
      eyebrow: "CORE CAPABILITIES",
      title: "Safe defaults, power on demand",
      description:
        "Rock-solid stop thresholds and bypass cooling first, paired with ultra-low idle drain and rich multi-surface controls.",
      learnMore: "Learn more",
      items: [
        {
          id: "stop-control",
          code: "01 // STOP",
          title: "Level & Temperature Stop",
          description:
            "Custom stop/resume hysteresis, overheat pause, scheduled windows, and per-app limits — with dedicated rules for wireless chargers.",
          icon: "i-lucide-battery-charging",
          to: "/en/guide/features",
          tag: "Core Protection",
          featured: true,
          viz: "stop-curve",
          highlights: ["Stop/Resume Hysteresis", "Thermal Pause", "Wireless Policy"],
        },
        {
          id: "current-bypass",
          code: "02 // BYPASS",
          title: "Bypass & Stepped Current Limits",
          description:
            "Opt-in during installation. Supports direct bypass power, slow charging, thermal stepped throttling, game limits, and USB slow-charge blocking.",
          icon: "i-lucide-zap",
          to: "/en/guide/features",
          tag: "Opt-in Power",
          featured: true,
          viz: "bypass-flow",
          highlights: ["Direct Bypass", "Thermal Curve", "Game Mode"],
        },
        {
          id: "idle-sleep",
          code: "03 // SLEEP",
          title: "Tiered Idle Power Saving",
          description:
            "Enters daily/deep sleep and night mode while unplugged, waking instantly via qscd on plug events.",
          icon: "i-lucide-moon",
          to: "/en/interfaces/qscd",
          tag: "Low Drain",
        },
        {
          id: "webui",
          code: "04 // WEBUI",
          title: "In-Manager WebUI",
          description:
            "Works inside KernelSU, APatch, and WebUI-X with live charging curves, diagnostics, and full settings.",
          icon: "i-lucide-layout-dashboard",
          to: "/en/interfaces/webui",
          tag: "Visual",
        },
        {
          id: "app-tiles",
          code: "05 // APP",
          title: "Companion App & QS Tiles",
          description:
            "Native Android app and Quick Settings tiles to pause the module or charge to 100% once in real time.",
          icon: "i-lucide-smartphone",
          to: "/en/interfaces/app",
          tag: "Native",
        },
        {
          id: "cli",
          code: "06 // CLI",
          title: "CLI & Automation",
          description:
            "Complete command-line interface for Tasker, MacroDroid, or shortcuts to switch policies automatically.",
          icon: "i-lucide-terminal",
          to: "/en/interfaces/cli",
          tag: "Automation",
        },
      ],
    },
    compare: {
      eyebrow: "WHY QSC-BATTERY",
      title: "Stock Charging vs QSC-Battery",
      description:
        "High voltage overnight and heat buildup during gaming drive battery wear. Smarter policies keep cells healthier.",
      beforeLabel: "Stock Charging",
      afterLabel: "With QSC-Battery",
      rows: [
        {
          topic: "Overnight Plug-in",
          without: "Holds 100% high voltage all night, accelerating cell aging",
          withQsc:
            "Stops cleanly at your target (e.g. 80%) and resumes only below threshold",
          metric: "High-V Time ↓",
        },
        {
          topic: "Gaming on Charger",
          without: "Simultaneous charge & load heat spikes cause thermal throttling",
          withQsc: "Bypass power or game current limit keeps the battery cool",
          metric: "Peak Heat ↓",
        },
        {
          topic: "Idle Overhead",
          without: "Frequent polling scripts keep waking CPU and drain battery",
          withQsc: "Event-driven qscd + tiered sleep stays close to stock standby",
          metric: "Wakeups ↓",
        },
      ],
    },
    webui: {
      eyebrow: "VISUAL INTERFACE",
      title: "WebUI Preview",
      description:
        "Works out of the box inside KernelSU, APatch, or WebUI-X — adjust policies and read live curves without touching config files.",
    },
    steps: {
      eyebrow: "GET STARTED IN 3 STEPS",
      title: "Up and running in two minutes",
      description: "Pick a build, flash once, and control everything visually.",
      items: [
        {
          step: "01",
          title: "Choose Your Variant",
          description:
            "Start with full or rust for most users, or pick sh / lite for minimal footprint using our interactive picker.",
          icon: "i-lucide-package-check",
          to: "/en/guide/install",
          action: "Open Variant Picker",
        },
        {
          step: "02",
          title: "Flash & Reboot",
          description:
            "Install the zip in Magisk, KernelSU, or APatch. Use volume keys during setup to opt into current control.",
          icon: "i-lucide-download",
          to: "/en/guide/install",
          action: "Read Install Guide",
        },
        {
          step: "03",
          title: "Control via WebUI or App",
          description:
            "Set stop thresholds, thermal limits, or Quick Settings tiles visually without editing plain text.",
          icon: "i-lucide-sliders-horizontal",
          to: "/en/interfaces/webui",
          action: "Explore Interfaces",
        },
      ],
    },
    cta: {
      eyebrow: "READY TO PROTECT",
      title: "Ready to take control of your battery?",
      description:
        "Supports most mainstream Android devices with multiple package variants and clear documentation.",
      primary: { label: "Get Started", to: "/en/guide/install" },
      secondary: { label: "Read FAQ", to: "/en/guide/faq" },
    },
  },
};
