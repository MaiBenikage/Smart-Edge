package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.util.Log
import android.view.View
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Which engine a lock or screenshot request falls back to. */
internal enum class AutomationRoute { ACCESSIBILITY, AUTOMATION }

/** Accessibility off means startService would create a plain, non-connected
 *  instance whose performGlobalAction returns false, so skip it. */
internal fun routeFor(accessibilityEnabled: Boolean): AutomationRoute =
    if (accessibilityEnabled) AutomationRoute.ACCESSIBILITY else AutomationRoute.AUTOMATION

/** Alpha to put back on the view at [index]; 1f when it was never recorded. */
internal fun restoredAlpha(alphas: List<Float>?, index: Int): Float =
    alphas?.getOrElse(index) { 1f } ?: 1f

/**
 * Entry point for the panel's simple tools. Owns the screenshot hide/restore
 * state and the lock-screen fallback chain. Takes narrow callbacks, never
 * the service. Torch, camera, rotation, volume and brightness stay in the
 * service for now.
 */
internal class ToolActions(
    private val context: Context,
    private val handler: Handler,
    private val scope: CoroutineScope,
    private val viewsToHide: () -> List<View>,
    private val hideIndicatorNow: () -> Unit,
    private val closePanelImmediate: () -> Unit,
    private val showIndicator: (String) -> Unit,
    private val isAccessibilityEnabled: () -> Boolean,
    private val isBlackScreenActive: () -> Boolean,
    private val isContentPickerActive: () -> Boolean
) {
    private var hiddenViews: List<View>? = null
    private var prevAlphas: List<Float>? = null
    private val restoreRunnable = Runnable { restoreScreenshotUi() }

    /** True while the overlays are hidden for a capture. */
    val isScreenshotHideActive: Boolean get() = hiddenViews != null

    fun screenshot() {
        // The indicator is hidden outright, not alpha-hidden and restored:
        // cancelling its fade animation here drops the fade's end action
        // (visibility = GONE), so a capture taken mid-fade restored it to a
        // visible alpha with no fade left to remove it.
        hideIndicatorNow()
        // A hide is already in flight (two rapid screenshots): the views
        // are already at alpha 0, so re-capturing "previous" alphas would
        // save 0 and the restore would leave the overlays invisible. Keep
        // the original alphas and just re-arm the safety restore timer.
        if (hiddenViews != null) {
            handler.removeCallbacks(restoreRunnable)
            handler.postDelayed(restoreRunnable, FloatingPanelService.SCREENSHOT_RESTORE_DELAY_MS)
            return
        }
        // Hide overlays instantly (alpha = 0) so the system screenshot does not
        // capture the sidebar/picker/handle. Keep the panel open.
        val views = viewsToHide()
        // Cancel any in-flight restore from a previous capture.
        handler.removeCallbacks(restoreRunnable)
        hiddenViews = views
        prevAlphas = views.map { it.alpha }
        views.forEach { view ->
            view.animate().cancel()
            view.alpha = 0f
        }

        // One frame so alpha=0 is committed, then dispatch capture.
        // Restore is driven by ACTION_SCREENSHOT_UI_RESTORE from the accessibility
        // service (preferred) with a safety timeout fallback.
        handler.post {
            if (routeFor(isAccessibilityEnabled()) == AutomationRoute.AUTOMATION) {
                screenshotViaAutomation()
            } else {
                try {
                    val intent = Intent(context, PanelAccessibilityService::class.java).apply {
                        action = PanelAccessibilityService.ACTION_TAKE_SCREENSHOT
                    }
                    context.startService(intent)
                } catch (e: SecurityException) {
                    Log.e(TAG, "startService(PanelAccessibilityService) denied; falling back to AutomationManager.takeScreenshot()", e)
                    screenshotViaAutomation()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to dispatch screenshot intent", e)
                }
            }
            // Safety net if accessibility never acks restore (OEM quirks).
            handler.postDelayed(restoreRunnable, FloatingPanelService.SCREENSHOT_RESTORE_DELAY_MS)
        }
    }

    /** Screenshot via the Shizuku/root automation engine, off the main thread
     *  (a shell call can take seconds on a cold engine probe). */
    private fun screenshotViaAutomation() {
        scope.launch(Dispatchers.IO) {
            try {
                AutomationManager.takeScreenshot()
            } catch (e: Exception) {
                Log.e(TAG, "Automation screenshot fallback failed", e)
            }
        }
    }

    fun restoreScreenshotUi() {
        handler.removeCallbacks(restoreRunnable)
        val views = hiddenViews ?: return
        val alphas = prevAlphas
        views.forEachIndexed { index, view ->
            view.alpha = restoredAlpha(alphas, index)
        }
        hiddenViews = null
        prevAlphas = null
    }

    fun lockScreen() {
        try {
            // Mutual exclusion: locking during Black Screen or Content Picker is
            // meaningless (black screen already turned the screen off; the picker
            // owns a full-screen overlay). Bail out cleanly.
            if (isBlackScreenActive() || isContentPickerActive()) return
            closePanelImmediate()
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
            dpm.lockNow()
        } catch (e: SecurityException) {
            Log.e(TAG, "Device admin required for lock screen; trying fallbacks", e)
            if (routeFor(isAccessibilityEnabled()) == AutomationRoute.ACCESSIBILITY) {
                try {
                    val intent = Intent(context, PanelAccessibilityService::class.java).apply {
                        action = PanelAccessibilityService.ACTION_LOCK_SCREEN
                    }
                    context.startService(intent)
                } catch (e2: SecurityException) {
                    Log.e(TAG, "startService denied for lock; trying AutomationManager", e2)
                    lockViaAutomation()
                } catch (e2: Exception) {
                    Log.e(TAG, "Accessibility lock fallback failed", e2)
                    showIndicator(context.getString(R.string.toast_lock_screen_failed))
                }
            } else {
                lockViaAutomation()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to lock screen", e)
            showIndicator(context.getString(R.string.toast_lock_screen_failed))
        }
    }

    /** Lock screen via the Shizuku/root automation engine, off the main thread. */
    private fun lockViaAutomation() {
        // Never block the main thread on a shell call (it can take seconds
        // on a cold engine probe); see ActionDispatcher.
        // The failure indicator must be posted back to the main thread.
        scope.launch(Dispatchers.IO) {
            try {
                AutomationManager.performLockScreen()
            } catch (e: Exception) {
                Log.e(TAG, "Automation lock fallback failed", e)
                handler.post { showIndicator(context.getString(R.string.toast_lock_screen_failed)) }
            }
        }
    }

    /** Drops the restore timer and the view references so nothing is pinned. */
    fun dispose() {
        handler.removeCallbacks(restoreRunnable)
        hiddenViews = null
        prevAlphas = null
    }

    private companion object {
        const val TAG = "ToolActions"
    }
}
