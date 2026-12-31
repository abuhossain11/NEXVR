# NexVR — Spatial Mixed Reality, Cinema & VR Games for Android

[![GitHub Repo](https://img.shields.io/badge/GitHub-abuhossain11%2FNEXVR-00D4FF?logo=github)](https://github.com/abuhossain11/NEXVR)
[![Latest Release](https://img.shields.io/github/v/release/abuhossain11/NEXVR?include_prereleases&color=7C3AED&label=Latest%20Release)](https://github.com/abuhossain11/NEXVR/releases/latest)
[![Android CI](https://img.shields.io/github/actions/workflow/status/abuhossain11/NEXVR/android-ci.yml?label=Android%20CI)](https://github.com/abuhossain11/NEXVR/actions/workflows/android-ci.yml)

## NexVR API & Update Links

| Resource | URL |
| --- | --- |
| **GitHub Repository** | [https://github.com/abuhossain11/NEXVR](https://github.com/abuhossain11/NEXVR) |
| **Latest Release** | [https://github.com/abuhossain11/NEXVR/releases/latest](https://github.com/abuhossain11/NEXVR/releases/latest) |
| **APK Direct Download** | [https://github.com/abuhossain11/NEXVR/releases/latest/download/NEXVR-release.apk](https://github.com/abuhossain11/NEXVR/releases/latest/download/NEXVR-release.apk) |
| **Update API Endpoint** | [https://api.github.com/repos/abuhossain11/NEXVR/releases/latest](https://api.github.com/repos/abuhossain11/NEXVR/releases/latest) |

> Central update endpoints and developer constants are managed cleanly inside [`ApiConfig.kt`](app/src/main/java/com/nexvr/app/config/ApiConfig.kt).

---

**NexVR** is a standalone Android smartphone Mixed Reality launcher, hand-tracked spatial desktop, 3D movie theater cinema, and VR arcade built in **Kotlin**, **Jetpack Compose**, **OpenGL ES 3.0**, **CameraX**, **MediaPipe Hand Landmarker**, and **Media3 ExoPlayer**.

---

## Features

### 1. Core Spatial UI, Glassmorphic Dock & 360° Environments
- **Circular 360° Scene Picker:** Radial floating scene selector with 6 live OpenGL ES 3.0 360° environments (**Mountain Sunset**, **Snow Forest**, **Starry Night**, **Floating in Venice**, **Cloudy Hills**, **Mirror of the Sky**) around central **My Room** rear-camera passthrough, plus a **Start in a scene** toggle.
- **Floating Glassmorphic Bottom Dock:** Translucent rounded dock displaying live time, `REC` recording indicator, shortcuts (**Browser**, **Cinema**, **Games**, **Apps**, **More**), close button (`X`), and a bottom drag handle to reposition the dock.
- **Spatial Launcher & Phone Apps Drawer:** Floating 3D grid launcher plus searchable **Phone Apps** drawer with **Pinned**, **Recent**, and **Apps from the web** tabs, per-app pin button, and close button.

### 2. Hand Tracking, Reticle & Tabbed Settings
- **3D Hand Tracking & Fallback Interaction:** Real-time camera-based two-hand MediaPipe Hand Landmarker tracking (index tip `#8` cursor + thumb `#4`/index `#8` pinch click with anti-accidental open-hand guard), paired with a central Gaze Reticle and intentional **Volume Up / DPAD / Game Controller A** click fallback (auto dwell timer disabled by default to prevent unintended menu activations).
- **Synchronized Stereoscopic Mirror Display:** Both Left and Right eye viewports render from a single unified spatial Compose UI tree with hardware stereo horizontal convergence and lens distortion alignment so menus, tabs, games, and windows stay 100% synchronized without double vision or split-screen divergence.
- **Settings Tabs:**
  - **Screen and look:** *Screen light*, *Text sharpness*, *Soften the screen's pixels*, **Liquid glass** toggle, *Start in a scene*, Window Distance & Curve, Headset / Mono mode.
  - **Hand and click:** *Point with hand*, *Flashlight on* (real CameraX torch), *Gaze reticle visible*, *Auto dwell click when looking*, *Click with volume button*, *Open palm shows menu*, *Show real hand*.
  - **Mouse and controller**, **Lens** (IPD, convergence offset, screen-to-lens, edge straightening, 180° camera mount flip, 2-mark alignment wizard), **Battery and voice**, and **Language** (`English`, `Banglish`, `বাংলা`, `Español`, `हिन्दी`, `العربية`).

### 3. Curved Multi-Window System & Virtual Keyboard
- **Side-by-Side Curved Windows:** Open multiple apps (such as Browser + Notes) tiled cleanly side-by-side with 3D curved perspective.
- **Per-Window Side Controls:** Zoom In (`+`), Zoom Out (`-`), Scroll Up/Down, Drag/Move hand handle, Back (`<`), Recenter, Expand/Restore, and Close (`X`).
- **Curved Floating Virtual Keyboard:** 3D curved QWERTY & multi-language layout with dynamic word suggestions bar, voice mic dictation button, emoji panel, backspace, shift, spacebar, and enter.

### 4. VR Cinema Mode
- Immersive 3D auditorium with **rows of red velvet cinema seats**, warm tiered aisles, and a **domed ribbed theater ceiling**.
- Massive **curved IMAX-style screen** in Cinema Hall for local 2D / 180° / 360° / 3D SBS / 3D Top-Bottom videos and supported online streams.
- Floating bottom theater playback bar with progress scrubber, Play/Pause, `-10s` / `+10s` seek, volume/mute toggle, fullscreen IMAX expand, and close button.

### 5. Built-in 3D VR Games Hub
1. **Zombie Survival VR:** Approaching 3D zombie waves with headshots, health HUD, ammo & reload, wave scaling, hit effects, and pause/restart overlay.
2. **Katana Block Slicer (Blade Rush):** Sunset lake with floating sky lanterns, water ripples, 3 difficulties (*River*, *Lanterns*, *Storm*), directional slice blocks, katana slash trails, combo multiplier, and star ratings.
3. **VR Space Target Shooter:** 360° starfield space combat against asteroids and enemy drones with laser beams, explosion particles, shield bar, and combo scoring.

### 6. Extra Utility & Self-Updater
- **Compass & GPS Widget:** Real magnetometer/rotation-vector 360° compass dial plus live Android GPS coordinates & altitude.
- **In-App GitHub Releases Updater:** Downloads releases, verifies SHA-256 checksums, and preserves app data across updates.

---

## Installation Guide

1. Download the latest verified APK (`NEXVR-release.apk`) from the [Releases Page](https://github.com/abuhossain11/NEXVR/releases/latest).
2. Enable **Install unknown apps** when prompted by Android and install the APK.
3. Grant **Camera** permission to enable live rear-camera passthrough and on-device hand tracking (or toggle **Start in a scene** for 360° virtual worlds).
4. Place your phone inside a smartphone VR headset, or tap **Use Without Headset** for single-screen spatial mode.
5. Future updates can be installed directly inside **NexVR → Settings / Menu → Updates**.

---

## Build From Source

```bash
gradle testDebugUnitTest --no-daemon
gradle assembleRelease assembleDebug --no-daemon
```

---

## Developer & Credits

- **Developer:** Abu Hossain Mahi
- **AI Development Assistance:**
  - Antigravity
  - ChatGPT
