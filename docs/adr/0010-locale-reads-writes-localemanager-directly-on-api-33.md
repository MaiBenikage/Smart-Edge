# 0010. Locale reads/writes LocaleManager directly on API 33+

- Status: Accepted
- Date: 2026-11-13

- Context: the `fbda333` locale change used AppCompat's per-app locale, but
  AppCompat's static getters only work while a live Activity delegate
  exists — in `Application.onCreate` there are none, so the startup sync was
  a no-op and the first screen used the stored preference.
- Decision: `LocaleHelper` uses
  `context.getSystemService(LocaleManager::class.java)` directly on API 33+
  (works from any Context); pre-33 it uses AppCompat. Precedence: per-app
  locale (en/es) → stored in-app preference → default → "en". AppCompat
  handles Activities; the manual `onAttach` wrap stays for Services and the
  Application.
