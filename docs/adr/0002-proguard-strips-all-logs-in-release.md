# 0002. ProGuard strips all logs in release

- Status: Accepted
- Date: 2026-11-11

- Context: audits flag log stripping.
- Decision: intentional (privacy: no crash-reporting service; release logs
  go nowhere). Keep the stripping. Only the Crashlytics justification for
  it was removed.
