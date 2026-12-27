# AzeriVoice AI

Android application starter for Azerbaijani speech-to-text notes and a tourist conversation mode.

## Build APK
GitHub Actions runs on every push to `main` and can also be started manually:
1. Open the **Actions** tab.
2. Select **Android APK**.
3. Press **Run workflow**.
4. Open the completed run and download the `AzeriVoiceAI-debug-apk` artifact.

## Current MVP
- Azerbaijani speech recognition through the Android device's installed speech recognition service.
- Editable lecture text.
- Save the current note locally on the device.
- Share recognized text through Android's share sheet.
- Tourist mode entry point.

## Important limitations
Speech recognition quality and availability depend on the phone's speech service and its Azerbaijani language support. Tourist-mode translation, two-way spoken translation, continuous background recording, cloud transcription, DOCX/PDF export, and note library are not implemented in this first MVP yet. The APK produced by this workflow is a debug build, not a Play Store release.
