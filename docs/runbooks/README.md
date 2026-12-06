# Runbooks

Step-by-step procedures for things that go wrong or have to be done exactly
right.

| Runbook | Use when |
|---|---|
| [release.md](release.md) | cutting a release `vX.Y.Z` |
| [ci-failures.md](ci-failures.md) | a CI check is red on a PR or on master |
| [bad-release.md](bad-release.md) | a published release is broken, or the release workflow failed partway |

**Monitoring.** The app has no telemetry, crash reporting or analytics, and
release builds strip logs
([ADR 0002](../adr/0002-proguard-strips-all-logs-in-release.md)). The only
signals are GitHub Issues, the maintainer's own device and CI. A user report
is reproduced with a debug build
([../development/debugging.md](../development/debugging.md)).
