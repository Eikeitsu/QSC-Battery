export default defineAppConfig({
  ui: {
    colors: {
      primary: "emerald",
      neutral: "stone",
    },
  },
  seo: {
    title: "充电控制 · QSC-Battery",
    description:
      "适用于 Magisk / KernelSU / APatch 的 Android 充电控制模块文档，涵盖电量与温度停充、可选电流控制、分级省电待机、WebUI、伴侣 APP 与 CLI。",
  },
  search: {
    fts: true,
  },
  header: {
    title: "充电控制",
    logo: {
      light: "/icon.png",
      dark: "/icon.png",
      alt: "QSC-Battery",
    },
    brand: {
      logo: "/icon.png",
      wordmark: "/brand/qsc-battery-kawaii-logo.svg",
    },
  },
  socials: {
    github: "https://github.com/Eikeitsu/QSC-Battery",
  },
  github: {
    url: "https://github.com/Eikeitsu/QSC-Battery",
    branch: "main",
    rootDir: "docs",
  },
  toc: {
    bottom: {
      title: "相关链接",
      links: [
        {
          icon: "i-lucide-download",
          label: "GitHub Releases",
          to: "https://github.com/Eikeitsu/QSC-Battery/releases",
          target: "_blank",
        },
        {
          icon: "i-lucide-bug",
          label: "反馈问题 / Issues",
          to: "https://github.com/Eikeitsu/QSC-Battery/issues",
          target: "_blank",
        },
      ],
    },
  },
  docus: {
    colorMode: "",
    navigation: {
      subNavigation: "header",
    },
  },
});
