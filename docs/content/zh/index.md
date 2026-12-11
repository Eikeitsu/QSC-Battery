---
title: 充电控制 - 管好充电，少伤电池
description: 适用于 Magisk / KernelSU / APatch 的充电控制模块，支持电量与温度停充、可选电流控制、分级省电待机，配套 WebUI 与独立伴侣 APP。
---

::u-page-hero{class="bg-gradient-to-b from-emerald-50/70 via-white to-white dark:from-emerald-950/30 dark:via-stone-950 dark:to-stone-950"}
---

orientation: horizontal
---

#top
:hero-background

#headline
:::div{class="inline-flex items-center gap-3 mb-2"}
<img src="/icon-mark-light.png" alt="充电控制" class="w-12 h-12 rounded-xl shadow-md dark:hidden" />
<img src="/icon-mark.png" alt="充电控制" class="w-12 h-12 rounded-xl shadow-md hidden dark:block" />
<span class="text-sm font-medium text-primary">QSC-Battery · Android Root 充电控制</span>
:::

#title
管好充电，[少伤电池]{.text-primary}。

#description
适用于 **Magisk / KernelSU / APatch** 的 Android 充电控制模块。支持电量与温度停充、可选旁路供电与限流、分级省电待机，配套 WebUI、伴侣 APP 与快捷磁贴。

#links
:::u-button
---

to: /zh/guide/install
size: xl
trailing-icon: i-lucide-arrow-right
---

快速安装
:::

:::u-button
---

to: /zh/guide/features
color: neutral
variant: outline
size: xl
---

功能介绍
:::

:::u-button
---

icon: i-simple-icons-github
color: neutral
variant: ghost
size: xl
to: https://github.com/Eikeitsu/QSC-Battery
target: _blank
---

GitHub
:::

#default
:charge-policy-demo{lang="zh"}
::

::u-page-section{class="dark:bg-stone-950"}
#title
核心能力

#description
默认策略温和稳妥，进阶功能按需开启，兼顾电池健康与日常体验。

#features
:::u-page-feature
---

icon: i-lucide-battery-charging
to: /zh/guide/features
---

#title
电量与温度停充

#description
自定义停充与恢复电量、过热自动停充、定时段与按 App 停充；无线充电可单独设置策略。
:::

:::u-page-feature
---

icon: i-lucide-zap
to: /zh/guide/features
---

#title
可选电流控制

#description
安装时按需启用。支持旁路供电、慢充、温度阶梯限流、游戏限流与禁止 USB 低速充电，默认关闭。
:::

:::u-page-feature
---

icon: i-lucide-moon
to: /zh/interfaces/qscd
---

#title
省电待机

#description
未插电时自动进入日常/深度休眠与夜间省电，插拔充电器即时唤醒，尽量接近系统原生待机。
:::

:::u-page-feature
---

icon: i-lucide-layout-dashboard
to: /zh/interfaces/webui
---

#title
管理器内 WebUI

#description
在 KernelSU / APatch / WebUI-X 中开箱即用，实时查看电量曲线、状态诊断与全部开关。
:::

:::u-page-feature
---

icon: i-lucide-smartphone
to: /zh/interfaces/app
---

#title
伴侣 APP 与快捷磁贴

#description
原生 Android 应用与下拉控制中心磁贴，一键暂停模块或临时充满，配置与模块实时同步。
:::

:::u-page-feature
---

icon: i-lucide-terminal
to: /zh/interfaces/cli
---

#title
CLI 与自动化

#description
提供完整命令行接口，可与 Tasker、MacroDroid 或自定义快捷方式联动，按场景自动切换策略。
:::
::

::u-page-section{class="dark:bg-stone-950"}
#title
WebUI 界面预览

#description
在 KernelSU、APatch 或 WebUI-X 中开箱即用，告别手改配置文件。

#default
:webui-showcase{lang="zh"}
::

::u-page-section{class="dark:bg-gradient-to-b from-stone-950 to-stone-900"}
:::u-page-c-t-a
---

links: - label: 立即安装
to: '/zh/guide/install'
trailingIcon: i-lucide-arrow-right - label: 常见问题
to: '/zh/guide/faq'
variant: subtle
icon: i-lucide-circle-help
title: 准备好保护你的电池了吗？
description: 支持绝大多数主流 Android 机型，提供多种变体包，按需选择即可上手。
class: dark:bg-stone-950
---

:stars-bg
:::div{class="flex justify-center mt-6"}
<img src="/brand/qsc-battery-kawaii-logo.svg" alt="QSC-Battery Sticker" class="h-28 w-auto drop-shadow-md" />
:::
:::
::
