# XIIN Arabic — Discord screen translator

XIIN Arabic is an Android prototype that overlays Arabic translations over English text recognized on the Discord screen. It does not patch Discord or ask for a Discord login, password, or token.

## Current behavior

- Processes accessibility events only while the foreground package is Discord (`com.discord`).
- Uses Android's AccessibilityService screenshot API and ML Kit Latin text recognition.
- Translates recognized English text into Arabic with ML Kit's on-device translation model.
- Draws non-touchable accessibility overlays so taps pass through to Discord.
- The translation model is downloaded when needed using the available internet connection. This may use mobile data.
- Screen OCR and translation happen locally; the screen text is not sent to a translation server.

## Important limitations

This is not a native Discord Arabic language pack. It is an OCR-based overlay prototype. It can miss text, misread small or stylized labels, and place longer translations imperfectly. It cannot guarantee that every Discord screen, message image, animation, voice item, or embedded graphic will be translated.

## Android security and setup

1. Install the APK.
2. Open XIIN Arabic and tap **تفعيل الترجمة**.
3. On Android 13 and newer, Android may restrict Accessibility for apps installed from an APK. If blocked, open App info > More (⋮) > **Allow restricted settings**. This is an explicit user security choice; the app cannot grant itself this setting or enable its own AccessibilityService.
4. Return to Accessibility settings and manually enable **ترجمة ديسكورد — XIIN Arabic**.
5. Open Discord and wait for the translation model to download.
6. Use the app's stop button to stop overlay processing.

The Accessibility permission is sensitive because it can read what appears on screen. Review the source before enabling it. The service filters package events to Discord only.

## Implementation

The Android activity, AccessibilityService, and ML Kit integration use Kotlin because they call Android framework APIs directly. Adding Rust would require a JNI bridge and would not remove Android's permission requirements or improve OCR/translation accuracy by itself.

## Build

GitHub Actions builds a debug APK on pushes to `master` or `main`, or by manually dispatching the workflow. The output artifact is named `XIIN-Arabic-debug-apk`.
