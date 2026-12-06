# 0008. One tick is one hardware step

- Status: Accepted
- Date: 2026-11-12

- Context: volume/brightness step size was assumed to be the platform
  default (15 steps). A probe on the maintainer's OnePlus 13 showed 160
  media steps.
- Decision: one tick = one hardware step on every phone (1% per step on a
  160-step phone). Volume uses absolute shell sets; brightness accumulates
  through `PercentStepAccumulator`.
- Consequences: slide pacing caps emission at 2 steps per MOVE event
  (remainder carried, drained on lift); the shell drain lands at most 4
  steps per batch with the indicator refreshing after every batch.
