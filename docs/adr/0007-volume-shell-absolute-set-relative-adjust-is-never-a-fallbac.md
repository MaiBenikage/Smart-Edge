# 0007. Volume: shell absolute set; relative adjust is never a fallback

- Status: Accepted
- Date: 2026-11-12

- Context: a shell set that reported failure (timeout, killed process,
  read-back race) fell back to a relative adjust (~10 indices on OnePlus) on
  top of a set that may already have landed — the "~10% jump" bug.
- Decision: relative `adjustStreamVolume` runs ONLY when no Shizuku/root
  engine exists at all. A shell batch that truly failed is dropped. The rule
  is extracted as pure `MediaVolumeMath.mayUseAdjust` and unit-tested.
