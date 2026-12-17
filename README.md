# CineCam Android Project

This is the first runnable-oriented Android Studio prototype scaffold for CineCam.

## Included in this prototype
- Kotlin + Jetpack Compose app shell
- CameraX camera preview
- CameraX video recording to `Movies/CineCam`
- Audio recording when microphone permission is granted
- Timed zoom automation: delay, duration, target zoom and smoothstep easing
- Recording continues after the automated zoom reaches its target

## Not yet implemented
- Camera2 manual ISO / shutter / focus controls
- DNG RAW photo capture
- Genuine RAW video (not generally available on Android phones)
- Device capability report UI
- External USB audio input selection and monitoring
- LUT import/export and 3D LUT GPU pipeline
- Non-destructive video editor and export pipeline
- Full multi-device testing and production hardening

## Build
1. Open this folder in Android Studio.
2. Use JDK 17.
3. Allow Gradle sync to complete.
4. Connect an Android device and run the `app` configuration.
5. Grant Camera and Microphone permissions.

The project uses AndroidX CameraX 1.4.1 and compileSdk 35. Android Studio may recommend updating Gradle or dependencies depending on the installed SDK.

## Important
This source project has not been compiled or tested on a physical device in this environment. Treat it as a development prototype, not a finished production APK. Camera zoom behavior and supported recording quality vary by device.
