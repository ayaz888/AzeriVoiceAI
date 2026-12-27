# AzeriVoice AI

Android MVP for Azerbaijani lecture speech-to-text and tourist speech translation.

## Included in this build
- Azerbaijani speech recognition through the phone's installed speech-recognition service.
- Editable lecture transcript and local note saving.
- Tourist mode with source/target language selection.
- Online text translation through MyMemory.
- Text-to-speech playback using Android TTS.
- Share recognized or translated text using Android's share sheet.

## Get the APK
Every push to `main` starts the **Android APK** GitHub Actions workflow. When it finishes successfully:
1. Open the repository's **Actions** tab.
2. Open the latest **Android APK** run.
3. Download the `AzeriVoiceAI-debug-apk` artifact.

You can also start a run manually from Actions → Android APK → Run workflow.

## Notes and limitations
The APK is a debug build. Speech recognition and voice output depend on language support installed on the phone. Online translation requires internet and may have service limits; machine translation should be checked for important or official use. This MVP saves one current note locally; continuous recording, note library, grammar correction, and DOCX/PDF export are not yet included.
