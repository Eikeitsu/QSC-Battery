# Features

QSC-Battery is a root module for Magisk, KernelSU, and APatch. Its background service
controls charging; WebUI, the companion app, and CLI are configuration and monitoring
interfaces.

## Charge control

- Stop and resume charging at configurable battery levels
- Temperature-based stop and resume protection
- Optional schedules and foreground-app triggers
- Device-node discovery with a switch test for hardware validation
- Optional wake-lock and unplug-restore policies

## Optional current control

Current control is disabled by default and can provide simulated or hardware bypass,
slow charging, thermal current limits, USB slow-charge blocking, and game current limits.

## Power saving and observability

The service uses long idle waits and an optional native event daemon to reduce wakeups.
Runtime logs, charging history, diagnostics, and status summaries are available through
the supplied interfaces.

See the [complete Chinese feature guide](/guide/features) for all settings and behavior.
