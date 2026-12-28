#!/usr/bin/env python3
"""Generate the reference tables in docs/api/ from the Kotlin sources.

The tables sit between `<!-- BEGIN GENERATED: name -->` and
`<!-- END GENERATED: name -->` markers. Everything outside the markers is
hand-written and left alone.

    python3 scripts/docs/gen_api_docs.py          # rewrite the tables
    python3 scripts/docs/gen_api_docs.py --check  # fail if they are stale (CI)

The parser is regex-based and only reads the patterns this codebase uses:
`const val NAME = "..."` / `= 123`, and the reader calls in
`PanelPreferences.importFromJson`. If a refactor changes those patterns,
update this script in the same PR (see docs/README.md).
"""
from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/main/java/com/imi/smartedge/sidebar/panel"
API = ROOT / "docs/api"

CONST_RE = re.compile(r'^\s*(?:private\s+|internal\s+)?const\s+val\s+(\w+)\s*=\s*(".*?"|-?\d+L?)\s*$', re.M)


def kt_files():
    return sorted(SRC.rglob("*.kt"))


def consts_of(path: pathlib.Path) -> dict[str, str]:
    out = {}
    for name, value in CONST_RE.findall(path.read_text(encoding="utf-8")):
        if value.startswith('"'):
            out[name] = value[1:-1]
        else:
            out[name] = value.rstrip("L")
    return out


def find_class_file(cls: str) -> pathlib.Path:
    for f in kt_files():
        if re.search(rf"^(?:object|class)\s+{cls}\b", f.read_text(encoding="utf-8"), re.M):
            return f
    raise SystemExit(f"gen_api_docs: class {cls} not found")


# ---------------------------------------------------------------- intents

def intents_table() -> str:
    rows = []
    for f in kt_files():
        cls = f.stem
        for name, value in consts_of(f).items():
            if not re.match(r"^(ACTION|EXTRA)_", name):
                continue
            # String-valued only; PanelPreferences' int ACTION_* codes go in
            # the gesture-codes table.
            if value.lstrip("-").isdigit():
                continue
            rows.append((cls, name, value))
    rows.sort()
    lines = ["| Declared in | Constant | Value |", "|---|---|---|"]
    lines += [f"| `{c}` | `{n}` | `{v}` |" for c, n, v in rows]
    return "\n".join(lines)


def gesture_codes_table() -> str:
    prefs = consts_of(find_class_file("PanelPreferences"))
    codes = [(int(v), n) for n, v in prefs.items() if n.startswith("ACTION_") and v.lstrip("-").isdigit()]
    codes.sort()
    lines = ["| Stored value | Constant |", "|---|---|"]
    lines += [f"| {v} | `{n}` |" for v, n in codes]
    return "\n".join(lines)


# ----------------------------------------------------------------- backup

