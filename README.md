# NexVR — Smartphone VR Gaming Platform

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

---

**NexVR** is an Android smartphone-based **VR Gaming Platform** built with **Kotlin**, **Jetpack Compose**, **OpenGL ES 3.0**, **CameraX**, and **MediaPipe Hand Landmarker** so players can insert their phone into a compatible VR headset and play VR games using rear-camera hand tracking — with **no external Bluetooth VR controller required**.

---

## Playable VR Games (Initial Library)

1. **VR Fruit Katana:** Slice 3D flying fruits with tracked hand katana trails, build multi-fruit combos, avoid bombs, hear procedural slice/buzz SFX, and compete across Easy / Medium / Hard speeds.
2. **VR Zombie Defense:** Arcade non-graphic cartoon zombie wave defense with virtual wrist blaster aiming (`Point`), firing (`Pinch` / `Fist` / Volume fallback), headshots, health, ammo & reload.
3. **VR Football:** 3D stadium penalty shootout against an animated goalkeeper with `Point` aiming, `Pinch` or upward hand-flick shooting, curve, woodwork hits, streaks, and 3 difficulty levels.
4. **VR Cricket:** 3D stadium cricket pitch with bowler deliveries (fast, swing, spin, bouncer), virtual bat tracking, real timing/direction run scoring (`1..6` runs or Bowled!), scoreboard, and 3 difficulty levels.

---

## Core Architecture

- **Unified Stereoscopic Rendering:** Left Eye renders the active UI/game state once while `StereoscopicEyeMirrorView` mirrors the live frame symmetrically to the Right Eye with `DisplayMetrics.xdpi`-calibrated optical IPD convergence — eliminating split-screen divergence and duplicate interfaces.
- **Rear-Camera Hand Tracking & Shared Game Input:** Single `CameraPassthroughController` + `HandTrackingEngine` (`MediaPipe Hand Landmarker`, CPU-first with GPU fallback) + `GestureProcessor` (`Pointing`, `Pinch`, `Open Hand`, `Fist`, hand velocity) feeding `VrGameInputController` across all 4 games, with synchronized Gaze Reticle & Volume/Controller button fallback.
- **5-Section Interface:** **Home / Games Library**, **VR Settings**, **Hand Tracking Calibration**, **About / Developer**, and **Exit**.

> **Headset Hardware Requirement:** Because hand tracking uses your smartphone's rear camera, ensure your VR headset's front camera flap/window is open so the rear lens has an unobstructed view of your hands.

---

## Developer & Credits

- **Developer:** Abu Hossain Mahi
- **AI Development Assistance:**
  - Antigravity
  - ChatGPT
- **Developer Contact / Support:** Editable inside **About / Developer** in the app (no hardcoded phone/email placeholders).
