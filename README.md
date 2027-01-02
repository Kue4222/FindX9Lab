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

## Device Compatibility

### 1. Confirmed Native HBP5 Architecture (`vendor-oplus-hardware-touch-V2-hbp5-service`)
Devices confirmed to ship `vendor-oplus-hardware-touch-V2-hbp5-service` in `/odm/bin/hw/` like **OPPO Find X9**, offering the best chance of working out of the box (especially models using `syna_tcm_v1` + Synaptics touch IC):
- **OPPO Find X9 Series (Dimensity 9500 / ColorOS 16–17)** — Primary target (full performance)
  - OPPO Find X9 (`CPH2797` / CN)
  - OPPO Find X9 Pro / Find X9s Pro / Find X9 Ultra
- **OnePlus Flagships (`SM8850` / Snapdragon 8 Elite Gen 5)**
  - OnePlus 15 (confirmed via [LineageOS `sm8850-common`](https://github.com/LineageOS/android_device_oneplus_sm8850-common/blob/lineage-24.0/extract-files.py) and [XDA crDroid](https://xdaforums.com/t/closed-rom-16-unofficial-crdroid-12-for-oneplus-15.4790391/page-3) to use `V2-hbp5-service` with `touchDaemon`)
  - OnePlus 15R (shared platform)
- **OnePlus Ace Series (`SM8750` / Snapdragon 8 Elite)**
  - OnePlus Ace 6 (CN, codename `ktm`) — confirmed via [LineageOS `oneplus_ktm`](https://github.com/LineageOS/android_device_oneplus_ktm/blob/lineage-24.0/extract-files.py) and [TWRP `oplus_sm87xx`](https://github.com/kmiit/twrp_device_oplus_sm87xx/issues/3) to use `V2-hbp5-service`

### 2. Shared Touch XML Structure (Potential / Driver Check Required)
Devices using Touch HAL V2 and reading `vnd_custom_config_main.xml` from `/data/vendor/touchconfig/` or `/data/vendor/touch/`, though the daemon version (e.g., standard `V2-service` or earlier HBP) or touch IC (e.g., Goodix instead of Synaptics) may differ:
- **OPPO Find X8 Series:** Find X8, Find X8 Pro, Find X8 Ultra (ColorOS 15–16)
- **OnePlus 13 & Ace 5 Series:** OnePlus 13, OnePlus 13R, OnePlus Ace 5 / Ace 5 Pro
- **Recent Realme GT Series:** e.g., Realme GT 7 Pro and flagship models running Realme UI 6.0 / 7.0+ (and future ColorOS 17-based builds)

> **Note:** On non-Find X9 devices, verify your touch daemon/XML paths and note that **Pro Tweaks** categories tuned for MediaTek Dimensity (`FPSGO v8`, `gpufreqv2`/GED) only apply to matching chipsets.

## Build & Sign
- **Debug APK:** `./gradlew assembleDebug`
- **Release APK:** `./gradlew assembleRelease` (v0.1 ships with **ads disabled** — all 7 Pro Tweaks are unlocked free during development).

## Credits
- Built with **Gemini / Google Antigravity** (architecture, Kotlin/Jetpack Compose UI, AGSL Liquid Glass shaders, root tweak scripts, builds, and documentation).
- Maintained & published by **Kue4222**.

