# Floating Window Launcher

Android app prototype for launching installed apps in movable floating windows where the device firmware supports it. Includes an overlay launcher and optional Shizuku-powered freeform launch attempt.

## Important limitation
This app cannot add native freeform support if the Android firmware disables it. The Shizuku launch mode is a best-effort request; some apps or firmware builds may still open fullscreen.

## Build
GitHub Actions builds a debug APK on pushes to `main` and stores it as an artifact.
