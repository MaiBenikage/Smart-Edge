# Data model

The app keeps all state on the device. It has no server, database or
account. Everything persistent is in one `SharedPreferences` file plus
in-memory caches.

## Storage

| Store | Owner | Contents | Survives |
|---|---|---|---|
| `side_panel_prefs` (SharedPreferences) | `PanelPreferences` | every setting, the sidebar list, labels, custom items, text actions, recents history, issued shortcut IDs, migration flags, scroll positions | app updates; not Android backup (`allowBackup="false"`) |
| AppCompat / `LocaleManager` per-app locale | `LocaleHelper` | the UI language (API 33+ system-held) | app updates |
| Icon LruCache | `AppRepository` | processed icons | process lifetime |
| Launch-intent cache | `RecentAppsManager` | resolved launch intents | process lifetime; cleared on package change |
| Black-screen session | `FloatingPanelService` | saved brightness and mode while black screen is on | service restarts |

The user-facing backup is the JSON export documented in
[../api/backup-format.md](../api/backup-format.md), which covers the
settings subset. The key list there is generated from the code.

## The sidebar list

`panel_apps` is an ordered list of identifiers (capped at
`MAX_PANEL_APPS`). Each identifier is resolved by
`AppRepository.getAppsForIdentifiers`:

| Identifier | Meaning | Resolved from |
|---|---|---|
| `com.example.app` | an installed app | PackageManager |
| `intent:…` | an activity or app shortcut, stored as an intent URI | `Intent.parseUri`; label from `panel_item_labels` |
| `smartedge.custom.<uuid>` | a user custom item (URL or intent) | `custom_items_json` |
| `smartedge.folder.…` | a folder (for example the tools folder) | built in |
| `smartedge.tool.…` | a tool tile | built in |
| `smartedge.shortcut.one_hand`, `smartedge.shortcut.reboot` | built-in shortcuts | built in |

The list is stored comma-separated with `\` and `,` escaped (intent URIs can
contain commas). Writes go through `setPanelApps` under a shared lock, and
they also prune labels for unpinned items.

## Structured values

- **Custom items** (`custom_items_json`): `{id, isUrl, title, content}`,
  decoded by `CustomItemJson` and validated by `CustomItemValidation` (the
  allowed schemes, length limits, UUID ids).
- **Text actions** (`text_actions_json`): `TextAction`, a JSON array. If the
  key is absent, the built-in presets are seeded.
- **Recents history** (`recent_history_json` plus `recent_last_*`): launch
  history recorded by `saveRecentLaunch` and ranked by `RecentAppsManager`.
- **Gesture bindings**: integer action codes per gesture slot
  ([../api/intents.md](../api/intents.md#gesture-action-codes)), plus an
  optional favourite app per slot (`favorite_app_<slot key>`).

## One-shot migrations

Migrations run once and record a flag key, so they never repeat:

| Flag | What it does | Where |
|---|---|---|
| `tools_folder_migrated` | turns on `show_tools` and `show_tools_panel_button` once, for the newer defaults | `FloatingPanelService.onCreate` |
| `shortcut_pins_migrated` | rewrites `intent:` shortcut pins from v1.5.5 and earlier to their canonical URIs; set even when it fails, so it never re-scans | `AppRepository.migrateShortcutPinsIfNeeded`, on `Dispatchers.IO` |

To add a migration, follow
[../development/migrations.md](../development/migrations.md).
