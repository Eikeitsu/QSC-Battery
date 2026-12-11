# Event Daemon (qscd)

**`qscd`** is a lightweight, **read-only event listener** that pairs with the module. It never writes any charging switches or current nodes (all stop-charging actions stay in the module scripts). Its sole job is to listen silently for power events while unplugged — **minimal standby drain, instant wakeup on plug/unplug**.

## Why Install qscd?

- **Lower standby drain**: without `qscd`, the module has to poll periodically (~every 90s while unplugged) to check if a charger was connected. With `qscd`, the service sleeps until the kernel signals an event, using almost no CPU and never blocking Doze.
- **Instant response**: reacts immediately the moment you plug or unplug a charger.
- **Read-only & safe**: listens only to kernel `power_supply` uevents, holds no `wake_lock`, and never touches charging nodes.

::: tip
If you flashed **`-full.zip`**, `qscd` is already bundled and enabled automatically — no extra setup needed.
:::

## Rust vs. C — Which One Should I Pick?

`qscd` ships two implementations (pick one):

| Implementation | Highlights                                                               | Recommendation          |
| -------------- | ------------------------------------------------------------------------ | ----------------------- |
| **Rust**       | Adds **threshold event filtering**, native process detection & snapshots | **Recommended default** |
| **C**          | Smaller binary, minimal listener                                         | Lightweight fallback    |

## Managing qscd

### Option 1: WebUI or Companion App (Recommended)

Open WebUI **Policy → Event daemon** (or Companion App **Policy → Advanced → Event daemon**):

- Check live status, version, and active implementation (Rust / C)
- Download, update, switch between Rust and C, or uninstall with one tap
- Existing downloaded daemons are automatically preserved across module upgrades

### Option 2: CLI

```bash
# Check daemon status
/data/adb/qsc/bin/qsc daemon status

# Download or switch implementation (rust / c)
/data/adb/qsc/bin/qsc daemon install rust
```

## FAQ

### Does disabling qscd save battery?

**No — it actually uses more battery.** `qscd` sleeps on kernel events with near-zero overhead; disabling it forces the module back to periodic shell polling.

### What if my device is not arm64 or armv7?

Prebuilt binaries are provided for `arm64` and `armv7`. On other architectures, simply skip `qscd` — all core level and temperature stop features still work via the shell polling fallback.

---

## Advanced / Developer Notes

- **How it works**: listens to kernel `power_supply` uevents over `netlink` using bounded `poll` without holding a `wake_lock`. The Rust build adds `--wake-file` (for LSPosed bus wakeup), threshold filtering, and read-only `BatterySnapshot` diagnostics.
- **Update manifest**: [`qscd/manifest.json`](https://eikeitsu.github.io/QSC-Battery/qscd/manifest.json), independent from module zip updates.
- **Status file**: installed version is tracked in `/data/adb/modules/QSC_Battery/data/native_version` (read-only).
- **Standalone binaries**: `qscd-rust-arm64`, `qscd-rust-arm`, `qscd-c-arm64`, and `qscd-c-arm` on [GitHub Releases](https://github.com/Eikeitsu/QSC-Battery/releases) are only for manual offline replacement or troubleshooting.
