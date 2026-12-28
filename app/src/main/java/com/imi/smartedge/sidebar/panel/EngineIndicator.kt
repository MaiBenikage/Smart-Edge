package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.os.Build
import android.os.Handler
import android.util.Log
import android.view.View
import android.view.WindowManager

/**
 * The service's short on-screen indicator ("Volume 40%", "Torch on") and the
 * engine-lost notice. Split out of FloatingPanelService as a pure move: the
 * bodies below are the service's own, with `this` replaced by [context].
 * The service keeps a one-line `showIndicator` delegate for its callers.
 */
class EngineIndicator(
    private val context: Context,
    private val windowManager: WindowManager,
    private val handler: Handler,
) {
    private var indicatorText: android.widget.TextView? = null
    private var indicatorFadeRunnable: Runnable? = null

    /**
     * The indicator lives in its own standalone overlay window (like
     * showConfirmOverlay), NOT in rootLayout: the panel is closed during the
     * indicator's primary use case (edge-slide volume/brightness), when
     * rootLayout is detached or null, so a rootLayout child would be
     * invisible. The view is created once and kept added (GONE when idle)
     * so rapid ticks don't churn addView/removeView. Returns true when the
     * overlay has been added and is ready to show text.
     *
     * The field, not isAttachedToWindow, says whether the overlay exists: a
     * view passed to addView is not attached until its window's first
     * traversal, a frame later. Two indicator updates inside that frame (a
     * MOVE that emits two steps, or a shell batch landing) used to read
     * "not attached", drop the reference and add a second window. The first
     * one was orphaned: no fade ever reached it, so it stayed on screen
     * until the service died.
     */
    private fun ensureOverlay(): Boolean {
        if (indicatorText != null) return true
        val density = context.resources.displayMetrics.density
        indicatorText = android.widget.TextView(context).apply {
            setTextColor(android.graphics.Color.WHITE)
            textSize = 14f
            setPadding((16 * density).toInt(), (10 * density).toInt(), (16 * density).toInt(), (10 * density).toInt())
            gravity = android.view.Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.parseColor("#E6303030"))
                cornerRadius = 24f * density
            }
            elevation = 8f * density
            visibility = View.GONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL
            // WindowManager.LayoutParams has no bottomMargin; use y offset
            // (negative = upward from the BOTTOM gravity anchor).
            y = -(90 * density).toInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        return try {
            windowManager.addView(indicatorText, params)
            true
        } catch (e: Exception) {
            Log.e(FloatingPanelService.TAG, "Failed to add indicator overlay", e)
            indicatorText = null
            false
        }
    }

    fun show(text: String) {
        if (!ensureOverlay()) return

        val tv = indicatorText ?: return
        tv.animate().cancel()
        tv.text = text
        tv.alpha = 1f
        tv.visibility = View.VISIBLE

        indicatorFadeRunnable?.let { handler.removeCallbacks(it) }
        indicatorFadeRunnable = Runnable {
            indicatorText?.animate()
                ?.alpha(0f)
                ?.setDuration(INDICATOR_FADE_DURATION_MS)
                ?.withEndAction { indicatorText?.visibility = View.GONE }
                ?.start()
        }
        handler.postDelayed(indicatorFadeRunnable!!, INDICATOR_SHOW_DURATION_MS)
    }

    /** Hides the indicator now and cancels its pending fade. */
    fun hideNow() {
        indicatorFadeRunnable?.let { handler.removeCallbacks(it) }
        indicatorFadeRunnable = null
        indicatorText?.let { tv ->
            tv.animate().cancel()
            tv.visibility = View.GONE
        }
    }

    /**
     * Audit H2 — the Shizuku/Root binder died mid-session. The old code showed
     * a Snackbar anchored to rootLayout / edgeHandleView, but both are
     * WindowManager overlay views: Snackbar.make() needs a CoordinatorLayout
     * or content FrameLayout parent, and a WindowManager view's parent is the
     * ViewRootImpl (not a View), so it threw IllegalArgumentException and
     * crashed the service — the isAttachedToWindow check did not prevent it.
     * The service's own indicator overlay is used instead (it is always
     * available), with a Toast only as a last resort if the overlay itself
     * cannot be created.
     */
    fun showEngineLost() {
        val msg = context.getString(R.string.engine_lost_msg)
        if (ensureOverlay()) {
            show(msg)
        } else {
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Removes the overlay and drops the references. Called from the service's
     * onDestroy after `handler.removeCallbacksAndMessages(null)`.
     */
    fun dispose() {
        // Remove the standalone indicator overlay if it is still attached
        // (avoids WindowLeaked when the service dies while it is visible).
        // Round-13 audit M2: also nil out the TextView reference — the
        // property holds a hard reference to the View object, which
        // transitively anchors the View internals (mContext, mAttachInfo,
        // mListenerInfo). Across service restarts that pile up. The
        // fade-runnable cancellation above removes the timing path; this
        // drops the memory anchor.
        // removeViewImmediate without an isAttachedToWindow guard: a view
        // added in the last frame is not attached yet but is still a window.
        indicatorText?.let { tv ->
            try { windowManager.removeViewImmediate(tv) } catch (e: Exception) {}
        }
        indicatorFadeRunnable = null
        indicatorText = null
    }
}
