# Call Recorder Pro

Android dialer starter built with Kotlin and Jetpack Compose.

## Current scope
- Arabic/English-ready Compose interface with light/dark theme toggle.
- Requests the Android default-dialer role.
- Declares the Android InCallService integration point.
- Basic call-log permission and recent-call screen.
- GitHub Actions workflow builds a debug APK.

## Important recording limitation
This starter does **not** claim to record both sides of phone calls. Android and device-vendor restrictions prevent ordinary third-party apps from reliably capturing call audio. Becoming the default dialer does not itself grant call-audio capture access. Recording support must be evaluated against the target Android versions, device behavior, local law, and Google Play policies before being advertised or published.

## Build
Open with Android Studio (AGP 8.7.3 / Kotlin 2.0.21) or run the GitHub Actions workflow. The workflow uploads the debug APK as an artifact.
