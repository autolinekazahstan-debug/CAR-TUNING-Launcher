# CAR TUNING KZ Launcher — Product Plan

Status: active development plan. Current home-screen visual source of truth: `docs/HOME_SCREEN_VISUAL_DIRECTION_V2.md` (user-approved 2026-12-16). This plan remains the source of truth for engineering scope, priorities, and release gates.
Working branch: `feature/customizable-home-tiles`.
Baseline reviewed: `3cb8119a4d0153e95095177a344f40f1853cf396`; product-plan and localization work is recorded in subsequent commits on the same feature branch.

## 1. Product definition

Build a standalone Android launcher for car head units, inspired by the usability principles of automotive launchers such as AGAMA, but with original CAR TUNING KZ visual identity and implementation. It is not a replacement for the head unit's firmware, OEM settings application, or native vehicle interface.

Primary goals:
- Landscape-first interface for 9-inch head units. Adaptation to other screen sizes is intended but must be verified before support is claimed.
- Android 8.0 (API 26) through Android 15+ as the intended compatibility range; each release must be validated against actual devices/emulators before claiming support.
- Clear, large, touch-friendly controls and readable typography.
- Full Russian and Kazakh localization; no accidental English in user-facing strings.
- User-configurable home screen: choose an installed app for each tile, rename it, select a built-in or custom icon, reorder, add, and remove shortcuts.
- Free/open-source-first dependencies; no mandatory paid API keys, subscriptions, or account registration for core launcher functions.
- Reliable offline operation for core launcher UI and settings.

## 2. Approved visual direction

The current home-screen visual direction is defined by `docs/HOME_SCREEN_VISUAL_DIRECTION_V2.md` and supersedes the earlier Almaty-background / foreground-car composition.

- Product inspiration: combine AGAMA's clear quick-action hierarchy with CarWebGuru's widget and personalization depth, using original CAR TUNING KZ interaction and visual design. Do not copy either product's assets or exact layouts.
- Japanese cyberpunk automotive identity: deep graphite/near-black base, vivid toxic-red neon primary accent, electric cyan/teal secondary accent, restrained gold details, precise geometric lines and subtle technical labels.
- No mandatory Almaty city background and no car illustration on the home screen. The center shows the selected vehicle make/model emblem.
- Central widget area uses a square/rectangular CAR TUNING KZ frame with a user-selectable widget such as clock, compass, GPS or anti-radar status.
- Main actions: Radio, Navigation, Music, Anti-radar, YouTube, Apps. Short tap launches the configured primary destination; long press opens its group/alternative chooser. Apps opens the full app drawer on short tap and a user-curated favorites group on long press.
- Top status: GPS satellite state/count and outside temperature only when supported data is available. Bottom status: parking timer/duration only when a valid user action or supported parking signal starts it.
- Themes: dark/light skins, selectable accent colors, user-selectable backgrounds, and day/night automation with manual override. Brightness control must respect Android/OEM restrictions and fall back to display settings when direct control is unavailable.
- Russian and Kazakh remain first-class, fully translated and persisted.
- Preserve existing Kotlin/native Android foundation, media-session controls, 2GIS notification HUD, tile editor, brand picker, profiles, diagnostics and voice foundations unless a specific conflict is found.
- Use public Android APIs, explicit permissions, and honest unsupported/unavailable states. Radio tuner, anti-radar data, weather, GPS, parking and brightness integrations are device/app-dependent and must not be promised universally.
- Keep large touch targets, readable contrast, Android 8+ compatibility, and validation on 16:9 / 16:10 head units. No game engine or heavy 3D framework for this redesign.

## 3. Current implementation baseline

