# Decision records

Short, dated records of why things are the way they are. The point is to
stop future audits (human or AI) re-litigating settled choices. New
decisions go on top, newest first.

## 2026-12-06 — Restructure order: tooling, tests, splits, then packages

- Context: the package split was deferred on 2026-12-05 until test seams
  exist. A follow-up review of the restructure plan against
  `docs/ARCHITECTURE.md` found three conflicts. The plan moved packages
  before tests. It moved manifest-declared activities. And it proposed a
  service "gesture router", though gestures live in the handle views and
  the service actually owns the tools.
- Decision: follow `docs/RESTRUCTURE.md`. The order is tooling, then test
  seams, then file splits in the same package, then packages (optional),
  then polish. `FloatingPanelService` splits into HandleController,
  PanelController, ToolActions and EngineIndicator. `PanelPreferences`
  becomes facades over the one `side_panel_prefs` file, with the same keys.
- Frozen component names (listed in `AGENTS.md`) never move. Internal,
  non-exported activities may move only with their manifest entry in the
  same commit.
- The toolchain stays parked; only `jvmTarget` 17 is in scope.

## 2026-12-05 — Package split deferred, not rejected

- Context: a structure review found all 52 files in one flat package and a
  ~3,000-line `FloatingPanelService`, and recommended feature/layer packages
  plus splitting the service.
- Decision: deferred — not rejected. The split's value (smaller per-task
  working set, fewer cross-cutting side effects) is real, but the service has
  no tests, so the split itself is the riskiest moment — a regression would
  only surface on the maintainer's phone. Revisit after test seams exist (see
  the testing gap in `docs/ARCHITECTURE.md`). Package directories alone
  (`ui/` / `service/` / `data/`) save nothing; the file-level decomposition
  is what matters.

## 2026-11-13 — Shortcut launch gate uses per-shortcut IDs, not a secret token

- Context: `ToggleActivity`'s `CREATE_SHORTCUT` result carried a shared
  token any app could harvest and reuse to launch the panel.
- Decision: the result now carries a per-shortcut ID minted by
  `PanelPreferences.issueShortcutId()` (newest 64 kept); the launch gate
  accepts an issued ID or the old token (kept for the ShortcutManager pin
  flow).
- Known limit: this proves "this install issued this shortcut", not "the tap
  came from the launcher" — a malicious app can call `ACTION_CREATE_SHORTCUT`
  itself, mint an ID, and launch with it. A caller check (verify the calling
  package is a launcher) was offered, not authorised.

## 2026-11-13 — Locale reads/writes LocaleManager directly on API 33+

- Context: the `fbda333` locale change used AppCompat's per-app locale, but
  AppCompat's static getters only work while a live Activity delegate
  exists — in `Application.onCreate` there are none, so the startup sync was
  a no-op and the first screen used the stored preference.
- Decision: `LocaleHelper` uses
  `context.getSystemService(LocaleManager::class.java)` directly on API 33+
  (works from any Context); pre-33 it uses AppCompat. Precedence: per-app
  locale (en/es) → stored in-app preference → default → "en". AppCompat
  handles Activities; the manual `onAttach` wrap stays for Services and the
  Application.

## 2026-11-13 — R8 rules stay tight: no blanket -keep for the app package

- Context: the old `-keep class com.imi.smartedge.sidebar.panel.** { *; }`
  kept every app class and member, so minify/shrinkResources barely shrank
  or obfuscated anything.
- Decision: keep only what has a real reason (`ShizukuProvider`, explicit)
  plus the `Log` stripping. Manifest components are kept by R8's default
  rules; reflection only touches framework classes; JSON is parsed by hand
  with org.json.

## 2026-11-12 — One tick is one hardware step

- Context: volume/brightness step size was assumed to be the platform
  default (15 steps). A probe on the maintainer's OnePlus 13 showed 160
  media steps.
- Decision: one tick = one hardware step on every phone (1% per step on a
  160-step phone). Volume uses absolute shell sets; brightness accumulates
  through `PercentStepAccumulator`.
- Consequences: slide pacing caps emission at 2 steps per MOVE event
  (remainder carried, drained on lift); the shell drain lands at most 4
  steps per batch with the indicator refreshing after every batch.

## 2026-11-12 — Volume: shell absolute set; relative adjust is never a fallback

- Context: a shell set that reported failure (timeout, killed process,
  read-back race) fell back to a relative adjust (~10 indices on OnePlus) on
  top of a set that may already have landed — the "~10% jump" bug.
- Decision: relative `adjustStreamVolume` runs ONLY when no Shizuku/root
  engine exists at all. A shell batch that truly failed is dropped. The rule
  is extracted as pure `MediaVolumeMath.mayUseAdjust` and unit-tested.

## 2026-11-12 — M5 toolchain bump parked

- Context: attempted AGP 9.5.1 / Kotlin 2.4.21 / Gradle 9.9.1 / SDK 36 /
  Shizuku 13.1.5 / colorpickerview 2.5.0.
- Decision: reverted to AGP 8.3.2 / Kotlin 1.9.24 / Gradle 8.6 / SDK 34 /
  Shizuku 13.1.0 / colorpickerview 2.3.0 after four CI failures. Blocker:
  AGP 9.5.1 embeds Kotlin 2.2.0, which cannot read 2.4.0 metadata (~7,200
  cascading errors). Do not retry without a new maintainer decision;
  alternatives are AGP 8.6/8.7 with SDK 35, or a later 9.x whose embedded
  Kotlin reads 2.4.0 metadata.

## 2026-11-12 — Release fails fast without a changelog section

- Context: v1.5.6's release run failed at Extract Changelog (no `### v1.5.6`
  section); v1.5.4 and v1.5.5 had shipped byte-identical release bodies.
- Decision: `release.yml` is fail-closed — a tag without its changelog
  section fails before signing, and `changelog.yml` requires PRs to add a
  bullet under `### Unreleased`. A tag is only pushed after its section
  lands on master.

## 2026-11-12 — Keep the deprecated startActivityAndCollapse(Intent) call

- Context: `PanelTileService.startAction` uses a deprecated overload.
- Decision: keep it with a scoped `@SuppressLint`. Below API 34 it is the
  only overload that exists. `resourceConfigurations` is likewise not
  deprecated under AGP 8.3.2.

## 2026-11-11 — versionCode stays 1

- Context: audits flag `versionCode = 1` as a bug.
- Decision: intentional by design. Do not bump it.

## 2026-11-11 — ProGuard strips all logs in release

- Context: audits flag log stripping.
- Decision: intentional (privacy: no crash-reporting service; release logs
  go nowhere). Keep the stripping. Only the Crashlytics justification for
  it was removed.

## 2026-11-11 — No NFC

- Context: asked whether the app uses OplusNfcTool.
- Decision: the app has no NFC — no permission, no NFC code. Its tools are
  volume, brightness, screenshot, black screen, lock screen and content
  picker, plus reboot / one-hand shortcuts. OplusNfcTool is a OnePlus/Oppo
  system component, not called by this app.
