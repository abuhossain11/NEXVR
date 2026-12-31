# NEXVR (N-E-X-V-R) — BatashVR-Faithful Mixed Reality & Spatial Cinema for Android

## NEXVR API & UPDATE LINKS

[![GitHub Repo](https://img.shields.io/badge/GitHub-abuhossain11%2FNEXVR-00D4FF?logo=github)](https://github.com/abuhossain11/NEXVR)
[![Latest Release](https://img.shields.io/github/v/release/abuhossain11/NEXVR?include_prereleases&color=7C3AED&label=Latest%20Release)](https://github.com/abuhossain11/NEXVR/releases/latest)
[![Android CI](https://img.shields.io/github/actions/workflow/status/abuhossain11/NEXVR/android-ci.yml?label=Android%20CI)](https://github.com/abuhossain11/NEXVR/actions/workflows/android-ci.yml)

| Resource | Endpoint / URL |
| --- | --- |
| **Main API Base URL** | [https://api.github.com/repos/abuhossain11/NEXVR](https://api.github.com/repos/abuhossain11/NEXVR) |
| **Update API URL** | [https://api.github.com/repos/abuhossain11/NEXVR/releases/latest](https://api.github.com/repos/abuhossain11/NEXVR/releases/latest) |
| **GitHub Repository URL** | [https://github.com/abuhossain11/NEXVR](https://github.com/abuhossain11/NEXVR) |
| **Latest Release URL** | [https://github.com/abuhossain11/NEXVR/releases/latest](https://github.com/abuhossain11/NEXVR/releases/latest) |
| **APK Download URL** | [https://github.com/abuhossain11/NEXVR/releases/latest/download/NEXVR-release.apk](https://github.com/abuhossain11/NEXVR/releases/latest/download/NEXVR-release.apk) |
| **Documentation URL** | [https://github.com/abuhossain11/NEXVR#readme](https://github.com/abuhossain11/NEXVR#readme) |

> Central API configuration lives in a single source file: [`ApiConfig.kt`](app/src/main/java/com/nexvr/app/config/ApiConfig.kt). Change `GITHUB_OWNER`, `GITHUB_REPO`, `API_BASE_URL`, or `UPDATE_API_URL` there without touching any other source files.

---

**NEXVR** is an independent Android Mixed Reality launcher, two-hand tracking workspace, and 360°/180°/3D spatial cinema application built in **Kotlin**, **Jetpack Compose**, **CameraX**, **MediaPipe Hand Landmarker**, **OpenGL ES 3.0**, **WebView**, and **Media3 ExoPlayer**.

It faithfully recreates the **BatashVR** spatial experience ([reference analysis](docs/REFERENCE_ANALYSIS.md)) while adding advanced hand-tracking stabilization, recessed comfort positioning, VR mini-games, an interactive 3D Marvel Hero showcase, multi-language support, and a built-in GitHub Releases SHA-256 self-updater.

---

## Core Capabilities

### 1. BatashVR-Faithful Interface & Dock
- **Top Status Bar**: NEXVR logo & wordmark, live clock, `L EYE` / `R EYE` (or `MONO`) indicators, `LH` / `RH` hand detection badges, FPS + inference latency (`ms`), update notification badge, `Menu`, and `VR Split` toggle.
- **Categorized Floating Launcher**: Dark translucent rounded surfaces with cyan/neon borders organized into **Work** (`Notes`, `Calculator`, `Script`, `Keyboard`, `Clock`), **Explore** (`Photo`, `Magnifier`, `Places`, `Games`, `Marvel 3D`), **Phone & System** (`Controls`, `Settings`, `Record`, `Updates`, `Tutorial`), and **Files & App** (`Files`, `Media`, `About`, `Exit`).
- **Bottom 7-Icon Dock**: `YouTube`, `Browser`, `Cinema`, `Clipboard`, `Translate`, `Apps`, `More`.
- **Signature Window Controls**: Floating `[X]` close, `[<]` back-to-menu, white `[=====]` drag bar, corner resize, and left-edge `+` / `-` viewing-distance buttons.

### 2. Rear-Camera Passthrough & Virtual Environments
- **Live Rear Camera (`CameraSelector.DEFAULT_BACK_CAMERA`)** via CameraX (`Preview` 16:9 + `ImageAnalysis` 16:9) rendered into both Left and Right eyes via OpenGL ES 3.0 (`MrPassthroughGlView`), with display rotation tracking for normal & reverse landscape headsets.
- **Virtual Environments (`Places`)**: Switch live between **My Room** (camera passthrough) and 8 procedural OpenGL ES 3.0 spaces (**Starry Night**, **Lake Sunrise**, **Sunset Coast**, **Cloudy Hills**, **Pink Dawn**, **Snowy Forest**, **Ocean Shore**, **Sky Mirror**) without leaving NEXVR.

### 3. On-Device Two-Hand Tracking & Gestures
- Bundled offline **MediaPipe `HandLandmarker`** (`app/src/main/assets/hand_landmarker.task`) tracking both **Left** and **Right** hands simultaneously (21 landmarks/hand, GPU delegate with CPU fallback).
- Aspect-matched 16:9 `ImageAnalysis` + double-buffered bitmap ring + pre-pinch cursor damping eliminate vertical misalignment, race jitter, and cursor slip during clicks.
- **Gestures**: Index pointing, pinch-to-click, pinch-and-hold scrolling, pinch-and-drag windows, two-hand pinch resize/reposition, and open-palm dwell (~450 ms) to toggle the menu.

### 4. Calibration & Settings
- **Screen Light** (live display brightness), **Camera Sleep During Film**, **Save Battery**, **Distance Between Lenses (IPD)**, **Screen to Lens Distance**, **Straightening Edges** (barrel distortion + strength), **Size of the Room** (recessed default `2.05 m`), **Text Sharpness**, **Language Selection** (`English`, `Banglish`, `বাংলা`, `Español`, `हिन्दी`, `العربية`), **Start VR with Headset** / **Use Without Headset**, **Interactive 2-Mark Lens Setup**, **Tutorial**, **About**, and live **Permission Status**.

### 5. Browser, Cinema Mode, Games, 3D Hero & Utilities
- **Browser & Apps**: Embedded WebView (`StereoscopicMirrorWebView` synced to both eyes) with URL bar, back/forward/reload, Google search, and YouTube; practical Android app launcher via `PackageManager`.
- **Cinema Mode**: Dark theater with 2D Flat, Curved Theater, 180°, and 360° (Mono, 3D SBS, 3D Top-Bottom). **Automatically hides the pointer dot and hand markers during movie playback**; tap or hold Open Palm to bring back controls.
- **Games & 3D Marvel Hero**: Two hand-controlled games (**Pulse Catch** & **Neon Target Strike**), plus an interactive **3D Spider-Hero Showcase** with pose toggle, wireframe mesh, angle presets, zoom, hand rotation, and **In Room** AR mode.

### 6. One-Time Install & In-App GitHub Releases Updater
- Checks `ApiConfig.UPDATE_API_URL` on launch (6-hour throttle) and on demand via **Updates**.
- Downloads the release APK with live progress, verifies **SHA-256** integrity, checks `canRequestPackageInstalls()`, and launches Android's `FileProvider` package installer while preserving all settings and data.
- Full release & signing guide: [`docs/RELEASE_AND_UPDATES.md`](docs/RELEASE_AND_UPDATES.md).

---

## Build & Test

```bash
gradle testDebugUnitTest --no-daemon
gradle assembleDebug --no-daemon
```

---

## Developer & Credits

- **Developer:** Abu Hossain Mahi
- **AI Development Assistance:** Antigravity, ChatGPT

---

## Reference & Attribution

- Reference concept, launcher layout, and calibration structure inspired by **Batash VR** by **P-Tanjim**: https://github.com/P-Tanjim/batash-vr
- NEXVR is built as an independent open-source Kotlin/Compose Android application with its own source code and branding under [abuhossain11/NEXVR](https://github.com/abuhossain11/NEXVR).
