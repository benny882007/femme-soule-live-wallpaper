# Android live wallpaper: engineering guide

**Reviewed:** 2026-12-11  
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
| compileSdk | 35 |
| targetSdk | 35 |
| Android Gradle Plugin | 8.7.3 |
| Gradle in CI | 8.9 |
| Kotlin Gradle plugin | 2.0.21 |
| JDK | 17 |

Compatibility note: Android's official AGP table lists Gradle 8.9 as the minimum for AGP 8.7. The current AGP/Gradle pairing is therefore consistent with that table.

**Dependency resolution note:** CI previously failed before compilation because Maven Central returned HTTP 429 responses for transitive Android Gradle Plugin dependencies. `settings.gradle.kts` now checks Google's documented Maven Central mirror before the canonical Maven Central repository; `mavenCentral()` remains as a fallback. This reduces dependence on a single endpoint but does not guarantee repository availability.

**Distribution note (reviewed 2026-12-11):** Google Play's published requirement says that, from August 31, 2026, new apps and app updates must target Android 16 (API 36) or higher, with listed platform-specific exceptions. This project currently targets API 35. That does not prevent local sideloading by itself, but it is below the stated requirement for a new Play submission/update. Before changing to API 36, install the matching SDK and run compatibility checks on API 36; update `targetSdk` separately from `minSdk` and `compileSdk`, and review behavior changes rather than raising values blindly.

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
| Tests | JVM tests cover animation clock, accumulated pause/resume timeline, render-loop state, and wallpaper launch-target selection | Keep Choreographer scheduling/cancellation and system-owned Engine callbacks covered by instrumentation or device-level checks |
| Artwork | Temporary original placeholder, not faithful official character art | Replace only with authorized/user-provided or otherwise properly licensed layered assets |

## 9. Android instrumentation smoke tests

The emulator-backed `connectedDebugAndroidTest` task checks the installed debug
application on an API 35 Google APIs emulator.

Current instrumentation coverage:
- The wallpaper service is present in the installed package, is exported, and
  declares the required `BIND_WALLPAPER` permission.
- The service exposes the wallpaper XML metadata and that resource has the
  expected `wallpaper` root element.
- The launcher activity can be created and displays a content view.

These are package/launch smoke tests. They do **not** drive the system wallpaper
picker, create a system-owned wallpaper Engine, or prove visibility/surface
callback ordering, preview-vs-active concurrency, or callback cancellation.
Those lifecycle guarantees still require a dedicated device-level test harness
or manual verification through the Android wallpaper picker. Do not treat
successful instrumentation smoke tests as lifecycle coverage.

### Manual system-lifecycle acceptance procedure

Run this on a physical Android device and record the device model, Android
version, launcher, and result for each step. The CI emulator smoke tests do not
replace this procedure.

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

The animation-time calculation is extracted into the Android-independent `elapsedAnimationSeconds(nowNanos, startNanos)` function and is used by the wallpaper renderer. Its four JUnit 4 tests cover:

- An inactive animation (`startNanos == 0`) returns zero.
- A normal monotonic interval is converted from nanoseconds to seconds.
- A negative elapsed interval is clamped to zero.
- A negative start timestamp is treated as inactive.

The engine's render-loop gate is separately extracted into the Android-independent `RenderLoopState` class. Its four JUnit 4 tests cover: rendering only when visible and the surface is ready; stopping and restarting across visibility changes; stopping and restarting across surface destruction/recreation; and permanently refusing rendering after Engine destruction. `AnimationTimelineTest` covers accumulated pause/resume behavior, and `WallpaperLaunchTargetTest` covers direct-preview/chooser/unavailable target selection. These tests validate pure logic only; they do not prove that Choreographer callbacks are scheduled or cancelled correctly.

**Latest CI verification before the current visual-fix batch (2026-12-12):** workflow run [48932507590](https://github.com/benny882007/femme-soule-live-wallpaper/actions/runs/48932507590), commit `fe6ecaaaa1f35f5d91cae206a90cc66ceaddc187`, completed successfully. Build, JVM tests, instrumentation job, and APK upload succeeded. The preview-flow instrumentation test was reported as `SKIPPED` because the emulator did not expose a compatible system preview handler; therefore this run does not verify the system wallpaper preview. Earlier CI runs are historical and should not be treated as verification of the latest source.

**CI verification (2026-12-12):** workflow run [48797970651](https://github.com/benny882007/femme-soule-live-wallpaper/actions/runs/48797970651), commit `d9eb70b`, completed successfully. The logs confirm:
- `:app:assembleDebug` — successful.
- `:app:testDebugUnitTest` — successful.
- Emulator API 35 booted; `:app:connectedDebugAndroidTest` started two instrumentation tests and completed successfully.
- Debug APK artifact `femme-soule-live-wallpaper-debug` was uploaded (artifact ID `16529088219`).

The instrumentation task success confirms the two current smoke tests completed without test failures. This validates JVM logic, package registration/metadata, Activity launch, and debug packaging. It does **not** exercise the system wallpaper picker, prove real Engine lifecycle transitions, frame pacing, physical-device rendering, or power use.

Earlier JVM/build runs:
- [Run 48744490319](https://github.com/benny882007/femme-soule-live-wallpaper/actions/runs/48744490319)
- [Run 48744496626](https://github.com/benny882007/femme-soule-live-wallpaper/actions/runs/48744496626)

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
