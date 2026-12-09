# Configuration

Prefer **WebUI** or the **companion app**. You can also use `bin/qsc.sh config` or edit files under `/data/adb/modules/QSC_Battery/`.

| File                  | Purpose                                                              |
| --------------------- | -------------------------------------------------------------------- |
| `config/config.conf`  | Stop/resume levels, temperature, wireless, app stop, history/chart   |
| `config/power.conf`   | Power-saving profile, idle sleeps, night window, daemon, live status |
| `config/notify.conf`  | Charge-event notifications and quiet hours                           |
| `config/current.json` | Current control (only if that component was installed)               |
| `data/device.profile` | Probe results (`preferred` stop switch, MCA hints, …)                |

`current.json` is parsed on-device with awk/sed (no `jq`). Repo sources may include `//` comments; packaging strips them to strict JSON.

## Soft switch

| How                         | Effect                                                           |
| --------------------------- | ---------------------------------------------------------------- |
| WebUI / app master switch   | Writes `data/module_off` and pauses logic                        |
| `qsc on` / `off` / `toggle` | Same                                                             |
| Shortcut scripts            | `打开充电控制.sh` / `关闭充电控制.sh` (legacy Chinese filenames) |

## Common `config.conf` keys

| Key                  | Default  | Meaning                                                                          |
| -------------------- | -------- | -------------------------------------------------------------------------------- |
| `power_stop`         | `100`    | Stop level; `110` disables level-based stop                                      |
| `power_start`        | `95`     | Resume level (must be below stop)                                                |
| `power_stop_time`    | `3`      | Delay (s) before stop; ignored when stop-after-full is on                        |
| `charge_full`        | `0`      | `1` = stop after full (requires `power_stop=100`)                                |
| `temperature_switch` | —        | Temperature stop enable                                                          |
| `ui_locale`          | `system` | `system` / `zh-CN` / `en-US` (shared with WebUI/app)                             |
| `compatibility_mode` | `0`      | Stop-only: skip current control when another limiter is present                  |
| `unplug_restore`     | `1`      | Resume charging right after unplug (`0` keeps the stop state until resume level) |
| `wireless_policy`    | `same`   | `ignore` = wireless-only skips level/temp/app stop                               |

Full tables and advanced keys: keep editing the Chinese [配置说明](/guide/config) as the exhaustive reference while this page covers day-to-day use.

## Developer notes

- Config writes should stay atomic (tmp → rename); avoid `sed -i` on Magisk paths.
- Language packs live in `i18n/` (repo). Each end ships only its own keys: the module gets `module/i18n` (shared + module), the Android app gets `assets/i18n` (shared + android), and the WebUI imports `i18n/scoped/webui` at build time. The full pack is published to `docs/public/i18n` for remote refresh. Edit fragments under `i18n/locales/{locale}/`, then `npm run sync:i18n`.
- Runtime logs may include `qsc_event=…` markers for WebUI session grouping across locales.