def backup_table() -> str:
    path = find_class_file("PanelPreferences")
    text = path.read_text(encoding="utf-8")
    c = consts_of(path)

    def val(tok: str) -> str:
        tok = tok.strip()
        return c.get(tok, tok)

    start = text.index("fun importFromJson")
    end = text.index("fun resetToDefaults", start)
    body = text[start:end]

    rows = []
    for m in re.finditer(r"readString\((KEY_\w+)\)", body):
        note = "imported as `es` or `en`" if m.group(1) == "KEY_APP_LANGUAGE" else ""
        rows.append((val(m.group(1)), "string", note))
    for m in re.finditer(r"readColor\((\w+)\)", body):
        rows.append((val(m.group(1)), "string (colour)", "must parse with `Color.parseColor`"))
    for m in re.finditer(r"readEnum\((\w+),\s*setOf\(([^)]*)\)\)", body):
        allowed = ", ".join(f"`{val(x)}`" for x in m.group(2).split(","))
        rows.append((val(m.group(1)), "string (enum)", f"one of {allowed}"))
    for m in re.finditer(r"putIntClamped\((\w+),\s*\w+,\s*([\w-]+),\s*([\w-]+)\)", body):
        rows.append((val(m.group(1)), "int", f"clamped to {val(m.group(2))}..{val(m.group(3))}"))
    ranges = dict(re.findall(r"val\s+(RANGE_\w+)\s*=\s*(-?\d+\.\.-?\d+)", text))
    for m in re.finditer(r"putRangeClamped\((\w+),\s*\w+,\s*(RANGE_\w+)\)", body):
        rows.append((val(m.group(1)), "int", f"clamped to {ranges[m.group(2)]}"))
    for m in re.finditer(r"putBoolIfPresent\((\w+),", body):
        rows.append((val(m.group(1)), "bool", ""))
    if "KEY_SCALE_FACTOR" in body:
        snap = re.search(r"coerceIn\(([\d.]+)f,\s*([\d.]+)f\)", text[text.index("fun snapScaleFactor"):])
        rng = f"{snap.group(1)}..{snap.group(2)}" if snap else "see snapScaleFactor"
        rows.append((c["KEY_SCALE_FACTOR"], "float", f"snapped to 0.1, clamped to {rng}"))
    if "FAVORITE_SLOT_KEYS" in body:
        slot_src = re.search(r"FAVORITE_SLOT_KEYS\s*=\s*listOf\(([^)]*)\)", text, re.S).group(1)
        slots = [val(s) for s in slot_src.replace("\n", " ").split(",") if s.strip()]
        prefix = c["KEY_FAVORITE_APP_PREFIX"]
        for s in slots:
            rows.append((prefix + s, "string", "per-slot favourite; written only when set"))

    seen = set()
    uniq = []
    for r in rows:
        if r[0] in seen:
            continue
        seen.add(r[0])
        uniq.append(r)
    uniq.sort(key=lambda r: r[0])
    lines = ["| Key | Type | Import rule |", "|---|---|---|"]
    lines += [f"| `{k}` | {t} | {n} |" for k, t, n in uniq]
    return "\n".join(lines)


def backup_limits() -> str:
    c = consts_of(find_class_file("PanelPreferences"))
    return "\n".join([
        f"- Prefs file: `{c['PREFS_NAME']}`",
        f"- Maximum import size: {c['IMPORT_MAX_CHARS']} characters",
        f"- Maximum pinned sidebar items: {c['MAX_PANEL_APPS']}",
        f"- Custom-item identifier prefix: `{c['CUSTOM_ID_PREFIX']}`",
    ])


# ------------------------------------------------------------------ write

TARGETS = {
    API / "intents.md": {"intents": intents_table, "gesture-codes": gesture_codes_table},
    API / "backup-format.md": {"backup-keys": backup_table, "backup-limits": backup_limits},
}


def render(path: pathlib.Path, blocks) -> str:
    text = path.read_text(encoding="utf-8")
    for name, fn in blocks.items():
        pat = re.compile(
            rf"(<!-- BEGIN GENERATED: {re.escape(name)} -->\n)(?:.*?\n)?(<!-- END GENERATED: {re.escape(name)} -->)",
            re.S,
        )
        if not pat.search(text):
            raise SystemExit(f"gen_api_docs: markers for '{name}' missing in {path.relative_to(ROOT)}")
        text = pat.sub(lambda m: m.group(1) + fn() + "\n" + m.group(2), text)
    return text


def main() -> int:
    check = "--check" in sys.argv[1:]
    stale = []
    for path, blocks in TARGETS.items():
        new = render(path, blocks)
        if new != path.read_text(encoding="utf-8"):
            if check:
                stale.append(str(path.relative_to(ROOT)))
            else:
                path.write_text(new, encoding="utf-8")
                print(f"updated {path.relative_to(ROOT)}")
    if stale:
        print("Generated API docs are stale. Run: python3 scripts/docs/gen_api_docs.py")
        for s in stale:
            print(f"  {s}")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
