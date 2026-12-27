# Architecture decision records

Each record is one settled decision: its context, what was decided, and what
follows from it. They exist so that audits, human or AI, don't re-open
settled choices. Read the relevant ones before proposing a change in that
area.

## Rules

- **Append-only.** Never delete or rewrite an accepted record. When a
  decision changes, add a new record, then edit only the old record's
  `Status` line to `Superseded by NNNN`, and its link.
- **Numbering.** Use the next free four-digit number, with no gaps:
  `NNNN-short-title.md`. Copy [template.md](template.md).
- **Status** is one of `Proposed`, `Accepted`, `Superseded by NNNN` or
  `Deprecated`.
- **Same PR.** A change that follows from a new decision lands with its
  record, and the record is added to the index below.
- `scripts/docs/check_docs.py` checks the numbering, the `Status` line and
  this index in CI.

Records 0001–0013 were converted unchanged from the old single decision log (DECISIONS.md)
on 2026-12-06, oldest first. Records from the same day keep their original
relative order.

## Index

| ADR | Decision | Date | Status |
|---|---|---|---|
| [0001](0001-no-nfc.md) | No NFC | 2026-11-11 | Accepted |
| [0002](0002-proguard-strips-all-logs-in-release.md) | ProGuard strips all logs in release | 2026-11-11 | Accepted |
| [0003](0003-versioncode-stays-1.md) | versionCode stays 1 | 2026-11-11 | Accepted |
| [0004](0004-keep-the-deprecated-startactivityandcollapse-intent-call.md) | Keep the deprecated startActivityAndCollapse(Intent) call | 2026-11-12 | Accepted |
| [0005](0005-release-fails-fast-without-a-changelog-section.md) | Release fails fast without a changelog section | 2026-11-12 | Accepted |
| [0006](0006-m5-toolchain-bump-parked.md) | M5 toolchain bump parked | 2026-11-12 | Accepted |
| [0007](0007-volume-shell-absolute-set-relative-adjust-is-never-a-fallbac.md) | Volume: shell absolute set; relative adjust is never a fallback | 2026-11-12 | Accepted |
| [0008](0008-one-tick-is-one-hardware-step.md) | One tick is one hardware step | 2026-11-12 | Accepted |
| [0009](0009-r8-rules-stay-tight-no-blanket-keep-for-the-app-package.md) | R8 rules stay tight: no blanket -keep for the app package | 2026-11-13 | Accepted |
| [0010](0010-locale-reads-writes-localemanager-directly-on-api-33.md) | Locale reads/writes LocaleManager directly on API 33+ | 2026-11-13 | Accepted |
| [0011](0011-shortcut-launch-gate-uses-per-shortcut-ids-not-a-secret-toke.md) | Shortcut launch gate uses per-shortcut IDs, not a secret token | 2026-11-13 | Accepted |
| [0012](0012-package-split-deferred-not-rejected.md) | Package split deferred, not rejected | 2026-12-05 | Accepted |
| [0013](0013-restructure-order-tooling-tests-splits-then-packages.md) | Restructure order: tooling, tests, splits, then packages | 2026-12-06 | Accepted |
| [0014](0014-documentation-layout-adrs-and-generated-references.md) | Documentation layout, ADRs and generated references | 2026-12-06 | Accepted |
| [0015](0015-adopt-split-spec-proposals-p1-p6.md) | Adopt split-spec proposals P1 to P6, staged | 2026-12-27 | Proposed |
