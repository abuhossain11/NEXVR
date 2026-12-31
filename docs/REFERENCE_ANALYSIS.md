# Phase 1 — BatashVR Reference Analysis & Architecture Mapping

- **Developer:** Abu Hossain Mahi
- **AI Development Assistance:** Antigravity, ChatGPT

This document records the complete technical and visual reference analysis of **BatashVR** ([P-Tanjim/batash-vr](https://github.com/P-Tanjim/batash-vr), v0.28.6) and maps every visible interface, interaction model, and subsystem into **NEXVR**.

---

## 1. Reference Materials Inspected

1. **Original Repository**: `P-Tanjim/batash-vr` (`README.md`, `README.bn.md`, `CHANGELOG.md`, `CREDITS.md`).
   - Note: BatashVR does not publish its source code; it documents its MediaPipe hand pipeline, Poly Haven environments, RCAS sharpening, and Android behavior in `CREDITS.md` and `CHANGELOG.md`.
2. **Interface Screenshots**:
   - `media/menu.jpg`: Main floating launcher (`Welcome` card + `Work` / `Explore` / `Phone` categorized grid), bottom 7-icon dock (`YouTube`, `Browser`, `Cinema`, game icon, `Translate`, `Apps`, `More`), left `+`/`-` viewing distance buttons, and crisp ring pointer over rear-camera room passthrough.
   - `media/places.jpg`: Starry night 360° environment (`Places` / `Jayga` 5×2 thumbnail grid with `"My Room"` home tile + 8 virtual environments), ambient floating clock widget on the left when the main menu collapses, and signature bottom-left window controls (`[X]` close, `[<]` back to menu, white pill `[=====]` drag handle).
   - `media/banner.jpg`: Hand-tracked VR aesthetic on ordinary Android phones without dedicated controllers.

---

## 2. Screen-by-Screen & Feature Breakdown

| Area | BatashVR Reference Behavior | NEXVR Implementation |
| --- | --- | --- |
| **Top Status Bar** | Branding, clock, status badges, FPS, Menu, VR/Mono toggle | `NEXVR` logo + wordmark, live clock, `L EYE` / `R EYE` (or `MONO`) badges, `LH` / `RH` hand tracking badges, FPS + inference latency (`ms`), Update badge, `Menu`, `VR Split` toggle |
| **Main Launcher** | Dark translucent rounded card (`Welcome` instruction header + `Work` / `Explore` / `Phone` icon grid) | `MainFloatingMenuPanel` with dark translucent glass (`#DE141822`), rounded corners, subtle cyan/neon borders, 5-column aligned sections (`Work`, `Explore`, `Phone & System`) |
| **Bottom Dock** | 7-icon floating dock anchored at bottom center | `YouTube`, `Browser`, `Cinema`, `Clipboard`, `Translate`, `Apps`, `More` |
| **Floating Windows** | Title header, bottom `[X]`, `[<]`, white pill drag handle; recessed at comfortable reading distance | `SpatialWindowFrame` with title drag, bottom `[X]` / `[<]` / `[=====]` bar, corner resize, recessed default `2.05m` distance + saved X/Y offsets |
| **Camera Passthrough** | Live rear camera rendered into both eyes behind floating UI; orientation & lens calibration | CameraX `Preview` (16:9) + `MrPassthroughGlView` (OpenGL ES 3.0 OES external texture), zoom, X/Y offsets, brightness, dimming, barrel distortion (`Straightening Edges`), display rotation listener |
| **Hand Tracking** | Bare-hand detection using MediaPipe Hands; pinch-to-click, hold, drag, scroll, palm menu | Offline MediaPipe `HandLandmarker` (`hand_landmarker.task`) tracking 2 hands (21 landmarks/hand), aspect-matched 16:9 analysis, ping-pong bitmap buffers, pinch-closing cursor stabilization, hysteresis click/scroll, 2-hand pinch resize |
| **Browser & Apps** | Integrated WebView browser & YouTube; launches device Android apps honestly | `SpatialWebSession` + `StereoscopicMirrorWebView` (URL bar, back/forward, reload, Google search, presets); `InstalledAppsRepository` launches Android apps via `PackageManager` intents with honest sandboxing note |
| **Cinema Mode** | Dark theater hall, large screen, 2D/180°/360° & 3D SBS/TB, hides pointer during playback | `VrGlSurfaceView` + Media3 `ExoPlayer` + `CinemaEyeOverlay`; hides cursor dot and hand markers during viewing (`cinemaHidePointer`), optional `Camera Sleep During Film`, tap or open palm wakes controls |
| **Virtual Environments** | `Places` 5-column grid (`My Room` + 8 sky/nature scenes) | Live GLSL procedural spaces (`My Room`, `Starry Night`, `Lake Sunrise`, `Sunset Coast`, `Cloudy Hills`, `Pink Dawn`, `Snowy Forest`, `Ocean Shore`, `Sky Mirror`) switchable in-app without closing windows |
| **Calibration & Settings** | Screen Light, Camera Sleep During Film, Save Battery, Lens Distance (IPD), Screen-to-Lens, Straightening Edges, Room Size, Text Sharpness, Language, Headset/Mono, Tutorial, About, Permissions | Complete persistent `DataStore` settings panel + interactive 2-target Lens Calibration Wizard + 6 languages + live Permission Status |
| **Headset & Non-Headset** | Works inside phone VR boxes (uncovered rear camera) or handheld Mono mode | Instant `VR Split` / `Mono` toggle on onboarding, top bar, Controls, and Settings |
| **NEXVR Extensions** | — | 2 hand-controlled games (`Pulse Catch`, `Neon Target Strike`), interactive 3D Marvel Hero showcase (`In Room` AR + wireframe + pose presets), offline phrase translator, and GitHub Releases SHA-256 self-updater |
