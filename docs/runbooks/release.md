# Release runbook

Releases are tag-driven: pushing `vX.Y.Z` runs
`.github/workflows/release.yml`. That workflow runs the unit tests on the
tag, builds the release APK with `-PversionName=X.Y.Z`, signs it with the
repo secrets, and publishes a GitHub Release with `app-release.apk`, using
the changelog section as its notes.

## Before you start

- `master` is green: CI, the `Changelog` check and the release-check job.
- Items in [../development/open-checks.md](../development/open-checks.md)
  that this release claims to fix have been tried on a device, or the notes
  don't claim them.
- The repo secrets exist: `RELEASE_KEYSTORE` (base64 of the keystore),
  `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`, `RELEASE_STORE_PASSWORD`.

## Steps

1. On a branch, rename `### Unreleased` in `CHANGELOG.md` to `### vX.Y.Z`,
   and put a fresh empty `### Unreleased` above it.
2. Open the PR (the `Changelog` check passes for release PRs), let CI go
   green, and merge it to `master`.
3. Tag the merge commit and push the tag:

   ```bash
   git checkout master && git pull
   git tag vX.Y.Z
   git push origin vX.Y.Z
   ```

4. Watch the "Build and Release APK" run. When it's green, check the
   release page: one `app-release.apk` asset, with the notes matching the
   changelog section.
5. Install the APK over the previous release on a device. Check that the
   service starts, the handle appears, and Accessibility, the tile and
   pinned shortcuts still work.

## Rules

- The tag needs its `### vX.Y.Z` section on master **before** you push it.
  Otherwise the workflow fails at "Extract Changelog", before signing, by
  design ([ADR 0005](../adr/0005-release-fails-fast-without-a-changelog-section.md)).
- Tags are `vX.Y.Z` only. A manual run (`workflow_dispatch`) takes the tag
  as input, rejects anything else, and builds and tests that tag rather
  than the selected branch.
- `versionCode` stays 1 ([ADR 0003](../adr/0003-versioncode-stays-1.md)).
- Version numbers can be skipped (v1.5.7 was).
- F-Droid publishing is manual, and the F-Droid listing for this package
  name is upstream's, not this fork's.

## Signing key

The keystore exists only as a repo secret. The workflow decodes it to
`app/release.keystore`, writes `keystore.properties`, and deletes both at
the end. Losing the key means future APKs can't update existing installs:
users would have to uninstall, losing their settings unless they exported
a backup. Keep an offline copy of the keystore and its passwords outside
GitHub.
