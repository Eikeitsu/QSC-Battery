# Configuration

For daily use, we recommend changing settings in **WebUI** or the **Companion App** — changes are saved and applied automatically.

If you prefer the CLI or editing files directly, all config files live under `/data/adb/modules/QSC_Battery/`.

## Config Files Overview

| File                  | Purpose                                                     |
| --------------------- | ----------------------------------------------------------- |
| `config/config.conf`  | Level stop, temperature stop, wireless, per-app stop, chart |
| `config/power.conf`   | Power-saving profile, sleep, daemon, description, language  |
| `config/notify.conf`  | Charge notifications, quiet hours, low-battery guard        |
| `config/current.json` | Current control (present only if installed)                 |
| `data/device.profile` | Auto-detected device switch profile (no manual edit needed) |

### Main Switch (Soft Disable)

Pause the module without uninstalling (writes `data/module_off`) via any of:

- WebUI Overview / Companion App Home main switch
- Companion App Quick Settings tile
- CLI: `/data/adb/qsc/bin/qsc off` (`on` / `toggle`)
- Helper scripts in module root: `关闭充电控制.sh` / `打开充电控制.sh`

---

## `config.conf` (Charging Stop & Behavior)

### Level Stop

| Key                   | Default     | Description                                                           |
| --------------------- | ----------- | --------------------------------------------------------------------- |
| `power_stop`          | `100`       | Stop level (%); set `110` to disable level stop                       |
| `power_start`         | `95`        | Resume level (%), must be lower than `power_stop`                     |
| `power_stop_time`     | `3`         | Delay (seconds) before stopping (ignored when Stop when full is on)   |
| `charge_full`         | `0`         | `1` = Stop when full (active only when `power_stop=100`)              |
| `power_reset`         | `0`         | `1` = Auto unplug/replug (for devices needing replug for fast charge) |
| `power_stop_schedule` | (commented) | Multi-line `HH:MM-HH:MM` windows; empty = active all day              |
| `power_switch`        | (commented) | Custom charging switch node; overrides auto-detection                 |

::: tip
On HyperOS / some Redmi devices, keep at least a **10% gap** between `power_stop` and `power_start` to avoid rapid stop/resume cycling.
:::

### Temperature Stop

| Key                        | Default | Description                    |
| -------------------------- | ------- | ------------------------------ |
| `temperature_switch`       | `1`     | Temperature stop master switch |
| `temperature_switch_stop`  | `60`    | Stop temperature (°C)          |
| `temperature_switch_start` | `50`    | Resume temperature (°C)        |

### Other Behavior

| Key                    | Default     | Description                                                    |
| ---------------------- | ----------- | -------------------------------------------------------------- |
| `unplug_restore`       | `1`         | Resume charging on unplug (`1` = clear stop state; `0` = keep) |
| `compatibility_mode`   | `0`         | `1` = skip this module's current control                       |
| `charge_full_mode`     | `auto`      | Trickle detection: `auto` / `current` / `time`                 |
| `wireless_policy`      | `same`      | Wireless charging: `same` / `ignore`                           |
| `app_stop`             | `0`         | `1` = enable per-app stop                                      |
| `app_stop_list`        | (commented) | Comma-separated package names                                  |
| `history_enable`       | `1`         | `1` = sample charge chart while plugged in                     |
| `history_interval_sec` | `60`        | Chart sampling interval (seconds)                              |

---

## `power.conf` (Power Saving)

UI path: WebUI **Policy → Power saving** or Companion App **Policy → Advanced → Power saving**.

Unplugged sleep timeline:

1. **Daily sleep**: switches to lightweight mode immediately on unplug, waiting via `qscd`.
2. **Deep sleep (light)**: enters after continuous screen-off (`screen_off_enter_sec`, default 90s).
3. **Deep sleep (full)**: enters after further continuous screen-off (`deep_after_sec`, default 10 min); fallback interval stretches to hours (1h Balanced / 2h Aggressive) and **does not exit on screen-on**.
4. **Night mode** (on by default): enters full deep sleep immediately during the night window.

