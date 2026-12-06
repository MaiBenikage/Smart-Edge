# 0012. Package split deferred, not rejected

- Status: Accepted
- Date: 2026-12-05
- Refined by: [ADR 0013](0013-restructure-order-tooling-tests-splits-then-packages.md) (sets the order: tests before splits, packages last).

- Context: a structure review found all 52 files in one flat package and a
  ~3,000-line `FloatingPanelService`, and recommended feature/layer packages
  plus splitting the service.
- Decision: deferred — not rejected. The split's value (smaller per-task
  working set, fewer cross-cutting side effects) is real, but the service has
  no tests, so the split itself is the riskiest moment — a regression would
  only surface on the maintainer's phone. Revisit after test seams exist (see
  the testing gap in `docs/architecture/overview.md`). Package directories alone
  (`ui/` / `service/` / `data/`) save nothing; the file-level decomposition
  is what matters.