Confirmed in the reviewed `feature/customizable-home-tiles` source:
- Kotlin Android application using native Android Views.
- Android HOME intent filter is declared alongside the regular launcher intent filter; user still needs to select it as the default Home app on a device.
- Landscape activity, immersive system UI flags, Russian/Kazakh language selection and persistence. Portrait phone layout is not implemented or claimed yet.
- Main dashboard with navigation, music, phone, applications, and settings sections.
- Launching installed apps and opening relevant Android settings screens.
- Configurable shortcut tiles with app assignment, rename, icon selection/custom image, ordering, add/remove, and persisted preferences.
- App panels and quick-access sections are present in source; their real-device behavior still needs verification.
- The active working branch already contains the car-brand logo picker and `app/src/main/assets/brands.json`; it is not necessary to merge the older `feature/car-brand-logo-picker` branch separately. Licensing, offline behavior, and failure handling still need review.
- GitHub Actions run `49251079810` completed successfully for commit `3cb8119a4d0153e95095177a344f40f1853cf396` and produced artifact `car-tuning-kz-debug-apk` (about 968 KB). A later validation run `49356133497` also passed for commit `9a3f043b88727a39d3a890ada6ab1b0e8193b8a9`, including localization parity, APK build, signature verification, and artifact upload. These confirm CI build and artifact upload, not on-device quality.
- Current default/Russian/Kazakh resource files each contain 88 unique string keys; a source-level parity check found no missing, extra, or duplicate keys.

## 4. Roadmap and acceptance criteria

### Phase A — Product baseline and build reliability
- [x] Kotlin/native Android foundation and reproducible GitHub Actions debug build.
- [x] Android 8+ minimum SDK configuration (`minSdk 26`), JDK 17 and Gradle 8.9 workflow.
- [x] Declare Android HOME intent filter.
- [ ] Verify APK installs and launches on Android 8, 10, 12, 13 and 15 devices/emulators where available.
- [ ] Verify the system Home-app chooser and default-launcher persistence after reboot.
- [x] Extract pure tile normalization, ordering, and ID-generation rules into a testable Kotlin component; add JUnit regression cases for duplicate IDs, blank metadata, the 24-tile cap, empty-state fallback, ID collisions, and ordering.
- [x] Add six JUnit regression cases covering normalization, duplicate IDs, blank app metadata, tile-count limits, fallback state, generated-ID collisions, and ordering.
- [ ] Run the new JUnit tests in the final release-gate workflow and add coverage for Android-backed persistence and app resolution where practical.

### Phase B — Home screen and customization
- [x] Main dashboard and primary navigation sections.
- [x] Assign installed apps to shortcut tiles.
- [x] Rename tiles and choose built-in/custom icons.
- [x] Add, remove, reorder, and persist tiles, with a 24-tile limit.
- [x] Preserve the built-in tile icon when a previously selected custom image is no longer readable.
- [x] Downsample custom tile images before display to avoid decoding full-resolution phone photos into memory on low-RAM head units.
- [x] Remove uninstalled applications from saved shortcut panels and show a clear fallback if a panel app cannot be launched.
- [x] Discard a newly created, still-unconfigured tile when the editor is cancelled or dismissed.
- [x] Keep a newly created tile pending while nested app, rename, icon, and panel dialogs are open; only successful app assignment completes the new tile, and reset/removal clears pending state.
- [x] Resolve assigned apps by package launch intent so stale activity class names do not block launch after an app update.
- [x] Use one guarded package-launch helper across shortcut tiles, app panels, and app selection; count unique installed packages rather than launcher activities.
- [x] Prune removed-tile entries, blank package values, duplicate packages, and uninstalled apps from persisted shortcut panels.
- [ ] Review every remaining editor path for cancellation, invalid/unavailable app targets, and persistence after process restart.
- [x] Adapt dashboard spacing, clock size, action-card heights, and dock height for compact landscape displays up to 500dp high.
- [x] Use a readable single-column quick-access tile layout at common head-unit widths; reserve two columns for very wide displays, scale tile icons/cards by available height, and truncate long tile titles safely.
- [x] Make quick-access rows fill the available panel width rather than relying on wrap-content measurement.
- [x] Add searchable app selection to the app drawer, app-matching choices, tile assignment, and saved shortcut panels.
- [x] Give shared action controls and tile-editor buttons minimum 44dp touch dimensions.
- [ ] Validate touch targets and the complete layout on real 9-inch 16:9 and 16:10 head units; source-level adaptation does not replace device testing.
- [x] Match the default, Russian, and Kazakh string-resource key sets; use Russian as the safe default fallback and keep the Kazakh resource set fully translated.
- [x] Replace the reviewed hard-coded section labels and app-picker titles with localized resources.
- [x] Add a CI validation script that rejects missing or duplicate string keys in Russian/Kazakh resources.
- [x] Extend the resource sets to 87 matching keys and localize the remaining reviewed action-picker titles, vehicle label, and Bluetooth hint.
- [ ] Audit all remaining user-visible text and accessibility labels on-device for natural language and clipping.

