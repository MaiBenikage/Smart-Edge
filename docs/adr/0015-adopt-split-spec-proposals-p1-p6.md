# 0015. Adopt split-spec proposals P1–P6, staged

- Status: Accepted
- Date: 2026-12-06
- Refines: [ADR 0013](0013-restructure-order-tooling-tests-splits-then-packages.md).

## Context

`docs/specs/split-spec.md` showed that the agreed phase 3 moves alone leave
ToolActions (about 1,160 lines), SidePanelView, AppPickerPanelView,
PanelPreferences, AppRepository (1,311) and `Extensions.kt` (658) over the
800-line target. It listed six proposals, P1–P6, beyond the agreed plan.

## Decision

All six are adopted, but staged, not done at once:

- Phase 3, step 1: P3 (more preference facades), then P6 (one table of
  each pref's type, default and range), after the phase 2 backup tests exist.
- Phase 3, step 3: P1 (ToolActions delegates to ContentPickerHelper and
  BlackScreenHelper; ToolActions stays the single entry point).
- Phase 3, step 6: P2 (more view helpers).
- New phase 3b, after phase 3 and before phase 4: P4 (AppRepository split),
  then P5 (`Extensions.kt` split by topic).

The constraints of ADR 0013 still hold: same package until phase 4, frozen
names and `side_panel_prefs` keys unchanged, and tests before each split.

## Consequences

The 800-line target becomes reachable for every file. Phase 4 packages move
files that are already split. P6 changes how import clamping reads ranges,
so it needs the backup round-trip tests green before and after.
