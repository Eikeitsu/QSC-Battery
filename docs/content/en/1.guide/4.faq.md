# FAQ

Common questions organized by scenario. Use WebUI **Policy** or the Companion App to change settings; see [Configuration](/en/reference/config) for key details.

## Install & Upgrade

### Flashed the module, but nothing happens?

Check these 4 steps in order:

1. **Reboot once**: a reboot is required after the first install.
2. **Check the main switch**: open WebUI or the Companion App and make sure the Home switch is ON.
3. **Check thresholds**: make sure Stop level is not `110` (`110` disables level stop), and Resume level is lower than Stop level (keep a **≥ 10% gap** on Xiaomi/Redmi devices).
4. **Run a switch test while plugged in**: in WebUI (**Policy → Switches & cache**) or via the manager Action button (Volume Down → Volume Down). If logs report no valid switch found, generate `/sdcard/qsc_diagnose.txt` and open an issue.

### Will upgrading overwrite my settings?

- **Default Install** (or Volume Up / timeout): **preserves** core stop-charging and temperature settings, while applying new default power-saving intervals so you get the latest standby improvements.
- **Volume Down**: resets all settings to package defaults.
- Upgrading from very old "QSC Quantitative Stop Charging" modules does not migrate old configs.

### WebUI won't open or says no bridge detected?

WebUI requires a module manager with a Root WebUI bridge (KernelSU, SukiSU, APatch, MMRL, WebUI-X, etc.) and cannot run in a normal browser. If your manager does not support WebUI or you skipped it during install, either re-flash `-full.zip` with Default Install or use the [Companion App](/en/interfaces/app).

### I don't see "Current Control" in Policy?

Current Control is an opt-in install component. Re-flash the module and select it (included automatically in Default Install). Once installed, its main switch starts **OFF** by default — enable it when needed.

---

## Charging Stop & Devices {#charging-stop-and-devices}

### Is my phone supported?

No whitelist is required — the module detects charging nodes on your device automatically. Flash and test with a lower stop level to be sure. See [Supported Devices](/en/guide/devices).

### Shows "Charging" even when unplugged?

Some kernels misreport charging status. Recent releases cross-check actual port power signals instead of trusting status strings alone — update to the latest version.

### Xiaomi / HyperOS keeps stopping and resuming repeatedly?

Usually caused by the system charging service fighting the switch, or an unstable node. Try:

1. Keep a **≥ 10% gap** between Stop and Resume levels.
2. Tap **Clear cache** in WebUI (**Policy → Switches & cache**) and reboot so the module re-detects nodes.
3. Clear any custom switches and run a switch test while plugged in.

### Can I use this alongside other fast-charge or current-limiting modules?

Yes. Enable **Compatibility mode** under Stop behavior (or skip Current Control during install) so this module only handles level and temperature stop.

### Why doesn't fast charge trigger on the first plug-in?

Enable **Auto unplug/replug** under Stop behavior. It simulates one unplug/replug each time charging starts, specifically for devices that need a replug to negotiate fast charge (leave off if your device does not have this issue).

---

## Standby & Power Saving

### Does this module drain battery on standby? {#standby}

With default settings, **no — standby drain stays very close to native Android**:

- While unplugged, the module enters staged sleep (Daily sleep → Deep sleep), and the lightweight `qscd` daemon waits silently for plug/unplug events without blocking Doze.
- During deep sleep, **briefly turning on the screen for notifications does not break sleep** — only plugging/unplugging or opening the module manager wakes it immediately.

If standby drain feels higher than expected, check:

1. **Event daemon active**: use the **Rust `qscd`** bundled in `-full.zip` (check under WebUI **Policy → Event daemon**; disabling it uses more power).
2. **Power-saving profile**: make sure Power saving and **Night mode** are ON; switch to **Aggressive** if you want the tightest overnight drain.
3. **Turn off heavy extras**: keep "Persistent power status notification", diagnostic mode, and debug mode OFF.
4. **Optional**: disable "Dynamic description" if you don't need live battery numbers in your manager list.

### Battery percentage in the module manager lags behind?

**That is intentional for power saving.** The module avoids updating description numbers when nobody is viewing the manager, and refreshes immediately when you open Magisk / KernelSU (stop/unplug state changes still update right away). Pairing the Companion App with LSPosed (`system` scope) makes manager refreshes even faster.

---

## Interface & Other Features

### WebUI and Companion App show different settings?

Both read and write the exact same config files — whichever saved last wins. Pull to refresh on the other side to sync.

### Some labels in WebUI still show old names after updating?

WebUI caches remote language packs locally. Open WebUI **More → Language** and tap **Refresh language pack** to fetch the latest labels.

### Do low-battery warning and auto-shutdown use extra power?

No. Both are **OFF** by default with zero overhead. When enabled, low-battery shutdown only activates after ~15 minutes of uptime and can be canceled by plugging in during the countdown; overheat shutdown cancels automatically if temperature drops.

### Is LSPosed required for the Companion App?

**No.** Every charging, current-control, and power-saving feature works without LSPosed. Scoping **System Framework (`system`)** is purely optional for faster manager description refreshes.

---

## Advanced Troubleshooting (CLI)

To inspect overnight power-saving stats yourself (remember to turn diagnostic mode off afterward):

```bash
/data/adb/qsc/bin/qsc diagnostic on
# After standby / overnight:
/data/adb/qsc/bin/qsc stats
/data/adb/qsc/bin/qsc diagnostic off
```

See [CLI](/en/interfaces/cli) for all commands.
