# Features

**Charge Control** (`QSC_Battery`) runs on Magisk, KernelSU, and APatch. All charging control and power-saving logic runs inside the module service; **WebUI**, the **Companion App**, and the **CLI** are simply configuration and monitoring interfaces with no background keep-alive.

## 1. Level & Temperature Stop

The core features for extending battery lifespan and avoiding prolonged high-voltage or high-temperature charging:

- **Level stop**: set a stop level (e.g. 80%) and a resume level (e.g. 70%). Charging stops at the upper threshold and resumes once the battery drops to the lower threshold. Set stop level to `110` to disable level stop.
- **Temperature stop**: automatically pauses charging when battery temperature gets too high and resumes once it cools down. Not restricted by level-stop schedules.
- **Stop when full**: active only when stop level is `100%` and battery is at `100%`; waits for trickle charge to finish before stopping.
- **Stop delay**: waits a few seconds after reaching the threshold before stopping (inactive when "Stop when full" is enabled).
- **Scheduled stop**: define one or more time windows (e.g. `23:00-07:00`) during which level stop is active.
- **Per-app stop**: pause charging automatically while specified games or apps are in the foreground.
- **Wireless policy**: either follow wired rules (`same`) or ignore level/temperature/app stop while on wireless charging (`ignore`).
- **Resume charging on unplug** (on by default): immediately clears the stop state when unplugged; when off, the stop state persists until battery drops to the resume level.
- **Auto unplug/replug** (off by default): simulates one unplug/replug each time charging starts, for devices that fail to trigger fast charge on the first plug-in and require replugging.
- **Compatibility mode**: skips this module's current control and keeps only level/temperature stop, useful when running alongside other fast-charge or current-limiting modules.

## 2. Current Control (Opt-in on Install)

Available when "Current control" is selected during installation (main switch is off by default):

- **Bypass charging**: reduces battery cycling and heat while gaming or navigating on power. Supports three modes:
  - `sim`: lowers charging current close to 0
  - `auto`: uses the device's hardware bypass node
  - `oplus`: uses OnePlus system bypass settings (falls back to `sim` if unsupported)
- **Temperature current limit**: two-stage thermal throttling (**Stage 1 / Stage 2 limit**) that lowers charging current as temperature rises.
- **Game / foreground limit**: limits charging current while specified games or apps are active.
- **Slow charge & default cap**: set a custom daily slow-charge or default current cap.
- **Block USB / slow charging**: blocks low-speed ports (such as PC USB SDP) when battery is above a minimum threshold, while still allowing emergency charging when battery is low.

::: info Safety Note
This module **never** modifies system thermal files, patches the kernel, or flashes DTBO. It only uses standard charging interfaces exposed by the kernel.
:::

## 3. Idle Power Saving

Enabled by default to keep unplugged standby drain close to native levels:

- **Event-driven sleep**: once unplugged, the lightweight `qscd` daemon waits silently for plug/unplug events, waking immediately when a charger is connected while using almost no CPU at rest.
- **Staged sleep**:
  - **Daily sleep**: lightweight idle interval right after unplugging.
  - **Deep sleep**: after continuous screen-off (~90s for light stage, ~10 min for full stage), extends fallback intervals to hours and **does not exit on brief screen-on notifications**.
  - **Night mode** (on by default): enters full deep sleep immediately during your configured night window.
- **Profiles**: choose between **Balanced (default)**, **Aggressive**, and **Custom**.
- **On-demand description refresh**: the module manager's description updates battery level mainly when you open the manager, avoiding unnecessary disk writes during standby.

## 4. Logs, Charts & Low-Battery Guard

- **Charge charts & health trends**: records level and current while plugged in (zero sampling while unplugged) for viewing in WebUI.
- **Run logs & charge events**: tracks plug/unplug, stop, resume, and errors clearly.
- **Low-battery guard** (off by default): optional low-battery warning, auto-shutdown (with cancelable countdown), and overheat shutdown. Zero overhead when off.

## 5. Recommended Setups

| Scenario                        | Recommendation                                                       |
| ------------------------------- | -------------------------------------------------------------------- |
| Overnight charging              | Set stop level to `80%–90%`; keep Night mode enabled                 |
| Gaming / navigation on power    | Enable Temperature stop; optionally enable Bypass or Game limit      |
| Full charge before heading out  | Set stop level to `100%` (or tap the "Stop when full" Quick Tile)    |
| Alongside other current modules | Enable Compatibility mode, or skip Current control during install    |
| Minimum standby drain           | Use `-full.zip` so `qscd` is active, and pick the Aggressive profile |

## Next Steps

- [Install & Upgrade](/en/guide/install) — choosing a zip and flashing
- [WebUI Guide](/en/interfaces/webui) — configure inside your module manager
- [Companion App](/en/interfaces/app) — native app, themes, and Quick Tiles
- [Supported Devices](/en/guide/devices) — reference list and self-test steps

---

## Advanced / Developer Notes

Key paths (under `/data/adb/modules/QSC_Battery/`):

```text
config/config.conf      # Stop thresholds, temperature stop, wireless & app stop
config/power.conf       # Power-saving profiles, sleep, daemon & description
config/notify.conf      # Notifications & low-battery guard
config/current.json     # Current control (present only if installed)
data/log.log            # Runtime log
data/charge_events.log  # Charge event log
/data/adb/qsc/bin/qsc   # CLI entrypoint
```
