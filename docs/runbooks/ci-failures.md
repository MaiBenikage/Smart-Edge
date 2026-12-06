# CI failures

| Check | Workflow | What it runs |
|---|---|---|
| `test / test` | `ci.yml` → `test.yml` | `./gradlew :app:testDebugUnitTest` |
| `release-check` | `ci.yml` | `./gradlew :app:lintRelease :app:assembleRelease` (unsigned, R8 on) |
| `changelog` | `changelog.yml` | a PR must add a `- ` bullet under `### Unreleased`, unless it has the `skip-changelog` label |
| `docs` | `docs.yml` | `scripts/docs/gen_api_docs.py --check` and `scripts/docs/check_docs.py` |

## By check

**test.** Open the run, then the "Upload test report" artifact
(`test-reports`), for the failing test and assertion. Reproduce with
`./gradlew :app:testDebugUnitTest --tests '<Class>'`.

**release-check.**
- *Lint:* the "Show full lint report on failure" step prints every error.
  Fix the code; there's no lint baseline to add to.
- *R8 / minify:* a missing class at runtime usually means something is
  referenced by name. Add a narrow `-keep` with a comment, never a blanket
  one ([ADR 0009](../adr/0009-r8-rules-stay-tight-no-blanket-keep-for-the-app-package.md)).

**changelog.** Add a real bullet (`- **area**: what changed`) under
`### Unreleased`. Rewording an existing bullet doesn't count, because the
check counts bullets. For a change with nothing user-facing, add the
`skip-changelog` label instead.

**docs.**
- *"Generated API docs are stale":* run
  `python3 scripts/docs/gen_api_docs.py` and commit the result. If you
  changed a key, an action string or a gesture code, check that the change
  was intended. These are frozen interfaces; see
  [../development/migrations.md](../development/migrations.md).
- *Broken link / missing path:* fix the link, or update docs that still
  name a moved or deleted file.
- *ADR numbering or index:* use the next free number and add the record to
  `docs/adr/README.md`.

## Rules

- CI is the verification. A local environment failure (no JDK, no SDK, a
  proxy) is not a code failure; say so instead of changing code to work
  around it.
- After editing a workflow, check that every `${{ secrets.… }}` reference
  survived. Some tools display them as `<redacted>`, and writing that back
  breaks the file: `grep -c 'secrets\.' .github/workflows/*.yml`.
- Re-run a failed job once for a suspected flake. If it fails twice, it's a
  real failure.
