# casri data amtel — README

Offline-first Android auto-recharge app for Amtel. Core workflows—including incoming SMS processing, customer/payment matching, local data access, and sending bundles through the device's SIM/USSD service—work without internet. Internet is used for optional features such as manually checking GitHub Releases and synchronizing customer and payment records across authorized devices.

For the complete description of behavior implemented in code—including payment decisions, duplicate handling, manual review, queue recovery, reversals, backup limits, permissions, and release signing—see [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md). It complements [ARCHITECTURE.md](ARCHITECTURE.md), [DATABASE.md](DATABASE.md), [SMS_FORMATS.md](SMS_FORMATS.md), and [USSD_FLOW.md](USSD_FLOW.md).

## Prerequisites

Online account sign-in and customer synchronization are implemented alongside the protected admin website in `admin-web/`. Customer sync is optional and incremental; Room remains the local source of truth, and SMS/recharge flows remain available offline. See the [online implementation order](docs/future-updates/00_ONLINE_SYNC_WEBSITE_ORDER.md) and [Vercel admin deployment guide](docs/WEBSITE_DEPLOYMENT.md). Backend credentials must remain server-side and must never be stored in this repository or an APK.

### Mobile API URL

Set `ONLINE_API_BASE_URL` as a Gradle property or environment variable when building the app, for example `-PONLINE_API_BASE_URL=https://your-public-api.example`. The value must be an HTTPS API origin/path publicly reachable from mobile devices; Vercel deployment-protection bypass secrets are not a substitute for public reachability. If the value is blank, the app clearly reports that online sync is unavailable. Do not put Vercel bypass secrets, Neon/database credentials, or authentication secrets in Gradle properties, `BuildConfig`, or the APK.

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

Release builds run R8 and must use the configured release signing key. Android only permits an in-place update when the installed APK and new APK have the same signing certificate. If `adb install -r` reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, check key continuity; uninstalling can erase local data. See [USB release troubleshooting](dev-tools/README.md#release-signing-and-usb-install-failures).

For local verification only, `assembleRelease` falls back to debug signing when no release keystore is configured. The GitHub publishing script rejects debug-signed APKs; configure the release key before publishing or distributing an APK.

## GitHub updates

Settings shows the installed version from the APK's `BuildConfig` and, after checking, reports the latest GitHub release version alongside it. The check uses `https://github.com/imabdram/casri-data-amtel/releases/latest`. To make the button offer an update, publish a normal GitHub Release with a numeric tag newer than the installed app version (for example, `v1.1.0` for app version `1.1.0`) and attach the APK built with the configured release key as an asset whose filename ends in `.apk`. The user starts the check manually, and the APK opens in the system browser for download. See [the release upload and verification plan](docs/future-updates/03-release-operations/01_GITHUB_RELEASES.md) for the full checklist and troubleshooting.

## Install

USB install scripts and release publishing commands are documented in [dev-tools/README.md](dev-tools/README.md). The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`; the release APK is at `app/build/outputs/apk/release/app-release.apk`. Grant required Android permissions on first launch. A release APK signed by a different key cannot update the installed package in place.

## Project Layout

See `docs/planning/CORE_APP_PLAN.md` for the product plan. Use `IMPLEMENTED_LOGIC.md` as the current code-behavior reference; planning and design documents are proposals unless the implementation audit confirms them. `docs/planning/DEEPSEEK_MASTER_HANDOFF.md` and `docs/planning/DEEPSEEK_IMPLEMENTATION_SEQUENCE.md` are historical implementation briefs. `docs/planning/PLAN_ALIGNMENT_AUDIT.md` records alignment and known gaps. Detailed references include `ARCHITECTURE.md`, `DATABASE.md`, `SMS_FORMATS.md`, `USSD_FLOW.md`, `docs/audits/UX_INSPECTION.md`, `docs/planning/UI_DESIGN_PLAN.md`, and `docs/planning/ULTRA_RESPONSIVE_PLAN.md`.

## Performance measurement

Phase 1 benchmark setup and the measurement rules are documented in `docs/PERFORMANCE.md`. Run `:benchmark:connectedCheck` on an authorized physical device before claiming performance improvements.
