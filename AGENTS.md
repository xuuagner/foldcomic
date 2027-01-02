# AGENTS.md — Repository Rules

## 1. Project Scope
- **Project:** FoldComic
- **Stack:** Kotlin / Jetpack Compose / Android (Gradle)
- **Goal:** A single native Android comic reader for the Samsung Galaxy Z Fold series and other Android devices.

## 2. Context Isolation & Boundaries
- Treat Obsidian vaults and `docs/reference/` as **read-only**.
- Only edit files inside the task's explicitly scoped folder.
- Do not modify `.env`, API keys, or unrelated directories.
- Ask before deleting files, renaming assets, or running destructive terminal commands.
- Keep personal names and local machine paths out of code, branding, and documentation; use `xuuagner` when an owner handle is needed.
- Never commit secrets, API keys, tokens, private keys, or keystores, and never expose privileged credentials to client code. A placeholder-only `.env.example` is allowed.
- **License:** All Rights Reserved, including the app, comic artwork, issues, and related assets. Keep the existing [LICENSE](LICENSE); do not change it without the owner's approval.
- Keep the release keystore and its passwords outside the repository; the permanent signing key is the same for every release.

## 3. Source of Truth
- Read [RULES.md](RULES.md) before making logic or architecture changes, and follow it.
- Do not rely on prior chat history for rules or decisions.
- Separate verified facts from provisional ones. Cite sources for specifications and do not invent missing values.
- Data models: `app/src/main/kotlin/com/foldcomic/reader/model/IssueModels.kt`. CI: `.github/workflows/`.

## 4. Workflow & Safety
- **Plan first:** Plan and define scope with the owner before building, refactoring, or executing major changes. Confirm the goal, the files or folders involved, and what "done" looks like. Start only after approval, and stop for approval at each phase gate.
- **Policy:** Request review on diffs before finalizing edits.
- **Checkpoints:** Assume changes are committed to Git before and after each task.
- **Git:** Work on a branch and open a pull request into protected `main`. Never push directly to `main`. Never merge pull requests; only the repository owner merges.
- **Commits:** Check `.gitignore` before committing. Use a noreply email address for commits, never a personal Gmail address.
- The `dev` branch builds **FoldComic Dev** for personal testing. Public builds and comic updates come from `main`, which only the owner merges into and tags.
- **Tests:** Run the test and build commands below after code changes and report the exact output.
- **Output:** Keep responses concise—list changed files and any open issues. Summarize changes in plain English.

**Commands** (run from the repository root)

Setup and run:

```bash
./gradlew assembleDebug --no-daemon
```

Test and build:

```bash
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

Requires JDK 17 and Android SDK 36. On Windows PowerShell, use `.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon`.
