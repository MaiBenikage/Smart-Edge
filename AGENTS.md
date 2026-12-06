# AGENTS.md — maintainer notes for Smart-Edge

This file is for anyone, human or AI, who maintains this repo. It records
decisions and traps you can't see from the code alone. If you change a rule
here, say so in the commit message.

This file is tool-neutral. Put notes about your own machine, VM or agent in
a gitignored `AGENTS.local.md` (paths, proxies, credentials, commit
identity). Never commit tokens, token locations or machine paths.

Read first: `docs/README.md` (the map). Then, for the area you touch:
`docs/architecture/overview.md` (component map, threading),
`docs/adr/` (settled choices; do not re-report them),
`docs/api/` (frozen interfaces: exported components, intents, backup
format), `docs/development/open-checks.md` (device-only items) and
`docs/specs/restructure-plan.md` (the agreed refactor plan and its order),
with its file-level detail in `docs/specs/split-spec.md`.

## Do not "fix" these — they are intentional

- `versionCode = 1` is intentional by design. Do not bump it.
- ProGuard strips ALL `Log` calls in release builds (see
  `app/proguard-rules.pro`). This is intentional for privacy: there is no
  crash-reporting service, so release logs go nowhere. Keep the stripping,
  and do not re-add logging without asking the maintainer.
- The deprecated `startActivityAndCollapse(Intent)` call in
  `PanelTileService.startAction` is needed: below API 34 it is the only
  overload that exists. It carries a scoped `@SuppressLint` that explains
  why, so leave it.
- `resourceConfigurations` in `app/build.gradle.kts` is NOT deprecated under
  the current toolchain (AGP 8.3.2).
- Do NOT backfill the 1.4/1.5 CHANGELOG sections.
- Do NOT add diagnostic logging without asking.
- The app has no NFC. Do not add NFC handling.

## Hard rules (break these and users break)

- **Frozen component names.** Never rename these classes or move them out
  of `com.imi.smartedge.sidebar.panel`, because the system, launchers or
  saved user state bind to them:
  - `SidePanelApp`, `MainActivity` (launcher)
  - `ToggleActivity`, which `res/xml/shortcuts.xml` names in full, and
    pinned shortcuts depend on it
  - `ProcessTextActivity`
  - `FloatingPanelService`, `PanelAccessibilityService` (and its
    accessibility config), `NotificationTrackingService`, `PanelTileService`
  - `BootReceiver`, `SmartEdgeDeviceAdminReceiver`

  If a move is unavoidable, keep the old name with an `activity-alias`.
  The internal, non-exported activities (settings, setup, picker) may move,
  but only with the manifest edit in the same commit.
- **String parity.** Every key in `res/values/strings.xml` must exist in
  `res/values-es/strings.xml`, and the reverse. Add both in the same commit.
- **Prefs compatibility.** `PanelPreferences` stays one `SharedPreferences`
  file (`side_panel_prefs`) with its existing keys. Export/import must keep
  reading older backups.
- **Overlay threading.** Overlay and `WindowManager` work stays on the main
  thread, and handles never use a Snackbar.
- **Pushes.** Work goes on a branch with a draft PR. Push to `master` only
  when the maintainer asks. Tags are `vX.Y.Z`.

## Toolchain — M5 is parked

- Current: AGP 8.3.2 / Kotlin 1.9.24 / Gradle 8.6 / SDK 34 / Shizuku 13.1.0 /
  colorpickerview 2.3.0.
- The M5 bump (AGP 9.5.1, Kotlin 2.4.21, Gradle 9.9.1, SDK 36) was reverted
  on 2026-11-12. AGP 9.5.1 embeds Kotlin 2.2.0, which cannot read 2.4.0
  metadata. Do not retry without a new maintainer decision. If it is
  revisited, the alternatives are AGP 8.6/8.7 with SDK 35, or a later 9.x
  whose embedded Kotlin reads 2.4.0 metadata.

## Build and verify — CI is the source of truth

- Needs JDK 17 and Android SDK 34.
  - Unit tests: `./gradlew :app:testDebugUnitTest`
  - Lint and release build: `./gradlew :app:lintRelease :app:assembleRelease`
- CI (`test.yml`, `ci.yml`) runs exactly these. If you can't build
  locally, treat CI as the verification, and never report a local
  environment failure as a code failure.
- Lint: `checkReleaseBuilds = true`, `abortOnError = true`, no baseline.
- Unit tests cover only the pure logic pulled out of Android code. View,
  service and applier behaviour needs a device: add it to
  `docs/development/open-checks.md` rather than claiming it works.
- Release and CI procedures: `docs/runbooks/`.
- Workflow files contain `${{ secrets.… }}` refs. Some tools show them as
  `<redacted>`, and writing that text back literally breaks the file.
  After editing a workflow, check that the refs survived, for example with
  `grep -c 'secrets\.'`.

## Changelog and releases

- Every PR to `master` adds a `- ` bullet under `### Unreleased` in
  `CHANGELOG.md`, or carries the `skip-changelog` label. `changelog.yml`
  enforces this.
- A tag needs its `### vX.Y.Z` section on master BEFORE the tag is pushed;
  otherwise `release.yml` fails fast by design.
- Procedure:
  1. Rename `### Unreleased` to `### vX.Y.Z`, keeping a fresh empty
     `### Unreleased` on top.
  2. Merge that to master.
  3. Tag the head as `vX.Y.Z` and push the tag.

  The release workflow tests the tag, signs the APK and publishes the
  release with that section as its notes.
- v1.5.7 was skipped on purpose. F-Droid publishing is manual.

## Conventions

- Commit prefixes: `feat(...)`, `fix(...)`, `ci`, `docs`, `chore(...)`.
- One tick is one hardware step: volume and brightness move one step per
  tick. Don't assume 15 media steps; some phones have 160.
- Keep docs free of hard counts that rot (file counts, line counts). If a
  count matters, date it.

## Documentation

- Update the affected docs in the same PR as the code. `docs/README.md`
  maps changes to the docs they touch.
- ADRs in `docs/adr/` are append-only. A changed decision gets a new
  numbered ADR, and the old one's `Status` becomes `Superseded by NNNN`.
  Don't rewrite or delete records.
- The tables in `docs/api/` are generated. After changing a pref key, an
  intent constant or a gesture code, run
  `python3 scripts/docs/gen_api_docs.py` and commit the result. The `docs`
  CI check fails on stale tables, broken relative links, missing repo paths
  and ADR numbering gaps.
