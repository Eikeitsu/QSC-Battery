# Companion App

Launcher name: **Charge Control** (package `com.qsc.battery`, Android 8.0+). Built with Kotlin and Jetpack Compose.

- **No background keep-alive**: the app only displays status, edits configs, checks updates, and manages themes. Actual stop-charging always runs inside the module.
- **Works standalone too**: even without the module installed, you can open the app to explore themes, check for updates, and download the module zip. Root + module are required to read/write charging settings.

## Installation

1. Flashing any non-lite module zip with **Default Install** automatically installs the bundled Companion App (selectable in Custom Install).
2. Alternatively, download `QSC-Battery_v<version>.apk` directly from [GitHub Releases](https://github.com/Eikeitsu/QSC-Battery/releases).
3. On first launch, grant **Root** (required for module control) and **Notification** permission (optional).

::: tip
Release builds use a fixed signing key. If you previously installed a debug build, uninstall it first before installing a release APK.
:::

## Main Features

| Section / Entry | Description                                                                                                              |
| --------------- | ------------------------------------------------------------------------------------------------------------------------ |
| Home            | Live charging status, one-tap main switch, quick access to active policies                                               |
| Policy          | Level & temperature stop; Advanced includes power saving, wireless, notifications, app stop, current control, and daemon |
| Activity        | Runtime logs and charge events, plus one-tap **Export logs zip** for bug reports                                         |
| More            | Themes & dynamic icon, update checker, profiles, troubleshooting, LSPosed panel, permissions                             |
| Quick Tiles     | Toggle **Charge Control** and **Stop when full** from Quick Settings — see [Quick Tiles](/en/guide/tiles)                |

### Themes & Dynamic Launcher Icon

- Supports Light, Dark, Pure Black AMOLED, and Material You dynamic colors with custom seed colors.
- **Dynamic launcher icon** (off by default): updates in ~10% battery steps with a lightning bolt while charging (Default / Ring styles). Refreshes only when opening the app or plugging/unplugging — no continuous battery drain.

### Independent Update Channels

The app checks updates independently for the **Module**, **App itself**, and **Event daemon (`qscd`)**, so updating the app never triggers a false module update prompt in Magisk.

## LSPosed Enhancement (Optional)

**All charging control features work completely fine without LSPosed.**

If you already use LSPosed, enabling this module and scoping **System Framework (`system`)** (one-tap request available under **More → LSPosed / XP**) and rebooting gives two nice quality-of-life improvements:

1. **Faster manager description refresh**: battery level in Magisk / KernelSU updates almost immediately when you open the manager.
2. **Assisted event wakeup**: helps the module react faster to plug/unplug, screen, and foreground app changes when `qscd` is unavailable.

::: info Note
Make sure **System Framework (`system`)** is checked (checking only `android` is not enough). The LSPosed hook only forwards status signals and **never writes charging nodes**.
:::

---

## Advanced / Developer Notes

- **Update manifests**:
  - Module: [update.json](https://eikeitsu.github.io/QSC-Battery/update.json)
  - Companion App: [app-update.json](https://eikeitsu.github.io/QSC-Battery/app-update.json)
  - Event daemon: [qscd/manifest.json](https://eikeitsu.github.io/QSC-Battery/qscd/manifest.json)
- **LSPosed diagnostics**: check the three-layer status and bus snapshot in **More → LSPosed / XP**, or inspect `adb logcat -s QscXp` / `sh /data/adb/modules/QSC_Battery/bin/xp_bus_check.sh`.
- **Building from source**: see [`apps/android/README.md`](https://github.com/Eikeitsu/QSC-Battery/blob/main/apps/android/README.md).
