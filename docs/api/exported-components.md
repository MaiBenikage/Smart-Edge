# Exported components

These are the app's entry points from outside its own process. Their class
names are frozen (see [AGENTS.md](../../AGENTS.md)), and
`app/src/main/AndroidManifest.xml` is the source of truth.

| Component | Type | Bound by | Notes |
|---|---|---|---|
| `MainActivity` | activity | launcher (`MAIN`/`LAUNCHER`) | hosts the static launcher shortcuts (`app/src/main/res/xml/shortcuts.xml`) |
| `ToggleActivity` | activity | pinned shortcuts, `CREATE_SHORTCUT`, `shortcuts.xml` | shortcut-ID launch gate; see [intents.md](intents.md) |
| `ProcessTextActivity` | activity | `android.intent.action.PROCESS_TEXT` | the text-selection menu entry; runs the user's text actions |
| `PanelAccessibilityService` | service | `BIND_ACCESSIBILITY_SERVICE` | config in `app/src/main/res/xml/accessibility_service_config.xml`; global actions, screenshot, content picker |
| `NotificationTrackingService` | service | `BIND_NOTIFICATION_LISTENER_SERVICE` | notification apps in the sidebar |
| `PanelTileService` | service | `BIND_QUICK_SETTINGS_TILE` | Quick Settings tile |
| `BootReceiver` | receiver | `BOOT_COMPLETED`, `QUICKBOOT_POWERON` | restarts the service when auto-start is on |
| `SmartEdgeDeviceAdminReceiver` | receiver | `BIND_DEVICE_ADMIN` | lock screen through device admin (`app/src/main/res/xml/device_admin.xml`) |
| `rikka.shizuku.ShizukuProvider` | provider | Shizuku (`INTERACT_ACROSS_USERS_FULL`) | kept by name in `app/proguard-rules.pro` |

The manifest's `<queries>` block (launcher apps, Nova/ADW/GO icon-pack
themes, the Shizuku provider) is for discovery, not an entry point.

Not exported: `FloatingPanelService` (the core overlay service), the
settings, setup and picker activities.

Renaming or moving any exported class silently breaks the user's grant
(accessibility, listener, device admin, tile) or their pinned shortcuts on
upgrade. If a move is ever unavoidable, keep the old name with an
`activity-alias`.
