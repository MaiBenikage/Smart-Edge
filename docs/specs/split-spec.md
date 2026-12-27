# Codebase split specification

This spec details `docs/specs/restructure-plan.md` and ADR 0013
(`docs/adr/`). It doesn't replace them. Where they disagree, they win. It was written on master 64b61b5 and its numbers were refreshed on
master 28b850d (2026-12-27): 22,474 lines in the 52 Kotlin files of the one
package. The phase order and the names come from the agreed plan.
Anything beyond it is listed in section 7 as a proposal and needs your
approval.

## 1. Invariants (every PR)

1. **Behaviour stays the same.** A PR either moves code without changing it,
   or extracts pure logic and adds tests for it. Never both.
2. **Frozen component names** (AGENTS.md hard rules) never move.
3. **`side_panel_prefs`** keeps one file with the same keys, and old backups
   still import.
4. **The toolchain stays where it is** (M5 is parked).
5. **Threading.** See section 2. Every executor keeps its owner,
   dispatcher and thread. A split moves code together with the executor it
   runs on. It never merges, adds or removes one.

6. **PR collisions.** The patch pipeline applies diffs to `master`, so a
   file move breaks every open patch that touches the moved file. While a
   move PR is open, no other PR touches the files it moves, and move PRs are
   merged quickly. A bug fix goes in before the move or after it, never
   between.

## 1a. Prerequisites (before phase 3)

On 28b850d none of these exists, so phase 3 cannot start yet:

- Phase 1 tooling: no ktlint, detekt, Kover or version catalog entries for
  test libraries.
- Phase 2 tests: only 10 JVM tests exist, all for pure helpers. There is no
  Robolectric test, so the backup round-trip, the import cases and the
  shortcut-pin migration are not covered.
- Robolectric has not been checked against AGP 8.3.2, Kotlin 1.9.24 and the
  current compile SDK. Check that in the first phase 2 PR.

## 2. Execution contexts (as they are on 28b850d; unchanged by this work)

| Executor | Owner | Runs on | Used for |
|---|---|---|---|
| `serviceScope` | FloatingPanelService | Main + Job | the service's own coroutines |
| `iconPreloadScope` | AppRepository | IO + SupervisorJob | icon preloading |
| `scope` | AutomationManager (object) | IO + SupervisorJob | engine probes, Shizuku/root work |
| `_scope` | AppPickerPanelView | Main + Job, recreated on attach | picker loading |
| `lifecycleScope` | AppPickerActivity, settings activities, dialogs | Main/IO per launch | settings I/O |
| `shellExecutor` | MediaVolumeApplier | single daemon thread `MediaVolumeApplier-shell` | volume shell sets. The isolation is the design: the main-thread set is skipped while batches are in flight |
| `autoActionExecutor` | ActionDispatcher | single daemon thread `SmartEdge-AutoAction` | automation actions |
| `collectExecutor` | PanelAccessibilityService | single thread | window-content collection |

**Rules for the split:**

- The new service controllers run on the main thread. They launch through
  the `serviceScope` that's passed in, and never create their own scope.
- Code that today runs on another executor stays on that executor after it
  moves. For example, ToolActions calls `MediaVolumeApplier`, which keeps
  its shell thread.
- Ownership stays the same: `iconPreloadScope` stays with the repository,
  and AutomationManager keeps its own scope.
- `docs/architecture/overview.md` gets this table under "Threading rules". It
  replaces the current wording, which names only `serviceScope` and the
  volume executor.

## 3. Phase 1: tooling (no app code)

As agreed:

- `.editorconfig`, ktlint and detekt with a baseline
- Dependabot
- the version catalog for hardcoded dependencies
- CI checks for en/es string parity and frozen names (manifest and
  `shortcuts.xml`)
- required checks, which you set in repo settings
- issue/PR templates, CONTRIBUTING and SECURITY

## 4. Phase 2: test seams (before any split)

**Robolectric:**

- `PanelPreferences` export → import → export round-trip, with a backup
  checked in from v1.5.9 as the "older backup".
- Import clamping and whitelist cases.
- `AppRepository` shortcut-pin migration (`migrateShortcutPinsIfNeeded`,
  `sameShortcutTarget`).

**Pure extraction plus JVM tests**, the way `SlideStepMath` and
`MediaVolumeMath` are done:

- **Handle tap/long-press state machine**, out of
  `EdgeHandleView.onTouchEvent` (lines 467–741) and `handleTap`:
  - inputs: down, move, up, cancel, timeout; plus a gesture-prefs snapshot
  - outputs: tap(n), long-press, slide step, drag start/end
  - tests: tap and long-press never both fire; multi-tap windows; slide
    reversal direction
  - the view keeps drawing, window flags and haptics
  - `NotchHandleView` reuses the machine for taps
