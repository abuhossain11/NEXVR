# NexVR Spatial Architecture Overview

- **Developer:** Mahi
- **Repository:** [abuhossain11/NEXVR](https://github.com/abuhossain11/NEXVR)

This document summarizes NexVR's core architecture across rendering, tracking, window management, cinema, and arcade modules.

---

## Architecture Mapping

| Subsystem | Primary Modules | Responsibilities |
| --- | --- | --- |
| **Core Entry & Sensors** | `MainActivity.kt`, `VrPlayerActivity.kt`, `HeadTracker.kt` | Display rotation sync, gimbal-free 3DoF world-to-head IMU matrix math, permissions, hardware button & gaze click events |
| **Passthrough & 360° Worlds** | `CameraPassthroughController.kt`, `CameraPassthroughGlView.kt` | CameraX rear passthrough, hardware flashlight torch, OpenGL ES 3.0 OES rendering, 6 procedural 360° GLSL scenes, barrel warp & pixel softening |
| **Hand Tracking & Pointer** | `HandTrackingEngine.kt`, `GestureProcessor.kt`, `HandSkeletonOverlay.kt`, `SpatialPointerDispatcher.kt` | Simultaneous left/right MediaPipe Hand Landmarker inference, 2-frame pinch debounce, volumetric 3D hand skeleton, gaze reticle fallback |
| **Curved Multi-Window UI** | `SpatialWindowManager.kt`, `SpatialHomeWorkspace.kt`, `SpatialUtilitiesExtended.kt` | Automatic side-by-side tiling, curved 3D glass frames, per-window Zoom/Scroll/Recenter/Expand controls, draggable glassmorphic dock |
| **Apps, Keyboard & Compass** | `SpatialAppContents.kt`, `SpatialWorkAndUtilityApps.kt`, `VrWebViewManager.kt` | Searchable Phone Apps drawer (Pinned/Recent/Web), curved keyboard with suggestions & voice dictation, Compass/GPS tool |
| **VR Cinema & Theater** | `VrMath.kt`, `VrShaders.kt`, `VrVideoRenderer.kt`, `SpatialCinemaOverlay.kt` | 3D auditorium with domed ribbed ceiling and rows of red cinema seats, curved IMAX screen, ExoPlayer playback & theater bar |
| **VR Games & 3D Showcase** | `SpatialVrGames.kt`, `SpatialGamesAndHero.kt` | Zombie Survival VR, Katana Block Slicer, VR Space Target Shooter, and interactive 3D hero viewer |
| **Self-Updater** | `ApiConfig.kt`, `NexVrUpdateManager.kt`, `SpatialUpdateWindow.kt` | GitHub Releases version comparison, SHA-256 verification, and Android FileProvider installation |
