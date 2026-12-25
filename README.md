# CAR TUNING KZ Launcher

A bilingual, landscape-first Android home launcher for automotive head units.

## Product direction

- Full Kazakh (Қазақша) and Russian (Русский) interface, switchable from the home screen and remembered after restart.
- Target Android 8.0 (API 26) through Android 15+.
- Landscape-first layout with large, readable touch targets for in-car use.
- Visual identity: graphite/black surfaces, restrained red accents and warm gold details.
- Real photography of Kazakhstan may be added as optimized local assets after visual review.
- No generated car artwork, planets, space scenes, or copied AGAMA interface.
- Prefer free, open-source components and avoid mandatory paid API keys.

## Current main-branch status\n\nThe current `main` branch is a landscape home-screen foundation with saved RU/KZ language selection and four static tiles. The tiles are not yet wired to app launches or customization. The larger implementation is under review in [PR #2](https://github.com/autolinekazahstan-debug/CAR-TUNING-Launcher/pull/2) (draft); the separate logo-picker [PR #1](https://github.com/autolinekazahstan-debug/CAR-TUNING-Launcher/pull/1) overlaps with it and must be reconciled before merging. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the verified boundary.\n\n## Technical baseline

The first implementation uses native Android Views and Kotlin rather than a game engine or a heavy 3D framework. A launcher is primarily a home-screen application; a game engine would add size, startup cost, and compatibility risk without solving a real requirement.

- Kotlin
- Android Gradle Plugin 8.7.3
- Gradle 8.9
- JDK 17
- compileSdk 35, targetSdk 35, minSdk 26
- Native Android HOME intent
- Resource-based localization (values-ru and values-kk)

## Build

The GitHub Actions workflow builds a debug APK on pushes and pull requests.

Expected output: app/build/outputs/apk/debug/app-debug.apk

## Important

This is the initial engineering scaffold, not a finished launcher. Hardware-specific integrations (radio, steering-wheel keys, OEM settings, CAN bus) must be validated per head-unit model and are not assumed to work universally.
