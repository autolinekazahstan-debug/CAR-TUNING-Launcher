> **Superseded home-screen direction (2026-12-16).** This document preserves historical implementation notes only. For all current home-screen visuals and layout decisions, follow [HOME_SCREEN_VISUAL_DIRECTION_V2.md](HOME_SCREEN_VISUAL_DIRECTION_V2.md) and the approved direction in [LAUNCHER_PRODUCT_PLAN.md](LAUNCHER_PRODUCT_PLAN.md). In particular, do not restore the Almaty cityscape or foreground car image to the default home screen; the current direction uses a graphite/cyberpunk interface and a central vehicle make/model emblem. The media-session requirements below remain relevant unless superseded by newer implementation notes.

# CAR TUNING KZ Launcher — Visual and Media Implementation Spec

Status: approved scope; implementation proceeds in small verified phases.
Branch: `feature/customizable-home-tiles`.

## Approved home-screen composition

- Nighttime Almaty cityscape with mountain silhouette and Kok-Tobe TV tower as the background layer.
- A separately rendered transparent 2D vehicle image in the foreground. The chosen vehicle must match the selected catalog model/variant; never imply an exact match when the asset is only approximate.
- Graphite/black dashboard surfaces with restrained cyan/teal neon and warm metallic-gold accents. Keep the city and vehicle visually strong but never let them reduce text/control contrast.
- Existing customizable app tiles, 2GIS navigation HUD, clock/status information, and dashboard navigation remain part of the layout.
- 2D is the default and only required vehicle renderer for the initial implementation. No 3D dependency or mandatory animation.

## Vehicle selection behavior

1. A dedicated “Мой автомобиль” entry opens a selector.
2. The catalog exposes only makes/models/years/variants for which the project has a verified usable image asset.
3. Selection persists across app restarts and is represented by a stable catalog ID, not a display name string.
4. The selected image is loaded from app assets/resources, decoded/downsampled off the UI thread, cached safely, and displayed as a separate foreground layer.
5. Background selection and vehicle selection are independent.
6. If an exact model asset is missing, show an explicit unavailable state or a clearly labeled generic image. Do not silently substitute another model.

## Media widget behavior

- Default mode: detect the active Android media session and show the session that is actually playing/active. If the user selected a preferred player and it exposes an active session, prefer that session.
- Manual mode: allow the user to choose a preferred installed player such as Yandex Music, Spotify, or YouTube Music. The preference controls the target app/filter and fallback launch behavior; it must not fabricate active playback metadata.
- Show title, artist, album art, playback state, and progress only when supplied by the session. Provide robust fallbacks for missing artwork/metadata.
- Previous, play/pause, and next controls send supported transport commands to the active session. Disable or explain unavailable commands instead of pretending they succeeded.
- Tapping artwork/title may open the corresponding active/preferred app.
- Use Android media-session APIs compatible with the project's minSdk and current dependencies. Add notification-listener onboarding only if needed for the chosen implementation and explain the special access.
- No private API, UI scraping, paid service API, or account registration is required for the core media widget. App-specific restrictions still apply.

## Approved product expansion

The following capabilities are now part of the approved roadmap, but remain staged work rather than claims about the current build.

### Personalization and driving profiles
- “Мой автомобиль” garage: editable make/model/year/trim/color fields are implemented. Verified make/model/year/trim asset catalog matching remains pending. A user may import their own transparent PNG/WebP vehicle image; it remains a separate foreground layer from the background. Never substitute a merely similar vehicle.
- Saved profiles: “Город”, “Трасса”, and “Медиа”. Profiles may store tile layout, widget visibility, and preferred-player choice. Switching profiles must preserve all saved configurations.
- Theme/background library: keep Almaty night as the default, allow local user-selected backgrounds, preserve text contrast with a graphite overlay, and handle image crop/downsampling safely.
- Day/night appearance: automatic mode only when a dependable system/time signal is available; manual override is mandatory.
- Parking marker: save the parked location only after an explicit user action. Show save time and location accuracy when available. No silent/background trip tracking.

### Diagnostics and quick actions
- Diagnostics are limited to data exposed by supported Android public APIs: storage, memory where permitted, battery, location/GPS state, app permissions, and Wi-Fi/Bluetooth status where accessible.
- Quick actions use documented intents and public APIs. If Android or an OEM blocks direct control, open the relevant system settings instead and explain the limitation.
- Split-screen is best-effort only on Android versions and head-unit firmware that support the relevant multi-window behavior.
- CAN, TPMS, climate, tuner, steering-wheel controls, and other vehicle-bus features are not guaranteed without a documented vendor interface or compatible adapter.

### Offline voice commands
- Engine: Vosk Android 0.3.75 with JNA 5.18.1. Russian and Kazakh small models are downloaded on demand from the official Vosk catalogue; archives are approximately 45 MB and 58 MB and small models use about 300 MB at runtime. Only one language model is loaded at a time.
- The explicit RU/KK command parser covers launcher, navigation, media, phone, settings, parking, and split-screen help. Unknown speech triggers no action.
- Listening is tap-to-talk, visible, cancellable, and limited to a short session. `RECORD_AUDIO` is requested only after the user taps the microphone. No hidden always-on capture, cloud recognition, paid key, or registration.
- The APK does not bundle the models; a one-time download is required before offline use. See `docs/THIRD_PARTY_NOTICES.md`.

## Delivery sequence and gates

### Stage 1 — Product contract and source audit
- [x] Record approved art direction and behavior in the product plan.
- [x] Record this implementation spec.
- [x] Inspect current dashboard composition, vehicle brand picker, dependencies, manifest, and test setup before code changes.

