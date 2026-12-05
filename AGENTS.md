# AGENTS.md — maintainer notes for Smart-Edge

This file is for anyone (human or AI) maintaining this repo. It records the
decisions and traps that are not visible from the code alone. If you change a
rule here, say so in the commit message.

## Do not "fix" these — they are intentional

- `versionCode = 1` is intentional by design. Do not bump it.
- ProGuard strips ALL `Log` calls in release builds (see
  `app/proguard-rules.pro`). This is intentional (privacy: no crash-reporting
  service, release logs go nowhere). Keep the stripping; do not re-add
  logging without asking the maintainer.
- The deprecated `startActivityAndCollapse(Intent)` call in
  `PanelTileService.startAction` is necessary: below API 34 it is the only
  overload that exists. It carries a scoped `@SuppressLint` with the
  reasoning — leave it.
- `resourceConfigurations` in `app/build.gradle.kts` is NOT deprecated under
  the toolchain in use (AGP 8.3.2). It would only need replacing with
  `androidResources.localeFilters` if the toolchain is bumped.
- Do NOT backfill the 1.4/1.5 CHANGELOG sections. They were never written and
  the history is intentionally left as-is.
- Do NOT add diagnostic logging without asking. Diagnostic logs added to
  `MediaVolumeApplier` were removed at the maintainer's request.

## Toolchain — M5 is parked

- Current: AGP 8.3.2 / Kotlin 1.9.24 / Gradle 8.6 / SDK 34 / Shizuku 13.1.0 /
  colorpickerview 2.3.0.
- The M5 bump (AGP 9.5.1, Kotlin 2.4.21, Gradle 9.9.1, SDK 36, Shizuku
  13.1.5, colorpickerview 2.5.0) was attempted 2026-11-12 and reverted after
  four CI failures. Blocker: AGP 9.5.1 embeds Kotlin 2.2.0, which cannot read
  2.4.0 metadata (~7,200 cascading errors). Do not retry without a new
  decision from the maintainer. If it is revisited, the alternatives are AGP
  8.6/8.7 with SDK 35, or a later 9.x whose embedded Kotlin reads 2.4.0
  metadata.
- Gradle 9.9.1's daemon cannot connect in this VM (single-use daemon starts
  but the client can't reach it); the 8.6 binary works. To regenerate wrapper
  files for a newer Gradle, run the 8.6 wrapper task with
  `--gradle-version <ver> --distribution-type bin` in an empty dir.

## Build and verify — CI is the source of truth

- Local Gradle builds cannot run in this VM (dependency downloads fail). Do
  not present a local build failure as a code failure — CI is the
  verification.
- JDK: Temurin 17 at `~/jdk-17.0.21+9` (`JAVA_HOME` must be set; `java` is
  not on PATH). Android SDK 34 at `~/android-sdk`. Gradle 8.6 at
  `~/gradle-dist/gradle-8.6/bin/gradle`.
- Local JVM tests only cover pure-math classes: compile with the Gradle 8.6
  embeddable Kotlin compiler (all jars in `~/gradle-dist/gradle-8.6/lib/` on
  its classpath) and run with JUnitCore. Android UI/applier files are NOT in
  the local compile set — CI verifies them.
- CI runs take ~2.5–3.5 min. Wait with `sleep 270` then check the run via
  the public GitHub API. Job logs require admin — read them via a browser
  signed in as the maintainer.
- Lint: `checkReleaseBuilds = true`, `abortOnError = true`. No lint
  baseline.
- After any edit touching a file with secrets (`${{ secrets.… }}` in
  workflows), verify the refs survived: tool output displays them as
  `<redacted>`, and writing that text back literally breaks the file. Check
  with `grep -c 'secrets\.'`.

## Pushing

- Direct git push works from this VM via the GitHub CLI (`gh auth login`,
  scopes `repo` + `workflow`), configured as git's credential helper
  (`gh auth git-credential`). Plain `git push` covers code, workflow files
  and tags — no browser, no approval card.
- SSH does NOT work from this VM: the egress proxy resets SSH connections
  during the handshake on port 22 and on ssh.github.com:443 alike. Do not
  switch the remote to SSH.
- The Meta Muse AI GitHub App lacks the `workflows` permission, so the old
  API/connector push route could never push workflow files. Do not go back
  to it.
- The gh token is stored in plain text at `~/.config/gh/hosts.yml` (this VM
  has no system credential store). It can be revoked at GitHub Settings →
  Applications → Authorized OAuth Apps → GitHub CLI.
- Pushes go to `master` only when the maintainer asks. Tags are `vX.Y.Z`.
  Local commits from this VM use `-c user.name="Muse"
  -c user.email="muse@local"`.

## Releases

- A tag needs its `### vX.Y.Z` section in CHANGELOG.md BEFORE it is pushed,
  or the release workflow fails fast at the changelog check by design (this
  bit v1.5.6).
- Procedure: rename `### Unreleased` → `### vX.Y.Z` in CHANGELOG.md (keep a
  fresh empty `### Unreleased` on top), push to master, then `git tag vX.Y.Z`
  at that head and push the tag. The release workflow tests the tag, builds
  the signed APK, and publishes the GitHub release with the changelog
  section as notes.
- `changelog.yml` requires PRs to master to add a bullet under
  `### Unreleased` (or a new `### vX.Y.Z` section with ≥1 bullet), unless
  the PR carries the `skip-changelog` label.
- v1.5.7 was skipped entirely (v1.5.6 → v1.5.8). F-Droid publishing is
  manual (the maintainer copies the APK).

## Conventions

- Commits use short prefixes: `feat(...)`, `fix(...)`, `ci`,
  `chore(...)`.
- One tick is one hardware step: volume and brightness move 1% per step. The
  maintainer's OnePlus 13 (CPH2653, Android 15) has 160 media steps.
- The app has no NFC. Do not add NFC handling; the OplusNfcTool on the phone
  is a OnePlus/Oppo system component, not called by this app.
- See `docs/ARCHITECTURE.md` for the component map, `docs/DECISIONS.md`
  for why things are the way they are, and `docs/OPEN_CHECKS.md` for the
  device-only items still awaiting confirmation.
