# Install & Upgrade

## Requirements

- A rooted Android device with **Magisk**, **KernelSU**, **APatch**, or a compatible module manager
- For **WebUI**: a manager that supports module WebUIs (KernelSU / SukiSU / APatch / MMRL / WebUI-X, etc.)
- For the **Companion App**: Android 8.0+ (`minSdk 26`)

## Which File Should I Download?

On [GitHub Releases](https://github.com/Eikeitsu/QSC-Battery/releases), most users only need one file:

> **`QSC-Battery_v<version>-full.zip`**

Flash it directly in your manager. It includes everything (WebUI, event daemons, and optional bundled Companion App). Your manager's built-in "Check update" also pulls this package.

Other release assets are optional and usually **not** needed separately:

| File                              | Best for                                                                   |
| --------------------------------- | -------------------------------------------------------------------------- |
| `QSC-Battery_v<version>-full.zip` | **Recommended default.** Ready out of the box with WebUI, app, and daemons |
| `QSC-Battery_v<version>-lite.zip` | Minimalists who only want core stop-charging scripts (no WebUI/app/daemon) |
| `QSC-Battery_v<version>-rust.zip` | Same as full, but bundles only the Rust event daemon                       |
| `QSC-Battery_v<version>-c.zip`    | Same as full, but bundles only the lighter C event daemon                  |
| `QSC-Battery_v<version>-sh.zip`   | No bundled daemon; download one later inside WebUI if needed               |
| `QSC-Battery_v<version>.apk`      | Standalone Companion App (already bundled in non-lite zips)                |
| `qscd-*` binaries                 | Standalone daemon binaries; regular users do not need to download manually |

::: tip
Packages with a `-debug` suffix are for testing only — do not use them for daily driving.
:::

## Installation Steps

1. Download **`QSC-Battery_v<version>-full.zip`**
2. Flash the zip in your module manager
3. During installation, use the volume keys to choose a mode (~20s timeout defaults to Default Install):
   - **Volume Up · Default Install (Recommended)**: installs all components; keeps core stop-charging settings if upgrading
   - **Volume Down · Custom Install**: choose WebUI, current control, Companion App, daemon, and config handling step by step
4. **Reboot** your device (reboot may be skipped if hot-update succeeds)
5. Open **WebUI** in your manager or the **Charge Control** app on your home screen to set your thresholds

## Upgrading & Config Handling

### Upgrading within the same series

- **Online update**: tap Update in your module manager or check for updates in the Companion App.
- **Settings**:
  - **Default Install** (or Volume Up / timeout): preserves core stop-charging thresholds and temperature settings; applies new default power-saving intervals so you get the latest standby optimizations.
  - **Volume Down**: resets all settings to the new defaults.
- If you previously tuned power-saving intervals, simply adjust them again under **Power saving** in WebUI or the app.

### Upgrading from legacy "QSC Quantitative Stop Charging"

This module's display name is **Charge Control** (module ID: `QSC_Battery`).

If an older legacy module (`QuantitativeStopCharging` or `QuantitativeStopCharging_switch`) is still installed, it will be **automatically uninstalled** without migrating old configs. Set your thresholds again after installing.

## Common Maintenance

### Manager Action Button

Tap the module's **Action** button in your manager for quick tools:

- **Volume Up** (or timeout): refresh module description status
- **Volume Down**: open troubleshooting menu — **Volume Up** generates a diagnostic report (`/sdcard/qsc_diagnose.txt`); **Volume Down** runs a switch test (charger must be plugged in)

### Pausing & Uninstalling

- **Pause temporarily**: no need to uninstall — toggle off the main switch in WebUI, the Companion App, or the Quick Settings tile.
- **Uninstall**: remove the module in your manager and reboot.

---

## Advanced / Developer Notes

- **Unattended install**: create `/data/adb/qsc/install_auto` or set `QSC_NONINTERACTIVE=1` to skip volume-key prompts with safe defaults (installs WebUI & current control, preserves core config, skips daemon download and APK install).
- **Event daemon (`qscd`)**: ships `arm64` / `armv7` binaries in Rust and C (pick one). Both are read-only `power_supply` uevent listeners and never write charging nodes. Other architectures fall back to shell-only mode cleanly.
- **Rebootless hot-update**: supported when upgrading via manager or Companion App; falls back to standard reboot update on failure. Temporary files under `/data/adb/qsc/` are cleaned up automatically.
