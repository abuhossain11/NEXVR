# NEXVR — Immersive Android Virtual Reality Media Platform

**NEXVR** is an independent, from-scratch Android Virtual Reality media platform and spatial cinema player built with **Kotlin**, **Jetpack Compose**, **OpenGL ES 3.0**, and **AndroidX Media3 ExoPlayer**.

---

## Core Capabilities

- **True Stereoscopic VR Rendering (OpenGL ES 3.0)**:
  - Dual-eye split-screen rendering with configurable **IPD (55–75 mm)**, **FOV (70°–115°)**, and **2-pass FBO optical barrel pre-distortion** for mobile VR headsets.
  - **Single-Screen Mono Mode** toggle for handheld viewing without a headset.
  - Real-time edge sharpening & video brightness boost inside custom GLSL 3.00 ES shaders.
- **Projection & 3D Video Formats**:
  - **360° Sphere** (equirectangular panoramic projection)
  - **180° Dome** (front VR180 hemisphere)
  - **Curved Theater** (wrap-around IMAX-style arc screen in a dark spatial horizon grid)
  - **Cinema Flat** (classic floating flat screen)
  - **Mono (2D)**, **3D Side-by-Side (SBS)**, and **3D Top-and-Bottom (TB / Over-Under)** UV mapping
  - Automatic filename tag detection (`_360`, `_180`, `vr180`, `sbs`, `tb`, `ou`)
- **Sensor-Adaptive Head Tracking**:
  - Uses `TYPE_GAME_ROTATION_VECTOR` → `TYPE_ROTATION_VECTOR` → `TYPE_GYROSCOPE` integration → `TYPE_ACCELEROMETER` tilt + **touch-pan fallback** on devices without a gyroscope.
  - Display-rotation axis remapping (`ROTATION_0/90/180/270`), adjustable gyroscope sensitivity (`0.3x–2.5x`), and instant **Recenter** (button or double-tap).
- **Full VR Media Library & Player**:
  - Local `MediaStore` video scanner (`READ_MEDIA_VIDEO` on Android 13+, `READ_EXTERNAL_STORAGE` on Android 8–12).
  - Storage Access Framework (`OpenDocument`) file importer with persistable URI access.
  - **Continue Watching** & **Recently Played** persistence via Jetpack DataStore.
  - Play/pause, seek, ±10s skip, volume control, FPS telemetry, and graceful error handling for unsupported codecs.
- **Futuristic NEXVR UI & Settings**:
  - Deep black `#05060A` + Neon Cyan `#00D4FF` + Electric Purple `#8B5CF6` design system.
  - Custom NEXVR adaptive launcher icon, vector logo, and animated splash screen.
  - Live sensor horizon monitor & lens calibration diagram in **VR Hub**.
  - Performance presets (**Battery Saver**, **Balanced**, **High Clarity**) and **Reset Settings**.

---

## Project Structure

```
NEXVR/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/libs.versions.toml
├── gradle/wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── drawable/ (ic_launcher_background, ic_launcher_foreground, ic_splash_logo)
        │   │   ├── mipmap-anydpi-v26/ (ic_launcher, ic_launcher_round)
        │   │   ├── values/ (colors, strings, themes)
        │   │   └── xml/ (backup_rules, data_extraction_rules)
        │   └── java/com/nexvr/app/
        │       ├── NexVrApplication.kt
        │       ├── MainActivity.kt
        │       ├── VrPlayerActivity.kt
        │       ├── data/ (model, preferences, history, media)
        │       ├── player/NexVrPlayerController.kt
        │       ├── vr/ (math, sensor, render)
        │       └── ui/ (MainViewModel, theme, components, screens)
        └── test/java/com/nexvr/app/VrMathAndDetectorTest.kt
```

---

## Setup & Build Instructions

### Prerequisites
- **Android Studio** Ladybug / Meerkat or newer (with **JDK 17+**)
- **Android SDK** Platform 35 (`compileSdk = 35`, `minSdk = 26`)

### Option 1: Open & Build in Android Studio (Recommended)
1. Open **Android Studio** → **Open** → select the `NEXVR` folder.
2. Allow Android Studio to sync Gradle (it will provision Gradle 8.9 and download Jetpack/Media3 dependencies automatically).
3. Connect an Android 8.0+ phone (USB debugging enabled) or create an Android emulator, then click **Run (`app`)**.
4. To generate an installable APK: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

### Option 2: Build via Command Line (with Gradle installed)
```bash
# Run unit tests
gradle testDebugUnitTest

# Build debug APK
gradle assembleDebug

# Build release APK (configure signingConfig in app/build.gradle.kts for distribution)
gradle assembleRelease
```
The compiled debug APK will be written to:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Verification Notes
- VR math, UV stereo mapping, mesh geometry invariants, and format tag auto-detection are covered in `app/src/test/java/com/nexvr/app/VrMathAndDetectorTest.kt`.
- Real on-device sensor & OpenGL ES video playback require an Android device or emulator with hardware/software video codecs.
