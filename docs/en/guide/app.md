# Companion app

Optional Compose client (`minSdk 26`). It configures and observes the Magisk module; it does **not** run a background stop-charge service of its own.

## Capabilities

- Home / policy / log / more aligned with WebUI
- Language: System / zh-CN / en-US (same `ui_locale` + JSON packs under assets)
- Optional embedded module ZIP install console
- Quick Settings tiles for soft switch and stop-after-full
- Optional LSPosed module for live manager status / plug-edge assist (does not write charge nodes)

## Permissions

| Permission         | Why                                         |
| ------------------ | ------------------------------------------- |
| Root               | Read/write module config, live status, logs |
| Notifications      | Update / install results                    |
| LSPosed (optional) | System Framework scope only                 |

Without Root you can still change theme and check updates; charge policies stay unavailable.
