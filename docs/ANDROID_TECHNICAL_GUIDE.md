# Android live wallpaper: engineering guide

**Reviewed:** 2026-12-13  
**Scope:** this repository's native Kotlin `WallpaperService` implementation.  
**Authority:** Android platform/API documentation and official Android build documentation. This file is an implementation guide, not a substitute for the linked API contracts.

## 1. Platform model and lifecycle

A live wallpaper is a bound Android `WallpaperService`. The service creates one or more `WallpaperService.Engine` instances; do not assume there is only one engine. The system can have an active wallpaper and a wallpaper-picker preview at the same time.

Implementation rules:

- Keep rendering state, callbacks, and resources owned by the individual `Engine`, not in mutable service-wide singleton state.
- Initialize engine resources in `onCreate()` / surface callbacks and release callbacks, threads, sensors, and other resources in `onDestroy()`.
- Treat `onSurfaceCreated`, `onSurfaceChanged`, and `onSurfaceDestroyed` as surface lifecycle boundaries. A surface can be recreated or resized independently of the service.
- Use `onVisibilityChanged(visible)` as the primary animation gate. Stop scheduling frames immediately when hidden; restart only when visible and the surface is usable.
- A wallpaper must not consume CPU continuously while hidden. A single redraw needed to initialize or refresh a surface is distinct from a continuous animation loop.
- The system calls several Engine callbacks on the app's main thread. Keep each callback and each frame bounded; do not perform file, network, or expensive asset work there.
- Use `isPreview()` where preview-specific behavior is needed; do not assume preview and active engines share the same lifetime.

