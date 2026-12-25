# CAR TUNING KZ Launcher

A bilingual, landscape-first Android home launcher for automotive head units.

## Product direction

- Full Kazakh (Қазақша) and Russian (Русский) interface.
- Target Android 8.0 (API 26) through Android 15+; compatibility is verified per device, not assumed.
- Landscape-first layout with large, readable touch targets for in-car use.
- Visual identity: graphite/black surfaces, restrained warm-gold and cyan/teal accents, an original Almaty night/day background, and an independent 2D vehicle foreground layer.
- Original automotive launcher design. No generated car artwork, planets, space scenes, or copied AGAMA interface.
- User-configurable app tiles: assign installed apps, rename shortcuts, choose icons/custom images, reorder and manage the home screen.
- Free/open-source-first dependencies; no mandatory paid API keys for core launcher functions.
- Android MediaSession music widget with a manual preferred-player choice.
- Saved City / Highway / Media dashboard profiles, theme/background selection, and day/night appearance.
- User vehicle profile fields (make/model/year/trim/color) with custom transparent PNG/WebP image import; verified exact-model image catalog remains pending.
- Android diagnostics, settings-based quick actions, a one-shot parking marker, and optional offline Vosk tap-to-talk commands in Russian and Kazakh.
- No always-on microphone, background location tracking, or unsupported CAN/OBD/TPMS claims.

## Current main-branch status\n\nThe current `main` branch is a landscape home-screen foundation with saved RU/KZ language selection and four static tiles. The tiles are not yet wired to app launches or customization. The larger implementation is under review in [PR #2](https://github.com/autolinekazahstan-debug/CAR-TUNING-Launcher/pull/2) (draft); the separate logo-picker [PR #1](https://github.com/autolinekazahstan-debug/CAR-TUNING-Launcher/pull/1) overlaps with it and must be reconciled before merging. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the verified boundary.\n\n## Technical baseline

- Kotlin and native Android Views.
- Android Gradle Plugin 8.7.3, Gradle 8.9, JDK 17.
- compileSdk 35, targetSdk 35, minSdk 26.
- Android HOME intent filter plus regular app-launcher entry.
- Russian and Kazakh resource localization.

## Build

GitHub Actions builds, verifies the APK signature/package metadata, and uploads a debug APK artifact.

Expected output: `app/build/outputs/apk/debug/app-debug.apk`.

## Development status

This is an actively developed functional prototype, not a production-certified launcher. CI success confirms that the APK builds and passes the configured packaging checks; it does not replace installation and testing on real head units.

See [`docs/LAUNCHER_PRODUCT_PLAN.md`](docs/LAUNCHER_PRODUCT_PLAN.md) for the approved roadmap and release gates; [`docs/LAUNCHER_VISUAL_AND_MEDIA_SPEC.md`](docs/LAUNCHER_VISUAL_AND_MEDIA_SPEC.md) for UI and media behavior; [`docs/VOICE_ASSISTANT.md`](docs/VOICE_ASSISTANT.md) for offline voice commands; [`docs/THIRD_PARTY_NOTICES.md`](docs/THIRD_PARTY_NOTICES.md) for dependency/model attribution; and [`docs/HEAD_UNIT_VALIDATION_CHECKLIST.md`](docs/HEAD_UNIT_VALIDATION_CHECKLIST.md) for real-device testing.

## Hardware integration limits

Radio tuner, steering-wheel keys, CAN bus, tire pressure, climate control, OEM settings, and other vehicle-specific functions depend on each head unit's firmware, vendor APIs, or external hardware. They are not assumed to work universally.