# Settings backup format

Settings → Miscellaneous exports a JSON object written by
`PanelPreferences.exportToJson()` and read back by `importFromJson()`.
Users keep these files across installs and devices, so the format only
grows: keys are never renamed or removed, and older files must keep
importing.

`android:allowBackup` is `false`, so Android's own backup never copies
`side_panel_prefs`. This JSON export is the only way to move settings.

## Envelope

```json
{
  "_version": 1,
  "_app": "SmartEdge",
  "panel_apps": "…",
  "panel_opacity": 100,
  "show_pill": true
}
```

- `_version` is `1` and has not changed since the format was introduced.
- Unknown keys are ignored, so a newer backup imports into an older build.
- Every key is optional and best-effort: a missing or wrongly typed value
  keeps the current setting, and the rest still apply.
- `Locale.Helper.Selected.Language` is exported only if the user picked a
  language, and imports as `es` or `en`.
- `text_actions_json` is exported only if the presets were ever saved; a
  blank value is removed on import so the built-in presets re-seed.
- After import, the sidebar list is re-encoded and capped.

## Limits

<!-- BEGIN GENERATED: backup-limits -->
- Prefs file: `side_panel_prefs`
- Maximum import size: 524288 characters
- Maximum pinned sidebar items: 128
- Custom-item identifier prefix: `smartedge.custom.`
<!-- END GENERATED: backup-limits -->

## Keys

<!-- BEGIN GENERATED: backup-keys -->
| Key | Type | Import rule |
|---|---|---|
| `Locale.Helper.Selected.Language` | string | imported as `es` or `en` |
| `accent_color` | string (colour) | must parse with `Color.parseColor` |
| `animation_speed` | int | clamped to 0..1000 |
| `apps_recent_split_percent` | int | clamped to 20..80 |
| `auto_hide_fullscreen` | bool |  |
| `auto_show_keyboard` | bool |  |
| `auto_start` | bool |  |
| `blur_amount` | int | clamped to 5..50 |
| `blur_enabled` | bool |  |
| `custom_items_json` | string |  |
| `deliberate_gesture_games` | bool |  |
| `double_tap_action` | int | clamped to 0..15 |
| `double_tap_to_open` | bool |  |
| `enable_device_admin_for_black_screen` | bool |  |
| `favorite_app_double_tap_action` | string | per-slot favourite; written only when set |
| `favorite_app_long_press_action` | string | per-slot favourite; written only when set |
| `favorite_app_notch_double_tap_action` | string | per-slot favourite; written only when set |
| `favorite_app_notch_long_press_action` | string | per-slot favourite; written only when set |
| `favorite_app_notch_tap_action` | string | per-slot favourite; written only when set |
| `favorite_app_notch_triple_tap_action` | string | per-slot favourite; written only when set |
| `favorite_app_package` | string |  |
| `favorite_app_tap_action` | string | per-slot favourite; written only when set |
| `favorite_app_triple_tap_action` | string | per-slot favourite; written only when set |
| `fullscreen_whitelist` | string |  |
| `game_apps` | string |  |
| `gestures_enabled` | bool |  |
| `handle_height` | int | clamped to 50..400 |
| `handle_offset` | int | clamped to -500..500 |
| `handle_width` | int | clamped to 5..50 |
| `haptic_enabled` | bool |  |
| `hide_bg` | bool |  |
| `home_button_style` | string (enum) | one of `power`, `classic` |
| `icon_shape` | string (enum) | one of `system`, `circle`, `squircle`, `square`, `rounded` |
| `long_press_action` | int | clamped to 0..15 |
| `notch_double_tap_action` | int | clamped to 0..15 |
| `notch_gestures_enabled` | bool |  |
| `notch_long_press_action` | int | clamped to 0..15 |
| `notch_tap_action` | int | clamped to 0..15 |
| `notch_triple_tap_action` | int | clamped to 0..15 |
| `only_on_home` | bool |  |
| `panel_apps` | string |  |
| `panel_bg_color` | string (colour) | must parse with `Color.parseColor` |
| `panel_columns` | int | clamped to 1..2 |
| `panel_item_labels` | string |  |
| `panel_max_height` | int | clamped to 200..800 |
| `panel_opacity` | int | clamped to 10..100 |
| `panel_radius` | int | clamped to 0..60 |
| `panel_side` | string (enum) | one of `left`, `right` |
| `picker_anim_type` | string (enum) | one of `slide`, `popup` |
| `picker_gap` | int | clamped to 0..100 |
| `picker_max_height` | int | clamped to 300..800 |
| `pill_color` | string (colour) | must parse with `Color.parseColor` |
| `pill_width` | int | clamped to 1..10 |
| `recent_enabled` | bool |  |
| `recent_history_size` | int | clamped to 64..256 |
| `recent_max_count` | int | clamped to 4..20 |
| `remember_scroll` | bool |  |
| `scale_factor` | float | snapped to 0.1, clamped to 0.8..2.0 |
| `selected_icon_pack` | string |  |
| `selected_icon_pack_label` | string |  |
| `show_black_screen_tool` | bool |  |
| `show_brightness_keys` | bool |  |
| `show_content_picker_tool` | bool |  |
| `show_in_landscape` | bool |  |
| `show_lock_screen_tool` | bool |  |
| `show_logs` | bool |  |
| `show_notification_apps` | bool |  |
| `show_pill` | bool |  |
| `show_power_menu` | bool |  |
| `show_screenshot_tool` | bool |  |
| `show_sys_info` | bool |  |
| `show_tools` | bool |  |
| `show_tools_panel_button` | bool |  |
| `show_volume_keys` | bool |  |
| `slide_brightness_enabled` | bool |  |
| `slide_sensitivity` | int | clamped to 1..100 |
| `slide_volume_enabled` | bool |  |
| `swipe_sensitivity` | int | clamped to 1..100 |
| `tap_action` | int | clamped to 0..15 |
| `tap_to_open` | bool |  |
| `text_actions_json` | string |  |
| `theme_mode` | int | clamped to 0..2 |
| `triple_tap_action` | int | clamped to 0..15 |
| `triple_tap_to_open` | bool |  |
| `ui_theme` | string (enum) | one of `origin`, `hyperos`, `realme`, `rich` |
| `use_automation_for_gestures` | bool |  |
| `use_custom_accent` | bool |  |
<!-- END GENERATED: backup-keys -->

