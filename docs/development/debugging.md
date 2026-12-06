# Debugging

## Logs

Release builds strip every `Log` call, so use a **debug build** for logcat.

```bash
adb logcat -s FloatingPanelService AutomationManager MediaVolumeApplier \
    PanelAccessibility NotchHandleView SidePanelView AppRepository RecentAppsManager
```

Those are the `TAG` values in the code; grep `TAG = "` for the rest. The
in-app "Show logs" toggle (Settings → Interaction) only adds a status dialog
on the main screen. It shows overlay, accessibility and service state and
the theme, not logcat.

## Common problems

| Symptom | Look at |
|---|---|
| Handle missing | `shouldShowHandle` / `handlePolicyAllows` in `FloatingPanelService`: only-on-home, landscape, game mode, full-screen auto-hide, and whether an engine is available. After a reboot, Shizuku/root-only users get the handle only once `AutomationManager.onEngineReady` fires. |
| Gestures do nothing | Accessibility enabled? If "use automation for gestures" is on: the engine state (`AutomationManager.engineState`). `ActionDispatcher` tries automation first, then accessibility. |
| Volume jumps or lags | `MediaVolumeApplier` on its shell thread. See ADRs [0007](../adr/0007-volume-shell-absolute-set-relative-adjust-is-never-a-fallbac.md) and [0008](../adr/0008-one-tick-is-one-hardware-step.md). `adb shell cmd media_session volume --stream 3 --get` prints the current index and the step range. |
| Panel or settings in the wrong language | `LocaleHelper` ([ADR 0010](../adr/0010-locale-reads-writes-localemanager-directly-on-api-33.md)); compare the in-app setting with the system per-app picker. |
| Pinned shortcut refused | the `ToggleActivity` launch gate ([ADR 0011](../adr/0011-shortcut-launch-gate-uses-per-shortcut-ids-not-a-secret-toke.md)); only shortcuts this install issued are accepted. |
| Backup won't import | file over the size limit, or not JSON; see [../api/backup-format.md](../api/backup-format.md). Individual bad keys are skipped, not fatal. |

## Overlays

`adb shell dumpsys window windows | grep -i smartedge` lists the overlay
windows the service has added. `adb shell dumpsys activity services
com.imi.smartedge.sidebar.panel` shows whether `FloatingPanelService` is
running in the foreground.

## When you find a bug you can't verify

Write the fix, then add an entry to [open-checks.md](open-checks.md) with
the date and the Android version, so someone confirms it on a device.
