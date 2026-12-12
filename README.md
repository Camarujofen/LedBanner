# LED Banner

A scrolling LED text banner for Android (Kotlin, no third-party libraries, Android 8.0+).

## Features
- Type any message and show it full screen in landscape; the screen stays on
- **Adjustable speed** (0–20): set it on the main screen, or change it live while the banner runs
  using the on-screen slider, the − / + buttons, or the phone's **volume keys**
- LED dot-matrix look (adjustable dot size) or smooth text
- Text color (9 colors + rainbow) and background color
- Text size, scroll direction, blink effect
- Live preview; settings are saved between launches
- While the banner runs, tap to show controls: pause/resume, reverse direction, speed, close

## Build
Open this folder in Android Studio and press Run, or from the command line
(with the Android SDK installed and `ANDROID_HOME` set):

    ./gradlew assembleDebug

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