### Phase C — Brand identity and visual polish
- [x] Confirm the brand-picker code and `brands.json` catalog are already present in the active branch; no risky branch merge is required.
- [x] Document the catalog source, MIT-licensed catalog metadata, trademark ownership of individual logo artwork, and non-affiliation notice in `NOTICE-CAR-BRAND-LOGOS.md`.
- [x] Recover from an unreadable cached bitmap by deleting the bad cache entry and retrying the selected logo download; a cache-write failure no longer discards a successfully decoded logo.
- [ ] Verify selected-logo download, valid cache reuse, corrupt-cache recovery, and offline text fallback on real devices.
- [ ] Final visual pass against the approved graphite / restrained red / metallic gold direction.
- [ ] Check contrast, font sizes, clipping, scrolling, and landscape/portrait behavior.

### Navigation HUD — 2GIS notification bridge
- [x] Add an opt-in Android notification listener that only inspects notifications from 2GIS package identifiers and stores normalized maneuver + distance, not full notification content.
- [x] Add a compact graphite / gold turn-indicator card to the launcher home dashboard and a user-facing notification-access setup entry.
- [x] Add pure Kotlin parser tests for left/right/straight/U-turn/keep-left/keep-right instructions and metric distances.
- [ ] Confirm the real 2GIS package identifier and actual notification text format on a target head unit. The bridge deliberately shows nothing when no recognized maneuver is present.
- [ ] Verify notification access and HUD refresh on Android 8–15 head units. This first phase uses the launcher home screen, not an always-on overlay over other apps.

### Phase D — Vehicle-oriented widgets and integrations
- [ ] Add the Almaty nighttime city background as an independently replaceable, optimized 2D layer; verify crop/scale behavior on 16:9 and 16:10 landscape screens.
- [x] Add pure image decode sampling rules for user-imported background and vehicle images, with regression tests for landscape, portrait, small, and invalid dimensions. CI execution remains pending.
- [ ] Add the selected vehicle as a separate transparent 2D foreground layer. Persist the selected catalog entry and supported variant; provide an honest unavailable-asset fallback rather than substituting a different model.
- [ ] Add a “Мой автомобиль” selector with make/model/year/variant filtering based only on the available asset catalog; retain the existing brand picker without conflating brand-logo selection with exact vehicle selection.
- [x] Add a home-screen media widget that reads Android media sessions and displays current track, artist, artwork, playback state, and progress when the active app exposes them.
- [x] Support previous, play/pause, and next actions through MediaController/MediaSession; gracefully handle apps that omit artwork, metadata, progress, or a particular transport action.
- [x] Offer automatic active-player detection and a manual preferred-player setting (e.g. Yandex Music, Spotify, YouTube Music, or another compatible installed player). Manual selection filters/opens the chosen app; it must not falsely claim that an inactive app is currently playing.
- [x] Use NotificationListenerService only where Android media-session visibility requires it, explain special notification access clearly, and store only the minimum needed state. Prefer supported media-session APIs over scraping app UI or private APIs.
- [x] Keep music controls tappable and usable from the home screen without launching the music app; tapping artwork/title may open the active or preferred music app.
- [x] Extract media-session selection policy into a pure Kotlin helper and add regression tests for preferred-player priority, inactive-preference fallback, active playback selection, paused-session fallback, and empty sessions. CI execution remains pending.
- [ ] Add GPS status, speed, heading, and location only through Android location APIs with clear runtime permission and privacy handling.
- [ ] Add weather only through a free/no-key source if one is available and its terms permit the use; otherwise omit it rather than introduce a paid-key dependency.
- [ ] Show Wi-Fi and Bluetooth status using APIs supported by the target Android version; where Android restricts access, link to system settings instead of pretending to control it.
- [ ] Treat CAN bus, tire pressure, climate control, radio tuner, steering-wheel keys, and OEM-specific controls as optional integrations requiring documented head-unit/vendor APIs or hardware adapters. Never promise universal support.