- **`handlePolicyAllows` / `shouldShowHandle`**, as a pure function of
  (prefs snapshot, foreground package, isLauncher, orientation, keyboard).
  Tests cover hide-in-packages, the whitelist, home-only and landscape.
- **AutomationManager engine-state transitions**, as a pure
  `nextState(prev, shizukuOk, rootOk)` covering lines 137–142 and 235–266.
  Tests cover UNKNOWN→READY firing `onEngineReady`, SHIZUKU_AND_ROOT
  degrading to ROOT_READY, and loss to NONE.

Exit: every phase 3 split below has a test that touches the logic it moves.

## 5. Phase 3: split the big files (same package)

### 5.1 FloatingPanelService: lifecycle shell plus four parts (agreed names)

| Part | Takes over |
|---|---|
| **HandleController** | `getLauncherPackages`, `isCurrentPackageLauncher`, `handleHeightPx`, `shouldShowHandle`/`handlePolicyAllows` (calling the phase 2 function), `syncHandleVisibility`, `addEdgeHandle`, `addNotchHandle`, the rotation part of `onConfigurationChanged`, the re-gate in `onEngineReady` |
| **PanelController** | `initRootLayout`, `initSidePanel`, `initPickerPanel*`, `openPanel`, `closePanel`, `updateBlur`, the picker toggle/open/close, `refreshApps`, the package and close-system-dialogs receivers; owns `isPanelOpen`, `isPickerOpen`, `currentFolderId` |
| **ToolActions** | screenshot (trigger, automation, UI restore), lock, torch and its callback, camera, rotation, **content picker**, **black screen** (activate/deactivate, brightness restore, session persistence, keyguard), favourites, `adjustVolume`, `adjustBrightness` |
| **EngineIndicator** | `onEngineLost`/`showEngineLost` and the indicator overlay (`ensureIndicatorOverlay`, `showIndicator`, `hideIndicatorNow`) |

The service shell keeps:

- the lifecycle (`attachBaseContext`, `onCreate`, `onStartCommand` as the
  action router, `onConfigurationChanged`, `onDestroy`)
- the companion constants
- the notification and foreground state
- `removeView` and the system-bar helpers
- the wiring

That's about 700 lines.

**Contracts:**

- Parts take the service `Context`, `PanelPreferences`, `serviceScope` and
  narrow callbacks. For example, ToolActions gets `closePanel()` and
  `isPanelOpen` from PanelController. No part holds the service itself.
- Each part has `dispose()`. `onDestroy` calls them and keeps today's order
  of view removal, black-screen brightness restore and receiver unregister.
- Gestures stay in `EdgeHandleView` / `NotchHandleView`. There's no
  gesture router.

**Size conflict:** ToolActions as agreed came to about 1,160 lines on
64b61b5 (screenshot and tools about 380, content picker about 330, black
screen about 450). Those parts were not re-measured: re-measure them before
the split, because FloatingPanelService is now 3,027 lines. That is over the
800-line target, so P1 (proposed) splits it.

### 5.2 PanelPreferences: facades over the same file (as agreed)

Facades over the one `SharedPreferences`, each one a class that holds the
shared instance:

- **panel apps:** list, labels, add/remove/isInPanel, sidebar cap
- **custom items:** add/update/remove/reorder/resync
- **recents:** section, history size, `saveRecentLaunch`
- **handle/appearance:** side, offset, gestures, hide-in-packages,
  whitelist, theme, colours, opacity, scale, columns, icon pack
- **shortcut IDs:** `issueShortcutId`, `isIssuedShortcutId`

Export/import stays in one place, in `PanelPreferences`. The existing
properties become one-line delegates, so callers (34 files) don't change in
the same PR. They migrate later, one area per PR. Until the callers have
migrated, the delegates stay in `PanelPreferences.kt`, so that file is not
expected to reach the 800-line target before then.

Not named in the agreed list, so they stay in `PanelPreferences` unless P3
is approved:

- text actions
- favourites and tool visibility
- `toggleService`, the write-settings prompt and language

### 5.3 SidePanelView and AppPickerPanelView (as agreed)

Helper classes, same package:

- **SidePanelView:**
  - edit/drag mode: the ItemTouchHelper callback and separator drag
  - the sys-info poller (`updateSystemInfo` runnable, start/stop on
    attach/detach)
- **AppPickerPanelView:**
  - custom-item editing: add/edit/cancel/delete/toggle/save,
    `isValidCustom` (stays `internal`, so `IsValidCustomTest` only changes
    its import), `commitPendingEdits`
  - the custom-item touch callback

Both views still end up over 800 lines after only these moves (they are
1,970 and 1,906 lines on 28b850d). P2 (proposed) covers the rest.

## 6. Phase 4: packages (optional, after phase 3)

These are the groups in `docs/architecture/overview.md`. Frozen components stay in the root.

