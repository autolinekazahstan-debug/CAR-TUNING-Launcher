# Offline voice assistant

## User flow

1. Tap the microphone icon in the dashboard header.
2. Choose Russian or Kazakh.
3. On first use, the selected small Vosk model is downloaded from the official catalogue: approximately 45 MB for Russian or 58 MB for Kazakh.
4. After the model is ready, tap **Listen**. Only then does the app request the Android microphone permission.
5. Speak one command. The session listens for up to 15 seconds; a recognized command is executed and the dialog closes. Unknown speech triggers no action.

The model is stored in the app's private files directory. After the first download, speech recognition runs locally. The APK does not bundle either model. No account, paid API key, or cloud speech service is required.

## Supported commands

| Action | Russian phrases | Kazakh phrases |
|---|---|---|
| Home screen | «Домой», «Главный экран», «На главный экран» | «Басты экран», «Басты бет», «Үйге» |
| Navigation | «Открой навигатор», «Открой карты», «Навигация», «Карты» | «Навигаторды аш», «Картаны аш», «Навигация» |
| Open music | «Открой музыку», «Музыкальный плеер», «Музыка» | «Музыканы аш», «Музыка» |
| Next track | «Следующая песня», «Следующий трек», «Дальше» | «Келесі ән», «Келесі трек» |
| Previous track | «Предыдущая песня», «Предыдущий трек», «Назад песня» | «Алдыңғы ән», «Алдыңғы трек» |
| Play / pause | «Продолжи музыку», «Воспроизведи», «Пауза», «Играй» | «Жалғастыр», «Ойнат», «Кідіріс» |
| Phone | «Открой телефон», «Телефон», «Позвони» | «Телефонды аш», «Телефон» |
| Settings | «Открой настройки», «Настройки» | «Баптауларды аш», «Баптаулар» |
| Save parking | «Сохрани парковку», «Сохранить парковку», «Запомни парковку» | «Тұрақ орнын сақта», «Тұрақты сақта» |
| Show parking | «Покажи парковку», «Где машина», «Найди машину» | «Тұрақты көрсет», «Көлікті көрсет» |
| Split-screen help | «Раздели экран», «Разделение экрана» | «Экранды бөл» |
| Cancel voice | «Отмена», «Отмени», «Стоп голос» | «Болдырма», «Тоқтат» |

## Behavior and limitations

- The parser accepts only the explicit command list above. Unknown speech does not trigger an action.
- Vosk constrained-grammar decoding is attempted first; if the selected model does not support it, the app falls back to standard decoding and still applies the local command allowlist.
- Music transport commands require an active Android media session and the relevant action advertised by the player. Unsupported actions produce a message instead of pretending they worked.
- “Open music” opens the selected preferred player when one is configured; otherwise it opens the active player or the installed-app chooser.
- Navigation and phone commands launch installed matching apps. They do not control proprietary navigation or telephony interfaces.
- Split-screen opens firmware-specific guidance; the launcher does not claim that every OEM supports split-screen.
- Parking commands use the foreground one-shot location flow. No background location permission or trip tracking is used.
- This is tap-to-talk, not a wake-word assistant. There is no always-on microphone capture.

## Device resource requirements

The Vosk catalogue describes small models as approximately 50 MB downloads and about 300 MB of runtime memory. The launcher loads one language model at a time, blocks model loading below 250 MB available RAM, and shows a warning below 420 MB. Actual recognition quality and memory pressure must still be checked on the target head unit, especially with road noise and the built-in microphone.

Official model catalogue and licenses: https://alphacephei.com/vosk/models
