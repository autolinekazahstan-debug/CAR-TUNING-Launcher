# CAR TUNING KZ Launcher

A bilingual, landscape-first Android home launcher for automotive head units.

## Product direction

- Full Kazakh (Қазақша) and Russian (Русский) interface.
- Target Android 8.0 (API 26) through Android 15+; compatibility is verified per device, not assumed.
- Landscape-first layout with large, readable touch targets for in-car use.
- Visual identity: graphite/black surfaces, restrained red accents and warm metallic-gold details.
- Original automotive launcher design. No generated car artwork, planets, space scenes, or copied AGAMA interface.
- User-configurable app tiles: assign installed apps, rename shortcuts, choose icons/custom images, reorder and manage the home screen.
- Free/open-source-first dependencies; no mandatory paid API keys for core launcher functions.

## Technical baseline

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

See [`docs/LAUNCHER_PRODUCT_PLAN.md`](docs/LAUNCHER_PRODUCT_PLAN.md) for the approved product direction, permission policy, roadmap, and release acceptance criteria.

## Hardware integration limits

Radio tuner, steering-wheel keys, CAN bus, tire pressure, climate control, OEM settings, and other vehicle-specific functions depend on each head unit's firmware, vendor APIs, or external hardware. They are not assumed to work universally.