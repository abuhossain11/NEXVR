# NEXVR — Advanced Smartphone Mixed Reality VR Launcher

**NEXVR (N-E-X-V-R)** is an independent, camera-based Mixed Reality and Virtual Reality launcher for Android smartphones inside VR headsets—built from scratch with **Kotlin**, **Jetpack Compose**, **CameraX**, **MediaPipe Hand Landmarker**, **OpenGL ES 3.0**, **WebView**, and **Media3 ExoPlayer**.

---

## Key Features & Architecture

### 1. Rear-Camera Passthrough & Virtual Environments
- **Rear Camera (`CameraSelector.DEFAULT_BACK_CAMERA`)** via CameraX (`Preview` + `ImageAnalysis`) rendered onto an **OpenGL ES 3.0** surface in both Left and Right eyes (with single-screen Mono toggle).
- **Camera & VR Alignment**: Zoom, X/Y offset, brightness, background dimming, IPD (`55–75 mm`), barrel distortion, and **comfortable recessed virtual window distance** (`1.1 m – 3.0 m`, default `1.85 m`) + window scale & interface X/Y positioning.
- **Room Decor Environments**: Switch between **My Room** (live passthrough) and procedural OpenGL ES 3.0 VR spaces (**Starry Night**, **Aurora Lake**, **Sunset Coast**, **Snowy Peaks**, **Cyber Grid**).
- **Monocular Limitation**: A smartphone provides one active rear camera lens for passthrough, so both eyes share the same monocular camera perspective without stereo depth disparity.

### 2. Real-Time On-Device Two-Hand Tracking & Gestures
- Bundled offline **MediaPipe `HandLandmarker`** (`app/src/main/assets/hand_landmarker.task`) tracking both **Left** and **Right** hands (21 landmarks/hand, GPU delegate with CPU fallback).
- Aspect-crop & zoom-aligned 21-joint holographic hand skeletons and a crisp circular ring cursor rendered over both eye views.
- **Gestures**: Index finger pointing (EMA-smoothed cursor), thumb+index pinch (click/select/scroll via real `MotionEvent` injection), pinch-and-drag window title bars, open-palm dwell (~450 ms) to toggle menu/controls, and two-hand pinch-to-resize.

### 3. BatashVR-Inspired Floating Interface & Apps
- **Top Status Bar**: NEXVR logo, clock, `L` / `R` hand indicators, FPS, inference latency (`ms`), Menu, and VR Split toggle.
- **Main Floating Menu**:
  - **Work**: `Notes` (persisted), `Calculator`, `Script` (auto-scrolling teleprompter), `Keyboard` (spatial virtual keyboard), `Clock` (+ stopwatch).
  - **Explore**: `Photo` (gallery), `Magnifier` (live camera zoom/brightness), `Games`, `Room Decor`, `Marvel 3D`, `Record` (MediaProjection permission session).
  - **Phone**: `Controls`, `Settings`, `Files`, `Media`, `Exit`.
- **Bottom Application Dock**: `YouTube`, `Browser`, `Cinema`, `Copy` (Clipboard), `Translate`, `Apps` (installed Android apps), `More`.

### 4. Dedicated Cinema Mode (With Clean Pointer Removal)
- Renders a dark virtual movie theater via OpenGL ES 3.0 (`VrGlSurfaceView`) supporting local & online video playback in **2D Flat / Curved**, **180°**, and **360°** (Mono, 3D SBS, 3D Top-Bottom) with adjustable screen size and distance.
- **Pointer Removal**: Automatically hides the floating cursor dot and hand skeleton markers during playback; hold **Open Palm** or tap to toggle Cinema Controls.

### 5. VR Mini-Games & 3D Marvel Hero Showcase
- **Pulse Catch**: Hand-tracked orb-catching game using both tracked Left & Right hands with combo multipliers and saved high score.
- **Neon Target Strike**: Point-and-pinch spatial target shooter with 3 difficulty levels (`Easy`, `Normal`, `Pro`), accuracy tracking, and saved high score.
- **3D Spider-Hero Showcase**: Real-time procedural 3D articulated character mesh rendered with 3D perspective projection, surface lighting, wireframe mesh toggle, angle presets, zoom, hand-pinch 360° orbit rotation, and **In Room** AR placement.

---

## Build & Test

```bash
gradle testDebugUnitTest
gradle assembleDebug
```
APK output: `app/build/outputs/apk/debug/app-debug.apk`.
