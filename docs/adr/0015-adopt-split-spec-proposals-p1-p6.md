# 0015. Adopt split-spec proposals P1 to P6, staged

- Status: Proposed
- Date: 2026-12-27
- Refines: [ADR 0013](0013-restructure-order-tooling-tests-splits-then-packages.md).

## Context

`docs/specs/split-spec.md` showed that the agreed phase 3 moves alone leave
ToolActions (about 1,160 lines on 2026-12-06, not re-measured),
SidePanelView (1,970), AppPickerPanelView (1,906), PanelPreferences (1,850),
AppRepository (1,349) and `Extensions.kt` (668) over the 800-line target.
Sizes are from master 28b850d. It listed six proposals, P1 to P6, beyond the
agreed plan.

## Decision

Proposed, pending the maintainer's approval. If approved, five are staged and
one is separate:

- Phase 3, step 1: P3 (more preference facades), after the phase 2 backup
  tests exist.
- Phase 3, step 3: P1 (ToolActions delegates to ContentPickerHelper and
  BlackScreenHelper; ToolActions stays the single entry point).
- Phase 3, step 6: P2 (more view helpers).
- New phase 3b, after phase 3 and before phase 4: P4 (AppRepository split),
  then P5 (`Extensions.kt` split by topic).
- P6 (one table of each pref's type, default and range) is not part of the
  refactor sequence. Import clamping and the sliders disagree today (F-30),
  so unifying them is a behaviour change. It gets its own PR, with an explicit
  range decision per pref, after the phase 2 backup tests.

The constraints of ADR 0013 still hold: same package until phase 4, frozen
names and `side_panel_prefs` keys unchanged, and tests before each split.
Phase 3 starts only once phases 1 and 2 exist, and a move PR is never open
at the same time as another PR touching the same files.

## Consequences

The 800-line target becomes reachable for every file, except that
`PanelPreferences.kt` keeps the one-line delegates until its callers migrate
to the facades. Phase 4 packages, if done, move files that are already split.
