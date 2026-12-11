# WebUI Guide

WebUI is the built-in visual interface that opens directly inside your module manager — no separate app required. It has four tabs: **Overview · Policy · Log · More**, with multiple themes and automatic light/dark mode.

## Preview

|                   Overview                   |                  Policy                  |
| :------------------------------------------: | :--------------------------------------: |
| ![Overview](/screenshots/webui-overview.png) | ![Policy](/screenshots/webui-config.png) |

|                Log                 |                 More                 |
| :--------------------------------: | :----------------------------------: |
| ![Log](/screenshots/webui-log.png) | ![More](/screenshots/webui-more.png) |

## How to Open

1. Choose **Default Install** when flashing (or select WebUI in Custom Install).
2. After rebooting, open a WebUI-capable manager (KernelSU, SukiSU, APatch, MMRL, WebUI-X, etc.), find **Charge Control**, and tap **WebUI / Open**.

::: warning Note
WebUI requires the Root shell bridge provided by a module manager and cannot work in a regular mobile browser. If your manager does not support WebUI, use the [Companion App](/en/interfaces/app) instead.
:::

## Four Tabs

### Overview

- Live battery level, temperature, and charging/stopped status
- One-tap main switch to pause or resume the module
- Summary of active policies
- Charge/discharge chart and battery health trends (with range selector and pull-to-refresh)

### Policy

All daily settings live here and generally take effect **immediately** after saving:

| Section          | What you can configure                                                                 |
| ---------------- | -------------------------------------------------------------------------------------- |
| Level stop       | Stop/resume thresholds, delay, scheduled windows, stop when full                       |
| Stop behavior    | Resume on unplug, auto unplug/replug, compatibility mode, notifications, quiet hours   |
| Temperature stop | Enable switch and stop/resume temperature thresholds                                   |
| Current control  | Bypass charging, slow charge, USB slow-charge block, temperature & game current limits |
| Power saving     | Balanced/Aggressive/Custom profiles, daily/deep sleep, night window                    |
| Switches & cache | Preferred/custom charging switch, one-tap switch test, clear node cache                |
| Advanced         | Wireless policy, per-app stop, chart sampling, dynamic description                     |
| Event daemon     | View `qscd` status; download, switch (Rust recommended), or remove the daemon          |

### Log

- **Run log**: filter by log level, group by charging session, or clear logs.
- **Charge events**: clean timeline of plug/unplug, stop, resume, and temperature stop events.

### More

- **Appearance & Language**: switch theme packs (Default / MD3 / MIUIX), dark mode, accent colors, and UI language (with online language pack refresh).
- **Profiles**: export or switch between multiple config presets.
- **Device archive & community presets**: manage your device profile or apply community-shared switch presets.
- **About**: version info, credits, and feedback links.

## Using WebUI Together with the Companion App

WebUI and the [Companion App](/en/interfaces/app) read and write the exact same module config files. You can use either one or both — whichever saves last takes effect immediately.
