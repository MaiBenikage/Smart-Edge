# Restructure plan

Agreed order for decomposing the codebase. Each phase lands as its own PR or
PRs, and each one must leave CI green and the app behaving the same. See
ADRs 0012 and 0013 in `docs/adr/` for why tests come before
splits and packages come last. `docs/specs/split-spec.md` gives the
file-by-file detail, the execution contexts and the proposals P1 to P6.

## Constraints that apply to every phase

- Frozen component names: see "Hard rules" in `AGENTS.md`. Upgrading from
  the previous release must keep these working: Accessibility, the Quick
  Settings tile, device admin, the notification listener and pinned
  shortcuts.
- `PanelPreferences` keeps one file, `side_panel_prefs`, with the same keys.
  Old backups must still import.
- Threading rules in `docs/architecture/overview.md` do not change.
- The toolchain stays where it is (M5 is parked).

## Prerequisites and PR collisions

- Phase 3 starts only after phases 1 and 2: on 28b850d there is no
  Robolectric, ktlint or detekt, and only 10 pure JVM tests.
- Check Robolectric against AGP 8.3.2 and Kotlin 1.9.24 in the first phase 2
  PR.
- While a move PR is open, no other PR touches the files it moves, and move
  PRs merge quickly. Patches are applied to `master` as diffs, so a move
  breaks any open patch on the same file.

## Phase 1 — tooling (no app code changes)

- `.editorconfig`, plus ktlint and detekt with a baseline, so only new code
  is held to them.
- Dependabot for Gradle and GitHub Actions.
- Move the dependencies hardcoded in `app/build.gradle.kts` into
  `gradle/libs.versions.toml`.
- CI checks:
  - en/es string-key parity
  - frozen component names still present in the manifest and
    `shortcuts.xml`
- Make the `Changelog`, test and lint checks required on `master`. The
  maintainer sets this in the repo settings.
- Issue and PR templates, `CONTRIBUTING.md`, `SECURITY.md`.

## Phase 2 — test seams

- Robolectric tests:
  - `PanelPreferences` export/import round-trips, including an older backup
  - `AppRepository` shortcut-pin migration
- Pull pure decision logic out of views and services, the way
  `SlideStepMath` and `MediaVolumeMath` already are. Then unit-test it:
  - the handle tap/long-press state machine
  - `handlePolicyAllows` / `shouldShowHandle`
  - `AutomationManager` engine-state transitions

## Phase 3 — split the big files (same package)

- `FloatingPanelService` becomes a lifecycle shell that delegates to:
  - `HandleController`: add, gate and sync the edge/notch handles; the
    re-gate in `onEngineReady`; rotation
  - `PanelController`: open and close the side panel and picker
  - `ToolActions`: screenshot, lock, torch, camera, rotation, content
    picker, black screen, favourites
  - `EngineIndicator`: `onEngineLost` and the indicator overlay

  Gesture handling stays in `EdgeHandleView` / `NotchHandleView`.
- `PanelPreferences` becomes feature facades (panel apps, custom items,
  recents, handle/appearance, shortcut IDs) over the same
  `SharedPreferences`. Export/import stays in one place.
- `SidePanelView` and `AppPickerPanelView` move edit/drag mode, custom
  items and the sys-info poller into helper classes.
- Also proposed in [ADR 0015](../adr/0015-adopt-split-spec-proposals-p1-p6.md):
  ToolActions delegates to two helpers (P1), the views get more helpers
  (P2), and the facades also cover text actions, tools/favourites and
  service settings (P3). P6 (each pref's type, default and range declared
  once) is a behaviour change and is its own PR, not part of this phase.
- Target: no file over about 800 lines. `PanelPreferences.kt` reaches it only
  after its callers migrate to the facades, because the delegates stay there
  until then.

## Phase 3b — remaining large files (same package)

- `AppRepository` splits into icon cache, catalogs, static-shortcut XML
  parser and migrations (P4).
- `Extensions.kt` splits by topic (P5).
- Lands after phase 3 and before phase 4, so packages move finished files.

## Phase 4 — packages (optional)

- Only after phase 3. Frozen components stay in the root package.
- Group everything else the way the file map in `docs/architecture/overview.md`
  does:
  - `engine`
  - `handle` / `panel`
  - `gesture`
  - `data`
  - `tools`
  - `settings`
- Move the internal activities with their manifest entries in the same
  commit.

## Phase 5 — polish

- `jvmTarget` 17 (works on AGP 8.3.2).
- `applicationIdSuffix ".debug"` for debug builds.
- Set `rootProject.name`.
- Kover coverage report.
- A few Espresso smoke tests (launch, open settings, settings search).

## Done when

- No file is over about 800 lines (`PanelPreferences.kt` only after its
  callers have migrated).
- Pure logic in each controller and facade has JVM or Robolectric tests.
  Window and service wiring is covered by the device check in the split spec.
- CI enforces lint, style, string parity and the component-name freeze.
- An upgrade install from the previous release keeps every system binding
  working.
