# Supported Devices

## Will It Work on My Phone?

**Your phone does not need to be on a whitelist.** This module automatically detects charging control nodes exposed by your kernel. Many devices not listed below work right out of the box.

The table below comes from maintainer and community **real-world feedback for reference only**. Behavior can vary across ROM versions and custom kernels, so always **flash and test on your own device**.

## Quick Self-Test

1. Flash the module and reboot.
2. Open WebUI or the Companion App, temporarily set **Stop level** slightly below your current battery (e.g. set `65%` when at 70%) and **Resume level** a bit lower (e.g. `55%`).
3. Plug in the charger:
   - If charging stops (current drops to ~0 or status shows Stopped) and resumes after unplugging or dropping to the resume level, **your device is supported**.
4. If it does not stop charging:
   - **While plugged in**, run a switch test in WebUI (**Policy → Switches & cache**) or via the manager Action button (Volume Down → Volume Down).
   - Check **More → Community presets** in WebUI to see if a preset already exists for your model.
   - Still stuck? Generate a diagnostic report (Action: Volume Down → Volume Up; saved to `/sdcard/qsc_diagnose.txt`) and submit feedback.

## Reference Devices (Community Verified)

| Device              | Notes                                                                    |
| :------------------ | :----------------------------------------------------------------------- |
| Redmi K40           | Standard Qualcomm node, works out of the box                             |
| Redmi K50U          | Same as above                                                            |
| Redmi K60           | Standard Qualcomm node; use a recent release for accurate plug detection |
| Redmi K60 Pro       | Keep "Resume charging on unplug" enabled                                 |
| Redmi Note 12 Turbo | Standard Qualcomm node                                                   |
| Redmi K90 Ultra     | HyperOS MCA node; showing "Not charging" while stopped is normal         |
| Xiaomi 13           | Keep a ≥ 10% gap between stop and resume levels                          |
| Xiaomi 14           | Standard Qualcomm node; avoid manual conflicting nodes                   |
| Xiaomi 17 Pro       | HyperOS MCA / voting interface, auto-detected                            |
| OnePlus Ace 2 Pro   | ColorOS `mmi_charging_enable`, works out of the box                      |
| OnePlus 15 / 15T    | ColorOS node; use a recent release for improved plug & maintain handling |
| ROG Phone 7         | ASUS `asuslib` stop-charging node, verified                              |
| Pixel 7a            | Google Tensor charger interface, supported                               |

Not listed does not mean unsupported.

## Share Your Device Profile

Help other owners of your model by submitting your profile directly inside WebUI or the Companion App (**Device database**):

- **Auto report (optional)**: when consented, reports minimal device identity and charging node summary in the background (silently skipped if offline).
- **Submit adaptation**: one-tap submission; automatically runs a diagnostic first if no preferred switch has been tested yet.
- You can also open a "Device adaptation" issue on GitHub. Approved submissions are archived in [`device-db/`](https://github.com/Eikeitsu/QSC-Battery/tree/main/device-db).

For more troubleshooting, see [FAQ · Charging Stop & Devices](/en/guide/faq#charging-stop-and-devices).

---

## Advanced / Developer Notes: Common Kernel Switch ABIs

If your diagnostic report shows any of the following interfaces, the module generally matches them automatically:

| Node / ABI Pattern                                                                 | Common Device Families                  | Concept                                                    |
| :--------------------------------------------------------------------------------- | :-------------------------------------- | :--------------------------------------------------------- |
| `…/mca_*/handle_state` or `stop_handle_charge`                                     | Xiaomi / Redmi HyperOS (K90U, 17, etc.) | Write `1` stop / `0` resume; direct echo, no chmod         |
| `/sys/class/xm_power/charger/charge_interface/charge_enable` + `input_suspend`     | Some Xiaomi models (incl. 17 Pro)       | 3-token vote (`qsc all 0/1`, `micharge all 1/0`)           |
| `/sys/class/oplus_chg/…/mmi_charging_enable` or `/sys/devices/virtual/oplus_chg/…` | OnePlus / OPPO / realme (ColorOS)       | `0` stop / `1` resume; deduplicated across class & virtual |
| `/sys/class/asuslib/bypass_stop_charging` (and `smartchg_stop_charging`)           | ASUS ROG                                | `1` stop / `0` resume (verify with switch test)            |
| `qcom-battery` / `battery` `input_suspend`, `charging_suspend*`                    | Most Snapdragon devices                 | `1` stop / `0` resume (verify with switch test)            |
| `/sys/devices/platform/google,charger/charge_stop_level` (and `charge_disable`)    | Google Pixel / Tensor                   | Low level (e.g. `1`) to stop, `100` to resume              |
| `charge_behaviour` (`auto` / `inhibit-charge`)                                     | Standard kernel interface               | Final fallback                                             |

::: warning
Do not manually put `charge_control_limit` or `handle_stop_charging` into custom switches — they can conflict with system thermal or charging services.
:::
