# WebUI

Bundled with non-`lite` packages. Open it from a module manager that supports Magisk WebUI (KernelSU / SukiSU / APatch / MMRL / WebUI-X, …).

## Pages

| Tab    | What you do                                                                   |
| ------ | ----------------------------------------------------------------------------- |
| Home   | Live status, chart, overnight tips                                            |
| Config | Stop/resume, temperature, current control, power policy, daemon               |
| Log    | Runtime / event logs; session grouping uses `qsc_event=` markers when present |
| More   | Language, theme, updates, adapt/report, troubleshooting export                |

## Language

Appearance → Language: System / 简体中文 / English. Preference is stored locally and written to `ui_locale` when the KSU bridge is available. Packs can refresh from the published `docs/public/i18n` mirror.

## Tips

- After upgrades, if charging flaps: Config → clear switch-test cache, reboot, or run Action switch test while plugged in.
- Current control is optional at install time; if missing, related cards stay hidden or warn.
