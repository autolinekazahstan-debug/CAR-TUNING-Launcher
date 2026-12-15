# Real head-unit validation checklist

Automated CI proves that the project compiles, tests pass, and the debug APK package/signature checks pass. It does not prove behavior on a specific car head unit. Use this checklist before calling the launcher device-validated.

## Record the test device

- [ ] Head-unit make/model and firmware
- [ ] Android version
- [ ] Screen resolution, density, and aspect ratio (16:9 or 16:10)
- [ ] RAM and free storage before installation
- [ ] CPU ABI (arm64-v8a / armeabi-v7a / x86_64 / x86)

## Install and dashboard

- [ ] Install the latest debug APK from the GitHub Actions artifact.
- [ ] Confirm the app opens as a regular launcher and can be selected as HOME where supported.
- [ ] Check the Almaty background, text contrast, dock, and touch targets.
- [ ] Test compact layout and center-panel scrolling at the native 9-inch resolution.
- [ ] Switch Day / Night / Auto appearance.
- [ ] Import a custom background and verify it remains separate from the vehicle layer.
- [ ] Import a transparent PNG/WebP vehicle image and confirm it does not cover dashboard controls.
- [ ] Edit make, model, year, trim, and color; close/reopen the garage and confirm persistence.

## Tiles and profiles

- [ ] Assign an installed app to a tile.
- [ ] Rename the tile and choose an icon/custom image.
- [ ] Reorder tiles and restart the launcher; confirm the layout persists.
- [ ] Switch City / Highway / Media profiles and confirm each keeps its own layout and settings.
- [ ] Verify profile changes do not reset another profile.

## Music and 2GIS

- [ ] Test Yandex Music, Spotify, and YouTube Music separately if installed.
- [ ] Select a preferred player and verify the home Music action opens it.
- [ ] Verify title, artist, artwork, and progress only when the player exposes media-session metadata.
- [ ] Verify previous/play-pause/next only when the active session advertises those actions.
- [ ] Test no active session, paused session, and an uninstalled preferred player.
- [ ] Grant notification-listener access and test 2GIS maneuver/distance notifications.
- [ ] Verify the HUD hides unavailable data instead of inventing route instructions.

## Parking, diagnostics, and quick actions

- [ ] Save parking with approximate location permission.
- [ ] Save parking with precise location permission.
- [ ] Deny location permission and confirm no location is stored.
- [ ] Disable location services and confirm the app opens Android location settings.
- [ ] Verify saved time/accuracy and opening the marker in a maps app.
- [ ] Remove the marker and confirm it disappears.
- [ ] Confirm no background location access or tracking.
- [ ] Compare diagnostics with Android Settings for storage, RAM, battery, Wi-Fi, Bluetooth, location, and notification access.
- [ ] Test Wi-Fi/Bluetooth/display/settings intents and confirm OEM-restricted controls are described honestly.
- [ ] Check split-screen guidance against the actual firmware.

## Offline voice

- [ ] Download the Russian model once, then disable internet and test commands.
- [ ] Repeat with the Kazakh model if needed.
- [ ] Confirm microphone permission is requested only after tapping Listen.
- [ ] Test known commands, unknown speech, Cancel, manual Stop, and the 15-second timeout.
- [ ] Test music commands with an active media session and with no active session.
- [ ] Test voice recognition with the vehicle stationary and with cabin/road noise.
- [ ] Confirm the microphone stops after the session and does not remain active in the background.
- [ ] Check memory behavior: below 250 MB available RAM the model should not load; below 420 MB the warning should appear.

## Performance and reporting

- [ ] Cold-start the launcher several times.
- [ ] Check for clipping, missed taps, jank, and excessive memory use.
- [ ] Leave the launcher running while switching between navigation and music.
- [ ] Capture screenshots/video for any failure.
- [ ] Record exact steps, Android version, resolution, free RAM, and app build/run number.

Do not merge or publish a release until the required device checks have been completed and reviewed.
