# 0001. No NFC

- Status: Accepted
- Date: 2026-11-11

- Context: asked whether the app uses OplusNfcTool.
- Decision: the app has no NFC — no permission, no NFC code. Its tools are
  volume, brightness, screenshot, black screen, lock screen and content
  picker, plus reboot / one-hand shortcuts. OplusNfcTool is a OnePlus/Oppo
  system component, not called by this app.
