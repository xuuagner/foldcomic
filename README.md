# FoldComic

Lightweight native Android (Kotlin + Jetpack Compose) comic reader optimized for the **Samsung Galaxy Z Fold 7**.

## Implemented Features
- **Adaptive Foldable Display:** Single-page cover and reading on the Z Fold 7 Cover Screen and S23 Ultra; face-down cover spread (Back Cover left, Front Cover right) with 3D rolling flip animation into two-page spreads. The unfolded hinge sits in the gutter between pages, captions stay off the inner hinge edge, and folding or unfolding keeps the exact current page.
- **Mixed Media & Physics:** Supports **WebP/PNG/JPG**, animated **GIF**, **MP4** (plays once automatically per page turn when Autoplay Video is enabled), and **Interactive Physics** Compose scenes (`gravity_orbit`, `pendulum_wave`, `particle_vortex`). Every media type shares the same page frame. Video and GIF hold a first-frame still until motion is ready, play quietly only while that page is on screen, and pause when leaving the page or folding.
- **Minimal UI:** Swipe page turns, including narrow left and right edge strips that stay reserved on interactive pages. A single tap hides or shows the reader controls (**Contents** + **Bookmark** pin). Interactive pages carry one small corner cue. Automatic resume returns to the last page.
- **Progressive Contents & End-of-Issue Menu:** Page 1 links to **Contents** while Pages 2–N stay locked until scrolled through once. **Credits**, **Restart**, and **Settings** (*Update Issue*, *Swipe Direction*, *Autoplay Video*) live inside the End-of-Issue Menu.
- **Non-Destructive Issue Updates:** Checks `latest-issue.json` on launch; updates automatically if not mid-issue, or prompts without overwriting your active issue if mid-read.

## Quick Commands (Windows PowerShell)

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

# Run unit tests + build debug APK
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon

# Install onto connected Galaxy Z Fold 7
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r "app\build\outputs\apk\debug\app-debug.apk"

# Build Play-ready release AAB (R8 minified)
.\gradlew.bat bundleRelease --no-daemon
```

## GitHub Issue Hosting (`latest-issue.json`)
Set `DEFAULT_REMOTE_INDEX_URL` in `app/src/main/kotlin/com/foldcomic/reader/data/IssueRepository.kt` to your raw GitHub `latest-issue.json` URL:

```json
{
  "version": 2,
  "issueId": "issue-02",
  "issueNumber": 2,
  "title": "Issue #2 Title",
  "summary": "Optional release note",
  "bundleZipUrl": "https://github.com/<user>/<repo>/releases/download/issue-02/issue-02.zip"
}
```
