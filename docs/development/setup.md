# Local setup

## Requirements

- JDK 17
- Android SDK 34 (compile and target), with a device or emulator on
  Android 8.0+ (min SDK 26)
- The repo's Gradle wrapper (Gradle 8.6). Don't install a different Gradle.

The toolchain is pinned (AGP 8.3.2, Kotlin 1.9.24). Don't bump it in a
feature PR; see [ADR 0006](../adr/0006-m5-toolchain-bump-parked.md).

Keep notes about your own machine (paths, proxies, emulator names,
credentials) in a gitignored `AGENTS.local.md`, never in committed docs.

## Build and test

```bash
./gradlew :app:testDebugUnitTest                  # JVM unit tests
./gradlew :app:assembleDebug                      # debug APK
./gradlew :app:lintRelease :app:assembleRelease   # what CI's release-check runs
```

- CI runs exactly these commands (`.github/workflows/test.yml` and
  `ci.yml`). If you can't build locally, CI is the verification. Don't
  report a local environment failure as a code failure.
- Lint runs with `abortOnError = true` and no baseline.
- A local release build is unsigned unless `keystore.properties` exists.
  Release signing uses CI secrets only; see
  [../runbooks/release.md](../runbooks/release.md).
- `versionName` comes from `-PversionName=` (CI passes the tag) and defaults
  to `1`. `versionCode` stays 1 on purpose
  ([ADR 0003](../adr/0003-versioncode-stays-1.md)).

## Installing over another build

The package name is `com.imi.smartedge.sidebar.panel`, the same as upstream
and its F-Droid build, but the signing key differs. Uninstall any other
build first. A debug build and a release build also have different keys
and replace each other only after an uninstall. Uninstalling loses
settings, so export a backup first (Settings → Miscellaneous).

## First run on a device

Grant, in order: the overlay permission, Accessibility, notification access
(for notification apps in the sidebar), then optionally Shizuku or root (the
automation engine) and device admin (lock screen). On Android 13+, a
sideloaded APK may need "Allow restricted settings" in App info before
Accessibility can be enabled.
