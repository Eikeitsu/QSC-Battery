---
name: kernelsu-webui
description: >
  Develop KernelSU module WebUIs using the `kernelsu-alt` JavaScript/TypeScript bridge.
  Use this skill whenever building, editing, styling, or debugging a KernelSU or APatch
  module WebUI — including running root shell commands (`exec`/`spawn`), handling
  edge-to-edge safe-area insets (`/internal/insets.css`), applying Material 3 Monet dynamic
  colors (`/internal/colors.css`), listing installed apps or rendering `ksu://icon/` app icons
  (`pm`), reading/writing large files (`io`), or handling file uploads and downloads in a
  WebUI. Do NOT use this skill for KernelSU kernel/C/Rust code or Android Manager Kotlin code.
---

# KernelSU Module WebUI Development

> **Scope:** This skill applies **only** to building and maintaining **KernelSU module WebUIs** (web frontends running inside KernelSU, APatch or other third-party KernelSU WebUI providers).

## 1. Install `kernelsu-alt`

First, check whether the project uses a Node.js package manager (`package.json`) or is a vanilla JS WebUI (plain HTML/JS/CSS) with no build system.

### With a Package Manager (`package.json`)

Check whether `kernelsu-alt` is already installed in the current project (inspect `package.json` or `node_modules/kernelsu-alt`).

If it is not installed yet, detect the package manager used by the project before installing so you don't mix lockfiles:

| Indicator in project                         | Install command         |
| -------------------------------------------- | ----------------------- |
| `pnpm-lock.yaml`                             | `pnpm add kernelsu-alt` |
| `yarn.lock`                                  | `yarn add kernelsu-alt` |
| `bun.lock` or `bun.lockb`                    | `bun add kernelsu-alt`  |
| `package-lock.json` (or default npm project) | `npm i kernelsu-alt`    |

Also check the `packageManager` field in `package.json` if multiple or no lockfiles exist.

### Without npm / Build System (Vanilla JS)

For simple vanilla JS WebUIs with no npm or build system, do **not** introduce a `package.json` or bundler just to use `kernelsu-alt`. `dist/index.mjs` is a self-contained ES module with zero dependencies — vendor it directly into the WebUI's assets/scripts directory (if not already present):

```sh
curl -sSL https://raw.githubusercontent.com/KOWX712/kernelsu-alt/master/dist/index.mjs -o <target/assets/path>/kernelsu.js
```

> Prefer saving with a `.js` extension (rather than `.mjs`) so Android WebView's asset loader always serves it with a JavaScript MIME type.

Load your entrypoint with `type="module"` and import via a relative path:

```html
<script type="module" src="./main.js"></script>
```

```js
import { exec, toast, isKsuWebui } from "./assets/kernelsu.js";
```

### Reading Exact API Details

Do not guess exact parameter types, return shapes, or edge-case behavior. Once `kernelsu-alt` is available, inspect it directly:

- **Package-manager project** (`node_modules/kernelsu-alt/`):
  - `node_modules/kernelsu-alt/README.md` — usage examples and API guide
  - `node_modules/kernelsu-alt/dist/index.d.ts` — TypeScript types and signatures
  - `node_modules/kernelsu-alt/dist/index.mjs` — exact runtime behavior and fallbacks
- **Vanilla JS project**: inspect the vendored `kernelsu.js` file directly (it includes JSDoc annotations and exact runtime fallbacks).

## 2. Check User Preferences Before Styling

Before writing styles, ask the user whether they want:

