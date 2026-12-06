# Intent actions, extras and gesture codes

## Intent actions and extras

All string `ACTION_*` and `EXTRA_*` constants in the app. Most are internal:
`FloatingPanelService` is not exported, so only the app itself can start it
with these actions. The ones that leave the app are:

- `ToggleActivity.ACTION_TOGGLE` (`com.imi.smartedge.sidebar.panel.TOGGLE`):
  named in `app/src/main/res/xml/shortcuts.xml` and carried by every pinned
  home-screen shortcut. `ToggleActivity` is exported. A launch is accepted
  only with a per-shortcut ID this install issued (extra
  `smartedge.shortcut_id`) or the legacy token used by the ShortcutManager
  pin flow; see [ADR 0011](../adr/0011-shortcut-launch-gate-uses-per-shortcut-ids-not-a-secret-toke.md).
- `ACTION_CREATE_SHORTCUT` (Android's) on `ToggleActivity`: returns a
  shortcut intent with `ACTION_TOGGLE` and a newly issued shortcut ID.

<!-- BEGIN GENERATED: intents -->
| Declared in | Constant | Value |
|---|---|---|
| `AppSinglePickerDialog` | `EXTRA_PACKAGE` | `package` |
| `AppSinglePickerDialog` | `EXTRA_SLOT_KEY` | `slot_key` |
| `FloatingPanelService` | `ACTION_CLOSE_PANEL` | `com.imi.smartedge.sidebar.panel.CLOSE_PANEL` |
| `FloatingPanelService` | `ACTION_FOREGROUND_CHANGED` | `com.imi.smartedge.sidebar.panel.FOREGROUND_CHANGED` |
| `FloatingPanelService` | `ACTION_LAUNCH_CAMERA` | `com.imi.smartedge.sidebar.panel.LAUNCH_CAMERA` |
| `FloatingPanelService` | `ACTION_OPEN` | `com.imi.smartedge.sidebar.panel.OPEN` |
| `FloatingPanelService` | `ACTION_OPEN_FAV_APP` | `com.imi.smartedge.sidebar.panel.OPEN_FAV_APP` |
| `FloatingPanelService` | `ACTION_OPEN_HUB` | `com.imi.smartedge.sidebar.panel.OPEN_HUB` |
| `FloatingPanelService` | `ACTION_REFRESH` | `com.imi.smartedge.sidebar.panel.REFRESH` |
| `FloatingPanelService` | `ACTION_SCREENSHOT` | `com.imi.smartedge.sidebar.panel.SCREENSHOT` |
| `FloatingPanelService` | `ACTION_SCREENSHOT_UI_RESTORE` | `com.imi.smartedge.sidebar.panel.SCREENSHOT_UI_RESTORE` |
| `FloatingPanelService` | `ACTION_SHOW_TEMP` | `com.imi.smartedge.sidebar.panel.SHOW_TEMP` |
| `FloatingPanelService` | `ACTION_STOP` | `com.imi.smartedge.sidebar.panel.STOP` |
| `FloatingPanelService` | `ACTION_STOP_RUNTIME` | `com.imi.smartedge.sidebar.panel.STOP_RUNTIME` |
| `FloatingPanelService` | `ACTION_TOGGLE` | `com.imi.smartedge.sidebar.panel.TOGGLE` |
| `FloatingPanelService` | `ACTION_TOGGLE_FLASHLIGHT` | `com.imi.smartedge.sidebar.panel.TOGGLE_FLASHLIGHT` |
| `FloatingPanelService` | `ACTION_TOGGLE_ROTATION` | `com.imi.smartedge.sidebar.panel.TOGGLE_ROTATION` |
| `FloatingPanelService` | `EXTRA_FAV_SLOT` | `fav_slot` |
| `PanelAccessibilityService` | `ACTION_BACK` | `com.imi.smartedge.sidebar.panel.ACTION_BACK` |
| `PanelAccessibilityService` | `ACTION_CONTENT_PICK_REFRESH` | `com.imi.smartedge.sidebar.panel.ACTION_CONTENT_PICK_REFRESH` |
| `PanelAccessibilityService` | `ACTION_HOME` | `com.imi.smartedge.sidebar.panel.ACTION_HOME` |
| `PanelAccessibilityService` | `ACTION_LOCK_SCREEN` | `com.imi.smartedge.sidebar.panel.ACTION_LOCK_SCREEN` |
| `PanelAccessibilityService` | `ACTION_NOTIFICATIONS` | `com.imi.smartedge.sidebar.panel.ACTION_NOTIFICATIONS` |
| `PanelAccessibilityService` | `ACTION_ONE_HANDED` | `com.imi.smartedge.sidebar.panel.ACTION_ONE_HANDED` |
| `PanelAccessibilityService` | `ACTION_PREVIOUS_APP` | `com.imi.smartedge.sidebar.panel.ACTION_PREVIOUS_APP` |
| `PanelAccessibilityService` | `ACTION_QUICK_SETTINGS` | `com.imi.smartedge.sidebar.panel.ACTION_QUICK_SETTINGS` |
| `PanelAccessibilityService` | `ACTION_RECENTS` | `com.imi.smartedge.sidebar.panel.ACTION_RECENTS` |
| `PanelAccessibilityService` | `ACTION_SHOW_POWER_MENU` | `com.imi.smartedge.sidebar.panel.ACTION_SHOW_POWER_MENU` |
| `PanelAccessibilityService` | `ACTION_TAKE_SCREENSHOT` | `com.imi.smartedge.sidebar.panel.ACTION_TAKE_SCREENSHOT` |
| `PanelAccessibilityService` | `ACTION_TRIGGER_SHORTCUT` | `com.imi.smartedge.sidebar.panel.ACTION_TRIGGER_SHORTCUT` |
| `SettingsMainActivity` | `EXTRA_SCROLL_TO` | `extra_scroll_to` |
| `ToggleActivity` | `ACTION_TOGGLE` | `com.imi.smartedge.sidebar.panel.TOGGLE` |
<!-- END GENERATED: intents -->

## Gesture action codes

Handle and notch gestures store an integer action code in prefs (for
example `tap_action`, `notch_long_press_action`) and in backups. The numbers
are persisted, so never renumber or reuse one; append new codes at the end
and widen the import clamp in `PanelPreferences.importFromJson` in the same
PR.

<!-- BEGIN GENERATED: gesture-codes -->
| Stored value | Constant |
|---|---|
| 0 | `ACTION_NONE` |
| 1 | `ACTION_OPEN_LAUNCHER` |
| 2 | `ACTION_SCREENSHOT` |
| 3 | `ACTION_PREVIOUS_APP` |
| 4 | `ACTION_BACK` |
| 5 | `ACTION_HOME` |
| 6 | `ACTION_RECENTS` |
| 7 | `ACTION_NOTIFICATIONS` |
| 8 | `ACTION_QUICK_SETTINGS` |
| 9 | `ACTION_LOCK_SCREEN` |
| 10 | `ACTION_POWER_MENU` |
| 11 | `ACTION_FLASHLIGHT` |
| 12 | `ACTION_CAMERA` |
| 13 | `ACTION_AUTO_ROTATION` |
| 14 | `ACTION_OPEN_FAVORITE_APP` |
| 15 | `ACTION_MOVE_HANDLE` |
<!-- END GENERATED: gesture-codes -->
