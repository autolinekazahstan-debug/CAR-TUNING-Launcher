# Architecture — CAR TUNING KZ Launcher

Last verified against `main`: 2026-12-26.

This describes the default branch only. Larger customization and logo-picker implementations are still in open pull requests and are not part of `main` yet.

## Current main implementation

- Native Android `Activity` and programmatic Android Views; no Compose dependency.
- Landscape-only home screen registered for both `LAUNCHER` and `HOME`.
- Russian and Kazakh strings are stored in Android resources.
- Selected language is persisted in `launcher_prefs` and applied through the Activity resource configuration.
- The screen displays brand text, local time/date, four visual tiles and language controls.
- The four tiles are currently presentation-only. They do not yet launch apps, enumerate installed applications, support long-press groups or persist a user-defined layout.
- No app discovery, vehicle logo picker, GPS widget, weather integration or media session integration exists in `main`.

## Current screen structure

```mermaid
flowchart LR
    A[MainActivity] --> B[Load launcher_prefs]
    B --> C[Apply saved RU/KZ locale]
    C --> D[Render landscape home]
    D --> E[Brand and clock]
    D --> F[Four static tiles]
    D --> G[Language selector]
    G --> H[Persist language]
    H --> C
```

## Android configuration

- Namespace/application ID: `kz.cartuning.launcher`.
- minSdk 26, targetSdk 35, compileSdk 35.
- JDK 17 / Kotlin JVM target 17.
- The manifest registers the Activity as both the normal launcher entry point and a HOME candidate.
- The current main manifest has no app-query declarations or permissions for location, notifications, media sessions or network access.

## Open implementation branches

- PR #1, [searchable car brand logo picker](https://github.com/autolinekazahstan-debug/CAR-TUNING-Launcher/pull/1), is open and not yet merged. Its latest observed Android build checks passed.
- PR #2, [customizable launcher tiles and 2GIS HUD](https://github.com/autolinekazahstan-debug/CAR-TUNING-Launcher/pull/2), is a draft. It contains a much larger implementation, including tile rules, media-session observers, navigation notification parsing, voice parser/model manager, localization and tests. Its latest observed Android build checks passed.
- PR #2 also includes the brand catalog/logo picker files, so the two PRs overlap. Do not merge both independently without reconciling the shared MainActivity and asset changes.

## Product boundary

The desired launcher direction is a restrained automotive interface: graphite base, red/turquoise accents and gold details, RU/KZ localization, configurable app tiles and a separately selected vehicle logo. The current main branch is only the visual foundation. Device-specific radio, steering-wheel, CAN and OEM controls must be treated as integrations that require a known head-unit model and physical testing.

## Validation

The main branch Android workflow builds a debug APK on pushes and pull requests. The successful runs currently visible are from 2026-12-14; they validate the then-current main commit, not the unmerged feature branches or real head-unit behavior.

## Next engineering steps

1. Reconcile PR #1 and draft PR #2 into one reviewed implementation branch.
2. Split the large Activity into focused UI/state and platform adapters before adding more features.
3. Verify app launch intents and long-press alternatives on a real head unit.
4. Persist tile position, size, app assignment and vehicle logo with migration-safe storage.
5. Test localization, touch target sizes, boot/home behavior and display cutouts at actual head-unit resolutions.
6. Publish an APK only after the current main commit passes CI and the artifact installs on target hardware.
