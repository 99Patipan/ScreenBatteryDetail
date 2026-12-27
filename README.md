# Screen Battery Detail

Android app prototype for iQOO 13 / Android. Kotlin + Jetpack Compose. GitHub Actions builds a debug APK.

## Build with GitHub Actions
1. Create a GitHub repository named `ScreenBatteryDetail`.
2. Upload/push the contents of this folder to the repository root.
3. Open **Actions** and run **Android CI** (or push to `main`).
4. Download `ScreenBatteryDetail-debug` from the completed workflow run's Artifacts section.
5. Install `app-debug.apk` on the phone.

## Current implementation
- A foreground service tracks screen-on/off time and percentage drops, and restarts after reboot or app update.
- Time and drops while plugged in are not counted.
- Drops that happen while tracking is stopped are shown separately.
- A new cycle starts when the battery is full after real discharge.

## Important accuracy limitation
This first build is a functional prototype, not yet a validated reproduction of GSam's BatteryStats calculation. The displayed ON/OFF percentages are **observed battery percentage-point drops**, not direct per-state energy attribution in mAh. Android's displayed battery percentage is integer-granularity and battery level broadcasts may not reveal exactly when fractional discharge occurred. Shizuku permission UI is included as groundwork; privileged `dumpsys batterystats` parsing and validation on the iQOO 13 remain a follow-up task.

## Technical
- minSdk 26, targetSdk 35
- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
