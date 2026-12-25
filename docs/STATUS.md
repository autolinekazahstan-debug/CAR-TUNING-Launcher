# Project status — CAR-TUNING-Launcher

Last reviewed: 2026-12-26. Default branch: `main`.

## Реализовано в main
- Android launcher foundation with the current main-branch UI and basic app discovery.
- Architecture and README document current limitations rather than draft-branch targets.

## В работе
- PR #1 adds a searchable car-brand/logo picker and is open, not Draft.
- PR #2 is Draft and contains customizable tiles, profiles, media widget, 2GIS HUD, parking marker and voice-command foundation.
- PR #1 and PR #2 overlap in home-screen coordination/assets; reconcile before either merge.

## Запланировано
- Persist customizable tiles and validate app launch/long-press groups.
- Physical head-unit validation for 16:9/16:10 layouts, MediaSession, navigation HUD and offline voice.

## Блокеры
- Do not merge PR #1/#2 until overlapping MainActivity and assets are reconciled.
- Latest recorded CI evidence for PR #2 is run 49414423480; physical-device testing remains outstanding.
