# 0011. Shortcut launch gate uses per-shortcut IDs, not a secret token

- Status: Accepted
- Date: 2026-11-13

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
