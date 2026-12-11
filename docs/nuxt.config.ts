export default defineNuxtConfig({
  modules: ["@nuxtjs/i18n"],

  app: {
    baseURL: process.env.NUXT_APP_BASE_URL || "/",
    head: {
      link: [
        {
          rel: "icon",
          type: "image/png",
          href: `${process.env.NUXT_APP_BASE_URL || "/"}icon.png`,
        },
      ],
    },
  },

  i18n: {
    defaultLocale: "zh",
    locales: [
      { code: "zh", name: "简体中文", language: "zh-CN", file: "zh.json" },
      { code: "en", name: "English", language: "en-US" },
    ],
  },

  site: {
    url: "https://eikeitsu.github.io",
    name: "QSC-Battery 充电控制",
  },

  llms: {
    domain: "https://eikeitsu.github.io/QSC-Battery",
    title: "QSC-Battery Charge Control Documentation",
    description:
      "Documentation for QSC-Battery, an Android root charging control module for Magisk, KernelSU, and APatch.",
    full: {
      title: "QSC-Battery Full Documentation",
      description: "Complete Chinese and English documentation for QSC-Battery.",
    },
  },

  content: {
    experimental: {
      sqliteConnector: "native",
    },
    build: {
      markdown: {
        highlight: {
          langs: [
            "bash",
            "diff",
            "json",
            "js",
            "ts",
            "html",
            "css",
            "vue",
            "shell",
            "mdc",
            "md",
            "yaml",
            "ini",
            "rust",
            "c",
            "kotlin",
          ],
        },
      },
    },
  },

  nitro: {
    prerender: {
      routes: ["/zh", "/en"],
      crawlLinks: true,
    },
  },
});
