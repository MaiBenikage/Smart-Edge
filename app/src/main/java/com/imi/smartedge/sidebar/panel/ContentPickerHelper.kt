package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.util.Log
import android.view.WindowManager

/**
 * Content Picker (highlight controls, tap to copy) moved out of
 * FloatingPanelService. Owns the overlay, the accumulated selections, the
 * refresh loop and the clipboard confirmation window. Takes narrow callbacks,
 * never the service.
 */
internal class ContentPickerHelper(
    private val context: Context,
    private val windowManager: WindowManager,
    private val handler: Handler,
    private val closePanelImmediate: () -> Unit,
    private val showIndicator: (String) -> Unit,
    private val isBlackScreenActive: () -> Boolean
) {
    companion object {
        private const val TAG = "ContentPickerHelper"
        private const val CONTENT_PICKER_REFRESH_MS = 1200L
    }

    /** True while the picker overlay is up. */
    val isActive: Boolean get() = contentPickerActive

    /** Service teardown: close the picker and the confirmation window. */
    fun dispose() {
        stop()
        confirmOverlay?.let { ov ->
            try { if (ov.isAttachedToWindow) windowManager.removeView(ov) } catch (e: Exception) {}
        }
        confirmOverlay = null
    }

    private var contentPickerOverlay: android.widget.FrameLayout? = null
    private var contentPickerOverlayParams: WindowManager.LayoutParams? = null
    private var contentPickerControls: List<ContentInfo> = emptyList()
    private var contentPickerActive = false
    private val contentPickerRefreshRunnable = Runnable { refreshContentPickerBorders() }
    private val contentPickerBorderColor = android.graphics.Color.YELLOW
    /** Consecutive empty snapshots (no accessible controls) seen so far. */
    private var contentPickerEmptySnapshots = 0
    /** Text snippets accumulated from single-tap selections. Written to the
     *  clipboard (joined with newlines) when the picker is dismissed by the
     *  two-finger gesture. */
    private val contentPickerAccumulated = mutableListOf<String>()
    /** In-overlay feedback label so the user sees "read" feedback even though
     *  the host rootLayout is removed while the picker is active. */
    private var contentPickerFeedbackText: android.widget.TextView? = null
    private val contentPickerFeedbackHideRunnable = Runnable {
        contentPickerFeedbackText?.visibility = android.view.View.GONE
    }
    /** Standalone mini-overlay used to confirm a clipboard flush after the
     *  Content Picker overlay is dismissed. Created as its own window so the
     *  confirmation is visible regardless of rootLayout/Toast/Window limits. */
    private var confirmOverlay: android.view.View? = null


    // ════════════════════════════════════════════════════════════════════
    // Content Picker — highlight interactive controls, tap to copy
    // ════════════════════════════════════════════════════════════════════

    fun start() {
        // Mutual exclusion: Content Picker and Black Screen both own full-screen
        // overlays. If Black Screen is active, don't stack a second overlay.
        if (contentPickerActive || isBlackScreenActive()) return
        contentPickerActive = true
        closePanelImmediate()

        // Register the snapshot callback on the accessibility service BEFORE
        // requesting the first refresh so no race drops the initial frame.
        // The accessibility service runs on the main looper, but we guard with
        // postToMain anyway: if a future refactor ever calls the callback from
        // a worker thread, touching the overlay View off the main thread would
        // crash. The guard keeps the contract safe without changing behavior.
        PanelAccessibilityService.contentPickerCallback = { controls ->
            if (contentPickerActive) {
                handler.post {
                    if (!contentPickerActive) return@post
                    if (controls.isEmpty()) {
                        // No accessible controls (a11y service just restarted, or the
                        // foreground window exposes nothing). Count consecutive empty
                        // snapshots and give up after a short grace period so the user
                        // is not stuck with a full-screen overlay that does nothing.
                        contentPickerEmptySnapshots++
                        if (contentPickerEmptySnapshots >= 3) {
                            contentPickerEmptySnapshots = 0
                            showIndicator(context.getString(R.string.content_picker_no_controls))
                            // Flush whatever was accumulated before giving up, so no
                            // selections are lost on the a11y-unavailable path.
                            flushContentPickerToClipboard()
                            stop()
                            return@post
                        }
                    } else {
                        contentPickerEmptySnapshots = 0
                    }
                    contentPickerControls = controls
                    drawContentPickerBorders()
                }
            }
        }

        // Full-screen dim overlay that draws yellow borders and receives taps.
        // Background #14141414 is a subtle dim so the user can tell the picker is
        // active and knows the tap target area, without fully hiding the page.
        val overlay = object : android.widget.FrameLayout(context) {
            private val borderPaint = android.graphics.Paint().apply {
                color = contentPickerBorderColor
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 3f * resources.displayMetrics.density
                isAntiAlias = true
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                for (c in contentPickerControls) {
                    canvas.drawRect(c.bounds, borderPaint)
                }
            }
            override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                        // Two-finger touch anywhere dismisses the picker and returns
                        // to the app. All accumulated single-tap selections are
                        // joined with newlines and written to the clipboard first.
                        if (event.pointerCount >= 2) {
                            flushContentPickerToClipboard()
                            stop()
                            return true
                        }
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        if (event.pointerCount <= 1) {
                            handleContentPickerTap(event.x, event.y)
                        }
                        return true
                    }
                }
                return true
            }
        }.apply {
            setBackgroundColor(android.graphics.Color.parseColor("#14141414"))
            isClickable = true
            // NOT focusable: a focusable TYPE_APPLICATION_OVERLAY becomes the
            // active window, so AccessibilityService.getRootInActiveWindow()
            // would return OUR overlay's node tree instead of the target app's.
            // Every node would then be skipped by the `pkg == packageName`
            // guard, producing zero controls (no borders drawn). Non-focusable
            // overlays still receive touch events when they sit on top of the
            // window stack, so tap-to-copy and tap-empty-to-dismiss keep working.
            isFocusable = false
            isFocusableInTouchMode = false
            // In-overlay feedback label (top-center) so feedback is visible even
            // while the picker covers the screen and the host rootLayout is gone.
            contentPickerFeedbackText = android.widget.TextView(context).apply {
                setTextColor(android.graphics.Color.WHITE)
                textSize = 14f
                setPadding((16 * resources.displayMetrics.density).toInt(),
                           (10 * resources.displayMetrics.density).toInt(),
                           (16 * resources.displayMetrics.density).toInt(),
                           (10 * resources.displayMetrics.density).toInt())
                gravity = android.view.Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(android.graphics.Color.parseColor("#E6303030"))
                    cornerRadius = 24f * resources.displayMetrics.density
                }
                visibility = android.view.View.GONE
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL
                    topMargin = (40 * resources.displayMetrics.density).toInt()
                }
            }.also { addView(it) }
        }

        contentPickerOverlay = overlay
        contentPickerOverlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        try {
            windowManager.addView(overlay, contentPickerOverlayParams)
        } catch (e: Exception) {
            contentPickerActive = false
            PanelAccessibilityService.contentPickerCallback = null
            contentPickerEmptySnapshots = 0
            Log.e(TAG, "Failed to add control picker overlay", e)
            return
        }

        // Request the first snapshot, then keep refreshing on the shared interval
        // (1200ms — frequent enough to track scrolling pages without hammering
        // the accessibility tree traversal on the main thread).
        requestContentPickerRefresh()
        handler.postDelayed(contentPickerRefreshRunnable, CONTENT_PICKER_REFRESH_MS)
        showContentPickerFeedback(context.getString(R.string.content_picker_hint))
    }

    private fun requestContentPickerRefresh() {
        try {
            val intent = Intent(context, PanelAccessibilityService::class.java).apply {
                action = PanelAccessibilityService.ACTION_CONTENT_PICK_REFRESH
            }
            context.startService(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to request control picker refresh", e)
        }
    }

    private fun refreshContentPickerBorders() {
        if (!contentPickerActive) return
        requestContentPickerRefresh()
        handler.postDelayed(contentPickerRefreshRunnable, CONTENT_PICKER_REFRESH_MS)
    }

    private fun drawContentPickerBorders() {
        contentPickerOverlay?.invalidate()
    }

    private fun handleContentPickerTap(x: Float, y: Float) {
        val controls = contentPickerControls
        // Find the smallest control containing the tap point (most specific hit).
        var best: ContentInfo? = null
        var bestArea = Long.MAX_VALUE
        for (c in controls) {
            if (c.bounds.contains(x.toInt(), y.toInt())) {
                val area = c.bounds.width().toLong() * c.bounds.height().toLong()
                if (area < bestArea) {
                    bestArea = area
                    best = c
                }
            }
        }
        if (best != null) {
            accumulateContentInfo(best)
        } else {
            // Single-tap on empty area dismisses the picker exactly like the
            // two-finger gesture: flush accumulated selections to the clipboard,
            // then close. (Tapping a control keeps the picker open for more picks.)
            flushContentPickerToClipboard()
            stop()
        }
        // NOTE: tapping a control keeps the picker open so the user can select
        // multiple controls; the joined clipboard write happens on dismissal.
    }

    /** Show transient feedback inside the Content Picker overlay (top-center).
     *  Unlike Toast, this is guaranteed visible because the overlay is the top
     *  window and the host rootLayout is removed while picking. */
    private fun showContentPickerFeedback(text: String) {
        val label = contentPickerFeedbackText ?: return
        handler.removeCallbacks(contentPickerFeedbackHideRunnable)
        label.text = text
        label.visibility = android.view.View.VISIBLE
        label.alpha = 1f
        label.animate().cancel()
        handler.postDelayed(contentPickerFeedbackHideRunnable, INDICATOR_SHOW_DURATION_MS)
    }

    /** Extract copyable text from a control and append it to the accumulation
     *  list (priority: text → contentDescription → viewIdResourceName). */
    private fun accumulateContentInfo(c: ContentInfo) {
        val text: String? = when {
            !c.text.isNullOrBlank() -> c.text
            !c.contentDescription.isNullOrBlank() -> c.contentDescription
            !c.viewIdResourceName.isNullOrBlank() -> c.viewIdResourceName
            else -> null
        }
        if (text == null) return  // nothing copyable → skip
        contentPickerAccumulated.add(text)
        // Per-tap feedback inside the overlay: user sees the control content was
        // read and appended. The "Copied to clipboard" confirmation is delivered
        // when the picker flushes on dismiss.
        showContentPickerFeedback(context.getString(R.string.content_picker_concatenated))
    }

    /** Show a standalone confirmation overlay (bottom-center, same look and
     *  duration as the regular indicator) that survives the Content Picker
     *  overlay dismissal. The mini window is independent of rootLayout, Toast,
     *  and PopupWindow anchor constraints, so it is reliably visible. */
    private fun showConfirmOverlay(text: String) {
        confirmOverlay?.let { old ->
            try { if (old.isAttachedToWindow) windowManager.removeView(old) } catch (e: Exception) {}
        }
        val density = context.resources.displayMetrics.density
        val label = android.widget.TextView(context).apply {
            setTextColor(android.graphics.Color.WHITE)
            textSize = 14f
            setPadding((16 * density).toInt(), (10 * density).toInt(), (16 * density).toInt(), (10 * density).toInt())
            gravity = android.view.Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.parseColor("#E6303030"))
                cornerRadius = 24f * density
            }
            this.text = text
            elevation = 8f * density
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
        confirmOverlay = label
        try {
            windowManager.addView(label, params)
            // Audit fix: the delayed runnable previously dereferenced the
            // shared confirmOverlay field, not the captured label — a second
            // call within 1,500ms made the first runnable remove/null the
            // second overlay early. Capture this call's label and only
            // clear the field if it still holds that label.
            handler.postDelayed({
                if (label.isAttachedToWindow) {
                    try { windowManager.removeView(label) } catch (e: Exception) {}
                }
                if (confirmOverlay === label) {
                    confirmOverlay = null
                }
            }, INDICATOR_SHOW_DURATION_MS)
        } catch (e: Exception) {
            confirmOverlay = null
            Log.e(TAG, "Failed to show confirm overlay", e)
        }
    }

    /** Join every accumulated snippet with newlines and write them to the
     *  clipboard once when the picker is dismissed via two-finger gesture. */
    private fun flushContentPickerToClipboard() {
        if (contentPickerAccumulated.isEmpty()) return
        val joined = contentPickerAccumulated.joinToString("\n")
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Content Picker", joined))
            // Confirm the flush (actual clipboard write) once via a standalone
            // mini-overlay. It outlives the picker overlay dismissal (independent
            // window), so the user reliably sees "Copied to clipboard" even when
            // system Toast from a Service context is dropped by the OS.
            showConfirmOverlay(context.getString(R.string.content_picker_copied))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write accumulated control info", e)
        }
    }

    fun stop() {
        if (!contentPickerActive) return
        contentPickerActive = false
        handler.removeCallbacks(contentPickerRefreshRunnable)
        contentPickerEmptySnapshots = 0
        contentPickerAccumulated.clear()
        PanelAccessibilityService.contentPickerCallback = null
        contentPickerControls = emptyList()
        contentPickerOverlay?.let { ov ->
            try {
                if (ov.isAttachedToWindow) windowManager.removeView(ov)
            } catch (e: Exception) {}
        }
        contentPickerOverlay = null
        contentPickerOverlayParams = null
        contentPickerFeedbackText = null
    }
}
