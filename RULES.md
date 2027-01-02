# RULES.md — Project Logic & Constraints

## 1. Non-Negotiables
- **Single app:** Ship every public release as the same app, `com.foldcomic.reader`, signed with the existing permanent key so it installs as an update.
- **Published data:** Never rename, move, or break the format of `latest-issue.json` or `issues-index.json` on `main`; installed builds, including older ones, read both. Keep any added field optional for older builds.
- **Release:** Increase `versionCode` in `app/build.gradle.kts` for every public release, then publish from `main` with a `v*` tag only after the owner approves. Any `v*` tag starts the signed release workflow.
- **Out of Scope:** Separate public versions of the app for different devices.

## 2. Core Numbers & Thresholds
- **Android support:** Minimum SDK 29; compile and target SDK 36; Java 17.
- **Offline packs:** The three newest issue packs are kept for offline reading. Older packs download when tapped.
- **Bundled issue:** `issue-01` is always available and does not use an offline pack slot.
- **Library columns:** Two on the unfolded inner screen; one on the cover screen.
- **Downloads:** Connect timeout 20 seconds; pack read timeout 120 seconds.

## 3. State & Edge Cases
- **Normal Flow:** Read a single page on the cover screen -> open a cover spread and two-page spreads when unfolded -> tap to show Contents and Bookmark -> resume saved progress -> open the Library from the end menu.
- **New issue published:** Add it to `issues-index.json`, then update `latest-issue.json`, which describes only the newest issue, and increase its `version`.
- **Invalid catalog entry:** The parser drops entries with a blank `issueId`, an `issueNumber` of zero or less, or a blank title, and keeps only the first entry for each `issueId`.
- **Catalog merge:** When merging catalogs, the primary catalog overrides matching entries from the fallback. The app bundles a fallback at `app/src/main/assets/issues-index.json`.
- **Downloads:** Every issue pack must contain `issue.json` and all referenced cover and page assets.
- **Cleanup:** Never evict the currently open issue or the bundled issue.

## 4. Data & Naming Conventions
- **Identifiers:** `issueId` uses `issue-01`, `issue-02`, and so on. Kotlin files and classes use PascalCase.
- **latest-issue.json:** `version`, `issueId`, `issueNumber`, `title`, `summary`, `bundleZipUrl`. The `version` field is separate from the app's `versionCode`.
- **issues-index.json:** An `issues` array with `issueId`, `issueNumber`, `title`, `summary`, `coverImageUrl`, `bundleZipUrl`, and `bundled`. The bundled issue uses an empty `bundleZipUrl`.
- **Asset Paths:** Packs in `issues/issue-NN.zip`; covers in `issues/covers/issue-NN.webp`; bundled content in `app/src/main/assets/`.
- **Single Source:** Do not hardcode values listed in Section 2 in multiple files.