Audit findings (source inspection):
- The launcher uses native Android Views in `MainActivity`, `minSdk 26`, `targetSdk 35`, and currently has only AndroidSVG plus JUnit as declared app dependencies.
- The existing vehicle UI is a brand/logo picker backed by `brands.json`; it is not a make/model/year vehicle catalog and must remain separate from the new exact-vehicle selector.
- The home screen currently uses a programmatic dark gradient background and does not yet have independent city/vehicle image layers.
- The existing notification listener service is reused for both 2GIS navigation HUD updates and Android media-session access; media observation and transport controls are implemented.
- The manifest already declares the 2GIS notification listener service; any media-session work must reuse or extend this permission path carefully rather than add broad permissions blindly.
- The home dashboard is built as a single native View hierarchy, so the new background and vehicle should be layered behind the current controls without replacing existing tile/navigation behavior.

### Stage 2 — Visual foundation
- [x] Add an original vector Almaty night background asset (`app/src/main/assets/almaty-night-background.svg`). It is project-authored artwork, not a photograph or licensed city photo.
- [x] Connect the vector artwork as the home dashboard background with a dark-gradient fallback if SVG loading fails.
- [x] Refine the dashboard into a layered FrameLayout composition with an independent, initially hidden vehicle foreground ImageView and separate dashboard controls.
- [x] Preserve legibility with translucent graphite panels; the vehicle layer is non-interactive and remains hidden until a verified asset is available.
- [ ] Add dimension/ratio handling for common 9-inch 16:9 and 16:10 landscape displays.

### Stage 3 — 2D vehicle selector
- [ ] Define a small, honest starter catalog backed by real assets and attribution.
- [ ] Add make/model/year/variant selection only to the extent supported by that catalog.
- [ ] Persist stable vehicle ID and render selected asset above the city background.
- [ ] Add tests for catalog lookup, invalid IDs, and persistence serialization.

### Stage 4 — Media-session service
- [x] Audit media APIs and minSdk/API behavior. The implementation uses platform `MediaSessionManager` / `MediaController` APIs and reuses the existing notification-listener access path; no extra media library dependency is needed.
- [x] Implement a lifecycle-bound active media-session observer/controller, registered while the launcher is foregrounded and released on stop.
- [x] Map title, artist, album, artwork, progress, playback state, and supported transport actions into a UI state model. Missing metadata is shown as unavailable rather than invented.
- [x] Add unit tests for no session, missing metadata, and bounded/unknown progress. Playback action availability is represented explicitly in the state model; device/session integration still needs validation.

### Stage 5 — Home and dedicated Music screen controls
- [x] Add a compact responsive home-screen media widget with previous/play/pause/next controls and available-action gating.
- [x] Add the same live transport widget to the dedicated Music screen, independent of the home-widget visibility preference.
- [x] Add automatic active-session detection and preferred-player session selection.
- [x] Add an explicit notification-access prompt and settings shortcut; the existing 2GIS listener service is reused and exported for Android system binding under `BIND_NOTIFICATION_LISTENER_SERVICE`.
- [ ] Verify Yandex Music, Spotify, and YouTube Music behavior where installed; report app/device-specific gaps honestly. CI build/signature validation alone does not prove device-level session access.

### Stage 6 — Validation
- [ ] Run resource parity, unit tests, lint/static checks, debug build, APK metadata/signature verification, and artifact inspection once the stage is ready. (Not run for this incremental asset/code commit.)
- [ ] Test on actual head units for rendering performance, touch behavior, media-session integration, restart persistence, and app return behavior.
- [ ] Do not merge the draft PR, modify `main`, or publish a release without explicit user approval.

### Stage 7 — Profiles, themes, diagnostics, and voice
- [x] Add adaptive compact breakpoints for 16:9/16:10 car displays and a scroll fallback for center-panel overflow. Layout-rule tests pass; verify touch behavior and low-memory performance on real head units.
- [x] Implement saved driving profiles with isolated tile layouts, additional panels, player preferences, and media-widget visibility. Unit tests and CI build pass; persistence still needs real-device verification.
- [x] Add user-selected local backgrounds, graphite contrast overlay, daytime Almaty vector artwork, and Auto / Day / Night override based on device local time. CI tests/build/signature passed; real-head-unit appearance check remains pending.
- [x] Add an explicit-action parking marker with fine/coarse permission handling, GPS/network provider fallback, accuracy rounding, timeout, and no background tracking. CI tests/build/signature pass; validate actual location fix quality on a head unit.
- [x] Add Android diagnostics and quick actions using public APIs and settings intents. Unit tests/build/package/signature pass; verify actual status values and OEM settings intents on real head units.
- [x] Add a minimal offline voice-command flow with visible listening and cancellation. Vosk RU/KK models download on demand; fixed command parser prevents arbitrary speech from triggering actions. Real-device recognition accuracy remains pending.
- [ ] Complete real-device verification for profile persistence, theme appearance, parking GPS accuracy/permission denial, diagnostics status accuracy, OEM quick-action intents, and voice recognition quality/memory use.

## Non-negotiable constraints

- Keep all changes on `feature/customizable-home-tiles`; do not merge or modify `main`.
- Do not produce repeated placeholder APKs. Build only at a meaningful release gate.
- No fabricated exact-vehicle assets, unlicensed artwork, unsupported Android privileges, paid keys, or private API/UI scraping.
- Do not mark device validation complete based only on CI.
