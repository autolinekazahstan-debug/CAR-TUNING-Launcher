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

- Default mode: detect the active Android media session and show the session that is actually playing/active.
- Manual mode: allow the user to choose a preferred installed player such as Yandex Music, Spotify, or YouTube Music. The preference controls the target app/filter and fallback launch behavior; it must not fabricate active playback metadata.
- Show title, artist, album art, playback state, and progress only when supplied by the session. Provide robust fallbacks for missing artwork/metadata.
- Previous, play/pause, and next controls send supported transport commands to the active session. Disable or explain unavailable commands instead of pretending they succeeded.
- Tapping artwork/title may open the corresponding active/preferred app.
- Use Android media-session APIs compatible with the project's minSdk and current dependencies. Add notification-listener onboarding only if needed for the chosen implementation and explain the special access.
- No private API, UI scraping, paid service API, or account registration is required for the core media widget. App-specific restrictions still apply.

## Delivery sequence and gates

### Stage 1 — Product contract and source audit
- [x] Record approved art direction and behavior in the product plan.
- [x] Record this implementation spec.
- [x] Inspect current dashboard composition, vehicle brand picker, dependencies, manifest, and test setup before code changes.

Audit findings (source inspection):
- The launcher uses native Android Views in `MainActivity`, `minSdk 26`, `targetSdk 35`, and currently has only AndroidSVG plus JUnit as declared app dependencies.
- The existing vehicle UI is a brand/logo picker backed by `brands.json`; it is not a make/model/year vehicle catalog and must remain separate from the new exact-vehicle selector.
- The home screen currently uses a programmatic dark gradient background and does not yet have independent city/vehicle image layers.
- The existing notification listener is dedicated to the 2GIS navigation HUD. Media-session observation and transport controls are not implemented yet.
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

### Stage 5 — Home media widget and player choice
- [x] Add a compact responsive home-screen media widget with previous/play/pause/next controls and available-action gating.
- [x] Add automatic active-session detection. Manual preferred-player selection remains pending.
- [x] Add an explicit notification-access prompt and settings shortcut; the existing 2GIS listener service is reused.
- [ ] Verify Yandex Music, Spotify, and YouTube Music behavior where installed; report app/device-specific gaps honestly.

### Stage 6 — Validation
- [ ] Run resource parity, unit tests, lint/static checks, debug build, APK metadata/signature verification, and artifact inspection once the stage is ready. (Not run for this incremental asset/code commit.)
- [ ] Test on actual head units for rendering performance, touch behavior, media-session integration, restart persistence, and app return behavior.
- [ ] Do not merge the draft PR, modify `main`, or publish a release without explicit user approval.

## Non-negotiable constraints

- Keep all changes on `feature/customizable-home-tiles`; do not merge or modify `main`.
- Do not produce repeated placeholder APKs. Build only at a meaningful release gate.
- No fabricated exact-vehicle assets, unlicensed artwork, unsupported Android privileges, paid keys, or private API/UI scraping.
- Do not mark device validation complete based only on CI.
