# QSC-Battery Architecture

Engineering map for contributors. **Frozen runtime contracts** must not change without an explicit migration plan; this document also records naming and layout conventions for the monorepo.

## Frozen runtime contracts

Changing any of the following breaks upgrades for existing installs. Refactor source layout, build wiring, and file splits instead.

| Contract                        | Value / path                                                                             |
| ------------------------------- | ---------------------------------------------------------------------------------------- |
| Magisk module id                | `QSC_Battery`                                                                            |
| Install path                    | `/data/adb/modules/QSC_Battery`                                                          |
| Magisk entry filenames          | `module.prop`, `service.sh`, `customize.sh`, `uninstall.sh`, `action.sh`, `META-INF/...` |
| Runtime layout                  | `config/config.conf`, `data/*`, `bin/*`, `webroot/`                                      |
| Android applicationId / package | `com.qsc.battery`                                                                        |
| Release asset habit             | `QSC-Battery_v*`                                                                         |
| Update / Pages URLs             | existing `update.json` / `app-update.json` / Pages channels                              |

Persisted config keys are `snake_case`. Magisk id / APP package / Magisk entry filenames stay frozen.

**Clean reinstall cutover (one-shot):** first post-cutover `versionCode` is `2026091701` (`QSC_CLEAN_CUTOVER_CODE` in [`module/install/migrate.sh`](module/install/migrate.sh)). Installing over an older `QSC_Battery` deletes `/data/adb/modules/QSC_Battery` and external `/data/adb/qsc` (same as a fresh install). Does **not** run `uninstall.sh` and never touches `modules_update` (that path is the live extract during install). Later updates use normal merge / hot update.

Optional CI guard: grep workflows / PR checks should fail if `id=QSC_Battery` or `applicationId = "com.qsc.battery"` drift accidentally.

## Top-level layout

```text
QSC-Battery/
  apps/
    webui/              # Vue 3 + Vite WebUI → builds into module/webroot
    android/            # Companion APP (Compose); Gradle project root
  module/               # Magisk delivery surface (stable entry names)
    bin/ lib/ config/ webroot/ META-INF/
    module.prop service.sh customize.sh uninstall.sh action.sh ...
  native/
    qscd-rust/          # Event waiter (Rust) → module bin qscd-arm64|arm
    qscd-c/             # Event waiter (C) → module bin qscdc-arm64|arm
    qsc-cli/            # Optional native CLI
  tooling/
    scripts/
      build/ package/ release/ test/   # grouped by concern (legacy flat names still OK via path)
      dev/                             # one-shot splitters / audits — never ship in module/
    qsc-api-worker/     # Cloudflare Worker (device-db report / preset / i18n)
    BUILD.md RELEASE.md
  docs/                 # VitePress user docs → GitHub Pages
  archives/
  .github/
  changelog.md
  package.json
  ARCHITECTURE.md
  README.md
```

- Keep `module/` at the top level for Magisk contributor familiarity.
- Use `apps/` for multi-client products (WebUI + Android).
- Do **not** invent a shared Kotlin/Vue runtime package.
- Do **not** put Node one-shot scripts under `module/`; keep them in `tooling/scripts/dev/`.

```mermaid
flowchart TB
  subgraph frozen [FrozenContracts]
    MagiskId[QSC_Battery]
    Entries[service_customize_webroot]
    AppId[com.qsc.battery]
  end
  subgraph src [SourceLayout]
    Apps[apps_webui_android]
    Mod[module]
    Nat[native]
    Tools[tooling]
  end
  Apps -->|build| Entries
  Nat -->|bins| Mod
  Tools -->|package| Mod
```

## Naming conventions

| Area             | Convention                                                                                   |
| ---------------- | -------------------------------------------------------------------------------------------- |
| Tooling scripts  | kebab-case for Node/shell (`build-web.mjs`); **Python modules stay snake_case** (importable) |
| Vue / TypeScript | PascalCase components, camelCase functions                                                   |
| Kotlin           | Android official style + Compose PascalCase `@Composable`                                    |
| Shell helpers    | `qsc_*` function prefix; Magisk entry script names frozen                                    |
| Config keys      | `snake_case`                                                                                 |
| Data markers     | clear names (`module_off`)                                                                   |
| Daemon artifacts | see table below — do not invent parallel names                                               |

Pre-cutover installs are wiped once at Magisk install when `versionCode < 2026091701` (see `qsc_wipe_incompatible_module`). No runtime key dual-read.

