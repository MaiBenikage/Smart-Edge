# Documentation

| Folder | Holds |
|---|---|
| [adr/](adr/README.md) | numbered, append-only decision records: why things are the way they are |
| [architecture/](architecture/overview.md) | components, threading, [data model](architecture/data-model.md), [module boundaries](architecture/module-boundaries.md), [diagrams](architecture/diagrams.md) |
| [api/](api/README.md) | the interfaces others depend on: exported components, intents, gesture codes, the backup format |
| [development/](development/README.md) | setup, coding standards, debugging, migrations, device checks |
| [runbooks/](runbooks/README.md) | release, CI failures, recovering from a bad release |
| [specs/](specs/README.md) | the restructure plan and split specification |

Rules for agents and maintainers are in [AGENTS.md](../AGENTS.md). Release
notes are in [CHANGELOG.md](../CHANGELOG.md).

## Keeping docs true

1. **Docs change in the same PR as the code.** Review treats a missing doc
   update as a missing part of the change. Typical pairings:

   | If the PR changes… | Update |
   |---|---|
   | a pref key, its range or the backup | `PanelPreferences`, then regenerate [api/backup-format.md](api/backup-format.md) |
   | an intent action, extra or gesture code | regenerate [api/intents.md](api/intents.md) |
   | the manifest (components, permissions) | [api/exported-components.md](api/exported-components.md), [architecture/overview.md](architecture/overview.md) |
   | an executor, scope or thread | "Threading rules" in [architecture/overview.md](architecture/overview.md) |
   | who starts or calls whom | [architecture/diagrams.md](architecture/diagrams.md), [architecture/module-boundaries.md](architecture/module-boundaries.md) |
   | stored data or a migration | [architecture/data-model.md](architecture/data-model.md) |
   | the build, CI or release workflow | [development/setup.md](development/setup.md), [runbooks/](runbooks/README.md) |
   | a settled rule | a new ADR in [adr/](adr/README.md) |
   | device-only behaviour | [development/open-checks.md](development/open-checks.md) |

2. **ADRs are append-only.** Supersede an ADR with a new one; never rewrite
   the old one.
3. **Generate what can be generated.** The tables in `api/` come from the
   code (`python3 scripts/docs/gen_api_docs.py`). CI's `docs` check fails
   when they are stale, when a relative link or a named repo path is
   broken, or when the ADR index is off.
4. **Date the counts.** Line counts, file counts and test counts rot. Write
   "as of YYYY-MM-DD", or leave them out.
