# Installation

## Requirements

- Magisk, KernelSU, APatch, or a compatible root solution
- WebUI needs a manager that hosts Magisk WebUI
- Companion app: Android 8+ (`minSdk 26`); Root to change policies

## Which package?

1. **Most users**: flash `QSC-Battery_v<version>-full.zip` (dual daemon + WebUI; optional embedded app).
2. **Smallest core**: `-lite.zip` (no WebUI / APK / daemon).
3. Standalone `*.apk` / `qscd-*` assets are usually unnecessary — install with the module or later from WebUI/app.

| ZIP          | Daemon    | WebUI | Embedded APK | Use when                                      |
| ------------ | --------- | ----- | ------------ | --------------------------------------------- |
| `…-full.zip` | Rust + C  | Yes   | Optional     | Default                                       |
| `…-rust.zip` | Rust only | Yes   | Yes          | Want threshold filter / native process detect |
| `…-c.zip`    | C only    | Yes   | Yes          | Smaller basic event wake                      |
| `…-sh.zip`   | None      | Yes   | Yes          | Install UI first; fetch daemon later          |
| `…-lite.zip` | None      | No    | No           | Scripts only                                  |

Rust and C are mutually exclusive. Daemons support **arm64 / armv7**.

## Steps

1. Download from [GitHub Releases](https://github.com/Eikeitsu/QSC-Battery/releases).
2. Flash in your module manager; keep defaults unless you need a special variant.
3. Reboot when asked (hot updates may skip reboot).
4. Open WebUI or the app; set stop/resume levels.

## Upgrades

- Normal updates keep config.
- Incompatible cutovers may force a clean reinstall (config cleared) — follow installer prompts.
- If charge flaps after upgrade: clear switch-test cache, delete `list_switch` / `device.profile`, reboot, or re-run switch test while plugged in.
