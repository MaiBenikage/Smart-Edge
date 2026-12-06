# 0009. R8 rules stay tight: no blanket -keep for the app package

- Status: Accepted
- Date: 2026-11-13

- Context: the old `-keep class com.imi.smartedge.sidebar.panel.** { *; }`
  kept every app class and member, so minify/shrinkResources barely shrank
  or obfuscated anything.
- Decision: keep only what has a real reason (`ShizukuProvider`, explicit)
  plus the `Log` stripping. Manifest components are kept by R8's default
  rules; reflection only touches framework classes; JSON is parsed by hand
  with org.json.
