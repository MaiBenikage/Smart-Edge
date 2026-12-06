# Interfaces

Smart Edge has no network API and no OpenAPI spec. Its interfaces are the
contracts other software, saved state and older installs depend on:

| Interface | Who depends on it | Reference |
|---|---|---|
| Exported components (launcher, tile, accessibility, listener, boot, device admin, `PROCESS_TEXT`, shortcuts) | Android, launchers, other apps | [exported-components.md](exported-components.md) |
| Intent actions and extras | the app's own components, pinned shortcuts | [intents.md](intents.md) |
| Gesture action codes | saved prefs and backups | [intents.md](intents.md#gesture-action-codes) |
| Settings backup JSON | users' exported backup files | [backup-format.md](backup-format.md) |

Every value on these pages is frozen: changing one breaks an upgrade, a
pinned shortcut or an old backup. See the hard rules in
[AGENTS.md](../../AGENTS.md).

The tables between `BEGIN GENERATED` / `END GENERATED` markers are produced
from the Kotlin sources by `scripts/docs/gen_api_docs.py`. Don't edit them by
hand: change the code and run the script. CI fails when they are stale.
