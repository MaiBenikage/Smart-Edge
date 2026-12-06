# Smart-Edge architecture

See also [diagrams.md](diagrams.md), [data-model.md](data-model.md) and
[module-boundaries.md](module-boundaries.md).

> Status as of v1.5.9 (2026-12-05): all Kotlin sources live in one flat
> package, `com.imi.smartedge.sidebar.panel`. There is no `ui/` / `service/` /
> `data/` split. The package split was deliberately deferred (see
> ADRs [0012](../adr/0012-package-split-deferred-not-rejected.md) and [0013](../adr/0013-restructure-order-tooling-tests-splits-then-packages.md)), because the file-level
> decomposition of the big classes is what would help, not the directories.
> The agreed order is in `docs/specs/restructure-plan.md`; the file-level detail is in
> `docs/specs/split-spec.md`. Line counts below are
> approximate as of that date.

## Entry points

- `SidePanelApp : Application` — `attachBaseContext` wraps with
  `LocaleHelper.onAttach`; `onCreate` syncs the stored language with AppCompat
  (`LocaleHelper.syncLocaleWithAppCompat`), applies the theme, and registers
  the Glide `AppIconRequest` loader.
- Activities: `MainActivity` (launcher), `SetupActivity` (first-run grants),
  `ToggleActivity` (exported; also the `CREATE_SHORTCUT` target),
  `SettingsMainActivity` plus six sub-activities (Appearance, Interaction,
  Handle, Tools, Miscellaneous, TextActions), `AppPickerActivity`,
  `ProcessTextActivity` (the single `ACTION_PROCESS_TEXT` entry).
- Services: `FloatingPanelService` (the core, foreground `specialUse`),
  `PanelAccessibilityService`, `NotificationTrackingService`,
  `PanelTileService` (Quick Settings tile).
- Receivers: `BootReceiver` (re-start after boot),
  `SmartEdgeDeviceAdminReceiver` (lock screen via device admin).
- `ShizukuProvider` (rikka.shizuku, manifest-referenced, kept explicitly by
  the R8 rules).

## The core: FloatingPanelService (~3,000 lines)

Owns all overlay windows (added via `WindowManager`) and most tool actions:

- Handles: `addEdgeHandle()` / `addNotchHandle()`, gated by
  `shouldShowHandle()` / `handlePolicyAllows()` (only-on-home, landscape,
  game mode, engine) and re-synced by `syncHandleVisibility()`; handles
  re-gate when the engine probe lands after a reboot
  (`AutomationManager.onEngineReady`).
- Panel: `initSidePanel()` builds `SidePanelView`; `openPanel()` /
  `closePanel()`; `initPickerPanel()` builds `AppPickerPanelView` (edit mode /
  app picking).
- Tools: screenshot (`triggerScreenshot` / `takeScreenshotViaAutomation`),
  lock screen, flashlight (torch callback), camera, auto-rotation, content
  picker, black screen (`activateBlackScreen` / `deactivateBlackScreen`,
  session persisted across restarts), favourites (`openFavoriteApp`).
- Lifecycle: `onCreate` / `onStartCommand` / `onDestroy` (clears the
  engine-ready callback); `onConfigurationChanged` re-gates the notch handle
  on rotation.

This is the file most likely to need splitting: handle, panel and tool
logic share its mutable state. Gesture handling is not here; it lives in the
handle views. The planned split is HandleController, PanelController,
ToolActions and EngineIndicator, behind this service as a lifecycle shell.
See `docs/specs/restructure-plan.md` phase 3.

## Handles and gestures

- `EdgeHandleView` and `NotchHandleView` are the overlay views. Both
  implement the same gesture state machine: tap (single/double via
  `tapRunnable` + `tapCount`), long-press, and slide.
- Slide math is pure and unit-tested: `SlideStepMath.accumulateDelta` (a
  direction reversal discards the stale leftover instead of emitting
  old-direction steps) and `liftEmit` (the lift lands at most one capped
  batch, remainder dropped). The views re-post `tapRunnable` on `ACTION_UP`
  when a touch counted as neither tap nor long-press, and reset `tapCount` in
  `onDetachedFromWindow`.
- Brightness and volume slides accumulate through a shared
  `PercentStepAccumulator` (1% per tick).

## Panel and picker

- `SidePanelView` (~2,000 lines): the sidebar itself — pinned apps, recents,
  tools dashboard, drag-to-reorder (separator between apps and recents),
  single-column layout when expanded.
