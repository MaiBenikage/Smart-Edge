# Smart Edge: Sidebar & Gestures (MaiBenikage fork)

<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="128" height="128" alt="Smart Edge Logo">
</p>

<p align="center">
  <b>An Android edge sidebar with apps, tools and gesture shortcuts.</b><br>
  An actively maintained fork of <a href="https://github.com/Imtiaz-Official/Smart-Edge">Imtiaz-Official/Smart-Edge</a>.
</p>

<p align="center">
  <img src="https://img.shields.io/github/v/release/MaiBenikage/Smart-Edge" alt="Latest release">
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-brightgreen.svg" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Language-Kotlin-blue.svg" alt="Kotlin">
  <img src="https://img.shields.io/badge/License-MIT-orange.svg" alt="License MIT">
</p>

<p align="center">
  <a href="https://github.com/MaiBenikage/Smart-Edge/releases/latest"><img src="https://raw.githubusercontent.com/machiav3lli/oandbackupx/master/badge_github.png" alt="Get it on GitHub" height="80" border="0"></a>
</p>

<div align="center">
  <table>
    <tr>
      <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="200" /></td>
      <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="200" /></td>
      <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="200" /></td>
      <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="200" /></td>
    </tr>
  </table>
</div>

---

## Status

- **Version line:** upstream stopped at v1.3.9. This fork carries on from
  v1.4 and is on **v1.5.x**. See [CHANGELOG.md](CHANGELOG.md) and
  [Releases](https://github.com/MaiBenikage/Smart-Edge/releases).
- **Distribution:** signed APKs are published on this repo's GitHub Releases
  only. The F-Droid listing for this package name is the upstream app, not
  this fork.
- **Toolchain:** AGP 8.3.2, Kotlin 1.9.24, Gradle 8.6, compile/target SDK 34,
  min SDK 26. A bigger toolchain bump is parked (see
  [ADR 0006](docs/adr/0006-m5-toolchain-bump-parked.md)).
- **Languages:** English and Spanish. The app is listed in Android 13+'s
  per-app language picker (added in this fork).
- **Verification:** CI runs unit tests, lint and a release build on every
  push and pull request. Some behaviour can only be checked on a phone and
  is tracked in [docs/development/open-checks.md](docs/development/open-checks.md).

### What this fork changed

- **Volume and brightness:** one slide tick is one hardware step (1% on a
  160-step phone). Volume is set absolutely through Shizuku or root, never
  with a relative "jump". A floating indicator shows the level.
- **Handle reliability:** tap and long-press no longer both fire, the notch
  handle re-gates on rotation, and a slide reversal no longer runs the wrong
  way.
- **Text actions (new):** a configurable "process text" menu (copy, share, open a
  URL template, launch an app, custom intent, upper/lower case).
- **Automation-only users:** the toggle, boot auto-start and handles work
  with Shizuku or root alone, and handles come back on their own when the
  engine starts after a reboot.
- **Hardening:** the toggle shortcut uses per-shortcut IDs instead of a
  shared token, custom URL items are validated, and settings import is
  validated and clamped.
- **Tooling:** CI, signed tag releases with changelog-driven notes, a
  changelog check on pull requests, and unit tests for the step, volume,
  locale and custom-item logic.

---

## Features

- **Sidebar:** pinned apps and shortcuts, recent apps (with history size and
  a clear option), recently-notified apps, drag to reorder, 1 to several
  columns, remembered scroll position.
- **Themes:** OriginOS, HyperOS, Realme UI and Rich UI panel styles; light,
  dark or follow system.
- **Look:** custom accent colour, panel opacity, corner radius, max height,
  real-time background blur on Android 12+, icon packs, and icon shapes
  (circle, squircle, rounded, square).
- **Tools:**
  - volume and brightness sliders
  - screenshot
  - lock screen
  - black screen
  - flashlight
  - camera
  - auto-rotation
  - content picker
  - power menu
  - favourite-app slots
  - Back / Home / Recents / Notifications / Quick Settings / previous app
- **Handle gestures:** single, double and triple tap, long-press and slide
  on the edge handle, plus notch-handle taps. Handles can be limited to the
  home screen, hidden in landscape, or hidden in game mode.
- **Motion:** spring animations with five feels: Calm, Balanced, Snappy,
  Instant or Disabled.
- **Per-app hiding:** pick apps where the handle hides itself.
- **Quick Settings tile and home-screen shortcut** to toggle the sidebar.
- **Backup:** export and import all settings as JSON.

---

## Install and set up

1. Download `app-release.apk` from the
   [latest release](https://github.com/MaiBenikage/Smart-Edge/releases/latest).
   If you have the upstream or F-Droid build installed, uninstall it first.
   They use the same package name but a different signing key, so Android
   won't update one with the other.
2. Open the app and follow the setup screen:
   - **Display over other apps:** required for the sidebar and handles.
   - **Accessibility service:** required for gestures and system actions.
     On a sideloaded install, you may first need to allow restricted
     settings, under Settings → Apps → Smart Edge.
   - **Notification access:** optional, for the recently-notified apps
     section.
   - **Shizuku or root:** optional, for precise volume and brightness,
     screenshots and other system actions.
   - **Device admin:** optional, for lock screen.
3. Swipe or tap the edge handle to open the sidebar.

## Requirements

- Android 8.0 (API 26) or later. Blur needs Android 12+, and the system
  per-app language picker needs Android 13+.
- Shizuku or root is optional. Without it, the app falls back to
  Accessibility, which gives coarser volume steps.

---

## Building

You need JDK 17 and the Android SDK 34.

```bash
./gradlew :app:testDebugUnitTest                   # unit tests
./gradlew :app:lintRelease :app:assembleRelease    # lint + release build
```

Release builds strip all `Log` calls on purpose. Release signing uses CI
secrets, so a local release build is unsigned.

## Contributing and maintenance

Start with [AGENTS.md](AGENTS.md), which covers the maintainer rules, what is
intentional and the release procedure. Then read:

- [docs/README.md](docs/README.md): the map of all documentation, and the
  rules that keep it current.
- [docs/architecture/](docs/architecture/overview.md): components,
  threading, data model and module boundaries.
- [docs/adr/](docs/adr/README.md): numbered decision records; why things are
  the way they are.
- [docs/api/](docs/api/README.md): exported components, intents and the
  settings backup format.
- [docs/development/](docs/development/README.md): setup, coding standards,
  debugging, migrations and device checks.
- [docs/runbooks/](docs/runbooks/README.md): releasing, CI failures and
  recovering from a bad release.
- [docs/specs/](docs/specs/README.md): the restructure plan and split
  specification.

Every pull request adds a bullet under `### Unreleased` in
[CHANGELOG.md](CHANGELOG.md), or carries the `skip-changelog` label.

---

## License

MIT. See [LICENSE](LICENSE). The original app and most of its UI are by
[Imtiaz-Official](https://github.com/Imtiaz-Official/Smart-Edge).

## Credits

- [Imtiaz-Official/Smart-Edge](https://github.com/Imtiaz-Official/Smart-Edge):
  the original project this fork is based on.
- [SmartDock (Axel358)](https://github.com/Axel358/SmartDock): conceptual
  inspiration.
- [Shizuku (RikkaApps)](https://github.com/RikkaApps/Shizuku): the optional
  privileged automation engine.
- [ColorPickerView (skydoves)](https://github.com/skydoves/ColorPickerView):
  colour picker.
- [Glide](https://github.com/bumptech/glide): icon loading.