| Key                             | Default       | Description                                                       |
| ------------------------------- | ------------- | ----------------------------------------------------------------- |
| `power_saver`                   | `1`           | Power saving master switch                                        |
| `power_profile`                 | `balanced`    | `balanced` / `aggressive` / `custom`                              |
| `screen_off_saver`              | `1`           | Screen-off power saving                                           |
| `screen_off_enter_sec`          | `90`          | Seconds of screen-off before light deep sleep                     |
| `night_saver`                   | `1`           | Night power saving                                                |
| `night_schedule`                | `23:00-07:00` | Night window (supports overnight wrap, multi-line)                |
| `deep_idle_enable`              | `1`           | Full deep sleep switch                                            |
| `deep_after_sec`                | `600`         | Seconds of screen-off before full deep sleep                      |
| `deep_idle_sec`                 | `3600`        | Full deep sleep fallback interval (~1h Balanced / ~2h Aggressive) |
| `native_daemon` / `native_impl` | `1` / `rust`  | Event daemon (`rust` recommended; `c` lightweight fallback)       |
| `description_enable`            | `1`           | Dynamic manager description (on-demand refresh by default)        |
| `ui_locale`                     | `system`      | UI language: `system` / `zh-CN` / `en-US`                         |

---

## `notify.conf` (Notifications & Low-Battery Guard)

| Key                                | Default            | Description                                                   |
| ---------------------------------- | ------------------ | ------------------------------------------------------------- |
| `notify_charge_event`              | `0`                | Charge event notifications (stop / resume / fail)             |
| `notify_charge_kinds`              | `stop,resume,fail` | Enabled notification types                                    |
| `notify_quiet_schedule`            | (commented)        | Quiet hours (failure alerts still fire)                       |
| `notify_power_status`              | `0`                | Persistent power status notification (uses extra battery)     |
| `low_batt_warn`                    | `0`                | Low-battery warning level (`0` = off; suggested `15`)         |
| `low_batt_shutdown`                | `0`                | Auto-shutdown level (`0` = off; suggested `5`, below warning) |
| `low_batt_shutdown_delay_sec`      | `60`               | Shutdown countdown (seconds; cancelable by plugging in)       |
| `low_batt_shutdown_min_uptime_sec` | `900`              | Minimum uptime before auto-shutdown (default 15 min)          |
| `low_batt_temp_shutdown`           | `0`                | Overheat shutdown temp °C (`0` = off; suggested `55`)         |

---

## `current.json` (Current Control)

Present only when Current Control is selected during install. Best edited in WebUI or the Companion App.

| Key                        | Default | Description                                               |
| -------------------------- | ------- | --------------------------------------------------------- |
| `current_control`          | `0`     | Current control master switch                             |
| `bypass_enable`            | `0`     | Bypass charging switch                                    |
| `bypass_mode`              | `sim`   | `sim` (simulated) / `auto` (hardware) / `oplus` (OnePlus) |
| `usb_slow_block_enable`    | `0`     | Block USB / slow charging                                 |
| `usb_slow_block_min_level` | `10`    | Do not block slow ports below this battery level          |

---

## Advanced / Developer Notes

- **Low-level switch verification** (`config.conf`): `switch_verify_sec` (default `1`), `switch_batch_blind` (default `1`), `switch_hard_verify` (default `0`), `charge_full_wait_sec` (default `600`).
- **Power-saving tuning** (`power.conf`): `heartbeat_sec` (default `600`), `loop_interval_idle_sec` (default `90`), `loop_interval_idle_native_sec` (default `1800`), `desc_viewer_pkgs` (comma-separated extra manager package names).
- **Config hot-reload**: manual edits are detected via file `mtime`; WebUI and Companion App also touch `data/conf_reload_req` for immediate reload.
- **Language packs**: edit fragments under `i18n/locales/{locale}/`, then run `npm run sync:i18n`. Each end ships only its own scoped pack; `docs/public/i18n` keeps the full pack for remote refresh.
