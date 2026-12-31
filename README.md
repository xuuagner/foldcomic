# FoldComic

FoldComic is a lightweight native Android comic reader built with Kotlin and Jetpack Compose for the **Samsung Galaxy Z Fold series** and other Android devices.

On a folded cover screen the reader shows a single page. Unfolded, it opens a face-down cover spread and two-page spreads across the hinge. Issues can mix WebP/PNG/JPG art, animated GIFs, MP4 motion panels, and interactive physics scenes. A tap reveals Contents and Bookmark; progress resumes automatically.

After finishing an issue, the end menu includes **Library**. That cover grid lists every issue in `issues-index.json`, pins the issue you are reading at the top, and uses two columns on the unfolded inner screen or one column on the cover screen. The three newest issues stay on the device for offline reading; older packs download when you tap them. Issue #1 stays bundled. `latest-issue.json` still describes only the newest issue so older installed builds keep receiving update prompts.

## Install the latest release

1. Open [GitHub Releases](https://github.com/xuuagner/foldcomic/releases).
2. Download the signed APK named `FoldComic-v*.apk` from the latest release.
3. On your Android device, allow installs from that source if prompted, then open the APK to install **FoldComic**.

The matching `FoldComic-v*.aab` file is the Google Play upload bundle.

## Personal testing vs public release

| Branch / tag | Purpose | Install name |
| --- | --- | --- |
| `dev` | Personal testing builds | **FoldComic Dev** (`com.foldcomic.reader.debug`) |
| `main` + `v*` tag | Public release | **FoldComic** (`com.foldcomic.reader`) |

Work on `dev` and install the debug APK for day-to-day testing on a Galaxy Z Fold 7. **FoldComic Dev** and **FoldComic** can stay installed side by side. Merge to `main` when a build is ready for the public, then push a version tag such as `v1.0.0` to publish a signed GitHub Release.

GitHub Actions builds the debug APK on pushes and pull requests to `dev` and `main`. Tagging `v*` (or running the Android Release workflow) produces the signed APK and AAB.

## Signed release secrets

Create a release keystore once:

```bash
keytool -genkeypair -v -keystore foldcomic-release.jks -alias foldcomic -keyalg RSA -keysize 2048 -validity 10000
```

Keep `foldcomic-release.jks` private. Encode it for GitHub with `base64 -w 0 foldcomic-release.jks`, then add these repository secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The release workflow fails with a clear error if any of those secrets are missing. Local `assembleRelease` and `bundleRelease` still succeed unsigned when the matching environment variables are unset.

## Local commands (Windows PowerShell)

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

# Personal testing: unit tests + FoldComic Dev debug APK
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon

# Install FoldComic Dev onto a connected Galaxy Z Fold 7
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r "app\build\outputs\apk\debug\app-debug.apk"

# Unsigned local release APK / Play AAB (R8 minified)
.\gradlew.bat assembleRelease bundleRelease --no-daemon
```

## License

Copyright (c) 2026 Keith Wagner. All rights reserved. See [LICENSE](LICENSE).
