# GitHub Releases and update distribution

Status: **Implemented in the app; release process can be improved later**

## Current behavior

- The user manually taps **Check for updates** in Settings.
- The app checks the latest GitHub Release for `imabdram/casri-data-amtel`.
- If a newer release has an `.apk` asset, the app opens the APK download in the system browser.
- The app does not check for updates in the background and does not silently install updates.
- The release APK should be signed before it is published.

The implementation is in `app/src/main/java/com/amtel/autorecharge/data/update/GithubReleaseUpdateChecker.kt`, with the Settings UI wired through `SettingsViewModel` and `SettingsScreen`.

## Upload an APK so the button can find it

The checker calls GitHub's **latest release** API for `imabdram/casri-data-amtel`. It reads the release `tag_name`, removes an optional leading `v`, compares the numeric version with the installed app version, and selects the first release asset whose filename ends in `.apk` (case-insensitive). The button can offer the APK only when the tag is newer and that APK asset is attached to the latest published release.

1. **Choose a higher version.** Increase `versionCode` and set the new `versionName` in `versions.gradle.kts`. Use a numeric dotted version such as `1.1.0`; the release tag should match, for example `v1.1.0`. The tag without the leading `v` must compare higher than the version on the phone.
2. **Prepare the release.** Update `CHANGELOG.md`, run the project's required tests, and build `assembleRelease` with the configured release keystore. The app's Gradle configuration can fall back to debug signing when the keystore is absent, so a successful build alone does not prove the APK is suitable for distribution.
3. **Locate and inspect the APK.** The expected output is `app/build/outputs/apk/release/app-release.apk`. Confirm it is signed with the intended release key. Keep that signing key and its passwords private and backed up; future APKs must use the same signing identity so Android can update an existing installation.
4. **Create a published GitHub Release.** In the `imabdram/casri-data-amtel` repository, create a release with tag `vX.Y.Z` matching the app's `versionName`, add release notes, and publish it. A draft or prerelease may not be returned as the latest release by the endpoint used by this checker, so publish it as a normal release for the update check.
5. **Attach the APK asset.** Upload `app-release.apk` (or another clearly named `.apk` file) to that release. Do not upload only a source archive; the checker needs an APK asset in the release's assets list.
6. **Verify the public release.** Open the release page and confirm the tag and downloadable APK asset are visible. The repository's latest-release API must return that release and asset.
7. **Verify from an older installed build.** Install an older version signed with the same key, connect to the internet, open Settings, and tap **Check for updates**. Confirm the new version is offered and **Download update** opens the APK download. Installing the APK should update the existing app and retain its local data. Also confirm that the current version reports that it is up to date.

### Common reasons the button does not offer an update

- The release is still a draft, is not the latest published release, or is marked prerelease.
- The release tag is missing, malformed, or not numerically newer than the installed `versionName`.
- The APK was not attached as a release asset, or its filename does not end in `.apk`.
- The GitHub repository or release is private/inaccessible to the unauthenticated API request.
- The APK is signed with a different key, so Android will refuse an in-place update after download.
- The phone has no internet access or GitHub is temporarily unavailable.

Never publish a debug-signed APK for normal users. The debug-signing fallback exists to let local release builds verify the shrinker pipeline; configure the real release keystore for distribution.

## Release checklist

The project helper at `dev-tools/scripts/publish-github-release.ps1` automatically increments the patch version and Android `versionCode` before each publishing run, then builds, verifies the signature, and uploads the APK to the matching GitHub Release. Use `-BumpType Minor` or `-BumpType Major` when appropriate. It requires GitHub CLI authentication and the real release keystore, and refuses to overwrite an existing APK asset. Review the release notes and page after it completes. Ordinary local builds do not change version numbers.

1. Update the version in `versions.gradle.kts`.
2. Update `CHANGELOG.md` with the user-visible changes.
3. Run the required unit tests and release build.
4. Verify the APK is signed with the configured release keystore.
5. Create a GitHub Release with a matching tag such as `v1.1.0`.
6. Attach the signed APK as a release asset whose filename ends with `.apk`.
7. Confirm that **Check for updates** finds the release and that the download opens correctly.

## Future improvements

- Add a documented signing-key backup and rotation procedure.
- Add a repeatable release workflow or CI job after repository secrets and permissions are approved.
- Add release notes and a minimum-supported-version policy.
- Consider checksum/signature verification before download, without enabling silent installation.
- Keep update checks user-triggered and preserve offline operation when no check is requested.

Never place keystore passwords, signing keys, GitHub tokens, or other secrets in the repository or APK.
