package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.content.Intent
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import java.util.concurrent.Executors

object ActionDispatcher {

    // Single-thread executor for the automation fallback (replaces the
    // raw Thread-per-gesture, which forked a thread — and a shell process —
    // per gesture with no cap). Named daemon thread, same as
    // MediaVolumeApplier's shellExecutor.
    private val autoActionExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "SmartEdge-AutoAction").apply { isDaemon = true }
    }

    fun performAction(
        context: Context,
        actionId: Int,
        panelPrefs: PanelPreferences,
        onTriggerPanel: (() -> Unit)? = null,
        onDragHandle: (() -> Unit)? = null,
        // Which gesture slot fired (the action pref key, e.g.
        // "tap_action"): only the favourite-app action needs it, so the
        // right per-slot app opens instead of the shared global one.
        slotKey: String? = null
    ) {
        if (actionId == PanelPreferences.ACTION_NONE) return

        vibrateHaptic(context, panelPrefs)

        when (actionId) {
            PanelPreferences.ACTION_OPEN_LAUNCHER -> onTriggerPanel?.invoke()
            PanelPreferences.ACTION_MOVE_HANDLE -> onDragHandle?.invoke()

            // Service Actions
            PanelPreferences.ACTION_FLASHLIGHT -> triggerServiceAction(context, FloatingPanelService.ACTION_TOGGLE_FLASHLIGHT)
            PanelPreferences.ACTION_CAMERA -> triggerServiceAction(context, FloatingPanelService.ACTION_LAUNCH_CAMERA)
            PanelPreferences.ACTION_AUTO_ROTATION -> triggerServiceAction(context, FloatingPanelService.ACTION_TOGGLE_ROTATION)
            PanelPreferences.ACTION_OPEN_FAVORITE_APP -> triggerServiceAction(context, FloatingPanelService.ACTION_OPEN_FAV_APP) { putExtra(FloatingPanelService.EXTRA_FAV_SLOT, slotKey) }

            // System/Navigation Gestures — screenshots go through
            // FloatingPanelService.ACTION_SCREENSHOT (not straight to the
            // a11y service), so triggerScreenshot() hides the overlays
            // first and the pill/handle don't appear in the capture.
            PanelPreferences.ACTION_SCREENSHOT -> triggerServiceAction(context, FloatingPanelService.ACTION_SCREENSHOT)
            PanelPreferences.ACTION_PREVIOUS_APP -> executeSystemAction(context, panelPrefs, PanelAccessibilityService.ACTION_PREVIOUS_APP)
            PanelPreferences.ACTION_BACK -> executeSystemAction(context, panelPrefs, PanelAccessibilityService.ACTION_BACK)
            PanelPreferences.ACTION_HOME -> executeSystemAction(context, panelPrefs, PanelAccessibilityService.ACTION_HOME)
            PanelPreferences.ACTION_RECENTS -> executeSystemAction(context, panelPrefs, PanelAccessibilityService.ACTION_RECENTS)
            PanelPreferences.ACTION_NOTIFICATIONS -> executeSystemAction(context, panelPrefs, PanelAccessibilityService.ACTION_NOTIFICATIONS)
            PanelPreferences.ACTION_QUICK_SETTINGS -> executeSystemAction(context, panelPrefs, PanelAccessibilityService.ACTION_QUICK_SETTINGS)
            PanelPreferences.ACTION_LOCK_SCREEN -> executeSystemAction(context, panelPrefs, PanelAccessibilityService.ACTION_LOCK_SCREEN)
            PanelPreferences.ACTION_POWER_MENU -> executeSystemAction(context, panelPrefs, PanelAccessibilityService.ACTION_SHOW_POWER_MENU)
        }
    }

    private fun triggerServiceAction(context: Context, action: String, extras: (Intent.() -> Unit)? = null) {
        val intent = Intent(context, FloatingPanelService::class.java).apply {
            this.action = action
            extras?.invoke(this)
        }
        // startService can throw (e.g. IllegalStateException when the app is
        // in the background with start restrictions); never let that escape
        // into the touch/gesture handler that called us.
        try {
            context.startService(intent)
        } catch (e: Exception) {
            Log.w("ActionDispatcher", "Could not start panel service for $action", e)
        }
    }

    /**
     * Runs a system action (power menu, one-handed mode, back, home...) with
     * the same routing as the gestures: Shizuku/root first when enabled, then
     * Accessibility. Shared with the sidebar's pinned rows and dashboard
     * buttons so they all behave the same without Accessibility.
     */
    fun runSystemAction(context: Context, panelPrefs: PanelPreferences, accAction: String) {
        executeSystemAction(context, panelPrefs, accAction)
    }

    private fun executeSystemAction(context: Context, panelPrefs: PanelPreferences, accAction: String) {
        // Audit U-High: do not block the touch dispatcher / main thread on
        // Shizuku / su shell `waitFor()`. The previous inline code called
        // AutomationManager.*() which synchronously forks a process and joins
        // it; every back/home/recents gesture therefore froze the UI for the
        // duration of the shell exec. We perform the work on the single
        // background executor thread and fall back to the Accessibility
        // path (which runs in the system process and is non-blocking for us)
        // when the automation route is unavailable or fails.
        autoActionExecutor.execute {
            val usedAutomation = panelPrefs.useAutomationForGestures &&
                AutomationManager.isAutomationPossible()
            if (usedAutomation) {
                val success = when (accAction) {
                    PanelAccessibilityService.ACTION_BACK -> AutomationManager.performBack()
                    PanelAccessibilityService.ACTION_HOME -> AutomationManager.performHome()
                    PanelAccessibilityService.ACTION_RECENTS -> AutomationManager.performRecents()
                    PanelAccessibilityService.ACTION_NOTIFICATIONS -> AutomationManager.performNotifications()
                    PanelAccessibilityService.ACTION_QUICK_SETTINGS -> AutomationManager.performQuickSettings()
                    PanelAccessibilityService.ACTION_LOCK_SCREEN -> AutomationManager.performLockScreen()
                    PanelAccessibilityService.ACTION_SHOW_POWER_MENU -> AutomationManager.performPowerMenu()
                    PanelAccessibilityService.ACTION_PREVIOUS_APP -> AutomationManager.performPreviousApp()
                    PanelAccessibilityService.ACTION_ONE_HANDED -> AutomationManager.performOneHanded()
                    else -> false
                }
                if (success) return@execute
            }

            // One-Handed Mode can only be started through the shell route
            // above: Accessibility has no global action for it. Tell the user
            // when it could not be started instead of doing nothing.
            if (accAction == PanelAccessibilityService.ACTION_ONE_HANDED) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(
                        context.applicationContext,
                        context.getString(R.string.one_handed_not_supported),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                return@execute
            }

            // Accessibility is the last resort here (automation already
            // failed or is unavailable): only dispatch to it when it is
            // actually enabled — otherwise startService creates a plain,
            // non-connected instance whose performGlobalAction returns false
            // and the action silently does nothing.
            if (context.isAccessibilityServiceEnabled()) {
                val intent = Intent(context, PanelAccessibilityService::class.java).apply {
                    this.action = accAction
                }
                try {
                    context.startService(intent)
                } catch (e: Exception) {
                    // ignore — service may simply not be reachable from this caller
                }
            }
        }
    }

    private fun vibrateHaptic(context: Context, panelPrefs: PanelPreferences, duration: Long = 20) {
        if (!panelPrefs.hapticEnabled) return
        try {
            // Strongly-typed getSystemService(Class) avoids the deprecated
            // Context.VIBRATOR_SERVICE String key. minSdk = 26 covers the API surface.
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            // minSdk = 26 (Android 8.0), so VibrationEffect.createOneShot(...) is
            // always available — the pre-O Vibrator.vibrate(long) overload
            // (deprecated in API 26) is unreachable under our minSdk.
            vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) {
            // Ignore
        }
    }
}