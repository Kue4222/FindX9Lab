# FindX9Lab v0.1 (OPPO Find X9 / HBP5)

An **Android Native** app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **`libsu 6.0.0`** for controlling **HBP5 Touch Sampling Rate** and **7 Pro Raw Tweak categories** on rooted **OPPO Find X9** devices, featuring a full **iOS Liquid Glass** UI.

> **Designed specifically for OPPO Find X9** — Tailored for **OPPO Find X9 (ColorOS / Dimensity / Synaptics S3910 / HBP5)** to deliver **full performance and maximum touch/frame efficiency**. Other rooted Android devices may only have partial compatibility.

> 📥 **Latest Release:** [GitHub Releases v0.1](https://github.com/Kue4222/FindX9Lab/releases/tag/v0.1)

## Features

### 1. Touch & Hz (Free / Root Tools)
- **Live Touch Sampling Rate Meter (No Root Required)** — Real-time Hz and peak Hz measurement with nanosecond precision and a **Rolling Number Counter**.
- **Automatic Root & HBP5 Detection** — Uses a persistent `libsu` root shell without blocking the UI, plus a raw `dump_features` viewer.
- **One-Tap / Sliding Boost Profiles (`RootCommand.kt`)** — **360 Hz** (`hz=6`), **288 Hz** (`hz=5`), **240 Hz** (`hz=4`), and **Reset** (`hz=0, smooth=1, game=0`).
- **Advanced HBP5 Tuning** — Adjust `smooth-level`, `sensitive-level`, and Keep-Alive interval with one-tap recommended defaults (`0 / 17 / 4s`).
- **Smart Keep-Alive Foreground Service** — Re-applies your selected profile while the screen is on and pauses automatically when the screen turns off.
- **Floating HBP5 Monitor (Overlay)** — Live pill over games (e.g., `360Hz • G:1 • S:0/17`), 100% touch-through by default, with an unlockable drag mode for repositioning.
- **Boot Auto-Start** — Restores your saved profile ~10 seconds after boot.

### 2. Pro Tweaks (All 7 Categories + Live Logs)
1. **Touch XML (HBP / Synaptics S3910)** — Native Kotlin XML patcher + RAM `mount --bind` + `touchdaemon` restart.
2. **Touch IRQ Affinity** — Auto-discovers touch IRQs from `/proc/interrupts` and binds to CPU `0–3` (`smp_affinity` `f` / `40` fallback + readback verification).
3. **InputFlinger & Logging Overhead** — Disables resampling (`resetprop`) and ColorOS background trackers/logs.
4. **SurfaceFlinger & Frame Pacing (120Hz Raw)** — Disables dynamic duration, Swappy, dejitter, backpressure, and configures 120Hz raw pacing.
5. **FPSGO (`mtk_fpsgo_v8`) Raw Mode** — Disables trace, minitop, rescue, RL, GCC, and QR scaling + `2.0 ms` dequeue bound.
6. **GPU 12-Core (`gpufreqv2` & GED)** — Clears GPU ceiling, enables native DVFS, and disables GED boost / OPP logs.
7. **VM & Network Low Latency** — Tunes kernel VM cache and TCP Low Latency + Fast Open.

### 3. UI & Rendering (iOS Liquid Glass Engine — 120Hz)
- **AGSL RuntimeShader Optical Lens (Android 13+ / API 33+)** with fallback for older devices.
- **Floating Liquid Glass Bottom Navigation Bar** — Frosted glass capsule with tap & 1:1 drag/scrub, Dual-Layer color split (gray/dark to accent blue), and icons.
- **Ambient Mesh / Aurora Background + Subtle Grain** for both **Dark Glass** and **Light Glass**.
- **True Backdrop Blur (API 31+)** + `1dp` directional specular bevel border.
- **Subtle Touch Glow** — Soft, faint neutral white light under touch/scroll.
- **Bilingual (TH / EN)** language switcher inside the app.

## Build & Sign
- **Debug APK:** `./gradlew assembleDebug` (automatically uses Google's official Test Rewarded Ad Unit ID).
- **Release APK:** `./gradlew assembleRelease` (uses production Ad Unit ID only, with AdMob ProGuard rules in `app/proguard-rules.pro`).

## Credits
- Built with **Gemini / Google Antigravity** (architecture, Kotlin/Jetpack Compose UI, AGSL Liquid Glass shaders, root tweak scripts, builds, and documentation).
- Maintained & published by **Kue4222**.

