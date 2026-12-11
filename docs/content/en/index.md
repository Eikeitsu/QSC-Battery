---
title: Charge Control - Manage charging, protect your battery
description: Root charging control module for Magisk / KernelSU / APatch with level & temperature stop, optional current control, idle power saving, WebUI, and Companion App.
---

::u-page-hero{class="bg-gradient-to-b from-emerald-50/70 via-white to-white dark:from-emerald-950/30 dark:via-stone-950 dark:to-stone-950"}
---

orientation: horizontal
---

#top
:hero-background

#headline
:::div{class="inline-flex items-center gap-3 mb-2"}
<img src="/icon-mark-light.png" alt="Charge Control" class="w-12 h-12 rounded-xl shadow-md dark:hidden" />
<img src="/icon-mark.png" alt="Charge Control" class="w-12 h-12 rounded-xl shadow-md hidden dark:block" />
<span class="text-sm font-medium text-primary">QSC-Battery · Android Root Charge Control</span>
:::

#title
Manage charging, [protect your battery]{.text-primary}.

#description
A Root charging control module for **Magisk / KernelSU / APatch**. Custom level & temperature stop, optional bypass & current limits, low-drain standby, plus WebUI, Companion App, and Quick Settings Tiles.

#links
:::u-button
---

to: /en/guide/install
size: xl
trailing-icon: i-lucide-arrow-right
---

Quick Install
:::

:::u-button
---

to: /en/guide/features
color: neutral
variant: outline
size: xl
---

Features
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
:charge-policy-demo{lang="en"}
::

::u-page-section{class="dark:bg-stone-950"}
#title
Key Capabilities

#description
Safe defaults out of the box, with advanced controls enabled only when you need them.

#features
:::u-page-feature
---

icon: i-lucide-battery-charging
to: /en/guide/features
---

#title
Level & Temperature Stop

#description
Custom stop/resume thresholds, overheat protection, scheduled windows, and per-app stop; wireless charging can follow its own policy.
:::

:::u-page-feature
---

icon: i-lucide-zap
to: /en/guide/features
---

#title
Optional Current Control

#description
Opt-in during installation. Supports bypass charging, slow charge, temperature current limits, game limits, and USB slow-charge blocking (off by default).
:::

:::u-page-feature
---

icon: i-lucide-moon
to: /en/interfaces/qscd
---

#title
Idle Power Saving

#description
Automatically enters daily/deep sleep and night mode while unplugged, wakes instantly on plug/unplug, and stays close to native standby drain.
:::

:::u-page-feature
---

icon: i-lucide-layout-dashboard
to: /en/interfaces/webui
---

#title
In-Manager WebUI

#description
Works inside KernelSU, APatch, and WebUI-X with live charging curves, status diagnostics, and full configuration.
:::

:::u-page-feature
---

icon: i-lucide-smartphone
to: /en/interfaces/app
---

#title
Companion App & QS Tiles

#description
Native Android app and Quick Settings tiles to pause the module or charge to 100% once — all synced in real time.
:::

:::u-page-feature
---

icon: i-lucide-terminal
to: /en/interfaces/cli
---

#title
CLI & Automation

#description
Full command-line interface for Tasker, MacroDroid, or custom shortcuts to switch policies automatically.
:::
::

::u-page-section{class="dark:bg-stone-950"}
#title
WebUI Preview

#description
Works out of the box inside KernelSU, APatch, or WebUI-X — no manual config editing required.

#default
:webui-showcase{lang="en"}
::

::u-page-section{class="dark:bg-gradient-to-b from-stone-950 to-stone-900"}
:::u-page-c-t-a
---

links: - label: Get Started
to: '/en/guide/install'
trailingIcon: i-lucide-arrow-right - label: Read FAQ
to: '/en/guide/faq'
variant: subtle
icon: i-lucide-circle-help
title: Ready to take control of your battery?
description: Works across most mainstream Android devices with multiple package variants to fit your setup.
class: dark:bg-stone-950
---

:stars-bg
:::div{class="flex justify-center mt-6"}
<img src="/brand/qsc-battery-kawaii-logo.svg" alt="QSC-Battery Sticker" class="h-28 w-auto drop-shadow-md" />
:::
:::
::
