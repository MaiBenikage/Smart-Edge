# Module boundaries

## Today

There is one Gradle module (`:app`) and one Kotlin package,
`com.imi.smartedge.sidebar.panel`. There are no enforced boundaries: any
file can call any other. The boundaries below are the ones the code mostly
follows, and the ones the restructure is meant to make real
([../specs/restructure-plan.md](../specs/restructure-plan.md)).

| Area | Files (see the file map in [overview.md](overview.md)) | Talks to |
|---|---|---|
| Service & engine | `FloatingPanelService`, the other services, `AutomationManager`, receivers | everything; the service owns the overlay windows |
| Handles & panel | `EdgeHandleView`, `NotchHandleView`, `SidePanelView`, `AppPickerPanelView`, adapters | the service (open/close), `ActionDispatcher`, prefs, repository |
| Gestures & math | `SlideStepMath`, `PercentStepAccumulator`, `VolumeStepMath`, `MediaVolumeMath`, `SpringAnimator` | nothing Android-specific (pure, unit-tested) |
| Data | `PanelPreferences`, `AppRepository`, `RecentAppsManager`, `CustomItem*`, icon packs | Android framework only |
| Tools | `MediaVolumeApplier`, `BlackScreenBrightnessController`, `ActionDispatcher`, `ToolsLayout`, `ToolIconHelper` | `AutomationManager`, `PanelAccessibilityService` |
| Settings & setup | settings activities, `SetupActivity`, dialogs | prefs; the service via intents (`ACTION_REFRESH` and others) |

## Rules that already hold

- Settings screens never touch overlay views. They write prefs and send the
  service an intent ([../api/intents.md](../api/intents.md)).
- Gesture recognition lives in the handle views, not the service
  ([ADR 0013](../adr/0013-restructure-order-tooling-tests-splits-then-packages.md)).
- Pure logic (the step maths, custom-item JSON, the recents split) has no
  Android imports and is tested on the JVM. New logic of that kind should
  follow the same pattern.
- Each executor stays with its owner (see "Threading rules" in
  [overview.md](overview.md)).

## Planned

Phase 3 of the plan splits `FloatingPanelService` into HandleController,
PanelController, ToolActions and EngineIndicator, and `PanelPreferences`
into facades. Phase 4 (optional) moves the areas above into packages, with
frozen components left in the root. The file-level detail is in
[../specs/split-spec.md](../specs/split-spec.md).