### Phase E — Permissions and system integration

Use least privilege. Request runtime permissions only at the point a user invokes the feature, explain why they are needed, and provide a graceful fallback.

Potential permissions/capabilities, subject to feature implementation:
- Location: GPS/location widget; foreground use only unless a justified background feature is added.
- Microphone: only for an implemented voice feature, with clear user activation and privacy indication.
- Notifications / notification listener: only if notification display or media-control behavior requires it; user must enable the special access in Android Settings.
- Read media: use Android Photo Picker or Storage Access Framework for custom icons where possible; avoid broad storage access.
- Internet: only for optional online features such as weather or logo catalog updates; core dashboard must remain usable offline.
- Boot completed: only if a specific supported startup behavior requires it; do not use it to bypass user control.

Special/system privileges are not assumed. `HOME` role does not grant `WRITE_SECURE_SETTINGS`, privileged permissions, signature permissions, root, CAN access, or OEM APIs. These require user-granted special access, device-owner/system-image integration, root, or vendor support as applicable. Never silently attempt to bypass Android security.

### Phase F — Release quality and APK
- [ ] Run unit tests, lint/static checks where configured, build, APK signature verification, and package/SDK metadata checks.
- [x] Stop automatic Android builds on every feature-branch push; keep builds for `main`, pull requests into `main`, or an explicit manual release-gate run.
- [x] Add `testDebugUnitTest` to the release-gate workflow before APK assembly; the new tests are authored but have not yet been executed.
- [ ] Inspect artifact existence, size, checksum, and expiry before sharing a download link.
- [ ] Install and manually test on at least one real target head unit before calling a build stable.
- [ ] Publish a release only after explicit approval; do not merge to `main`, change repository visibility, or publish publicly without authorization.

### Phase G — Personalization and driving profiles
- [ ] Complete the “Мой автомобиль” garage with a verified make/model/year/trim asset catalog. **Implemented:** editable make/model/year/trim/color fields and user-imported PNG/WebP image in a separate, sample-decoded foreground layer. Automatic catalog matching remains pending; no approximate vehicle art is substituted.
- [x] Add saved dashboard profiles “Город”, “Трасса”, and “Медиа”. Each profile stores its own tile arrangement, additional tile panels, selected player preference, and music-widget visibility. Legacy tile/player settings migrate into “Город”; switching profiles preserves the other profiles.
- [x] Add a theme/background library with user-selected local images, safe downsampling, and a readable graphite overlay. Keep the Almaty night artwork as the default; allow restoring it at any time.
- [x] Add automatic day/night styling using the device's local hour (day 07:00–18:59) with manual Auto / Day / Night override. Re-evaluates on activity resume.
- [x] Add an optional compact parking marker using a user-initiated single location fix. Supports fine/GPS and approximate/network fallback, shows save time and accuracy when available, opens the location in a maps app, and stores only the latest marker. No background location permission or trip tracking. Unit tests and CI build pass; real-head-unit GPS/permission behavior remains to be checked.
- [x] Add adaptive compact breakpoints for common 16:9/16:10 car displays plus a scroll fallback for center-panel overflow; keep the clock/media at the top of the scroll area. Real-head-unit low-memory and touch testing remains pending.

### Phase H — Diagnostics, quick actions, and voice

