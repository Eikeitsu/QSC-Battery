# Devices

Charge-control nodes differ by OEM. The module probes switches into `data/list_switch` and may store a `preferred` path in `data/device.profile`.

## If stop fails on your phone

1. Plug in a charger.
2. Run Action volume-down → switch test, or `qsc test-switch`.
3. Or clear `data/list_switch` + `data/device.profile`, reboot, and let it re-probe.
4. Optionally submit an adapt request from WebUI/app (diagnostics + model identity).

## Notes

- Xiaomi / MCA / OnePlus / Pixel paths are covered in the Chinese [适配机型](/guide/devices) page with more detail.
- Never flash random DTBO or thermal mods for this module; it only writes charge-control / current nodes it can discover.