| Package | Contents |
|---|---|
| `engine` | AutomationManager (frozen services stay in root) |
| `handle` / `panel` | EdgeHandleView, NotchHandleView, HandleController / SidePanelView, AppPickerPanelView, PanelAppsAdapter, AppsRecentSplit, PanelController, EngineIndicator |
| `gesture` | SlideStepMath, PercentStepAccumulator, VolumeStepMath, MediaVolumeMath, SpringAnimator, the phase 2 state machine |
| `data` | PanelPreferences and its facades, AppRepository, RecentAppsManager, CustomItemJson, CustomItemValidation, IconPackManager, IconPackPickerDialog |
| `tools` | ToolActions, MediaVolumeApplier, BlackScreenBrightnessController, ActionDispatcher, ToolIconHelper, ToolsLayout |
| `settings` | the settings activities, SetupActivity, SecureSettingsDialog, AccessibilityGuideDialog |

- Internal activities move together with their manifest entries in the same
  commit.
- Each package is one `git mv` PR, with no edits except package and import
  lines.

## 7. Proposals beyond the original plan (proposed, ADR 0015)

These six are proposed, not yet approved. P1 to P5 are scheduled in the PR
order in section 8 if approved. P6 is a behaviour change and is not part of
the refactor sequence. See [ADR 0015](../adr/0015-adopt-split-spec-proposals-p1-p6.md).

| # | Proposal | Why | Lands in |
|---|---|---|---|
| P1 | ToolActions stays the single entry point but delegates to two helper classes in the same package: ContentPickerHelper and BlackScreenHelper | keeps the agreed name and ownership while meeting the 800-line target | phase 3, step 3 (with ToolActions) |
| P2 | More helpers to reach 800 lines. SidePanelView: scroll state, the recent/apps split heights (pure, testable), the volume/brightness slider buttons, the tools grid. AppPickerPanelView: the flattened-list builder (pure, testable), the adapter, the notification-strip adapter, the item models | the agreed helpers alone leave both views around 1,550–1,800 lines | phase 3, step 6 (with the view helpers) |
| P3 | Facades also for text actions, tools/favourites and service settings | otherwise PanelPreferences keeps about 400 lines of unrelated settings | phase 3, step 1 (with the facades) |
| P4 | AppRepository split: icon cache, catalogs, static-shortcut XML parser (Robolectric-testable), migrations | 1,349 lines on 28b850d; not in RESTRUCTURE | phase 3b, after phase 3 |
| P5 | Extensions.kt split by topic: UI, system settings, OEM (MIUIUtils, VivoUtils), media packages, intent safety, dimens | 668 lines of unrelated helpers on 28b850d | phase 3b, after phase 3 |
| P6 | Declare each pref's type, default and range once, so import clamping and defaults share one table | the import ranges currently copy the slider ranges by hand, and they disagree (F-30). Unifying them changes behaviour, so each pref needs an explicit range decision | its own PR, not part of the refactor sequence; after the phase 2 backup tests |

## 8. PR order

1. Phase 1 tooling (several PRs).
2. Phase 2: prefs backup tests; repo migration test; the handle state
   machine; the handle policy function; the engine-state function.
3. Phase 3:
   1. PanelPreferences facades, including the P3 facades (text actions,
      tools/favourites, service settings)
   2. EngineIndicator
   3. ToolActions, delegating to ContentPickerHelper and BlackScreenHelper
      (P1)
   4. HandleController
   5. PanelController
   6. the view helpers, including the P2 helpers
4. Phase 3b (same package, before any package moves):
   1. AppRepository split (P4); its shortcut-XML parser gets a Robolectric
      test, and the phase 2 migration test must pass unchanged
   2. Extensions.kt split by topic (P5); `MIUIUtils` and `VivoUtils` keep
      their names
5. Phase 4, optional.
6. Phase 5 polish, as agreed.

**Device check** after the handle state machine, ToolActions,
HandleController, PanelController and the PanelPreferences facades:

- tap, long-press and slide
- rotation re-gate
- black screen across a reboot
- screenshot hides and restores the panel
- Content Picker in two or three apps, including a screen with a password
  field (the field must be skipped)
- Shizuku or root grant: with Shizuku stopped, Grant shows the "not running"
  message; with it running, the grant finishes or shows the failure message
- One-Handed Mode and the Power Menu open, act and close cleanly
- backup export, then import on a fresh install
- upgrade over v1.5.9 keeps Accessibility, the tile, device admin, the
  listener and the pinned shortcut

## 9. Done when (from the restructure plan)

- No file is over about 800 lines (`PanelPreferences.kt` only after its
  callers have migrated to the facades).
- Pure logic in each controller and facade has JVM or Robolectric tests.
  Window and service wiring is covered by the device check above.
- CI enforces lint, style, string parity and the name freeze.
- An upgrade install keeps every system binding.
