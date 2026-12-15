# CAR TUNING KZ — Home Screen Visual Direction (v2)

Status: user-approved direction, supersedes earlier Almaty-background / foreground-car composition for the HOME screen.
Working branch: feature/customizable-home-tiles.
Scope: visual redesign and integration of the existing launcher foundation. Do not restart the project or replace working features.

## Product formula
Combine the information hierarchy and fast one-tap access associated with AGAMA, the widget/personalization depth associated with CarWebGuru, and an original Japanese cyberpunk automotive visual identity. This is inspiration only: do not copy proprietary assets, exact layouts, icons, or source code.

## Visual identity
- Base: deep graphite / near-black surfaces.
- Primary accent: vivid toxic red / crimson neon.
- Secondary accents: electric cyan/teal and restrained warm gold.
- Japanese cyberpunk influence through precise geometry, thin illuminated rules, compact technical labels, subtle grid details, and controlled glow.
- Keep text contrast, large touch targets, low distraction, and performance on modest head units ahead of decoration.
- Remove the mandatory Almaty city background and the foreground car image from the default home screen. Background/theme must be selectable.
- Provide dark and light skins plus configurable accent palettes. Persist choices.
- Central widget frame is square/rectangular with CAR TUNING KZ styling; do not imitate AGAMA's oval centerpiece.

## Home screen information architecture
### Primary quick actions
Six clear primary destinations:
1. Radio
2. Navigation
3. Music
4. Anti-radar
5. YouTube
6. Apps

Each action supports:
- Short tap: launch the configured primary installed app / destination.
- Long press: open its category group / chooser.
- Category chooser shows installed compatible alternatives and lets the user select the default.
- Apps short tap opens the full installed-app drawer; long press opens up to three user-selected favorite apps/services.
- Missing/uninstalled targets show a clear setup state, never a fake successful launch.

### Center identity and widget area
- Display the user's selected vehicle make/model emblem in the central identity area (logo only; no car illustration).
- Allow the user to replace the central square widget with supported widgets such as clock/date, compass, GPS status, anti-radar status, or other implemented dashboard widgets.
- Widget picker, visibility, order and selected vehicle emblem persist across restart.

### Status rails
- Top: GPS satellite count/status and outside temperature when a permitted, reliable weather source is configured. If unavailable, show a truthful unavailable/setup state; do not invent values.
- Bottom: parking duration/timer only when a supported parking-start event or explicit user action exists; display and configure day/night/automatic appearance.
- Brightness: provide an in-launcher brightness control where Android/device policy allows it; otherwise open display settings and explain the restriction. Automatic brightness/day-night behavior must use supported system capabilities and retain manual override.

## Bilingual requirements
- Russian and Kazakh are first-class languages (ru and kk), switchable in settings and persisted.
- All new labels, dialogs, empty states, permissions explanations and accessibility descriptions must be translated in both languages.
- Add/maintain resource parity checks. No untranslated English UI strings.

## Interaction and implementation constraints
- Preserve existing app assignment, tile editor, media-session integration, 2GIS notification HUD, brand-logo picker, profiles, backgrounds, diagnostics and voice foundations unless a deliberate conflict is identified.
- Use public Android APIs and explicit permissions. Radio tuner, anti-radar integrations, weather, GPS, brightness, and parking data are device/app-dependent; do not claim universal support.
- No UI scraping, private APIs, root assumptions, paid API keys, or copied AGAMA/CarWebGuru assets.
- Keep Android 8+ compatibility in mind and validate 16:9 / 16:10 landscape head units.
- Native Android Views/Kotlin remain the implementation baseline. Avoid introducing a game engine or heavy 3D stack for a visual redesign.
- Keep all work on feature/customizable-home-tiles. Do not merge PRs, modify main, or publish releases without explicit user approval.

## Fast delivery plan (2–3 day target, conditional on CI and device access)
Day 1: source audit; implement visual tokens/theme system and rebuild home layout hierarchy with six primary categories and square center widget; preserve existing actions.
Day 2: implement long-press category groups/default app selection, Apps favorites behavior, center widget picker, RU/KK strings and persistence.
Day 3: integrate GPS/weather/parking/brightness states only where supported; run localization parity, unit tests, lint/static checks, APK build/signature/metadata checks; inspect artifact and perform emulator/device smoke tests.
Release gate: deliver one APK only after meaningful implementation and successful CI. Distinguish CI evidence from real-head-unit testing. A good visual/functional first version may fit 2–3 days; full OEM radio/weather/anti-radar integrations and physical-device certification cannot honestly be guaranteed in that time.
