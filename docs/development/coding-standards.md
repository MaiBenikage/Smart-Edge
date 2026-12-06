# Coding standards

These hold for every change. The hard rules in [AGENTS.md](../../AGENTS.md)
take precedence over anything here.

## Kotlin and Android

- One package (`com.imi.smartedge.sidebar.panel`) until phase 4 of the
  [restructure plan](../specs/restructure-plan.md).
- Overlay and `WindowManager` work run on the main thread. Never show a
  Snackbar on an overlay view. Blocking work goes to the executor that
  already owns it; see "Threading rules" in
  [../architecture/overview.md](../architecture/overview.md). Don't add new
  scopes or threads without a reason recorded in an ADR.
- Pull decision logic that doesn't need Android into a pure object or
  function and unit-test it on the JVM, the way `SlideStepMath`,
  `MediaVolumeMath` and `CustomItemJson` do.
- Treat input from intents, backups and other apps as untrusted: validate it
  (as in `CustomItemValidation` and `isSafeIntentUri`), clamp numbers to the
  range their UI accepts, and whitelist enum strings.
- No new `Log` calls without asking. Release builds strip them anyway
  ([ADR 0002](../adr/0002-proguard-strips-all-logs-in-release.md)).
- R8 rules stay tight. Add a `-keep` only for something referenced by name
  from XML or reflection
  ([ADR 0009](../adr/0009-r8-rules-stay-tight-no-blanket-keep-for-the-app-package.md)).
- Volume and brightness: one tick is one hardware step
  ([ADR 0008](../adr/0008-one-tick-is-one-hardware-step.md)). Never assume
  15 media steps.

## Resources

- Every string key exists in both `values/strings.xml` and
  `values-es/strings.xml`, added in the same commit.
- No user-visible text in code; use string resources.

## Commits and PRs

- Commit prefixes: `feat(...)`, `fix(...)`, `ci`, `docs`, `chore(...)`.
- Work on a branch and open a draft PR. Nothing is pushed straight to
  `master`.
- Each PR adds a bullet under `### Unreleased` in `CHANGELOG.md`, or carries
  the `skip-changelog` label.
- **Docs in the same PR.** Update the affected docs whenever a change
  touches behaviour, an exported component, an intent, a pref key, the
  backup format, threading, the build or CI. `docs/README.md` maps the
  common changes to the docs they affect.
- Behaviour you can't verify without a phone goes in
  [open-checks.md](open-checks.md), not in a claim that it works.
