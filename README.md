# Femme Soule Live Wallpaper

An unofficial Android live wallpaper fan project for *Drunken Goddess Reflux*.

## Current milestone: 0.1.0 foundation

- Native Android application and live wallpaper service.
- Hardware Canvas rendering with a software-Canvas fallback.
- Animated ambient particles, gentle idle motion, and a stylized temporary placeholder character.
- Visibility- and surface-gated frame scheduling, with animation time preserved across pause/resume.
- GitHub Actions debug APK build, JVM tests, and emulator smoke tests.

### Feature status

**Implemented:** system wallpaper preview/chooser launch with unavailable-handler fallback; animated placeholder scene; bounded visible-only render loop; cached paths and shaders; pause/resume timeline; launcher offset notifications disabled because parallax is not implemented.

**Not implemented yet:** launcher-page parallax, touch interaction, device-tilt response, user-facing animation intensity/reduced-motion settings, and faithful Femme Soule character artwork. These are not available features in the current build.

> **Artwork status:** The current character is an original placeholder, not official Femme Soule artwork. A faithful version requires a properly sourced layered character illustration. See [docs/ARTWORK.md](docs/ARTWORK.md).

## Technical documentation

- [Android live wallpaper engineering guide](docs/ANDROID_TECHNICAL_GUIDE.md) — official API contracts, lifecycle, Canvas/surface rules, frame pacing, power budget, input handling, SDK compatibility, current implementation audit, and acceptance criteria.

## Android compatibility

- Minimum supported OS: **Android 15 (API 35)**.
- Primary development and acceptance target: **Android 17 (API 37)** and newer stable releases.
- Build configuration: `minSdk 35`, `compileSdk 37`, `targetSdk 37`.
- Android 15 and 16 remain compatibility targets; Android 17 is the primary target.
- Android 18 preview builds are not yet a release target; they will be added to CI when the stable Android build toolchain supports that API level.

## Build requirements

- JDK 17.
- Gradle 9.6.0.
- Android SDK Platform 37 and the matching Build Tools.

## Build

```bash
gradle --no-daemon :app:assembleDebug
gradle --no-daemon :app:testDebugUnitTest
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions builds the debug APK, runs JVM tests, and runs instrumentation tests on Android 15 (API 35), Android 16 (API 36), and Android 17 (API 37). The debug APK is published as a workflow artifact.

## Install

1. Download the debug APK from the latest successful GitHub Actions run.
2. Install it on the Android device (allow installation from the chosen source if prompted).
3. Open **Femme Soule — Live Wallpaper**.
4. Tap **Установить живые обои** and confirm the system preview.

## Battery and performance

The renderer schedules continuous frames only while the wallpaper is visible and the surface is ready, targets approximately 30 FPS, prefers the hardware canvas, and falls back to a software canvas if hardware locking fails. It does not request network, location, storage, or background execution permissions.

## Licensing

This is an unofficial fan project, not affiliated with or endorsed by the developers or publisher of *Drunken Goddess Reflux*. Character names and official artwork remain the property of their respective rights holders. See [docs/ARTWORK.md](docs/ARTWORK.md) before contributing character assets.
