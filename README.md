# AzeriVoice AI

Android MVP for Azerbaijani lecture speech-to-text and tourist speech translation.

## Included in this build
- Azerbaijani speech recognition through the phone's installed speech-recognition service.
- Editable lecture transcript and local note saving.
- Tourist mode with source/target language selection.
- Online text translation through MyMemory.
- Text-to-speech playback using Android TTS.
- Image-based test solving: capture a full-resolution photo or select one from the gallery, then ask Gemini AI to read multiple questions, identify answer options, and explain answers in Azerbaijani.
- Share recognized or translated text using Android's share sheet.

## Get the APK
Every push to `main` starts the **Android APK** GitHub Actions workflow. When it finishes successfully:
1. Open the repository's **Actions** tab.
2. Open the latest **Android APK** run.
3. Download the `AzeriVoiceAI-debug-apk` artifact.

You can also start a run manually from Actions → Android APK → Run workflow.

## Notes and limitations
The APK is a debug build. Speech recognition and voice output depend on language support installed on the phone. Online translation requires internet and may have service limits; machine translation should be checked for important or official use. The image-test feature requires internet and a Gemini API key entered in the app; the key is stored in the app's private preferences on the device. Images are sent to Google's Gemini API for analysis. Never share your API key or publish an APK containing a personal key. AI answers can be wrong, so verify important results. This MVP saves one current note locally; continuous recording, note library, grammar correction, and DOCX/PDF export are not yet included.


## Image test solver setup
1. Create a Gemini API key in Google AI Studio: https://aistudio.google.com/app/apikey
2. Open **Şəkildən test** in the app and paste the key.
3. Take a photo or choose an image from the gallery, then tap **Sualları oxu və cavabları tap**.
4. Uncertain answers are marked as uncertain rather than intentionally guessed. A clear, well-lit image improves recognition.
