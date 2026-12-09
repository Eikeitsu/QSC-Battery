# CLI

After install (needs Root):

```bash
/data/adb/qsc/bin/qsc help
/data/adb/qsc/bin/qsc status
```

Binaries live under `/data/adb/qsc/bin/` (not mounted into `system/bin`).

## Common commands

| Command                               | Purpose                          |
| ------------------------------------- | -------------------------------- |
| `help`                                | List commands                    |
| `status` / `st`                       | Status summary                   |
| `on` / `off` / `toggle`               | Soft switch (`data/module_off`)  |
| `config` / `cfg` `list`\|`get`\|`set` | Read/write config                |
| `log` `[n]`                           | Tail runtime log                 |
| `events` `[n]`                        | Tail charge events               |
| `stats`                               | Power-saving evidence            |
| `diagnose` / `diag`                   | Write `/sdcard/qsc_diagnose.txt` |
| `test-switch` / `test`                | Switch test (**plug in first**)  |
| `detect`                              | Re-probe device profile          |
| `daemon …`                            | Manage qscd                      |
| `version`                             | Version info                     |

## Examples

```bash
/data/adb/qsc/bin/qsc cfg set power_stop 80
/data/adb/qsc/bin/qsc cfg set power_start 70
/data/adb/qsc/bin/qsc diagnostic on
/data/adb/qsc/bin/qsc test   # while charging
```
