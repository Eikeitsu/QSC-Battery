# Quick Settings Tiles

With the **Companion App** installed (Root granted + module installed), you can add Quick Settings tiles to your notification shade for one-tap control without opening the app or manager.

Tiles **never run in the background** — they only check status when visible in Quick Settings or when tapped.

## How to Add Tiles

1. Install the [Companion App](/en/interfaces/app) and grant Root permission.
2. Swipe down to open Quick Settings and tap the **Edit (pencil)** icon.
3. Find **Charge Control** or **Stop when full** in the available tiles list and drag them into your active panel.

::: tip
If a tile appears grayed out (unavailable), open the Companion App once to verify Root access and confirm the module is installed and enabled.
:::

## Built-in Tiles

### 1. Charge Control (Main Switch)

- **What it does**: pauses or resumes the entire Charge Control module (same as the Home main switch).
- **Best for**: temporarily charging without any restrictions, or pausing the module without disabling it in your manager and rebooting.
- **State**: active = running; inactive = paused.

### 2. Stop when full

- **What it does**: toggles the "Stop when full" (`charge_full`) feature.
- **Behavior**:
  - **Tap to turn ON**: automatically sets stop level to `100%` and enables `charge_full=1`, so the phone charges all the way through trickle charge before stopping.
  - **Tap to turn OFF**: disables `charge_full=0`.
- **Best for**: daily 80% stop users who want a one-tap full 100% charge before heading out.

---

## Creating Custom Tiles with the CLI

If you want extra one-tap tiles (such as switching 80% / 100% stop levels, toggling temperature stop, or switching power-saving profiles), you can pair `/data/adb/qsc/bin/qsc` with any third-party app that supports **custom Quick Settings tiles + Root shell commands** (e.g. **Tasker**, **MacroDroid**, **Quick Settings**, **Scene**).

### Example Commands

Create a custom tile in your tool of choice, set the action to run a Root shell command, and paste one of the snippets below:

#### 1. Toggle 80% / 100% Stop Threshold

```sh
cur=$(/data/adb/qsc/bin/qsc cfg get power_stop)
if [ "$cur" = "80" ]; then
  /data/adb/qsc/bin/qsc cfg set power_stop 100
  /data/adb/qsc/bin/qsc cfg set power_start 90
else
  /data/adb/qsc/bin/qsc cfg set power_stop 80
  /data/adb/qsc/bin/qsc cfg set power_start 70
fi
```

#### 2. Toggle Temperature Stop

```sh
cur=$(/data/adb/qsc/bin/qsc cfg get temperature_switch)
if [ "$cur" = "1" ]; then
  /data/adb/qsc/bin/qsc cfg set temperature_switch 0
else
  /data/adb/qsc/bin/qsc cfg set temperature_switch 1
fi
```

#### 3. Toggle Balanced / Aggressive Power Saving

```sh
cur=$(/data/adb/qsc/bin/qsc cfg get power_profile)
if [ "$cur" = "aggressive" ]; then
  /data/adb/qsc/bin/qsc cfg set power_profile balanced
else
  /data/adb/qsc/bin/qsc cfg set power_profile aggressive
fi
```

#### 4. Toggle Main Switch (Works Even Without the Companion App)

```sh
/data/adb/qsc/bin/qsc toggle
```

For more commands and config keys, see [CLI](/en/interfaces/cli) and [Configuration](/en/reference/config).
