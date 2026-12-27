# VoiceMate

Android application for Azerbaijani voice notes and two-way tourist translation.

## Main features
- Azerbaijani continuous speech-to-text note capture with start/stop controls.
- Editable text notes and a local notes history.
- Separate manual text entry for notes.
- Tourist mode with selectable source and target languages.
- Turn-by-turn two-way conversation: the app listens in the selected first language, translates and speaks in the other language, then listens for the reply and translates back.
- Manual text translation and text-to-speech playback.
- Share translated text with other apps.

## Build APK
Every push starts the **VoiceMate Android APK** GitHub Actions workflow. When it completes successfully:
1. Open the repository's Actions tab.
2. Open the latest VoiceMate Android APK run.
3. Download the `VoiceMate-debug-apk` artifact.

A workflow can also be started manually from Actions.

## Important notes
- Speech recognition and speech output depend on the recognition and TTS engines and language packs installed on the phone. Azerbaijani availability varies by device/provider.
- Live conversation alternates between the two selected languages after each spoken turn. It is not a simultaneous interpreter and may need a pause between speakers.
- Translation uses the online MyMemory service and requires internet access; it can have usage limits and may make mistakes. Check important or official translations.
- Voice-note mode continuously converts speech to editable text. The saved note is the transcript, not a stored audio recording.
- The APK produced by the workflow is an unsigned debug APK for testing.
