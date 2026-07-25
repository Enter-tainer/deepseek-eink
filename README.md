# DeepSeek E-Ink

An [LSPosed](https://github.com/LSPosed/LSPosed) module (libxposed API 102) that
adapts the **DeepSeek** Android app (`com.deepseek.chat`) for **e-ink tablets** —
turning its low-contrast, color-and-shadow UI into a clean high-contrast
black-and-white interface, collapsing the verbose chain-of-thought block, and
adding volume-key paging.

Built for, and tested on, a **Boox N10ProIII** (Android 14) against **DeepSeek
2.2.2** (version code 233). The obfuscated class signatures are pinned to that
version; the monochrome and volume-key hooks are more generic.

> **Note:** This module was written by **GLM-5.2** (Zhipu AI), driven
> interactively through Claude Code. See the commit history for the full
> development trace.

## Why

DeepSeek's app is designed for color LCD/OLED screens: tinted backgrounds, soft
shadows, blue accents, and a streaming chain-of-thought that constantly scrolls
the viewport. On an e-ink panel all of that becomes low-contrast flicker — hard
to read, and the incessant reflow during streaming is especially unpleasant on
a slow-refresh display. This module rewrites the rendering to suit e-ink:

- **Pure black & white UI.** Every paint color is quantized to black or white by
  luminance; large filled containers become white surfaces with a thin black
  outline; all strokes are forced black. Bitmap content (images, avatars) is
  left untouched.
- **No shadows.** Paint shadow layers, blur mask filters, View/RenderNode
  elevation, ambient/spot shadow colors, and Compose's `SimpleDropShadow`
  painter are all neutralized — shadows read as smudges on e-ink.
- **Chain-of-thought collapsed by default.** DeepSeek's "deep thinking" reasoning
  block streams inline and dominates the screen. The module forces it collapsed
  (showing just the "已思考（用时 N 秒）" header); tap to expand if you want to
  read it. Deep thinking itself still runs.
- **Volume-key paging.** Volume down/up dispatch a swipe gesture that pages
  down/up by one screen, instead of the default volume behavior.

## Screenshots

| Home | Chat (CoT collapsed) |
|------|----------------------|
| ![home](docs/screenshots/01-home.png) | ![chat](docs/screenshots/02-cot-collapsed.png) |

## How it works

The app is Jetpack Compose (its `AndroidCanvas`, `AndroidPaint` wrappers and the
`f34` color-conversion helper are hooked directly), so the hooks intercept paint
setup and draw calls rather than theme resources.

| File | Responsibility |
|------|----------------|
| `HookEntry.java` | Module entry point; lifecycle, light window, volume-key hook. |
| `MonochromeRenderer.java` | Paint color quantization, STROKE-force-black, large-fill outlining, shadow/elevation disabling, Compose drop-shadow painter disabling. |
| `ThinkingCollapse.java` | Hooks `h00.f` (the thinking-block expand-state getter, which reads `uo.e` — a Compose `SnapshotStateMap` with inverted semantics where `false` = expanded) to force the collapsed state. |
| `PageScroller.java` | Synthesizes a swipe gesture for volume-key paging. |
| `StreamPager.java` | Reserved seam. DeepSeek's streaming auto-follow is measure-driven (`firstVisibleItemOffset` grows as the answer item grows, with no scroll API to intercept); the per-token creep is addressed by collapsing the CoT block rather than throttling the list. |

### Obfuscated class map (DeepSeek 2.2.2)

| Obfuscated | Meaning |
|------------|---------|
| `hb` | Compose `AndroidCanvas` (backing `Canvas` in field `a`) |
| `qe` | Compose `AndroidPaint` (backing `Paint` in field `b`) |
| `ye` | Compose `AndroidPath` (backing `Path` in field `a`) |
| `f34` | Compose color conversions (`Z(ColorLong)` → ARGB) |
| `pq4` | `LazyListState` |
| `h00` | Thinking-block expand-state getter |
| `uo` | Chat message view-state (`uo.e` = expand-state map) |
| `mn2` | Compose drop-shadow painter |

## Requirements

- A rooted device with **LSPosed** (or Xposed) framework installed.
- **DeepSeek 2.2.2** (the hooks match this version's obfuscated names).
- An e-ink or any Android 8.0+ (minSdk 23) device.

## Build

Gradle 8.9, Android SDK 35 (compileSdk), Java 17:

```bash
export ANDROID_HOME=/path/to/Android/Sdk
gradle :app:assembleDebug
```

The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

## Install

1. Install the APK: `adb install -r app-debug.apk`
2. Open LSPosed Manager, enable the **DeepSeek E-Ink** module, and scope it to
   `com.deepseek.chat`.
3. Force-stop and reopen DeepSeek:
   `adb shell am force-stop com.deepseek.chat && adb shell am start -n com.deepseek.chat/.MainActivity`

Check the logcat tag `DeepSeekEInk` to confirm the hooks loaded:

```bash
adb logcat -s LSPosedFramework | grep DeepSeekEInk
```

## Status & caveats

- Verified working on the N10ProIII: monochrome rendering, shadow removal, CoT
  collapsed by default, volume-key paging.
- The CoT-collapse hook is blunt: it forces the collapsed state on every
  recompose, so a manually-expanded block will collapse again on the next
  recomposition. Acceptable for e-ink (you rarely want it expanded), but noted.
- Obfuscated class names break on DeepSeek version changes; re-map them from a
  fresh decompile if you update the app.

## License

MIT — see [LICENSE](LICENSE).
