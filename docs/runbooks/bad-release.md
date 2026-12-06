# Recovering from a bad release

## The release workflow failed

| Failed step | Cause | Fix |
|---|---|---|
| `test` job | tests fail on the tagged commit | fix on master, then re-tag (below) |
| Resolve tag name | a manual run with a malformed tag | re-run with `vX.Y.Z` |
| Extract Changelog | no `### vX.Y.Z` section on the tagged commit | add the section on master, then re-tag |
| Keystore decode / properties | a secret is empty or wrong | fix the repo secret, then re-run the workflow for the same tag (`workflow_dispatch`) |
| Build Release APK | build or R8 error that release-check didn't catch | fix on master, then re-tag |

**Re-tag** (only if nothing was published, or the release was deleted):

```bash
git tag -d vX.Y.Z && git push origin :refs/tags/vX.Y.Z
git checkout master && git pull
git tag vX.Y.Z && git push origin vX.Y.Z
```

This was done for v1.5.8, after its first run failed on a missing changelog
section.

## A published release is broken

1. **Assess.** Does it crash on start, break a system binding
   (Accessibility, tile, device admin, notification access, shortcuts), or
   lose settings? Any of those is urgent.
2. **Stop new installs.** Edit the GitHub Release and mark it as a
   pre-release, or delete its APK asset, so it stops showing as Latest.
   Leave the tag in place unless you will re-tag the same version.
3. **Point users back.** Say in the release notes, and in an issue if users
   reported it, which version to use. Because every build has
   `versionCode` 1 and the same signing key, Android installs the previous
   release's APK over the broken one as a same-version update, and
   settings are kept. (Unverified on a device; add it to open-checks if
   anyone tries it.)
4. **Fix forward.** Fix on a branch and PR, with a changelog bullet naming
   the regression, then release the next patch version (`vX.Y.Z+1`) with
   [release.md](release.md). Prefer a new version to re-tagging a published
   one: users and caches may already hold the old APK.
5. **Record.** If the regression came from an untestable path, add an item
   to [../development/open-checks.md](../development/open-checks.md). If it
   changed a rule, add an ADR.

## Settings lost after an update

That only happens when the install was replaced rather than updated (a
signing-key mismatch, so the user uninstalled). Prefs survive normal
updates. The user's JSON export is the only recovery
([../api/backup-format.md](../api/backup-format.md)).