Official API: [WallpaperService](https://developer.android.com/reference/android/service/wallpaper/WallpaperService), [WallpaperService.Engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine).

## 2. Surface and Canvas correctness

The wallpaper draws into the `SurfaceHolder` supplied by the system.

- Pair every successful `lockCanvas()` or `lockHardwareCanvas()` with exactly one `unlockCanvasAndPost(canvas)`, including exceptional paths (`try/finally`).
- `lockHardwareCanvas()` provides a hardware-accelerated Canvas, but hardware Canvas does not support every Canvas operation. Check the compatibility table before introducing effects or Paint features.
- The surface contents are not guaranteed to persist between frames. Redraw the full frame unless deliberately using a dirty rectangle and preserving all pixels outside it.
- Do not repeatedly lock a surface that is not ready. Respect surface callbacks and handle the documented failure cases.
- Rebuild size-dependent geometry and scale factors after `onSurfaceChanged`; never assume a fixed phone resolution or aspect ratio.
- Keep reusable Paint, Path, shader, and geometry objects where practical. Avoid per-frame object churn and bitmap allocation.
- If a renderer changes between hardware and software Canvas, test both paths rather than assuming identical behavior.

Official references: [SurfaceHolder](https://developer.android.com/reference/android/view/SurfaceHolder), [Hardware acceleration](https://developer.android.com/develop/ui/views/graphics/hardware-accel).

## 3. Frame scheduling and animation time

The renderer now uses a one-shot `Choreographer.FrameCallback` and requests the next callback with a 33 ms delay. This keeps callbacks aligned to display frames while retaining an approximate 30 FPS cap; it is not a guarantee that every requested frame is presented.

Engineering direction:

- Prefer a display-frame callback (`Choreographer`) for rendering work that should align with display VSYNC. A frame callback is one-shot: schedule the next callback only while the engine is visible and its surface is ready.
- Derive elapsed animation time from a monotonic clock (`SystemClock.elapsedRealtimeNanos()` in the current renderer). Do not define elapsed animation time as `frameCount / assumedFps`: delayed or dropped frames then make animation speed depend on rendering success.
- `Choreographer.FrameCallback.frameTimeNanos` is a frame-start timestamp for scheduling/measurement, not the preferred animation clock in current Android guidance. If animation timing must follow the display's chosen timeline, use `VsyncCallback` and `FrameData.getAnimationTimeNanos()` on API 33+.
- The current renderer deliberately uses `SystemClock.elapsedRealtimeNanos()` for a monotonic elapsed clock and supports API 26+. This is a valid fallback, but it is not the display-adjusted animation time exposed by `FrameData`. Any API 33+ `VsyncCallback` path must be guarded and retain an API 26–32 fallback.
- Do not automatically render at the panel's maximum refresh rate. A restrained wallpaper should use a modest target rate and only raise it when visual benefit justifies the battery and thermal cost.
- Measure frame-time distribution and dropped frames on real hardware. A nominal 30 FPS timer does not prove that 30 frames are actually presented per second.

Official references: [Choreographer](https://developer.android.com/reference/android/view/Choreographer), [Choreographer.FrameCallback](https://developer.android.com/reference/android/view/Choreographer.FrameCallback), [Android rendering performance](https://developer.android.com/topic/performance/issues/render), [Adaptive refresh rate](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate).

## 4. Battery, memory, and thermal budget

Live wallpaper rendering is persistent visual work while visible; optimize for the time it remains on screen.

- No continuous rendering while hidden, screen-off, or after engine destruction.
- Avoid wake locks, foreground services, alarms, network polling, location, and sensors unless a concrete feature requires them. This project currently has no reason to request these permissions.
- Prefer procedural low-cost motion and cached assets over decoding or allocating images on every frame.
- Keep particle counts and effects bounded; provide a low-motion / reduced-effects option before adding expensive effects.
- Avoid needless full-resolution layers, large intermediate bitmaps, and repeated shader/path construction.
- Measure energy and thermal impact on a physical device over a representative session. Emulator results are not a substitute for device measurements.
- Compare idle/static, normal animation, and interaction scenarios; record device model, Android version, brightness, refresh rate, duration, and battery/thermal observations. Do not claim a battery-life improvement without measurements.

Official references: [Android performance overview](https://developer.android.com/topic/performance/issues), [Power and performance quality](https://developer.android.com/quality/technical), [Adaptive refresh rate](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate).

## 5. Launcher offsets, touch, and sensors

These are separate input mechanisms and must be implemented deliberately.

### Launcher/page offsets

- `Engine.onOffsetsChanged(...)` reports wallpaper movement within its host container; it is appropriate for subtle launcher-page parallax.
- Offset callbacks are enabled by default. This implementation does not use launcher-page parallax and disables offset notifications in `Engine.onCreate()` with `setOffsetNotificationsEnabled(false)`. Re-enable them only when `onOffsetsChanged()` is implemented.
- Do not confuse launcher page offsets with device tilt or gyroscope input.

### Touch

- Raw touch callbacks are disabled by default. Enable them explicitly with `setTouchEventsEnabled(true)` only when an interaction is implemented.
- Handle touch in `onTouchEvent(MotionEvent)` and keep work lightweight; the host application determines which touch events are delivered, so move events can be sparse.
- Consider `onCommand()` for wallpaper host tap/drop commands where appropriate.
- Touch effects should be transient, bounded, and should not interfere with launcher gestures.

### Motion sensors

- Device tilt requires sensor APIs; it is not provided by `onOffsetsChanged`.
- Register sensors only while the wallpaper is visible and unregister them when hidden/destroyed.
- Prefer low sampling rates and a small, clamped parallax range. Sensor input must not force high-rate rendering when the scene is otherwise idle.
- Keep sensor-driven motion optional and provide a non-sensor fallback.

Official reference: [WallpaperService.Engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine).

## 6. Manifest and user flow

- The service must declare the `android.service.wallpaper.WallpaperService` intent action, require `android.permission.BIND_WALLPAPER`, and publish wallpaper metadata pointing to an XML resource containing the wallpaper declaration.
- The app should ask Android to show the system live-wallpaper preview; the user confirms the change. Use `WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER` with `EXTRA_LIVE_WALLPAPER_COMPONENT` for a direct preview of this service.
- Do not attempt to silently replace the user's wallpaper.
- Keep requested permissions minimal. The current wallpaper does not need network, location, storage, or notification permissions.

Official references: [WallpaperService](https://developer.android.com/reference/android/service/wallpaper/WallpaperService), [WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager).

## 7. Build configuration and Android 16 readiness

Current repository configuration at review time:

| Setting | Current value |
|---|---:|
| minSdk | 26 (Android 8.0) |
| compileSdk | 36 |
| targetSdk | 35 |
| Android Gradle Plugin | 8.10.1 |
| Gradle in CI | 8.11.1 |
| Kotlin Gradle plugin | 2.0.21 |
| JDK | 17 |

Compatibility note: Android's official AGP table lists AGP 8.10 as supporting API 36 and requiring Gradle 8.11.1 with JDK 17. The current AGP 8.10.1 / Gradle 8.11.1 / JDK 17 pairing supports compiling against API 36.

**Dependency resolution note:** CI previously failed before compilation because Maven Central returned HTTP 429 responses for transitive Android Gradle Plugin dependencies. `settings.gradle.kts` now checks Google's documented Maven Central mirror before the canonical Maven Central repository; `mavenCentral()` remains as a fallback. This reduces dependence on a single endpoint but does not guarantee repository availability.

**Distribution note (reviewed 2026-12-11):** Google Play's published requirement says that, from August 31, 2026, new apps and app updates must target Android 16 (API 36) or higher, with listed platform-specific exceptions. This project currently targets API 35. That does not prevent local sideloading by itself, but it is below the stated requirement for a new Play submission/update. `compileSdk` is now 36, but `targetSdk` deliberately remains 35. CI now builds and runs instrumentation on an API 36 emulator without opting into API 36 target behavior. Before raising `targetSdk` to 36, address the target-specific changes: edge-to-edge is mandatory (the current programmatic Activity layout does not yet apply system-bar insets explicitly), and on displays with smallest width >= 600dp orientation, aspect-ratio, and resizability restrictions are ignored. The current Activity has a centered vertical layout and no explicit orientation restriction, but its short-height and large-window behavior still needs verification. Predictive-back changes should also be checked if back handling is introduced. Raise `targetSdk` in a separate change after insets and adaptive-layout validation; do not treat compileSdk 36 or an API 36 emulator run with targetSdk 35 as proof of targetSdk 36 compatibility.

Official references: [About the Android Gradle plugin](https://developer.android.com/build/releases/about-agp), [Google Play target API requirements](https://developer.android.com/google/play/requirements/target-sdk), [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16).

## 8. Current implementation audit

This section describes the source currently in this repository; it is not a claim that the items are already fixed.

| Area | Current state | Required follow-up |
|---|---|---|
| Engine isolation | Renderer state is held inside each Engine | Preserve this if settings/sensors are added |
| Visibility | Choreographer loop starts/stops based on visibility and surface readiness | Verify transitions and duplicate callback prevention on device |
| Surface lifecycle | `onSurfaceCreated`, `onSurfaceChanged`, and `onSurfaceDestroyed` are handled | Verify rapid destroy/recreate and resize sequences on device |
| Canvas | Hardware Canvas, unlock in `finally`, full frame redrawn | Keep hardware-operation compatibility and diagnostics |
| Timing | One-shot Choreographer callback with 33 ms delay; elapsed time uses monotonic clock | Measure actual frame pacing and dropped frames on device |
| Touch | Not enabled | Add only with a defined interaction and tests |
| Launcher parallax | Not implemented; offset notifications are disabled in `Engine.onCreate()` | Implement `onOffsetsChanged` before enabling notifications |
| Device tilt | Not implemented | Optional later; sensor lifecycle and power budget required |
| Settings | Not implemented | Add user controls for motion intensity / reduced effects |
| Tests | 31 JVM tests cover animation clock, accumulated pause/resume timeline, render-loop state, frame scheduling, per-instance Engine state isolation, and wallpaper launch-target selection; 3 API 36 instrumentation tests cover package metadata, Activity launch, and system preview/cancel flow | Keep lifecycle and surface behavior under device-level verification; current preview test does not prove visual correctness or preview/active concurrency |
| Artwork | Temporary original placeholder, not faithful official character art | Replace only with authorized/user-provided or otherwise properly licensed layered assets |

## 9. Android instrumentation tests

The emulator-backed `connectedDebugAndroidTest` task runs on an API 36 Google APIs
emulator. Current instrumentation coverage consists of three tests:

- The wallpaper service is present in the installed package, is exported, declares
  `BIND_WALLPAPER`, and exposes valid wallpaper XML metadata.
- The launcher Activity can be created and displays a content view.
- `WallpaperPreviewFlowTest.systemPreviewCanBeOpenedAndCancelled` launches the
  app, resolves and opens the system live-wallpaper preview for this service,
  verifies that the app leaves the foreground, then presses Back and verifies
  return to the app.

The preview-flow test uses an assumption if the emulator image has no compatible
system wallpaper picker. Such an environment reports the test as **skipped**, not
passed. Inspect the instrumentation XML report and its `skipped` count; a green
Gradle job alone is insufficient to establish that the preview flow ran.

The current preview test verifies system navigation into and out of the preview.
It does not prove that the rendered scene is visually correct, that the wallpaper
was applied, that preview and active Engine instances coexist, or that every
visibility/surface callback ordering is safe. Those still require physical-device
checks or a more complete lifecycle harness.

### Manual system-lifecycle acceptance procedure

Run this on a physical Android device and record the device model, Android
version, launcher, and result for each step. The CI emulator preview test does
not replace this procedure.

1. Launch the app and tap **Установить живые обои**. Confirm Android opens the
   system live-wallpaper preview for Femme Soule rather than silently changing
   the current wallpaper.
2. Wait in preview for at least 60 seconds. Confirm the scene renders and
   animation continues without a crash, black frame, or visible runaway
   resource use.
3. Back out of preview without applying. Confirm the previous wallpaper remains
   selected and the launcher returns normally.
4. Open preview again and apply the wallpaper. Confirm it appears on the
   selected destination offered by the system (home screen, or home and lock
   screen where supported).
5. Open the app again and enter preview while the wallpaper is active. Confirm
   preview works and exiting it returns to the active wallpaper.
6. Switch launcher pages, open another app, return home, lock and unlock the
   device. Confirm motion pauses when not visible and resumes without duplicate
   animation loops or a stale/blank surface.
7. Replace the wallpaper with a static image, then reopen Femme Soule preview.
   Confirm the service can be started again.
8. Rotate the device if rotation is supported by the device/launcher, and repeat
   the preview/apply/cancel flow. Confirm geometry is recalculated without
   stretching or stale dimensions.

Record each step as **pass**, **fail**, or **not applicable**. A pass requires
observing the behavior on the device; do not infer it from a successful build.

## 10. Unit-test baseline and CI verification

The current JVM suite contains 31 JUnit tests across six classes:

- `AnimationClockTest` — 4 tests for inactive timestamps, nanosecond conversion,
  and negative intervals.
- `AnimationTimelineTest` — 6 tests for start/advance, pause/resume accumulation,
  idempotent transitions, and negative intervals.
- `RenderLoopStateTest` — 6 tests for visibility, surface readiness,
  destroy/recreate, idempotent events, and permanent Engine destruction.
- `FrameLoopControllerTest` — 9 tests for single-callback scheduling, render
  gating, delayed successors, cancellation, failed rendering, and stale callbacks
  arriving after stop/restart.
- `EngineStateIsolationTest` — 3 tests for independent Engine timelines, frame
  loops, and surface lifecycle state. These tests compose separate state objects
  to model two Engine instances; they do not instantiate two Android framework
  `WallpaperService.Engine` objects concurrently.
- `WallpaperLaunchTargetTest` — 3 tests for direct preview, chooser fallback,
  and unavailable handlers.

These JVM tests validate deterministic logic without Android framework scheduling.
The instrumentation suite adds three Android tests described above.

**Latest CI verification (2026-12-13):** workflow run
[49118464527](https://github.com/benny882007/femme-soule-live-wallpaper/actions/runs/49118464527),
commit `3a19718ab90d61c57949fa27ac6f40d51a3837cf`, completed successfully. The build uses AGP 8.10.1, Gradle 8.11.1, compileSdk 36, and an API 36 Google APIs emulator; `targetSdk` remains 35.
The archived reports were downloaded and inspected:

- `:app:assembleDebug` — successful.
- `:app:testDebugUnitTest` — 31 tests, 0 failures, 0 errors, 0 skipped.
- `:app:connectedDebugAndroidTest` — 3 tests, 0 failures, 0 errors, 0 skipped.
- Total — 34 tests, 0 failures, 0 errors, 0 skipped.
- `AnimationClockTest` — 4/4 passed.
- `AnimationTimelineTest` — 6/6 passed.
- `RenderLoopStateTest` — 6/6 passed.
- `FrameLoopControllerTest` — 9/9 passed, including stale-callback regression coverage.
- `EngineStateIsolationTest` — 3/3 passed.
- `WallpaperLaunchTargetTest` — 3/3 passed.
- `WallpaperIntegrationTest` — 2 integration checks plus the preview-flow test, all passed.
- `WallpaperPreviewFlowTest.systemPreviewCanBeOpenedAndCancelled` — **passed**
  on the API 35 emulator; it was not skipped.
- Test report artifact `android-test-reports` — artifact ID
  `16661924140`; APK artifact `femme-soule-live-wallpaper-debug` —
  artifact ID `16662841571`.

The archived reports were downloaded and inspected:

- `:app:assembleDebug` — successful.
- `:app:testDebugUnitTest` — 31 tests, 0 failures, 0 errors, 0 skipped.
- `:app:connectedDebugAndroidTest` — 3 tests, 0 failures, 0 errors, 0 skipped.
- Total — 34 tests, 0 failures, 0 errors, 0 skipped.
- `WallpaperPreviewFlowTest.systemPreviewCanBeOpenedAndCancelled` — passed on the API 36 emulator, not skipped.
- `android-test-reports` artifact ID `16678461260`; APK artifact ID `16678740007`.

The preview test's Logcat records the system
`com.android.wallpaper.livepicker/.LiveWallpaperChange` activity being
displayed, `WallpaperService.reportEngineShown`, and the wallpaper surface
being updated. This confirms that the system-owned preview flow reached the
wallpaper service on this API 36 emulator. The test then returned to the app.
It does **not** prove visual correctness, successful application as the active
wallpaper, preview/active Engine coexistence, physical-device behavior, frame
pacing, or power use.

The preceding API 35 baseline run
[49049036033](https://github.com/benny882007/femme-soule-live-wallpaper/actions/runs/49049036033)
also passed 34/34 tests. Run 49081885891 verifies the documentation-only
follow-up commit and independently repeats the same full CI checks.


## 11. Definition of done for the renderer


A renderer change is not complete until all applicable checks pass:

1. Build and unit-test tasks pass in CI.
2. Wallpaper can be previewed, applied, removed, and previewed again without crashes.
3. Preview and active wallpaper instances can coexist safely.
4. Home-screen visibility changes stop and resume animation without duplicate loops.
5. Surface resize/recreation and rotation do not produce blank frames or stale geometry.
6. No continuous frame work occurs while hidden.
7. Touch, offsets, and sensors are inactive unless enabled and required.
8. Test on at least one API 26–32 device/emulator and one API 33+ target; add API 36 validation before targeting API 36.
9. Record frame pacing, memory, and battery observations on a physical device before making performance claims.
10. The artwork's provenance and permitted use are documented.

## Official source index

- [WallpaperService](https://developer.android.com/reference/android/service/wallpaper/WallpaperService)
- [WallpaperService.Engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine)
- [WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager)
- [SurfaceHolder](https://developer.android.com/reference/android/view/SurfaceHolder)
- [Hardware acceleration](https://developer.android.com/develop/ui/views/graphics/hardware-accel)
- [Choreographer](https://developer.android.com/reference/android/view/Choreographer)
- [Rendering performance](https://developer.android.com/topic/performance/issues/render)
- [Adaptive refresh rate](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate)
- [Android Gradle Plugin compatibility](https://developer.android.com/build/releases/about-agp)
- [Google Play target API requirement](https://developer.android.com/google/play/requirements/target-sdk)
- [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
