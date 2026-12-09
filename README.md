# Global Sleep Overlay

A lightweight, zero-dependency Android 11+ utility that brings transparent PNG lockscreen overlays globally to **Onyx Boox** e-ink devices—not just inside a single reader app.

When the screen updates (debounced) or as the device enters sleep, an Android `AccessibilityService` captures the current screen, composites a transparent `.png` overlay from `/storage/emulated/0/SleepOverlay/` on top, and writes a single file atomically to `/storage/emulated/0/Pictures/sleep_overlay.png` for Boox's sleep screen (`onyx.action.SCREENSAVER`).

## Features

- **Global across all apps:** Works over launchers, NeoReader, third-party readers, browsers, and system screens.
- **No piling up of files:** Overwrites `/storage/emulated/0/Pictures/sleep_overlay.png` in place via `AtomicFile`.
- **Flexible overlay folder:** Defaults to `/storage/emulated/0/SleepOverlay/` (with `.nomedia` so raw transparent PNGs stay out of Gallery). Choose **Random from folder** or pick a specific PNG, import PNGs directly, or change the folder path.
- **Fit modes:** `Fill` (crop edges), `Fit` (show whole), `Center` (1:1), and `Stretch`.
- **E-ink friendly UI:** High-contrast black-on-white controls with zero animations.

## Supported E-Ink Models

Requires **Android 11 (API 30) or newer** (`AccessibilityService.takeScreenshot()`). Automatic sleep-screen handoff uses Boox's `onyx.action.SCREENSAVER` broadcast (`com.onyx`).

**Tested:**
- **Onyx Boox C69_M_STAR** (Star Education / Faust 5, Android 11, firmware `3.2.2-bridge`)

**Compatible Onyx Boox models (Android 11 / 12 / 13+):**
- **Poke series:** Poke 4 Lite, Poke 5
- **Leaf & Page series:** Leaf 2, Boox Page
- **Nova series:** Nova Air, Nova Air 2, Nova Air C
- **Note series:** Note 5, Note Air2, Note Air2 Plus, Note Air 3, Note Air 3 C, Note Air 4C, Note Air5 C
- **Tab series:** Tab Ultra, Tab Ultra C, Tab Ultra C Pro, Tab Mini C, Tab X C
- **Palma series:** Palma, Palma 2, Palma 2 Pro
- **Go series:** Go 6, Go Color 7 (Gen I & II), Go 10.3 (Gen I & II)

*(Other Android 11+ e-ink tablets such as Meebook or Bigme can also run the app to keep `/storage/emulated/0/Pictures/sleep_overlay.png` updated if their firmware supports selecting a custom sleep image in place.)*

## Setup

1. Install the APK (`./gradlew assembleDebug` or `adb install app-debug.apk`).
2. Put one or more transparent `.png` files into `/storage/emulated/0/SleepOverlay/` (or import them in the app via **Add Transparent PNG...**).
3. Grant **All Files Access** and enable **Global Sleep Overlay** in **Settings › Accessibility** (or via ADB):

```sh
adb shell appops set dev.sleepoverlay MANAGE_EXTERNAL_STORAGE allow
adb shell dumpsys deviceidle whitelist +dev.sleepoverlay
```

## Building & Testing

Requires JDK 17 and Android SDK (`platforms;android-35`):

```sh
./gradlew testDebugUnitTest assembleDebug
```
