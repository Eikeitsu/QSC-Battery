import { defineConfig } from "vitepress";

const repoName =
  process.env.VITEPRESS_BASE?.replace(/^\//, "").replace(/\/$/, "") || "QSC-Battery";

export default defineConfig({
  base: `/${repoName}/`,
  head: [
    ["link", { rel: "icon", type: "image/png", href: `/${repoName}/icon.png` }],
    [
      "link",
      {
        rel: "apple-touch-icon",
        href: `/${repoName}/icon.png`,
      },
    ],
  ],
  themeConfig: {
    logo: "/icon.png",
    socialLinks: [
      {
        icon: "github",
        link: "https://github.com/Eikeitsu/QSC-Battery",
      },
    ],
    search: {
      provider: "local",
    },
  },
  locales: {
    root: {
      label: "简体中文",
      lang: "zh-CN",
      title: "充电控制",
      description:
        "Magisk / KernelSU / APatch 充电管理：电量与温度停充、可选电流控制、分级省电、WebUI 与伴侣 APP",
      themeConfig: {
        siteTitle: "充电控制",
        nav: [
          { text: "首页", link: "/" },
          { text: "功能", link: "/guide/features" },
          { text: "安装", link: "/guide/install" },
          { text: "机型", link: "/guide/devices" },
          { text: "常见问题", link: "/guide/faq" },
          {
            text: "更多",
            items: [
              { text: "配置说明", link: "/reference/config" },
              { text: "WebUI", link: "/interfaces/webui" },
              { text: "伴侣 APP", link: "/interfaces/app" },
              { text: "快捷磁贴", link: "/interfaces/tiles" },
              { text: "事件守护 (qscd)", link: "/interfaces/qscd" },
              { text: "命令行 CLI", link: "/interfaces/cli" },
            ],
          },
          { text: "更新日志", link: "/reference/changelog" },
        ],
        sidebar: [
          {
            text: "开始使用",
            items: [
              { text: "功能介绍", link: "/guide/features" },
              { text: "安装与升级", link: "/guide/install" },
              { text: "适配机型", link: "/guide/devices" },
              { text: "配置说明", link: "/reference/config" },
              { text: "常见问题", link: "/guide/faq" },
            ],
          },
          {
            text: "界面与工具",
            items: [
              { text: "WebUI", link: "/interfaces/webui" },
              { text: "伴侣 APP", link: "/interfaces/app" },
              { text: "快捷磁贴", link: "/interfaces/tiles" },
              { text: "事件守护 (qscd)", link: "/interfaces/qscd" },
              { text: "命令行 CLI", link: "/interfaces/cli" },
            ],
          },
          {
            text: "其它",
            items: [
              { text: "更新日志", link: "/reference/changelog" },
              { text: "致谢", link: "/reference/credits" },
            ],
          },
        ],
        outline: { label: "本页目录" },
        docFooter: { prev: "上一页", next: "下一页" },
        darkModeSwitchLabel: "外观",
        sidebarMenuLabel: "菜单",
        returnToTopLabel: "回到顶部",
        footer: {
          message: "充电控制 · QSC_Battery · Magisk / KernelSU / APatch",
          copyright: "由许小墨维护",
        },
      },
    },
    en: {
      label: "English",
      lang: "en-US",
      link: "/en/",
      title: "Charge Control",
      description:
        "Magisk / KernelSU / APatch charging: level & temperature stop, optional current control, idle power saving, WebUI and companion app",
      themeConfig: {
        siteTitle: "Charge Control",
        nav: [
          { text: "Home", link: "/en/" },
          { text: "Configuration", link: "/en/reference/config" },
          { text: "Devices", link: "/en/guide/devices" },
          {
            text: "More",
            items: [
              { text: "WebUI", link: "/en/interfaces/webui" },
              { text: "Companion app", link: "/en/interfaces/app" },
              { text: "Quick tiles", link: "/en/interfaces/tiles" },
              { text: "Event daemon (qscd)", link: "/en/interfaces/qscd" },
              { text: "CLI", link: "/en/interfaces/cli" },
            ],
          },
          { text: "Changelog", link: "/en/reference/changelog" },
        ],
        sidebar: [
          {
            text: "Getting started",
            items: [
              { text: "Features", link: "/en/guide/features" },
              { text: "Install & upgrade", link: "/en/guide/install" },
              { text: "Devices", link: "/en/guide/devices" },
              { text: "Configuration", link: "/en/reference/config" },
              { text: "FAQ", link: "/en/guide/faq" },
            ],
          },
          {
            text: "Interfaces",
            items: [
              { text: "WebUI", link: "/en/interfaces/webui" },
              { text: "Companion app", link: "/en/interfaces/app" },
              { text: "Quick tiles", link: "/en/interfaces/tiles" },
              { text: "Event daemon (qscd)", link: "/en/interfaces/qscd" },
              { text: "CLI", link: "/en/interfaces/cli" },
            ],
          },
          {
            text: "Other",
            items: [
              { text: "Changelog", link: "/en/reference/changelog" },
              { text: "Credits", link: "/en/reference/credits" },
            ],
          },
        ],
        outline: { label: "On this page" },
        docFooter: { prev: "Previous page", next: "Next page" },
        footer: {
          message: "Charge Control · QSC_Battery · Magisk / KernelSU / APatch",
          copyright: "Maintained by Xu Xiaomo",
        },
      },
    },
  },
});
