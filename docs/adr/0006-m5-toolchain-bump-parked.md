# 0006. M5 toolchain bump parked

- Status: Accepted
- Date: 2026-11-12

- Context: attempted AGP 9.5.1 / Kotlin 2.4.21 / Gradle 9.9.1 / SDK 36 /
  Shizuku 13.1.5 / colorpickerview 2.5.0.
- Decision: reverted to AGP 8.3.2 / Kotlin 1.9.24 / Gradle 8.6 / SDK 34 /
  Shizuku 13.1.0 / colorpickerview 2.3.0 after four CI failures. Blocker:
  AGP 9.5.1 embeds Kotlin 2.2.0, which cannot read 2.4.0 metadata (~7,200
  cascading errors). Do not retry without a new maintainer decision;
  alternatives are AGP 8.6/8.7 with SDK 35, or a later 9.x whose embedded
  Kotlin reads 2.4.0 metadata.
