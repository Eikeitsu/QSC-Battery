# CLI

If you prefer a terminal, ADB, or automation scripts (such as when using `-lite.zip` without WebUI), use the built-in `qsc` CLI with Root (`su` or `adb shell su -c ...`).

```bash
/data/adb/qsc/bin/qsc help
/data/adb/qsc/bin/qsc status
```

## Common Commands

| Command / Alias                       | Description                                                |
| ------------------------------------- | ---------------------------------------------------------- |
| `help` / `-h`                         | List all commands                                          |
| `status` / `st`                       | Show current battery, temperature, stop, and daemon status |
| `on` / `off` / `toggle`               | Enable / pause / toggle the main switch                    |
| `config` / `cfg` `list`\|`get`\|`set` | View or update single-line config keys (`ls` = `list`)     |
| `log` `[lines]`                       | Show recent runtime log entries                            |
| `events` `[lines]`                    | Show recent charge events                                  |
| `diagnose` / `diag`                   | Generate diagnostic report (`/sdcard/qsc_diagnose.txt`)    |
| `test-switch` / `test`                | Test charging switch (**charger must be plugged in**)      |
| `detect`                              | Re-detect device charging node profile                     |
| `daemon …`                            | Inspect, start/stop, or switch `qscd`                      |
| `version` / `ver`                     | Show module version info                                   |

Mistyped subcommands automatically suggest the closest valid command.

## Examples

```bash
# Check current status
/data/adb/qsc/bin/qsc st

# Update stop and resume levels
/data/adb/qsc/bin/qsc cfg set power_stop 80
/data/adb/qsc/bin/qsc cfg set power_start 70

# Pause or resume the module
/data/adb/qsc/bin/qsc off
/data/adb/qsc/bin/qsc on

# Generate diagnostics / test switch while plugged in
/data/adb/qsc/bin/qsc diag
/data/adb/qsc/bin/qsc test
```

::: tip
For multi-line configs (such as `power_stop_schedule`), use WebUI / Companion App or edit `config.conf` directly.
:::

---

## Advanced / Developer Notes

- **Path choice**: placed at `/data/adb/qsc/bin/qsc` rather than mounting into `/system/bin`, avoiding extra Root exposure.
- **Diagnostics & power stats**:
  - `status --raw`: raw status fields
  - `stats` / `power-stats`: sleep summary and power-saving stats
  - `diagnostic on|off|status`: toggle diagnostic stats (turn off after testing)
  - `debug on|off|status`: toggle verbose debug logs (turn off after troubleshooting)
- **Underlying scripts** (`/data/adb/modules/QSC_Battery/`): `bin/qsc.sh`, `bin/diagnose.sh`, `bin/test_switch.sh`, `bin/detect_device.sh`, `bin/qscd_fetch.sh`, `打开充电控制.sh`, `关闭充电控制.sh`.
