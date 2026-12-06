# Diagrams

Mermaid diagrams render on GitHub. They show the code as of 2026-12-06
(one flat package). Update them in the same PR as any change to who starts,
binds or calls whom.

## Components and who drives them

```mermaid
flowchart LR
    subgraph System["Android / launcher"]
        L[Launcher]
        QS[Quick Settings]
        A11y[Accessibility framework]
        NL[Notification listener binding]
        Boot[BOOT_COMPLETED]
        TS[Text selection menu]
    end

    L --> MainActivity
    L -- pinned shortcut --> ToggleActivity
    QS --> PanelTileService
    Boot --> BootReceiver
    TS --> ProcessTextActivity
    A11y --> PanelAccessibilityService
    NL --> NotificationTrackingService

    MainActivity --> FPS[FloatingPanelService]
    ToggleActivity --> FPS
    PanelTileService --> FPS
    BootReceiver --> FPS
    Settings[Settings activities] -- ACTION_REFRESH etc. --> FPS

    FPS --> Edge[EdgeHandleView]
    FPS --> Notch[NotchHandleView]
    FPS --> Side[SidePanelView]
    FPS --> Picker[AppPickerPanelView]

    Edge --> AD[ActionDispatcher]
    Notch --> AD
    AD -- service actions --> FPS
    AD --> PanelAccessibilityService
    AD --> AM[AutomationManager]
    Side --> MVA[MediaVolumeApplier]
    FPS --> MVA
    MVA --> AM
    AM -- Shizuku / root --> Shell[(shell)]

    FPS --> Prefs[(PanelPreferences<br/>side_panel_prefs)]
    Settings --> Prefs
    FPS --> Repo[AppRepository]
    Repo --> Prefs
```

## A handle gesture

```mermaid
sequenceDiagram
    participant U as User
    participant H as EdgeHandleView / NotchHandleView
    participant D as ActionDispatcher
    participant S as FloatingPanelService
    participant A as PanelAccessibilityService
    U->>H: tap, double/triple tap, long-press or slide
    H->>H: gesture state machine (in the view)
    H->>D: performAction(action code, slot)
    alt ACTION_OPEN_LAUNCHER
        D->>H: onTriggerPanel()
        H->>S: onTrigger: open the panel
    else torch, camera, rotation, favourite app, screenshot
        D->>S: start service with ACTION_* intent
    else back, home, recents, notifications, lock, power menu
        Note over D: on the SmartEdge-AutoAction thread
        D->>D: AutomationManager first, if "use automation for gestures" is on
        D->>A: otherwise (or on failure) the accessibility global action
    end
```

## Engine state (AutomationManager)

```mermaid
stateDiagram-v2
    [*] --> UNKNOWN: process start (cold cache)
    UNKNOWN --> SHIZUKU_READY: probe
    UNKNOWN --> ROOT_READY: probe
    UNKNOWN --> SHIZUKU_AND_ROOT: probe
    UNKNOWN --> NONE: probe
    NONE --> SHIZUKU_READY: refresh (fires onEngineReady)
    NONE --> ROOT_READY: refresh (fires onEngineReady)
    SHIZUKU_AND_ROOT --> ROOT_READY: Shizuku binder died
    SHIZUKU_READY --> NONE: Shizuku binder died (fires onEngineLost)
```