## Embedded formats

- **`panel_apps`**: a comma-separated list of sidebar identifiers. `\` and
  `,` inside an identifier are escaped as `\\` and `\,` (intent URIs can
  contain commas). Identifier kinds:
  - a package name (an app)
  - `intent:…` (an activity or app shortcut, as an intent URI)
  - `smartedge.custom.<uuid>` (a custom item)
  - `smartedge.folder.…`, `smartedge.tool.…`
  - `smartedge.shortcut.one_hand`, `smartedge.shortcut.reboot`
- **`panel_item_labels`**: a JSON object mapping an identifier to the label
  captured when it was pinned. Labels for unpinned identifiers are pruned.
- **`custom_items_json`**: a JSON array of `{id, isUrl, title, content}`.
  `id` must be a UUID; duplicates and rows that fail
  `CustomItemValidation.isValidCustom` (for example `file:`, `javascript:`,
  `content:` schemes) are dropped on read. See `CustomItemJson`.
- **`text_actions_json`**: a JSON array of `{id, name, type, enabled,
  urlTemplate, targetPackage, customIntentAction, customIntentData,
  replaceTransform, editableOnly}`. See `TextAction.toJson` / `fromJson`.
- **Gesture keys** (`tap_action` and the rest): the integer codes in
  [intents.md](intents.md#gesture-action-codes).

Not exported: setup state, scroll positions, recents history, issued
shortcut IDs, the shortcut token, migration flags.