Voice implementation uses Vosk Android 0.3.75 plus JNA 5.18.1. Official small RU and KK model archives are downloaded only when selected; recognition is local after download. The app loads one model at a time, blocks voice-model loading below 250 MB available RAM and warns below 420 MB, and never starts the microphone in the background. Third-party attribution: `docs/THIRD_PARTY_NOTICES.md`.
- [x] Add an Android diagnostics panel using public APIs: internal storage, RAM, Android battery state, Wi-Fi adapter state, Bluetooth where permitted, location mode, and notification-listener access. Restricted/unavailable values are labelled honestly; this does not read vehicle battery or CAN data.
- [x] Add a quick-action center for navigation, media, phone, Wi-Fi/Bluetooth settings, display settings, and Android settings. Split-screen provides firmware-dependent guidance rather than claiming an unsupported direct launch; restricted toggles are not represented as successful.
- [x] Add a first offline voice-command set for a small, explicit list of launcher/navigation/media/parking actions. Implemented with Vosk Android 0.3.75 and JNA 5.18.1: RU/KK models download on demand (about 45/58 MB), one model is loaded at a time, and the small-model runtime budget is about 300 MB. The mic permission is requested only after tapping the microphone; listening is visible, cancellable, and limited to one 15-second session. No always-on capture or paid/cloud recognition. Real head-unit mic accuracy and memory use remain to be validated.
- [x] Keep vehicle/CAN/TPMS/climate/radio/steering-wheel functions out of the guaranteed feature set unless a documented vendor API or compatible adapter is detected and tested.
- [ ] Complete remaining integration and real-device tests for profile persistence, parking permission denial, diagnostics unavailable states, and OEM quick-action fallbacks. Pure unit coverage now exists for parking provider/accuracy rules, diagnostics formatting, voice command parsing/model catalog, and adaptive layout breakpoints.

## 5. Non-goals and safety boundaries

- The launcher is not a replacement for the vehicle's safety-critical controls or OEM firmware.
- No hidden microphone recording, silent location tracking, credential collection, or broad storage scraping.
- No claims of root/system privileges merely because the app is selected as the Home launcher.
- No destructive device operations, automatic disabling of OEM apps, or changing secure settings without explicit supported authorization.
- Do not bundle copyrighted third-party launcher assets or brand artwork without permission.

## 6. Next engineering sequence

1. Keep all work on `feature/customizable-home-tiles`; preserve `main` unchanged.
2. Check the latest branch head and CI results before each code change; the newest run must match the current head SHA before it is treated as validation evidence.
3. Complete media-widget verification on real head units: confirm notification access, Yandex Music/Spotify/YouTube Music session visibility, transport actions, and observer lifecycle. Pure selection-policy regression tests are now added.
4. Complete the layered visual foundation: verify background/vehicle z-order and aspect-ratio behavior, then implement the verified 2D vehicle catalog and user-imported foreground image path.
5. Finish tile-editor cancellation and process-restart persistence review; add saved “Город”, “Трасса”, and “Медиа” profiles without changing existing tile data.
6. Add theme/background selection and automatic day/night mode with manual override and performance-safe fallbacks.
7. Add the diagnostics panel and quick-action center using only public APIs and supported settings intents; explicitly handle restricted Android/OEM capabilities.
8. Add the optional user-initiated parking marker with foreground location permission, accuracy/time display, and no background tracking.
9. Add a small offline voice-command set with explicit listening/cancel UI and tests; keep cloud speech and paid keys out of the core scope.
10. Validate the 2GIS notification bridge and media integrations on a real head unit. Do not infer unavailable notification text or scrape other apps.
11. Run one release-gate workflow after the implementation stage is complete: localization parity, unit tests, static checks, APK build/signature/metadata, and artifact inspection. Then request real-device testing.
12. Do not merge PR #2, modify `main`, or publish a release without explicit user approval.

Update this document whenever implementation status changes. Mark an item complete only after source inspection or test evidence; distinguish CI success from real-device validation.