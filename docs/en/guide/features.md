# Features

**Charge control** (repo QSC-Battery, module id `QSC_Battery`) runs on Magisk / KernelSU / APatch. The module service does the work; WebUI, companion app, and CLI only configure and observe.

## Components

| Piece                    | Role                                                                       |
| ------------------------ | -------------------------------------------------------------------------- |
| Magisk module            | Main loop: stop/resume decisions, nodes/current, logs, manager status text |
| WebUI (optional)         | Four tabs: Home / Config / Log / More                                      |
| Companion app (optional) | Compose client; may embed the module ZIP; no keep-alive service            |
| qscd (optional)          | Read-only `power_supply` uevent waiter                                     |
| CLI                      | `/data/adb/qsc/bin/qsc`                                                    |

## Stop charging

- **Level stop/resume** (`power_stop` / `power_start`; `110` disables level stop)
- **Delayed stop** and **stop after full** (`charge_full`, only when stop level = 100%)
- **Temperature stop/resume**
- **Schedules** and **foreground-app stop**
- **Wireless policy** (`same` vs `ignore` for wireless-only)
- **Auto replug**, **stop-only mode** (skip current control), **resume charging on unplug**

Write priority (simplified): user `power_switch` → MCA → preferred → scan → fallback. See [Configuration](/en/guide/config).

## Current control (optional at install)

File `config/current.json`, master switch off by default:

- Bypass charge (`sim` / `auto` / OnePlus system bypass)
- Slow charge, default current cap, thermal stair limits, game/FG limits
- Block PC / SDP slow charge above a battery floor (does not clear `usb/online`)

No thermal-file edits, no DTBO, no BAA patches.

## Power saving

Default `power_saver=1` in `config/power.conf`:

- Unplugged: skip full switch rounds when safe; qscd blocks on charge uevents
- Daily / deep idle tiers; night window can jump to full deep idle
- Exit idle on plug or opening the manager — not on screen-on alone

Not “zero power”: service/qscd still reside; the goal is fewer wakeups.

## Logs and charts

- Runtime log (`data/log.log`) may include `qsc_event=` markers for locale-stable WebUI sessions
- Charge events and optional history sampling for the home chart
