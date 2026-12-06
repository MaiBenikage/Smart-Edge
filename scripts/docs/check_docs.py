#!/usr/bin/env python3
"""Offline documentation checks, run in CI by .github/workflows/docs.yml.

1. Every relative Markdown link in README.md, AGENTS.md, CHANGELOG.md and
   docs/**.md resolves to an existing file (anchors are not checked).
2. Every backtick path that looks like a repo path (`docs/...`,
   `app/...`, `.github/...`, `scripts/...`) exists.
3. ADRs are numbered 0001.. without gaps, each has a `- Status:` line,
   and each appears in docs/adr/README.md.

External http(s) links are not fetched, so the check is deterministic.
"""
from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
FILES = [ROOT / "README.md", ROOT / "AGENTS.md", ROOT / "CHANGELOG.md"] + sorted((ROOT / "docs").rglob("*.md"))

LINK_RE = re.compile(r"\[[^\]]*\]\(([^)\s]+)\)")
PATH_RE = re.compile(r"`((?:docs|app|\.github|scripts)/[A-Za-z0-9_./-]+)`")
# Paths that docs mention on purpose but that are not in the repo.
IGNORED_PATHS = {"app/release.keystore"}


def check_links(errors: list[str]) -> None:
    for f in FILES:
        if not f.exists():
            continue
        text = f.read_text(encoding="utf-8")
        # CHANGELOG history names files that were later moved; only links matter there.
        check_paths = f.name != "CHANGELOG.md"
        for target in LINK_RE.findall(text):
            if re.match(r"^[a-z]+:", target) or target.startswith("#"):
                continue
            path = target.split("#", 1)[0]
            if not path:
                continue
            if not (f.parent / path).resolve().exists():
                errors.append(f"{f.relative_to(ROOT)}: broken link -> {target}")
        if not check_paths:
            continue
        for p in PATH_RE.findall(text):
            p = p.rstrip(".")
            if p in IGNORED_PATHS or "*" in p or "<" in p:
                continue
            if not (ROOT / p).exists():
                errors.append(f"{f.relative_to(ROOT)}: missing path `{p}`")


def check_adrs(errors: list[str]) -> None:
    adr_dir = ROOT / "docs/adr"
    records = sorted(p for p in adr_dir.glob("[0-9][0-9][0-9][0-9]-*.md"))
    index = (adr_dir / "README.md").read_text(encoding="utf-8")
    for i, p in enumerate(records, 1):
        num = int(p.name[:4])
        if num != i:
            errors.append(f"docs/adr: expected ADR {i:04d}, found {p.name} (numbers must not skip or repeat)")
            break
        body = p.read_text(encoding="utf-8")
        if not re.search(r"^- Status: (Proposed|Accepted|Superseded|Deprecated)", body, re.M):
            errors.append(f"{p.relative_to(ROOT)}: missing '- Status:' line")
        if p.name not in index:
            errors.append(f"docs/adr/README.md: {p.name} is not in the index")


def main() -> int:
    errors: list[str] = []
    check_links(errors)
    check_adrs(errors)
    for e in errors:
        print(e)
    if errors:
        print(f"{len(errors)} documentation problem(s).")
        return 1
    print("Docs OK.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
