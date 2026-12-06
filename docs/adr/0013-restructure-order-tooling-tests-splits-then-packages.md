# 0013. Restructure order: tooling, tests, splits, then packages

- Status: Accepted
- Date: 2026-12-06
- Refines: [ADR 0012](0012-package-split-deferred-not-rejected.md).

- Context: the package split was deferred on 2026-12-05 until test seams
  exist. A follow-up review of the restructure plan against
  `docs/architecture/overview.md` found three conflicts. The plan moved packages
  before tests. It moved manifest-declared activities. And it proposed a
  service "gesture router", though gestures live in the handle views and
  the service actually owns the tools.
- Decision: follow `docs/specs/restructure-plan.md`. The order is tooling, then test
  seams, then file splits in the same package, then packages (optional),
  then polish. `FloatingPanelService` splits into HandleController,
  PanelController, ToolActions and EngineIndicator. `PanelPreferences`
  becomes facades over the one `side_panel_prefs` file, with the same keys.
- Frozen component names (listed in `AGENTS.md`) never move. Internal,
  non-exported activities may move only with their manifest entry in the
  same commit.
- The toolchain stays parked; only `jvmTarget` 17 is in scope.
