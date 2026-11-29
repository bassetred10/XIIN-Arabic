# XIIN Arabic — Discord screen translator

An Android prototype that reads English text from the Discord app screen and places Arabic translations over the original text. It does not modify Discord, patch its APK, or ask for a Discord login, password, or token.

## What it currently does

- Targets the Android Discord package `com.discord`.
- Uses Android AccessibilityService screenshot capture and on-device ML Kit Text Recognition.
- Translates English to Arabic with the ML Kit on-device translation model.
- Draws non-touchable accessibility overlay labels over the recognized text, so taps should pass through to Discord.
- Keeps screen OCR and translation on the device. The language model is downloaded from Google's model delivery service on first use; the screen text is not sent to a translation server.

## Important limitations

- This is a prototype, not a real Discord language pack. Discord's original English labels remain underneath the Arabic overlay.
- OCR placement can be imperfect, especially with small text, animations, unusual fonts, or overlapping UI. Some text may be missed or translated more than once.
- The initial version is tuned for English text in the Android Discord app. It does not translate embedded images, voice, or text drawn in a way OCR cannot read.
- The app uses Android's sensitive Accessibility permission to capture the screen. Review the source before enabling the service. The service only processes events from `com.discord` and the app does not upload screen contents.
- Android 11 / API 30 or newer is required for the screenshot API used here.

## Build in Android Studio

1. Open this folder as an existing Android Studio project.
2. Allow Gradle sync and install Android SDK Platform 35 if requested.
3. Build > Build APK(s).
4. The debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Build with GitHub Actions

Push this project to a GitHub repository. The workflow `.github/workflows/build.yml` builds a debug APK on each push to `main`/`master`, or when manually started from the Actions tab. Download the `XIIN-Arabic-debug-apk` artifact from the completed workflow run.

## Install and use

1. Install the debug APK on the Android phone.
2. Open XIIN Arabic and tap **تفعيل الترجمة**.
3. In Android Settings > Accessibility, enable **ترجمة ديسكورد — XIIN Arabic**.
4. Return to the app, then open Discord.
5. The English-to-Arabic model downloads when a Wi-Fi connection is available. After it is ready, translations appear over recognized English text.
6. Return to XIIN Arabic and tap **إيقاف الترجمة** to stop showing translations.

## Privacy

No Discord account credentials, bot token, or Discord API access is used. OCR runs locally and ML Kit translation runs on-device after model download. The app requires Internet only to download ML Kit's language model. It stores only the on/off preference and a temporary in-memory translation cache.
