# Changelog

## 2026.12.09

> Regarding the recently added device adaptation requests: GitHub has received many issues lately, but some of these devices are already adapted. If you really need a device adaptation, please leave a comment under the corresponding device issue after submitting the request so you can communicate with the developers in time. So far we have received requests for more than 20 devices, but none of them have a real person commenting, so we cannot follow up on those device adaptations.
> Regarding bug reports: if the device is already adapted and only has a bug, please open an issue using the bug report template. This module is a full rewrite of the QuantitativeStopCharging_switch_magisk, so some bugs are unavoidable. The developers only have a Redmi K60 and a REDMI K90 Ultra for testing; data for other devices comes from community users.

- **i18n**: Multilingual support (zh-CN / en-US) across WebUI, companion app, and module scripts
- **Removed "Stop wakelock"** (`stop_hold_wakelock`): The new stop route on K90U and other new Xiaomi models does not need a wakelock. A wakelock also did not solve the Meizu issue, and on MCA devices `auto` blocked Doze while the screen was off. Any leftover kernel wakelock is released on install. The feature was originally added to address some Meizu problems, but without usable log files it never resolved them. Meizu users who run into problems, please report them on GitHub. So far there are only issues for two models, MEIZU 20/Pro, and without device diagnostics the adaptation cannot be completed.
- **Renamed "Restore nodes immediately when unplugged" to "Resume charging on unplug"**: label only, behavior unchanged.
- **Unified "Temperature control" and "Temp stop" as "Temperature stop"** (WebUI, strategy name, log badges, module logs): label only, behavior unchanged. This avoids confusion with system thermal control: this module does not touch any system thermal files.
- **WebUI optimization**: Standardized the WebUI code and improved page smoothness.

---

Earlier release notes are available in the [Chinese changelog](/reference/changelog) and [GitHub Releases](https://github.com/Eikeitsu/QSC-Battery/releases).
