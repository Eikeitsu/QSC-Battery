# FAQ

## Nothing happens after install

Reboot once, confirm the module and soft switch are on, then check the runtime log. While plugged in, run the switch test from Action / WebUI or:

```sh
/data/adb/qsc/bin/qsc test-switch
```

## Charging does not stop

Nodes vary by device. Plug in and run the switch test. After upgrades that flap charge, delete `data/list_switch` and `data/device.profile`, reboot, and re-probe.

## Can I use another charging module?

Enable **stop-only mode** (compatibility) or omit QSC’s optional current-control component. Avoid two modules writing the same current/charge nodes.

## Overnight settings

Typical: stop at 80–90% with a 5–10% resume gap. Enable temperature stop for gaming/navigation. Prefer stop-only mode if another limiter is installed.

## Where is the diagnostic report?

```sh
/data/adb/qsc/bin/qsc diagnose
```

Usually written to `/sdcard/qsc_diagnose.txt`. Action: volume down → up also generates it.

## Language stays Chinese / English looks wrong

Set language in WebUI Appearance or app More. Ensure `ui_locale` is `system` / `zh-CN` / `en-US`. Refresh the language pack if a remote update is available.

## Standby drain

Deep idle does not exit on screen-on; wake on plug or opening the manager. Check `qsc stats` and FAQ notes in the Chinese guide for profile defaults if you need exhaustive tables.
