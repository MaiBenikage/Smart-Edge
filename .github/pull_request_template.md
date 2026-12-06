## What and why

<!-- One or two sentences. Link the issue, ADR or spec if there is one. -->

## Checklist

- [ ] `CHANGELOG.md`: a bullet under `### Unreleased`, or the `skip-changelog` label
- [ ] Docs updated in this PR for any change to behaviour, interfaces, prefs/backup, threading, build or CI (see `docs/README.md`)
- [ ] Generated API docs refreshed if a pref key, intent constant or gesture code changed (`python3 scripts/docs/gen_api_docs.py`)
- [ ] en and es strings both updated (if any strings changed)
- [ ] No frozen component name or persisted value changed (`AGENTS.md` hard rules)
- [ ] Device-only behaviour added to `docs/development/open-checks.md` instead of claimed
