# 0005. Release fails fast without a changelog section

- Status: Accepted
- Date: 2026-11-12

- Context: v1.5.6's release run failed at Extract Changelog (no `### v1.5.6`
  section); v1.5.4 and v1.5.5 had shipped byte-identical release bodies.
- Decision: `release.yml` is fail-closed — a tag without its changelog
  section fails before signing, and `changelog.yml` requires PRs to add a
  bullet under `### Unreleased`. A tag is only pushed after its section
  lands on master.