- **Monet theming** — inherit Material 3 dynamic colors from KernelSU Manager for a native, consistent look (see [Monet Dynamic Colors](#monet-dynamic-colors-material-3)), or
- **Custom theming** — use their own color palette (skip the Monet section).

## 3. `kernelsu-alt` API Overview

All APIs are ESM named exports from `'kernelsu-alt'` (or from the relative path to your vendored file in a no-npm project). For full signatures and options, read `node_modules/kernelsu-alt/` or the vendored file.

- **`isKsuWebui()`** — Returns `boolean` indicating whether the global `ksu` WebUI bridge exists. Useful for providing mock/fallback behavior when previewing the UI in a regular desktop browser.
- **`exec(command, options?)`** — Runs a root shell command and resolves `{ errno, stdout, stderr }`. Supports `{ cwd, env }`. **Blocking** (see below).
- **`spawn(command, args?, options?)`** — Spawns a non-blocking root shell `ChildProcess` (`stdout`/`stderr` streams with `.on('data', ...)`, plus `'exit'` and `'error'` events). Accepts `spawn(cmd, options)` when no args are needed.
- **`fullScreen(isFullScreen)`** — Requests the WebView to enter or exit fullscreen mode.
- **`enableEdgeToEdge(isEnable)`** _(replaces deprecated `enableInsets`)_ — Requests edge-to-edge mode (`padding` set to `0` vs. system bar insets). Automatically enabled when `/internal/insets.css` is loaded.
- **`toast(message)`** — Displays a native Android toast (falls back to `console.log` outside WebUI).
- **`exit()`** — Closes the WebUI window.
- **`pm`** _(replaces deprecated top-level `listPackages` & `getPackagesInfo`)_ — Multi-user-aware package manager helpers:
  - `pm.support` (`boolean`), `pm.version` (`number`)
  - `pm.listPackages(type?)` (`'user' | 'system' | 'all'`, deduplicated across users)
  - `pm.getPackagesInfo(packages)` (returns per-UID entries with `userId`, or `{ packageName, error }`; falls back automatically on older managers)
- **`io`** — `java.io`-style root filesystem interface backed by `libsu`:
  - `io.support` (`boolean`), `io.version` (`number`)
  - `io.File(path)`, `io.FileInputStream()`, `io.FileOutputStream()`, `io.RandomAccessFile()`

## 4. Runtime Caveats & Best Practices

### `exec` vs. `spawn` (Avoid Freezing the UI)

`exec` is **blocking**: while a command runs, the WebUI screen freezes until the shell returns.

- Use **`exec`** for short-lived commands or any inline shell script that contains quotes, variables, pipes, or newlines.
- Use **`spawn`** for long-running commands with simple arguments (e.g. `spawn("sh", ["/path/to/script.sh"])` or `spawn("pm", ["list", "packages"])`) or streaming output.
- **Cross-manager `spawn` caveats (APatch / FolkPatch / older KSU):**
  - Do **not** pass arbitrary inline scripts via `spawn("sh", ["-c", script])`. Many managers' `WebViewInterface.spawn` join `command` and `args` into a single shell string without proper escaping, which breaks scripts containing quotes, `$VAR`, or newlines. For inline scripts, use `exec(script)` or invoke a standalone script file.
  - `stdout.on("data", chunk)` / `stderr.on("data", chunk)` are delivered line-by-line **without** trailing `\n` in `libsu`. Append `\n` (or collect into an array and `.join("\n")`) instead of `stdout += chunk`.

### Edge-to-Edge & Safe-Area Insets

Edge-to-edge mode (`enableEdgeToEdge`) is enabled automatically whenever the WebUI requests `/internal/insets.css`:

```css
@import url("https://mui.kernelsu.org/internal/insets.css");
```

Example response injected by the WebUI runtime:

```css
:root {
  --safe-area-inset-top: 32px;
  --safe-area-inset-right: 0px;
  --safe-area-inset-bottom: 16px;
  --safe-area-inset-left: 0px;
  --window-inset-top: var(--safe-area-inset-top, 0px);
  --window-inset-bottom: var(--safe-area-inset-bottom, 0px);
  --window-inset-left: var(--safe-area-inset-left, 0px);
  --window-inset-right: var(--safe-area-inset-right, 0px);
  --f7-safe-area-top: var(--window-inset-top, 0px) !important;
  --f7-safe-area-bottom: var(--window-inset-bottom, 0px) !important;
  --f7-safe-area-left: var(--window-inset-left, 0px) !important;
  --f7-safe-area-right: var(--window-inset-right, 0px) !important;
}
```

Not all KernelSU WebUI runtimes provide inset values (such as older versions or third-party WebUI providers). Define your own fallback variables in `:root`:

```css
:root {
  --top-inset: var(--safe-area-inset-top, 0px);
  --bottom-inset: var(--window-inset-bottom, 0px);
}
```

Apply these insets to every element that can collide with system bars — both static edge elements (headers, top app bars, nav rails, bottom bars) and floating elements (toasts, snackbars, FABs):

```css
.header {
  /* Without the inset, the header overlaps the status bar */
  padding-top: calc(12px + var(--top-inset));
}
```

### Monet Dynamic Colors (Material 3)

_(Skip this section if the user chose custom theming.)_

KernelSU Manager exposes Material 3 Monet tokens so module WebUIs can match the Manager's dynamic theme:

```css
@import url("https://mui.kernelsu.org/internal/colors.css");
```

Example response injected by KernelSU Manager:

```css
:root {
  --primary: #495f8b;
  --onPrimary: #f9f8ff;
  --primaryContainer: #b3c9fc;
  --onPrimaryContainer: #2b426c;
  --inversePrimary: #b3c9fc;
  --secondary: #575f72;
  --onSecondary: #f9f8ff;
  --secondaryContainer: #dbe2f9;
  --onSecondaryContainer: #4a5264;
  --tertiary: #685781;
  --onTertiary: #fef7ff;
  --tertiaryContainer: #e4ceff;
  --onTertiaryContainer: #54436b;
  --background: #faf9fe;
  --onBackground: #2f323a;
  --surface: #faf9fe;
  --tonalSurface: #f1f1f8;
  --onSurface: #2f323a;
  --surfaceVariant: #e0e2ed;
  --onSurfaceVariant: #5c5f68;
  --surfaceTint: #495f8b;
  --inverseSurface: #0d0e12;
  --inverseOnSurface: #9c9ca2;
  --error: #a83836;
  --onError: #fff7f6;
  --errorContainer: #fa746f;
  --onErrorContainer: #6e0a12;
  --outline: #787a84;
  --outlineVariant: #afb1bc;
  --scrim: #000000;
  --surfaceBright: #faf9fe;
  --surfaceDim: #d8d9e4;
  --surfaceContainer: #ededf6;
  --surfaceContainerHigh: #e7e8f1;
  --surfaceContainerHighest: #e0e2ed;
  --surfaceContainerLow: #f3f3fa;
  --surfaceContainerLowest: #ffffff;
  --filledTonalButtonContentColor: #2b426c;
  --filledTonalButtonContainerColor: #dbe2f9;
  --filledTonalButtonDisabledContentColor: #5c5f68;
  --filledTonalButtonDisabledContainerColor: #e0e2ed;
  --filledCardContentColor: #2b426c;
  --filledCardContainerColor: #b3c9fc;
  --filledCardDisabledContentColor: #5c5f68;
  --filledCardDisabledContainerColor: #e0e2ed;
}
```

Because older KernelSU versions and some third-party WebUI providers do not provide Monet tokens, wrap them in your own `:root` theme variables with sensible fallbacks:

```css
:root {
  --md-sys-color-primary: var(--primary, #6750a4);
  --md-sys-color-on-primary: var(--onPrimary, #ffffff);
}

.fab {
  background-color: var(--md-sys-color-primary);
  color: var(--md-sys-color-on-primary);
}
```

### Package Manager, App Icons & Multi-User Support

- **App icons:** In addition to the `pm` API, KernelSU exposes app icons directly via a custom URI scheme:
  ```js
  img.src = `ksu://icon/${packageName}`;
  ```
  This works across all KernelSU WebUI runtimes that support package manager APIs, whether the runtime provides the legacy deprecated API or the new `pm` API.
- **Multi-user requirement:** `pm.listPackages` and `pm.getPackagesInfo` automatically fall back to the legacy deprecated API on older runtimes, **but the legacy API does not properly support Android multi-user** (it can return multiple apps colliding on the same UID / fail to distinguish user profiles). If the WebUI **requires multi-user support**, explicitly check `pm.support === true`; if it is `false`, prompt the user to update to a newer KernelSU WebUI provider that supports the new `pm` API.

### Root File I/O (`io` API)

The `io` interface is a `java.io`-like API built on `libsu`.

- General/small file operations can still be implemented via `exec`/`spawn`.
- Use `io.FileInputStream`, `io.FileOutputStream`, and `io.RandomAccessFile` for **large files**, because transferring large payloads through the WebUI shell bridge is too heavy.
- Because `io` is relatively new compared to older WebUI APIs, always gate usage with `io.support === true`. If `!io.support` — **or if `stream.write()` returns `false` / throws at runtime** (some managers expose `io` but fail on specific paths such as `/data/local/tmp`) — close the stream and fall back to a shell writer instead of returning failure immediately.

### Standard HTML File Upload & Download

Standard HTML file controls work directly inside KernelSU WebUI, with support depending on the WebUI provider version:

- **File upload:**
  ```html
  <input type="file" multiple accept=".jpg,.png" />
  ```
  Supported in most KernelSU WebUI providers and 100% supported in newer KernelSU WebUI runtimes.
- **Internal Blob download (≤ 10 MiB):**
  ```html
  <a download="blob.bin" href="blob:...">Download</a>
  <!-- e.g., link.href = URL.createObjectURL(blob) -->
  ```
  Supported in any KernelSU WebUI provider that implements the `io` API, **up to 10 MiB (`10 * 1024 * 1024` bytes)** — blobs within this limit are saved directly to Android's `Downloads` folder via the WebUI download bridge.
  - **Exceeding 10 MiB:** Do **not** rely on `<a download>` for blobs larger than 10 MiB. Instead, implement your own file saver using `io.FileOutputStream` (after checking `io.support === true`), writing base64-encoded chunks (e.g., 1–2 MiB per chunk to reduce WebView bridge overhead) directly to the destination path (such as `/sdcard/Download/<filename>`), then calling `flush(id)` and `close(id)`.
- **External URL download / open:**
  ```html
  <a download href="https://example.com/file.zip">Download</a>
  ```
  Supported in any KernelSU WebUI provider that implements the `io` API; external links are handed off to Android via `Intent.ACTION_VIEW`.
