# casri data amtel — README

Offline-first Android auto-recharge app for Amtel. Core workflows—including incoming SMS processing, customer/payment matching, local data access, and sending bundles through the device's SIM/USSD service—work without internet. Internet is used only for optional features such as manually checking GitHub Releases; future data synchronization will also require internet when implemented.

## Prerequisites

- Android SDK at `C:\Users\dhom\AppData\Local\Android\Sdk` (or set `ANDROID_HOME`)
- Java 17+ (JAVA_HOME or `java` on PATH)
- Gradle 8.7 (wrapper provided; see workaround below if download fails)

## Build

```bash
export ANDROID_HOME=/c/Users/dhom/AppData/Local/Android/Sdk
./gradlew assembleDebug
```

If the Gradle wrapper cannot download the distribution due to network timeouts, use the locally extracted Gradle:

```bash
export PATH="/c/Users/dhom/.gradle-dl/gradle-8.7/bin:$PATH"
gradle assembleDebug --no-daemon
```

Or pre-populate the wrapper cache once:

```bash
cp /c/Users/dhom/.gradle-dl/gradle-8.7-bin.zip \
  /c/Users/dhom/.gradle/wrapper/dists/gradle-8.7-bin/bhs2wmbdwecv87pi65oeuq5iu/
```

## Test

```bash
export ANDROID_HOME=/c/Users/dhom/AppData/Local/Android/Sdk
./gradlew testDebugUnitTest
```

## Release Build

```bash
export RELEASE_KEYSTORE_PATH=/path/to/keystore.jks
export RELEASE_KEYSTORE_PASSWORD=your_store_password
export RELEASE_KEY_ALIAS=your_alias
export RELEASE_KEY_PASSWORD=your_key_password
./gradlew assembleRelease
```

Release builds run R8 and require a signing config.

## GitHub updates

Settings can check the latest published release at `https://github.com/imabdram/casri-data-amtel/releases/latest`. To make the button offer an update, publish a normal GitHub Release with a numeric tag newer than the installed app version (for example, `v1.1.0` for app version `1.1.0`) and attach the APK built with the configured release key as an asset whose filename ends in `.apk`. The user starts the check manually, and the APK opens in the system browser for download. See [the release upload and verification plan](docs/future-updates/03-release-operations/01_GITHUB_RELEASES.md) for the full checklist and troubleshooting.

## Install

Transfer `app/build/outputs/apk/debug/app-debug.apk` to the device and install. Grant all runtime permissions (SMS, Phone, Notifications, Battery optimization) on first launch.

## Project Layout

See `CORE_APP_PLAN.md` for the consolidated product plan. Use `DEEPSEEK_MASTER_HANDOFF.md` for the complete DeepSeek implementation brief, `DEEPSEEK_IMPLEMENTATION_SEQUENCE.md` for the one-task-at-a-time sequence, and `PLAN_ALIGNMENT_AUDIT.md` to distinguish implemented work from planned UX improvements. Detailed references are in `ARCHITECTURE.md`, `DATABASE.md`, `SMS_FORMATS.md`, `USSD_FLOW.md`, `UX_INSPECTION.md`, `UI_DESIGN_PLAN.md`, and `ULTRA_RESPONSIVE_PLAN.md`.

## Performance measurement

Phase 1 benchmark setup and the measurement rules are documented in `docs/PERFORMANCE.md`. Run `:benchmark:connectedCheck` on an authorized physical device before claiming performance improvements.
