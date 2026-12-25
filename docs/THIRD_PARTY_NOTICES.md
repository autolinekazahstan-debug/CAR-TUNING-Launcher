# Third-party notices

The launcher uses the following third-party components for offline voice recognition.

| Component | Version / model | License | Source |
|---|---|---|---|
| Vosk Android API | 0.3.75 | Apache License 2.0 | https://github.com/alphacep/vosk-api |
| Java Native Access (JNA) | 5.18.1 | Apache License 2.0 | https://github.com/java-native-access/jna |
| Vosk small Russian model | vosk-model-small-ru-0.22 | Apache License 2.0 | https://alphacephei.com/vosk/models |
| Vosk small Kazakh model | vosk-model-small-kz-0.42 | Apache License 2.0 | https://alphacephei.com/vosk/models |

The Russian and Kazakh model archives are not bundled into the APK. They are downloaded from the official Vosk model catalogue only after the user selects a voice language. Approximate archive sizes are 45 MB and 58 MB respectively. Vosk reports that small models typically use about 300 MB of runtime memory. The launcher loads one selected language model at a time and warns when available system memory is low.

Voice recognition is local after the selected model has been downloaded. No paid API key, account registration, or cloud speech service is required. The microphone permission is requested only when the user explicitly starts a voice session.
