# 0014. Documentation layout, ADRs and generated references

- Status: Accepted
- Date: 2026-12-06

## Context

The docs had grown into five top-level files (`ARCHITECTURE`, `DECISIONS`,
`OPEN_CHECKS`, `RESTRUCTURE`, `SPLIT-SPEC`). The decision log was edited in
place, nothing checked links or paths, and the backup key list and intent
constants existed only in code. That meant a moved file or a renamed key
could leave the docs silently wrong.

## Decision

- Docs follow a layered layout under `docs/`: `adr/`, `architecture/`,
  `api/`, `development/`, `runbooks/` and `specs/`, with `docs/README.md` as
  the map.
- Decisions are numbered ADRs and are append-only (see
  [README.md](README.md)).
- The reference tables in `docs/api/` (intent constants, gesture codes,
  backup keys and limits) are generated from the Kotlin sources by
  `scripts/docs/gen_api_docs.py`.
- CI (`.github/workflows/docs.yml`) fails when the generated tables are
  stale, when a relative link or a repo path named in the docs doesn't
  exist, or when the ADR numbering or index is wrong.
- A PR that changes behaviour, an interface, configuration or architecture
  updates the affected docs in the same PR.

## Consequences

- The generator is regex-based and reads the patterns this code uses
  (`const val`, the reader calls in `importFromJson`). A refactor that
  changes those patterns must update the script in the same PR.
- External links are not checked, so the check stays offline and
  deterministic.
- There is no OpenAPI spec because the app has no network API. `docs/api/`
  documents the contracts that do exist.
