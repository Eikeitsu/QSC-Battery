# FAQ

## Nothing happens after installation

Reboot once, confirm that the module and its soft switch are enabled, and inspect the
runtime log. With a charger connected, run the switch test from WebUI or:

```sh
/data/adb/qsc/bin/qsc test-switch
```

## Charging does not stop

Charge-control nodes vary by device. Connect power and run the switch test. If an upgrade
left stale detection data, remove `data/list_switch` and `data/device.profile`, then reboot
to detect the nodes again.

## Can I use another charging module too?

Enable compatibility mode or omit QSC-Battery's optional current-control component.
Avoid letting two modules write the same current or charging nodes.

## Where is the diagnostic report?

Run `/data/adb/qsc/bin/qsc diagnose`. The report is normally written to
`/sdcard/qsc_diagnose.txt`.

See the [complete Chinese FAQ](/guide/faq) for device-specific and power-saving guidance.
