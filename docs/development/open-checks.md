# Open checks — device-only items awaiting confirmation

These can only be confirmed on a phone. Code fixes are listed where they
exist; "fix applied" means the change is on master and CI-green, but nobody
has seen it behave on a device yet.

Reference device: OnePlus 13 (CPH2653), Android 15. List reviewed
2026-12-05. When you add an item, give it the date and the Android version
where it was seen.

## Fixes awaiting on-device confirmation

- **Volume slide after the batch bound (4 steps) and indicator refresh** —
  a fast flick should stay in small steps; the indicator should refresh
  after every batch. (Third-audit fix + audit-4 lift-drop change; also
  affected by the maintainer's own volume rewrite in v1.5.8.)
- **Notch handle on the current gated/shrunk build** — 48x32dp target,
  policy-gated (only-on-home / landscape / game mode). Note: it sits over
  the status-bar area, so pulling down the notification shade from the very
  top centre may hit the handle instead.
- **Tap-then-long-press no longer fires both actions** — fix applied in the
  full-review fix-all; device confirmation pending.
- **Handles after reboot for Shizuku/root-only users** — the engine probe
  lands after the service starts; handles re-gate via `onEngineReady`. Fix
  applied in audit-4.
- **Engine-lost indicator instead of Snackbar** — the H2 fix (indicator
  overlay, Toast only as a last resort) has never been triggered on a
  device.
- **Locale picker behaviour after the LocaleManager fix** — per-app locale
  is now read/written directly on API 33+; check the in-app language picker
  and the system per-app picker agree.

## Unverified behaviours (no fix yet — needs a device to even confirm)

- **Black Screen 1 s timeout reachability** — whether the timeout path is
  reachable at all.
- **Notch Back-gesture swallow** — whether the notch handle swallows the
  back gesture.
- **RTL: right-side panel stays right** — with an RTL locale, the panel
  should stay on the right.
- **Notch handle cutout sizing** — whether the handle clears the camera
  cutout.
- **11 `screen_brightness_float` writes** — whether they take effect as
  expected.
- **Picker row indent** — the picker row indent issue from the third audit.

## Known cosmetic issues (noted, not scheduled)

- **Picker drag animation looks weird** — reorder works and follows the
  finger; only the animation is off.
- **Icon-pack picker button mislabelled "Done"** — it opens the picker; it
  should say "Select". Pre-existing.

When an item is confirmed (or refuted) on a device, delete its line here
and note the outcome in the commit message.
