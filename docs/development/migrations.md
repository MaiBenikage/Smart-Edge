# Migration guide

How to change things that persist across installs without breaking users.
The rules come from [AGENTS.md](../../AGENTS.md) and the ADRs. This page
covers the procedure.

## Adding a setting

1. Add a `KEY_*` constant and a property to `PanelPreferences`, with a
   default that keeps today's behaviour.
2. If it belongs in backups, add it to `exportToJson` **and** to
   `importFromJson`, with the right reader:
   - `readEnum` with a whitelist for enums
   - `readColor` for colours
   - `putIntClamped` with the exact range of its settings control
   - `putBoolIfPresent` for booleans
3. Run `python3 scripts/docs/gen_api_docs.py` so
   [../api/backup-format.md](../api/backup-format.md) lists it.
4. Add the en and es strings for its UI in the same commit.

## Renaming or removing a setting

Don't rename a key: old prefs and old backups carry it. Read the old key
as a fallback, write the new one, and keep importing the old key from
backups. Removing a setting means ignoring its key, not deleting the
import path for neighbouring keys.

## One-shot data migrations

Follow the existing pattern (`toolsFolderMigrated`, `shortcutPinsMigrated`;
see [../architecture/data-model.md](../architecture/data-model.md)):

1. Add a boolean flag key (`*_migrated`) to `PanelPreferences`.
2. Run the migration once, off the main thread if it touches
   PackageManager or a lot of data.
3. Set the flag even when the migration fails, so a failing scan doesn't
   repeat on every launch.
4. Make it idempotent, and leave anything ambiguous untouched.
5. Add a test (Robolectric, once phase 2 of the restructure lands).

## Gesture action codes

Codes are stored as integers in prefs and backups. Append new ones after
`ACTION_MOVE_HANDLE`, never renumber, and raise the upper bound of the
`putIntClamped` calls for every gesture key in `importFromJson`. Then
regenerate [../api/intents.md](../api/intents.md).

## Frozen components and intent actions

Never rename or move the classes listed in AGENTS.md, and never change an
action string a shortcut or the system holds (for example
`com.imi.smartedge.sidebar.panel.TOGGLE`). If a move is unavoidable, keep
the old component name with an `activity-alias`, and check that an upgrade
over the last release keeps its grants: Accessibility, notification access,
device admin, the tile and pinned shortcuts.

## Toolchain

Parked ([ADR 0006](../adr/0006-m5-toolchain-bump-parked.md)). A bump needs
a new ADR first. Only `jvmTarget` 17 is in scope
([ADR 0013](../adr/0013-restructure-order-tooling-tests-splits-then-packages.md)).