- `AppPickerPanelView` (~1,900 lines): the app picker / edit panel, including
  custom items (custom URL rows) and the icon-pack picker dialog
  (`IconPackPickerDialog`; `IconPackManager` resolves packs).
- `PanelAppsAdapter`: binds panel rows; slide-to-reorder uses `SlideStepMath`
  with an anchor rebase.
- `AppsRecentSplit`: pure split-height math for the apps/recents divider
  (unit-tested).

## Data: preferences, repository, recents

- `PanelPreferences` (~1,800 lines) is the single settings store,
  `SharedPreferences` file `side_panel_prefs`. It owns panel apps
  (`getPanelApps` / `setPanelApps`, intent-URI identifiers), labels, custom
  items (`getCustomItems` / `setCustomItems`), favourites, recents history
  (`saveRecentLaunch`), shortcut IDs (`issueShortcutId`, capped at the newest
  64), and JSON `exportToJson` / `importFromJson` (validated, clamped,
  unknown keys ignored).
- `AppRepository`: loads panel apps + recents, migrates pre-v1.5.6 shortcut
  pins to canonical intent URIs once (`migrateShortcutPinsIfNeeded`),
  preloads icons via Glide.
- `RecentAppsManager`: `getTopPackages` is `suspend` — ranks first (pure
  CPU), validates in rank order on `Dispatchers.IO`, stops at the limit,
  caches launch intents (`launchIntentCache`, cleared by a once-per-process
  package-change receiver).
- `CustomItemJson` / `CustomItemValidation`: the JSON codec and validation for
  custom items (unit-tested).

## Automation engine: AutomationManager

- Singleton `object`. `EngineState`: `UNKNOWN` (cold cache at boot) →
  `SHIZUKU_READY` / `ROOT_READY` / `SHIZUKU_AND_ROOT` / `NONE`.
- `refresh()` probes Shizuku (binder + permission) and root, under a lock so
  a binder-death that fires mid-probe can't be overwritten by a stale READY.
  `onEngineReady` fires on the UNKNOWN/NONE → ready transition (hosts
  re-gate handles); `onEngineLost` fires on binder death (hosts show the
  indicator overlay — never a Snackbar on a `WindowManager` view).
- Hosts that need the engine (`PanelTileService`, `ToggleActivity`) trigger
  `refresh()` and proceed when the state is `UNKNOWN` (probe in flight); a
  probed `NONE` still refuses.
- Shizuku 13.1.0 (`api` + `provider`); root via shell. No NFC anywhere in
  the app.

## Tools: volume and brightness

- `MediaVolumeApplier`: volume moves by absolute shell set
  (`cmd media_session volume --set`) on a dedicated single thread, drained in
  batches of at most 4 steps; the indicator refreshes after every batch.
  Relative `adjustStreamVolume` runs ONLY when no shell engine exists at all
  — never as a fallback for a shell set that reported failure (a failed set
  may already have landed). One tick is one hardware step: the maintainer's
  OnePlus 13 has 160 media steps.
- `MediaVolumeMath.mayUseAdjust` is the pure rule behind that, unit-tested.
- Brightness: `PercentStepAccumulator` (1% per tick) +
  `BlackScreenBrightnessController`; brightness writes go through
  `screen_brightness_float` (device-only verification pending, see
  `docs/development/open-checks.md`).

## Locale

- `res/xml/locales_config.xml` (en, es) + `android:localeConfig` in the
  manifest, so the system per-app language picker lists the app.
- `LocaleHelper`: on API 33+ it reads/writes `android.app.LocaleManager`
  directly (AppCompat's static getters only work while a live Activity
  delegate exists); pre-33 it uses AppCompat. `getEffectiveLanguage`
  precedence: per-app locale (en/es) → stored in-app preference → default →
  "en". AppCompat handles Activities; the manual `onAttach` wrap stays for
  Services and the Application. `SidePanelApp.onCreate` syncs the two at
  process start.

## Settings

- `SettingsMainActivity` is the hub; the search index is cached across
  resumes (`IndexSnapshot` of the `isRuntimeHidden()` gates + effective
  language, compared in `onResume` — 0 inflations on a plain resume).
- `SetupActivity`: the first-run grant chain (overlay, accessibility,
  notification listener, Shizuku/root, device admin). `POST_NOTIFICATIONS`
  is requested once listener access is confirmed. `SecureSettingsDialog`
  grants `WRITE_SECURE_SETTINGS` via Shizuku/root (`pm grant` on
  `Dispatchers.IO`, collected in `repeatOnLifecycle`).
