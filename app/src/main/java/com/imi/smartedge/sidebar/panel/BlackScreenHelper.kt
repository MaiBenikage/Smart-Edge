package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.util.Log
import android.view.WindowManager

/**
 * Black Screen (dim overlay or true screen-off) moved out of
 * FloatingPanelService. Owns the overlay, wake lock, saved brightness and
 * screen-off timeout, and the persisted session used to recover after a
 * process kill. Takes narrow callbacks, never the service.
 */
internal class BlackScreenHelper(
    private val context: Context,
    private val windowManager: WindowManager,
    private val handler: Handler,
    private val enableDeviceAdmin: () -> Boolean,
    private val closePanel: () -> Unit,
    private val showIndicator: (String) -> Unit,
    private val hideBars: (android.view.View) -> Unit,
    private val showBars: (android.view.View) -> Unit,
    private val isContentPickerActive: () -> Boolean
) {
    private var blackScreenOverlay: android.widget.FrameLayout? = null
    private var blackScreenOverlayParams: WindowManager.LayoutParams? = null
    private var blackScreenWakeLock: android.os.PowerManager.WakeLock? = null
    private var savedBrightness: Int = 0
    private var savedBrightnessFloat: Float? = null
    private var savedBrightnessMode: Int = android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    private var savedScreenOffTimeout: Int = -1
    private var trueScreenOffActive: Boolean = false

    /** True while the black overlay exists. */
    val isActive: Boolean get() = blackScreenOverlay != null

    /**
     * Service teardown. Same order as the old onDestroy block: release the
     * wake lock, remove the overlay, stop the picker, then restore state.
     */
    fun dispose(stopPicker: () -> Unit) {
        val wasBlackScreenActive = blackScreenOverlay != null || trueScreenOffActive
        blackScreenWakeLock?.let { if (it.isHeld) it.release() }
        blackScreenWakeLock = null
        blackScreenOverlay?.let { overlay ->
            try {
                if (overlay.isAttachedToWindow) {
                    windowManager.removeViewImmediate(overlay)
                }
            } catch (e: Exception) {}
        }
        blackScreenOverlay = null
        blackScreenOverlayParams = null
        stopPicker()
        if (wasBlackScreenActive) {
            restoreSavedBrightness()
            if (trueScreenOffActive) {
                trueScreenOffActive = false
                try {
                    if (savedScreenOffTimeout > 0) {
                        android.provider.Settings.System.putInt(
                            context.contentResolver,
                            android.provider.Settings.System.SCREEN_OFF_TIMEOUT,
                            savedScreenOffTimeout
                        )
                    }
                    savedScreenOffTimeout = -1
                } catch (e: Exception) {}
                reenableKeyguardIfDeviceOwner()
            }
            clearSession()
        }
    }

    // Persisted Black Screen session (SharedPreferences "black_screen_session"):
    // the saved brightness/timeout live in memory only, so a process kill
    // while Black Screen is active would leave the device at a 15s timeout
    // and minimum brightness. The session is written at activation, cleared
    // at deactivation, and restored on the next service start if present.
    private fun sessionPrefs(): android.content.SharedPreferences =
        context.getSharedPreferences("black_screen_session", Context.MODE_PRIVATE)

    private fun persistSession() {
        sessionPrefs().edit()
            .putBoolean("active", true)
            .putInt("brightness", savedBrightness)
            .putFloat("brightness_float", savedBrightnessFloat ?: -1f)
            .putInt("brightness_mode", savedBrightnessMode)
            .putInt("screen_off_timeout", savedScreenOffTimeout)
            .putBoolean("true_screen_off", trueScreenOffActive)
            .apply()
    }

    private fun clearSession() {
        sessionPrefs().edit().clear().apply()
    }

    /** Restore a session persisted by [persistSession] when the
     *  previous process died while Black Screen was active. Runs once. */
    fun restorePersisted() {
        val prefs = sessionPrefs()
        if (!prefs.getBoolean("active", false)) return
        savedBrightness = prefs.getInt("brightness", 128)
        savedBrightnessFloat = prefs.getFloat("brightness_float", -1f).takeIf { it >= 0f }
        savedBrightnessMode = prefs.getInt(
            "brightness_mode",
            android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        )
        savedScreenOffTimeout = prefs.getInt("screen_off_timeout", -1)
        trueScreenOffActive = prefs.getBoolean("true_screen_off", false)
        clearSession()
        restoreSavedBrightness()
        if (trueScreenOffActive) {
            trueScreenOffActive = false
            try {
                if (savedScreenOffTimeout > 0) {
                    android.provider.Settings.System.putInt(
                        context.contentResolver,
                        android.provider.Settings.System.SCREEN_OFF_TIMEOUT,
                        savedScreenOffTimeout
                    )
                    savedScreenOffTimeout = -1
                }
            } catch (_: Exception) {}
            reenableKeyguardIfDeviceOwner()
        }
    }
    /**
     * setKeyguardDisabled is device-owner-only: a plain device admin cannot
     * disable the keyguard, so the call throws (and was silently swallowed)
     * on every activation. Only call it when this app is the device owner.
     */
    private fun disableKeyguardIfDeviceOwner() {
        try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
            val cn = android.content.ComponentName(context, SmartEdgeDeviceAdminReceiver::class.java)
            if (dpm.isAdminActive(cn) && dpm.isDeviceOwnerApp(context.packageName)) {
                dpm.setKeyguardDisabled(cn, true)
            }
        } catch (_: Exception) {}
    }

    private fun reenableKeyguardIfDeviceOwner() {
        try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
            val cn = android.content.ComponentName(context, SmartEdgeDeviceAdminReceiver::class.java)
            if (dpm.isAdminActive(cn) && dpm.isDeviceOwnerApp(context.packageName)) {
                dpm.setKeyguardDisabled(cn, false)
            }
        } catch (_: Exception) {}
    }



    fun activate() {
        try {
            // Guard against re-entrant activation — if overlay already exists, ignore.
            if (blackScreenOverlay != null) return
            // Mutual exclusion with Content Picker: both own full-screen overlays.
            if (isContentPickerActive()) return

            closePanel()
            val resolver = context.contentResolver

            // 1. Save brightness state + dim to minimum via the pure helper.
            //    The lambda bridge lets us call Settings.System without making
            //    the helper depend on ContentResolver (keeps it unit-testable).
            val canWrite = android.provider.Settings.System.canWrite(context)
            val snapshot = saveAndDimBrightness(
                readAutoMode = {
                    android.provider.Settings.System.getInt(
                        resolver,
                        android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
                        android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                    ) == android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                },
                readBrightness = {
                    android.provider.Settings.System.getInt(
                        resolver,
                        android.provider.Settings.System.SCREEN_BRIGHTNESS,
                        125
                    )
                },
                setAutoMode = { auto ->
                    if (canWrite) {
                        android.provider.Settings.System.putInt(
                            resolver,
                            android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
                            if (auto) android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                            else android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        )
                    }
                },
                setBrightness = { value ->
                    if (canWrite) {
                        android.provider.Settings.System.putInt(
                            resolver,
                            android.provider.Settings.System.SCREEN_BRIGHTNESS,
                            value
                        )
                    }
                },
                setFloatBrightness = if (canWrite && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {{
                    try {
                        android.provider.Settings.System.putFloat(
                            resolver,
                            "screen_brightness_float",
                            it
                        )
                    } catch (_: Exception) {}
                }} else null,
                // Capture the pre-dim float so dismiss can restore it (A2):
                // on Android 12+ the system slider follows the float, not
                // the int, so restoring only the int leaves the device dim.
                readFloatBrightness = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    {
                        val intBrightness = android.provider.Settings.System.getInt(
                            resolver,
                            android.provider.Settings.System.SCREEN_BRIGHTNESS,
                            125
                        )
                        try {
                            android.provider.Settings.System.getFloat(
                                resolver,
                                "screen_brightness_float",
                                intBrightness / 255f
                            )
                        } catch (_: Exception) {
                            intBrightness / 255f
                        }
                    }
                } else null
            )
            savedBrightnessMode = if (snapshot.autoMode)
                android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            else
                android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            savedBrightness = snapshot.brightness
            savedBrightnessFloat = snapshot.floatBrightness

            // 4. Wake lock strategy — two modes:
            //    - True screen-off (device admin active + pref enabled):
            //      PARTIAL_WAKE_LOCK keeps the CPU running so the foreground
            //      app stays alive, while the screen itself is turned off via
            //      a minimal SCREEN_OFF_TIMEOUT and keyguard is suppressed.
            //    - Legacy dim overlay: no wake lock — the overlay window's
            //      FLAG_KEEP_SCREEN_ON keeps the screen on, which is the
            //      supported replacement for the deprecated
            //      SCREEN_BRIGHT_WAKE_LOCK.
            val isDeviceAdminActive = try {
                (context.getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager)
                    .isAdminActive(android.content.ComponentName(context, SmartEdgeDeviceAdminReceiver::class.java))
            } catch (e: Exception) {
                false
            }
            // True screen-off also needs WRITE_SETTINGS: it turns the
            // screen off by writing SCREEN_OFF_TIMEOUT. Without the grant
            // the write throws (swallowed below), the screen never turns
            // off, and the session would wrongly persist as
            // true-screen-off. Fall back to the legacy dim overlay.
            val useTrueScreenOff = enableDeviceAdmin() && isDeviceAdminActive && canWrite
            if (enableDeviceAdmin() && isDeviceAdminActive && !canWrite) {
                showIndicator(context.getString(R.string.toast_write_settings_required))
            }
            trueScreenOffActive = useTrueScreenOff
            try {
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                if (useTrueScreenOff) {
                    // CPU stays awake; screen may be off.
                    blackScreenWakeLock = powerManager.newWakeLock(
                        android.os.PowerManager.PARTIAL_WAKE_LOCK,
                        "SmartEdge:BlackScreen"
                    )
                    blackScreenWakeLock?.acquire() // held until Black Screen is dismissed (no fixed timeout so long-running background tasks survive past 10 min)
                    // Suppress the lock screen so waking returns to the app.
                    // Device-owner-only; a plain device admin cannot do this.
                    disableKeyguardIfDeviceOwner()
                    // Drive a real screen-off with the shortest supported timeout.
                    try {
                        savedScreenOffTimeout = android.provider.Settings.System.getInt(
                            context.contentResolver,
                            android.provider.Settings.System.SCREEN_OFF_TIMEOUT,
                            30000
                        )
                        android.provider.Settings.System.putInt(
                            context.contentResolver,
                            android.provider.Settings.System.SCREEN_OFF_TIMEOUT,
                            FloatingPanelService.SCREEN_OFF_TIMEOUT_MIN_MS
                        )
                    } catch (e: Exception) {}
                }
                // No wake lock in legacy dim mode: the overlay below carries
                // FLAG_KEEP_SCREEN_ON, the supported replacement for the
                // deprecated SCREEN_BRIGHT_WAKE_LOCK.
            } catch (_: Exception) {}

            // Persist the saved brightness/timeout so a process kill while
            // Black Screen is active does not leave the device dimmed with
            // a 15s timeout: the next service start restores them.
            persistSession()

            // 5. Create full-screen black overlay with FLAG_KEEP_SCREEN_ON
            //    (replaces deprecated FULL_WAKE_LOCK for API 17+)
            // Focusable overlay so KEYCODE_BACK is delivered here and can be
            // fully consumed (must not reach the foreground app underneath).
            blackScreenOverlay = object : android.widget.FrameLayout(context) {
                override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
                    if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                        // Consume DOWN and UP so the back is not forwarded.
                        if (event.action == android.view.KeyEvent.ACTION_UP) {
                            deactivate()
                        }
                        return true
                    }
                    return super.dispatchKeyEvent(event)
                }

                override fun onKeyPreIme(keyCode: Int, event: android.view.KeyEvent): Boolean {
                    if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                        if (event.action == android.view.KeyEvent.ACTION_UP) {
                            deactivate()
                        }
                        return true
                    }
                    return super.onKeyPreIme(keyCode, event)
                }
            }.apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                isClickable = true
                isFocusable = true
                isFocusableInTouchMode = true
                // In true screen-off mode the screen is physically off, so there is
                // nothing to keep on; keepScreenOn would fight the screen-off timer.
                keepScreenOn = !trueScreenOffActive
                // Status & navigation bars are hidden once the overlay is
                // attached (hideSystemBarsForOverlay, called after addView)
                // via the platform WindowInsetsController on API 30+ (legacy
                // systemUiVisibility flags below that). Transient bars
                // auto-hide again after a swipe, so no re-hide listener
                // is needed.
                // Tap no longer exits — Back is the exit gesture.
                setOnFocusChangeListener { v, hasFocus ->
                    if (!hasFocus && blackScreenOverlay === v) {
                        // Reclaim focus so gesture-nav / system UI cannot steal Back.
                        v.post { if (blackScreenOverlay === v) v.requestFocus() }
                    }
                }
            }

            // FLAG_NOT_FOCUSABLE is intentionally OMITTED — the overlay MUST
            // receive touch events so Back can be delivered and consumed here. Without
            // focus the WindowManager also draws system bars on top of the
            // overlay, defeating immersive mode.
            // FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS tells WM we handle the area
            // behind status/nav bars ourselves, so our black fill covers them.
            // FLAG_LAYOUT_IN_SCREEN + FLAG_LAYOUT_NO_LIMITS extends the overlay
            // into the system-bar regions, and WindowInsetsControllerCompat
            // (applied after addView) hides the bars themselves.
            blackScreenOverlayParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                (if (trueScreenOffActive) 0 else WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) or
                WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
                PixelFormat.OPAQUE
            ).apply {
                // Extend into display cutouts (notch, hole-punch, etc.) so
                // the black fill reaches the physical screen edge, not just
                // the safe-area inset. Without this, apps that draw behind
                // cutouts leave a bright strip at the top.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            handler.postDelayed({
                blackScreenOverlay?.let { overlay ->
                    blackScreenOverlayParams?.let { params ->
                        try {
                            windowManager.addView(overlay, params)
                            // Ensure the overlay owns focus so Back is delivered here.
                            overlay.isFocusableInTouchMode = true
                            overlay.requestFocus()
                            hideBars(overlay)
                        } catch (e: Exception) {
                            // addView runs on a delay, outside the outer
                            // try/catch: a failure here (e.g. the overlay
                            // permission was revoked after activation) used
                            // to leave the device dimmed at minimum
                            // brightness with a wake lock held and no
                            // overlay. Tear the session down — that restores
                            // brightness, releases the wake lock and clears
                            // the overlay — and report the failure.
                            Log.e(FloatingPanelService.TAG, "Failed to add black screen overlay", e)
                            deactivate()
                            showIndicator(context.getString(R.string.toast_black_screen_failed))
                        }
                    }
                }
            }, FloatingPanelService.BLACK_SCREEN_OVERLAY_DELAY_MS)

            showIndicator(context.getString(R.string.indicator_black_screen_on))
        } catch (e: Exception) {
            Log.e(FloatingPanelService.TAG, "Failed to activate black screen", e)
            // Undo whatever was applied before the failure (brightness,
            // screen-off timeout, wake lock, persisted session).
            deactivate()
            showIndicator(context.getString(R.string.toast_black_screen_failed))
        }
    }

    fun deactivate() {
        // Idempotent: Back DOWN/UP both return true; only the first real exit should run.
        // A persisted session counts too: a start that failed after dimming
        // but before the overlay or wake lock existed must still be undone.
        if (blackScreenOverlay == null && blackScreenWakeLock == null &&
            !sessionPrefs().getBoolean("active", false)) return
        try {
            // 1. FIRST: exit immersive mode — restore status & navigation bars
            blackScreenOverlay?.let { overlay ->
                showBars(overlay)
            }

            // 2. Remove the black overlay safely (removeViewImmediate avoids WindowLeaked)
            blackScreenOverlay?.let { overlay ->
                try {
                    if (overlay.isAttachedToWindow) {
                        windowManager.removeViewImmediate(overlay)
                    }
                } catch (e: Exception) {}
            }
            blackScreenOverlay = null
            blackScreenOverlayParams = null

            // 3. Release wake lock if still held (legacy guard for old instances)
            blackScreenWakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
            blackScreenWakeLock = null

            // 3b. Restore the screen-off timeout + re-enable keyguard when a true
            //     screen-off session is being torn down.
            if (trueScreenOffActive) {
                trueScreenOffActive = false
                try {
                    if (savedScreenOffTimeout > 0) {
                        android.provider.Settings.System.putInt(
                            context.contentResolver,
                            android.provider.Settings.System.SCREEN_OFF_TIMEOUT,
                            savedScreenOffTimeout
                        )
                        savedScreenOffTimeout = -1
                    }
                } catch (e: Exception) {}
                reenableKeyguardIfDeviceOwner()
            }

            // 4. Restore brightness + auto-mode via the pure helper.
            //    The BrightnessSnapshot was constructed by activateBlackScreen
            //    and stored in savedBrightness / savedBrightnessMode fields.
            restoreSavedBrightness()
            clearSession()

            showIndicator(context.getString(R.string.indicator_black_screen_off))
        } catch (e: Exception) {
            Log.e(FloatingPanelService.TAG, "Failed to deactivate black screen", e)
        }
    }

    /**
     * Restore the brightness saved by [activate], without any
     * UI (no indicator overlay). Used by [deactivate] and by
     * [onDestroy]: if the service is killed while Black Screen is active,
     * onDestroy must restore brightness too, or the device is left stuck
     * at minimum brightness.
     */
    private fun restoreSavedBrightness() {
        try {
            val resolver = context.contentResolver
            val canWrite = android.provider.Settings.System.canWrite(context)
            restoreBrightness(
                snapshot = BrightnessSnapshot(
                    autoMode = savedBrightnessMode == android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
                    brightness = savedBrightness,
                    floatBrightness = savedBrightnessFloat
                ),
                setBrightness = { value ->
                    if (canWrite) {
                        android.provider.Settings.System.putInt(
                            resolver,
                            android.provider.Settings.System.SCREEN_BRIGHTNESS,
                            value
                        )
                    }
                },
                setAutoMode = { auto ->
                    if (canWrite) {
                        android.provider.Settings.System.putInt(
                            resolver,
                            android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
                            if (auto) android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                            else android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        )
                    }
                },
                setFloatBrightness = if (canWrite && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { value ->
                    try {
                        android.provider.Settings.System.putFloat(
                            resolver,
                            "screen_brightness_float",
                            value
                        )
                    } catch (_: Exception) {
                        try {
                            android.provider.Settings.System.putString(
                                resolver,
                                "screen_brightness_float",
                                value.toString()
                            )
                        } catch (_: Exception) {}
                    }
                } else null
            )
        } catch (e: Exception) {
            Log.e(FloatingPanelService.TAG, "Failed to restore brightness", e)
        }
    }
}
