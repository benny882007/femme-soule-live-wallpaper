# Femme Soule Live Wallpaper

An unofficial Android live wallpaper fan project for *Drunken Goddess Reflux*.

## Current milestone: 0.1.0 foundation

- Native Android application and live wallpaper service.
- Hardware-accelerated Canvas rendering.
- Animated ambient particles, gentle idle motion, and a stylized temporary placeholder character.
- GitHub Actions debug APK build and test job.

> **Artwork status:** The current character is an original placeholder, not official Femme Soule artwork. A faithful version requires a properly sourced layered character illustration. See [docs/ARTWORK.md](docs/ARTWORK.md).

## Technical documentation

- [Android live wallpaper engineering guide](docs/ANDROID_TECHNICAL_GUIDE.md) — official API contracts, lifecycle, Canvas/surface rules, frame pacing, power budget, input handling, SDK compatibility, current implementation audit, and acceptance criteria.

## Requirements

- Android 8.0 (API 26) or newer.
- JDK 17 and Gradle 8.9 for local builds.
- Android SDK platform 35.

## Build

```bash
gradle --no-daemon :app:assembleDebug
gradle --no-daemon :app:testDebugUnitTest
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

The GitHub Actions workflow builds and publishes the debug APK as a downloadable workflow artifact on pushes, pull requests, and manual runs.

## Install

1. Download the debug APK from the latest successful GitHub Actions run.
2. Install it on the Android device (allow installation from the chosen source if prompted).
3. Open **Femme Soule — Live Wallpaper**.
4. Tap **Установить живые обои** and confirm the system preview.

## Battery and performance

The renderer draws only while the wallpaper is visible, targets approximately 30 FPS, and uses the hardware canvas. It does not request network, location, storage, or background execution permissions.

## Licensing

This is an unofficial fan project, not affiliated with or endorsed by the developers or publisher of *Drunken Goddess Reflux*. Character names and official artwork remain the property of their respective rights holders. See [docs/ARTWORK.md](docs/ARTWORK.md) before contributing character assets.