- Settings search covers all sub-activities; rows hidden at runtime are
  excluded from the index.

## Threading rules

- UI and all overlay work run on the main thread. Do not move overlay work
  off it.
- Execution contexts (as of 2026-12-06). Each keeps its owner, dispatcher
  and thread; a refactor moves code together with the executor it runs on,
  and never merges, adds or removes one:

  | Executor | Owner | Runs on | Used for |
  |---|---|---|---|
  | `serviceScope` | FloatingPanelService | Main + Job | the service's own coroutines |
  | `iconPreloadScope` | AppRepository | IO + SupervisorJob | icon preloading |
  | `scope` | AutomationManager | IO + SupervisorJob | engine probes, Shizuku/root work |
  | `_scope` | AppPickerPanelView | Main + Job, recreated on attach | picker loading |
  | `lifecycleScope` | AppPickerActivity, settings activities, dialogs | Main/IO per launch | settings I/O, `pm grant` |
  | `shellExecutor` | MediaVolumeApplier | single daemon thread `MediaVolumeApplier-shell` | volume shell sets |
  | `autoActionExecutor` | ActionDispatcher | single daemon thread `SmartEdge-AutoAction` | automation actions |
  | `collectExecutor` | PanelAccessibilityService | single thread | window-content collection |

- `MediaVolumeApplier`'s shell executor is single-threaded and daemon; the
  main-thread set is skipped while shell batches are in flight so the two
  can't race. This isolation is the design: never fold it into a coroutine
  scope.
- Gesture touch handling runs on the main thread; blocking I/O (package
  lookups, recents validation) runs on `Dispatchers.IO`.

## Testing

- `app/src/test` (as of 2026-12-05: 10 files, 177 `@Test` methods): all JVM, all pure functions
  extracted from Android-dependent code (slide math, volume math, brightness
  accumulator, locale order, custom-item JSON/validation, recents split,
  tool-visibility mapping). No `androidTest` — no instrumented or UI tests.
- Nothing tests `AppRepository`, prefs import/export flows, gestures in the
  views, or the services. That is the known gap: changes there are verified
  by CI build + on-device checks (see `docs/development/open-checks.md`).
- CI is the build/test verification: the test job runs the unit tests and a
  release-check job; lint runs with `abortOnError = true`.

## File map (by role)

- Service & engine: `FloatingPanelService`, `PanelAccessibilityService`,
  `NotificationTrackingService`, `PanelTileService`, `AutomationManager`,
  `BootReceiver`, `SmartEdgeDeviceAdminReceiver`
- Handles & panel: `EdgeHandleView`, `NotchHandleView`, `SidePanelView`,
  `AppPickerPanelView`, `PanelAppsAdapter`, `AppsRecentSplit`
- Gestures & math: `SlideStepMath`, `PercentStepAccumulator`,
  `VolumeStepMath`, `MediaVolumeMath`, `SpringAnimator`
- Data: `PanelPreferences`, `AppRepository`, `RecentAppsManager`,
  `CustomItemJson`, `CustomItemValidation`, `IconPackManager`,
  `IconPackPickerDialog`
- Tools: `MediaVolumeApplier`, `BlackScreenBrightnessController`,
  `ActionDispatcher`, `ToolIconHelper`, `ToolsLayout`
- Locale & app: `LocaleHelper`, `SidePanelApp`
- Settings & setup: `SettingsMainActivity`, Appearance / Interaction /
  Handle / Tools / Miscellaneous / TextActions settings activities,
  `SetupActivity`, `SecureSettingsDialog`, `AccessibilityGuideDialog`
- Misc: `MainActivity`, `ToggleActivity`, `AppPickerActivity`,
  `AppSinglePickerDialog`, `ProcessTextActivity`, `TextAction`, `AppInfo`,
  `AppIconModelLoader`, `Extensions` (also holds the OEM helpers
  `MIUIUtils` and `VivoUtils`)

Frozen component names (system- or launcher-bound, never move; see
`AGENTS.md`): `SidePanelApp`, `MainActivity`, `ToggleActivity`,
`ProcessTextActivity`, `FloatingPanelService`, `PanelAccessibilityService`,
`NotificationTrackingService`, `PanelTileService`, `BootReceiver`,
`SmartEdgeDeviceAdminReceiver`.