Enforce on **new / touched** code; Magisk id / APP package remain frozen.

## Daemon name mapping

| Role           | Source directory    | On-module binary habit                                | CI / release asset habit            |
| -------------- | ------------------- | ----------------------------------------------------- | ----------------------------------- |
| Rust waiter    | `native/qscd-rust/` | `qscd-arm64`, `qscd-arm` (active symlink/copy `qscd`) | `qscd-rust-*` / rust channel assets |
| C waiter       | `native/qscd-c/`    | `qscdc-arm64`, `qscdc-arm` (active `qscdc`)           | `qscd-c-*` / c channel assets       |
| Shell fallback | (module scripts)    | no separate daemon bin                                | `native=sh` / lite packaging        |

Rust and C implementations share CLI surface and exit codes; Magisk install may offer either. WebUI / APP talk to module helpers (`qscd_fetch.sh`), not to crate paths.

## Oversized source guidance

Prefer business source files under ~500 lines (harder ceiling ~800). Generated assets and long switch-node lists may exceed that. Prefer thin Magisk entry scripts that `source` domain libs under `module/bin/lib/` (and `module/install/` for customize fragments).

## Module shell layout

Stable **aggregator** entries under `module/bin/lib/` `source` domain siblings (do not expand Magisk root scripts for this):

| Aggregator       | Role                          | Example siblings                                                                                                       |
| ---------------- | ----------------------------- | ---------------------------------------------------------------------------------------------------------------------- |
| `charge.sh`      | Stop / restore / switch write | `charge_write.sh` → `charge_switch_write.sh`, `charge_mca.sh`, …                                                       |
| `current.sh`     | Current / bypass / USB gate   | `current_limits.sh`, `current_bypass.sh`, `bypass_oplus.sh`, `usb_slow_block.sh`, `current_apply.sh`                   |
| `power_saver.sh` | Idle wait / plugged / decide  | `power_policy.sh` → `power_policy_scene.sh`; `power_saver_idle.sh` → `power_saver_native.sh`, `power_saver_xp_edge.sh` |
| `hot_update.sh`  | Hot update apply / verify     | `hot_update_txn.sh` → `hot_update_txn_prep.sh`, `hot_update_verify.sh`, …                                              |

**Packaging:** [`tooling/scripts/package-module.mjs`](tooling/scripts/package-module.mjs) `listLibScripts()` copies every **top-level** `module/bin/lib/*.sh` into the Magisk zip (not recursive). Keep runtime libs flat under `bin/lib/`; if you introduce subdirectories, update packaging in the same change.

## Versioning policy

- **Module display version** (`module.prop` `version=`): release stamp / CI stamp owns this (date-aligned display + `versionCode`).
- **Root `package.json` `version`**: npm metadata only; sync from `module.prop` via `node tooling/scripts/sync-package-version.mjs` when cutting a release (maps `2026.09.16` → `20260916.0.0`). Do not hand-edit drift.
- **APP `versionName` / `versionCode`**: Gradle properties / packaging scripts; same date-aligned `versionCode` policy as module where applicable.

## Debug / packaging hygiene

- Debug-only scripts and `package:module:debug` stay out of the default contributor “happy path” docs; primary commands are `build:web`, `build:module`, `package:module`, `check`.
- Do not ship debug-only helpers into user-facing Magisk zips unless explicitly selected by a packaging flag.
- One-shot splitters / audits live only under `tooling/scripts/dev/`; never leave `.mjs` under `module/bin/`.

## Where to start

| Want…                         | Go to…                                                                                                                        |
| ----------------------------- | ----------------------------------------------------------------------------------------------------------------------------- |
| Magisk install / boot loop    | `module/customize.sh`, `module/service.sh`                                                                                    |
| Stop-charge / current / saver | `module/bin/qsc_switch.sh`, `module/bin/lib/` (aggregators above)                                                             |
| WebUI                         | `apps/webui/`                                                                                                                 |
| Companion APP                 | `apps/android/` — charge UI `ui/design/charge/ChargeHero*.kt`; XP `xposed/` (`QscXpConsts`, `QscXpPlugProbe`, `QscXpReflect`) |
| QSC API Worker                | `tooling/qsc-api-worker/src/`                                                                                                 |
| qscd build                    | `native/qscd-rust/`, `native/qscd-c/`, `tooling/scripts/build-native*.mjs`                                                    |
| Release / CI                  | `tooling/RELEASE.md`, `.github/workflows/`                                                                                    |
