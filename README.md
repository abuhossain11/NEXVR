# NEXVR — Camera-Based Hand-Tracking VR & Mixed Reality Environment

**NEXVR** is an independent Android Mixed Reality / Virtual Reality workspace built from scratch with **Kotlin**, **Jetpack Compose**, **CameraX**, **MediaPipe Hand Landmarker**, **OpenGL ES 3.0**, and **Media3 ExoPlayer**.

Place an ordinary Android phone inside any compatible VR headset with an unobstructed rear camera opening, see your real-world environment through live rear-camera passthrough, see both of your hands tracked in real time, and control floating virtual windows with natural hand gestures—without touching the screen.

---

## Core Architecture & Capabilities

### 1. Real-Time Rear-Camera Passthrough (Monocular)
- Bound strictly to `CameraSelector.DEFAULT_BACK_CAMERA` via **CameraX** (`Preview` + `ImageAnalysis`).
- Rendered directly onto an **OpenGL ES 3.0** `GL_TEXTURE_EXTERNAL_OES` surface across **both Left Eye and Right Eye** viewports (with single-screen Mono toggle for handheld use).
- Live in-VR **Camera Calibration** controls: Zoom, Horizontal/Vertical alignment offset, Brightness, Background Dimming, IPD (`55–75 mm`), and Optical Barrel Distortion.
- **Technical Limitation (Monocular Passthrough)**: A smartphone has a single active rear camera lens for passthrough, so both eyes receive the same monocular camera perspective without genuine stereo depth disparity.

### 2. On-Device Simultaneous Two-Hand Tracking
- Powered by **Google MediaPipe Tasks Vision (`HandLandmarker`)** with the bundled offline model `app/src/main/assets/hand_landmarker.task` (GPU delegate with automatic CPU fallback).
- Tracks **Left** and **Right** hands simultaneously (21 landmarks per hand, fingertip coordinates, palm center, wrist orientation, and scale-invariant pinch ratio) completely on-device with zero network video transmission.
- Renders real-time glowing 21-joint holographic hand skeletons and a stabilized spatial pointer cursor inside both eye views.

### 3. Natural Hand Gesture Interaction
- **Index Finger Pointing**: Moves the EMA-smoothed spatial pointer cursor.
- **Thumb + Index Pinch**: Dispatches real Android `MotionEvent` clicks onto buttons, sliders, icons, and WebView links (with hysteresis and click cooldown to prevent accidental triggers).
- **Pinch & Drag**: Grab floating window title bars to reposition panels, or drag vertically inside lists/WebViews to scroll.
- **Open Palm (Hold ~450 ms)**: Toggles the floating **NEXVR Spatial Home & Application Launcher**.
- **Two-Hand Pinch**: Pinch with both hands simultaneously to scale/resize and reposition the active floating window.

### 4. Spatial Home, Floating Windows & In-VR Applications
- **Floating Dashboard**: Clock, hand-tracking badges (`L`/`R`), FPS & inference latency telemetry, and quick VR/Passthrough/Recenter controls.
- **Web Browser & YouTube**: Embedded `WebView` sessions mirrored stereoscopically into both eyes (`StereoscopicMirrorWebView`) so web pages and YouTube videos play inside the VR headset.
- **Media Player**: Local `MediaStore` scanner + SAF importer launching into the full **OpenGL ES 3.0 360° / 180° / Curved Cinema / 3D SBS & Top-Bottom VR Player** (`VrPlayerActivity`) with gyroscope head tracking and no-gyro fallback.
- **Gallery & File Manager**: Browse local photos and device storage folders directly inside floating panels.
- **Applications Launcher**: Lists installed Android apps (`PackageManager`) and launches them via Android intents.
  - **Android Platform Limitation**: Standard Android sandboxing prevents third-party Android apps from rendering directly inside NEXVR's stereoscopic OpenGL viewport without system/root privileges; selecting an installed app launches it normally on Android.

---

## Build & Setup Instructions

### Prerequisites
- **Android Studio** Ladybug / Meerkat or newer (**JDK 17+**)
- **Android SDK** Platform 35 (`compileSdk = 35`, `minSdk = 26`)

### Build with Android Studio or Gradle
```bash
# Run unit tests (VR math, gesture processor, spatial window manager, format detector)
gradle testDebugUnitTest

# Build debug APK
gradle assembleDebug
```
The compiled debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
