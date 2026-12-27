package com.imi.smartedge.sidebar.panel

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.util.Log

/** Snapshot of one visible control for Content Picker. */
data class ContentInfo(
    val bounds: android.graphics.Rect,
    val text: String?,
    val contentDescription: String?,
    val viewIdResourceName: String?,
    val className: String?
)

class PanelAccessibilityService : AccessibilityService() {

    override fun attachBaseContext(base: android.content.Context) {
        // See FloatingPanelService: services are outside AppCompat's
        // per-app locales, so wrap the base context with the chosen
        // language here.
        super.attachBaseContext(LocaleHelper.onAttach(base))
    }

    private lateinit var panelPrefs: PanelPreferences
    private var lastPackageName: String? = null
    // Round-12 audit L-Medium: pre-allocate a single main-looper Handler
    // for the few postDelayed sites in this class. Previously each call to
    // ACTION_PREVIOUS_APP allocated a fresh `Handler(Looper.getMainLooper())`
    // (now fixed below to use this field instead). Holding the reference
    // here also lets onDestroy sweep pending runnables when the system
    // un-binds the service, preventing the Looper from holding a lambda
    // that captures `this` past the service's death.
    private val accessibilityHandler = android.os.Handler(android.os.Looper.getMainLooper())
    // Single-thread executor for the Content Picker tree walk. Keeps the heavy
    // AccessibilityNodeInfo traversal off the service's main thread so complex
    // windows (web pages, long lists) cannot block a11y event dispatch.
    private val collectExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    // Audit fix — Content Picker walk coalescing. Repeated
    // ACTION_CONTENT_PICK_REFRESH intents previously enqueued a full tree
    // walk each time with no cancellation, so rapid refreshes queued
    // unbounded walks. At most one walk runs at a time; a refresh that
    // arrives mid-walk sets [collectPending], and the running walk
    // re-runs once at the end so the final snapshot is fresh.
    private val collectInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val collectPending = java.util.concurrent.atomic.AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        panelPrefs = PanelPreferences(this)
    }

    companion object {
        private const val TAG = "PanelAccessibility"
        const val ACTION_TAKE_SCREENSHOT = "com.imi.smartedge.sidebar.panel.ACTION_TAKE_SCREENSHOT"
        const val ACTION_SHOW_POWER_MENU = "com.imi.smartedge.sidebar.panel.ACTION_SHOW_POWER_MENU"
        const val ACTION_TRIGGER_SHORTCUT = "com.imi.smartedge.sidebar.panel.ACTION_TRIGGER_SHORTCUT"
        const val ACTION_ONE_HANDED = "com.imi.smartedge.sidebar.panel.ACTION_ONE_HANDED"
        const val ACTION_PREVIOUS_APP = "com.imi.smartedge.sidebar.panel.ACTION_PREVIOUS_APP"
        const val ACTION_BACK = "com.imi.smartedge.sidebar.panel.ACTION_BACK"
        const val ACTION_HOME = "com.imi.smartedge.sidebar.panel.ACTION_HOME"
        const val ACTION_RECENTS = "com.imi.smartedge.sidebar.panel.ACTION_RECENTS"
        const val ACTION_NOTIFICATIONS = "com.imi.smartedge.sidebar.panel.ACTION_NOTIFICATIONS"
        const val ACTION_QUICK_SETTINGS = "com.imi.smartedge.sidebar.panel.ACTION_QUICK_SETTINGS"
        const val ACTION_LOCK_SCREEN = "com.imi.smartedge.sidebar.panel.ACTION_LOCK_SCREEN"
        const val ACTION_CONTENT_PICK_REFRESH = "com.imi.smartedge.sidebar.panel.ACTION_CONTENT_PICK_REFRESH"

        // Timing (ms)
        const val SCREENSHOT_RESTORE_NOTIFY_DELAY_MS = 300L
        const val PREV_APP_INTERVAL_OFF_MS = 150L
        const val PREV_APP_INTERVAL_REDUCED_MS = 200L
        const val PREV_APP_INTERVAL_DEFAULT_MS = 350L
        const val PREV_APP_INTERVAL_SLOW_MS = 500L

        /** Set by FloatingPanelService while Content Picker is active; invoked on the
         *  main thread each time the service collects a fresh control snapshot. */
        @Volatile
        var contentPickerCallback: ((List<ContentInfo>) -> Unit)? = null
        
        @Volatile
        var isRunning = false
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        // B4: onUnbind stops the panel service without clearing
        // serviceEnabled (see onUnbind), so a transient unbind/rebind — or
        // the user re-enabling accessibility — left the sidebar stopped
        // while the tile and prefs still claimed it was running. Restart
        // the panel here when the user still wants it.
        ensurePanelRunning()
    }

    override fun onRebind(intent: Intent?) {
        super.onRebind(intent)
        isRunning = true
        ensurePanelRunning()
    }

    /**
     * Restart the panel service when accessibility (re)connects and the
     * user still has the sidebar enabled. Starting an already-running
     * service is a no-op, so calling this from both onServiceConnected
     * and onRebind is safe.
     */
    private fun ensurePanelRunning() {
        if (!::panelPrefs.isInitialized || !panelPrefs.serviceEnabled) return
        try {
            val intent = Intent(this, FloatingPanelService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to restart panel service on a11y connect", e)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isRunning) {
            // Started via startService while Accessibility is disabled: this
            // is a plain, non-connected instance — performGlobalAction would
            // return false and nothing would happen, and the instance would
            // linger started. Ignore the command and stop immediately.
            stopSelf(startId)
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_TAKE_SCREENSHOT -> {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                }
                // Tell the overlay service it is safe to restore alphas after the
                // system has had a moment to start the capture pipeline.
                accessibilityHandler.postDelayed({
                    try {
                        val restore = Intent(this, FloatingPanelService::class.java).apply {
                            action = FloatingPanelService.ACTION_SCREENSHOT_UI_RESTORE
                        }
                        startService(restore)
                    } catch (_: Exception) {}
                }, SCREENSHOT_RESTORE_NOTIFY_DELAY_MS)
            }
            ACTION_SHOW_POWER_MENU -> {
                performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
            }
            ACTION_ONE_HANDED -> {
                // Round-12 audit L-Low: Toast.makeText is already main-thread
                // safe and runs the show on the calling thread. Wrapping the
                // show in another `Handler(Looper.getMainLooper()).post { … }`
                // only added an extra main-looper round trip; this branch
                // already runs on the main looper (AccessibilityService
                // onStartCommand dispatches on the main thread by contract).
                android.widget.Toast.makeText(this, getString(R.string.one_handed_not_supported), android.widget.Toast.LENGTH_SHORT).show()
            }
            ACTION_PREVIOUS_APP -> {
                // Double-tap KEYCODE_APP_SWITCH to switch to the previous app.
                // The interval is scaled by the device's animator_duration_scale
                // so it adapts automatically to each OEM's animation speed:
                //   scale 0   (animations off)  → 150ms
                //   scale 0.5 (reduced)         → 200ms
                //   scale 1.0 (default)          → 350ms
                //   scale >1  (slow / accessibility) → 500ms
                val animScale = try {
                    android.provider.Settings.Global.getFloat(
                        contentResolver,
                        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                        1f
                    )
                } catch (_: Exception) { 1f }
                val intervalMs = when {
                    animScale <= 0f  -> PREV_APP_INTERVAL_OFF_MS
                    animScale < 0.8f -> PREV_APP_INTERVAL_REDUCED_MS
                    animScale < 1.5f -> PREV_APP_INTERVAL_DEFAULT_MS
                    else             -> PREV_APP_INTERVAL_SLOW_MS
                }
                performGlobalAction(GLOBAL_ACTION_RECENTS)
                accessibilityHandler.postDelayed({
                    performGlobalAction(GLOBAL_ACTION_RECENTS)
                }, intervalMs)
            }
            ACTION_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            ACTION_HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            ACTION_RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            ACTION_NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            ACTION_QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            ACTION_LOCK_SCREEN -> {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                }
            }
            ACTION_TRIGGER_SHORTCUT -> {
                val shortcut = intent.getStringExtra("shortcut")
                if (shortcut == "smartedge.shortcut.one_hand") {
                    // Round-12 audit L-Low: same drop-the-redundant-Handler fix
                    // as ACTION_ONE_HANDED above. Toast from the main thread is
                    // already main-thread safe.
                    android.widget.Toast.makeText(this, getString(R.string.one_handed_not_supported), android.widget.Toast.LENGTH_SHORT).show()
                    // Attempting standard fallback if the OEM supports it via AccessibilityService
                    // true specific one-handed mode intents are heavily fragmented
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        // In Android 12+, there's no public GLOBAL_ACTION_ONE_HANDED.
                        // We rely on standard gesture dispatch or root if really necessary.
                    }
                }
            }
            ACTION_CONTENT_PICK_REFRESH -> {
                collectControlsAndNotify()
            }
        }
        return START_NOT_STICKY
    }

    /**
     * Recursively walk the active window's node tree and collect visible controls
     * with their screen bounds plus description/id metadata for Content Picker.
     * Skips nodes belonging to our own overlay windows so the picker never
     * highlights its own mask.
     */
    private fun collectControlsAndNotify() {
        val cb = contentPickerCallback ?: return
        // Coalesce: if a walk is already running, just mark a re-run
        // pending instead of queueing another full tree walk.
        if (!collectInFlight.compareAndSet(false, true)) {
            collectPending.set(true)
            return
        }
        // Run the (potentially large) accessibility tree walk off the main
        // thread. rootInActiveWindow is safe to touch from a background thread
        // once obtained; the snapshot + callback are the only parts that must
        // hop back to the main looper.
        val root = rootInActiveWindow ?: run {
            collectInFlight.set(false)
            // Re-check the callback at post time too (see below).
            if (contentPickerCallback === cb && isRunning) cb(emptyList())
            if (collectPending.compareAndSet(true, false)) {
                collectControlsAndNotify()
            }
            return
        }
        val out = ArrayList<ContentInfo>(64)
        val target = this
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        collectExecutor.execute {
            try {
                fun walk(node: AccessibilityNodeInfo?) {
                    if (node == null) return
                    try {
                        val pkg = node.packageName?.toString()
                        if (pkg == target.packageName) { /* skip our own overlay windows */ }
                        else {
                            val b = android.graphics.Rect()
                            node.getBoundsInScreen(b)
                            // Skip zero-area, off-screen and invisible nodes, and
                            // password fields (never offer them for copying).
                            if (b.width() > 0 && b.height() > 0 &&
                                b.right > 0 && b.bottom > 0 &&
                                b.left < screenW && b.top < screenH &&
                                node.isVisibleToUser && !node.isPassword
                            ) {
                                val cd = node.contentDescription?.toString()
                                val vid = node.viewIdResourceName
                                val cls = node.className?.toString()
                                val txt = node.text?.toString()
                                // Keep nodes that are interactive OR have copyable metadata
                                // (contentDescription / viewIdResourceName). Text-only nodes
                                // without id are still useful for contentDescription-less
                                // icons, so include them too but prefer metadata-bearing ones.
                                if (node.isClickable || !cd.isNullOrBlank() || !vid.isNullOrBlank() || !txt.isNullOrBlank()) {
                                    out.add(ContentInfo(b, txt, cd, vid, cls))
                                }
                            }
                        }
                    } catch (_: Exception) {}
                    val childCount = node.childCount
                    for (i in 0 until childCount) {
                        walk(node.getChild(i))
                    }
                    // No manual recycle(): AccessibilityNodeInfo.recycle() is
                    // deprecated (API 34) — the platform now manages node
                    // lifetime automatically, and unrecycled nodes are
                    // reclaimed by GC.
                }
                walk(root)
            } catch (_: Throwable) {
                // A StackOverflowError on a very deep tree, or a nested node
                // IPC failure, must not wedge the picker: the in-flight flag
                // is reset in finally below, so the next refresh can run.
                // The partial snapshot is still delivered.
            } finally {
                collectInFlight.set(false)
            }
            // Audit fix: re-check the callback at post time. The old code
            // captured `cb` once and fired it even if the callback had been
            // replaced/nulled or the service destroyed while the walk ran.
            // Clearing in-flight first lets a pending re-run start promptly.
            accessibilityHandler.post {
                if (contentPickerCallback === cb && isRunning) {
                    cb(out)
                }
                // A refresh arrived while this walk was running: re-run once
                // so the delivered snapshot is not stale.
                if (collectPending.compareAndSet(true, false)) {
                    collectControlsAndNotify()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val packageName = event.packageName?.toString() ?: return
            if (packageName == lastPackageName) return

            // Get the current active keyboard package
            val defaultIme = android.provider.Settings.Secure.getString(
                contentResolver,
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD
            )
            val imePackage = defaultIme?.substringBefore("/") ?: ""

            val isSystemPkg = packageName == "android" || packageName == "com.android.systemui"

            // Record the foreground package only for real user apps. The IME,
            // SystemUI and our own package must not become "foreground": with
            // the keyboard up the launcher check, game detection and
            // onlyOnHome all misread, and returning to the same app would
            // count as a new launch for Recents.
            if (packageName != this.packageName && packageName != imePackage && !isSystemPkg) {
                lastPackageName = packageName

                // Store current foreground package for Context/Game mode
                panelPrefs.currentForegroundPackage = packageName

                // Feed the sidebar "Recent" section: every user-app foreground
                // switch counts as one use (debounced inside the manager).
                try {
                    RecentAppsManager(this).recordLaunch(packageName, RecentAppsManager.SOURCE_A11Y)
                } catch (_: Exception) {}

                if (panelPrefs.serviceEnabled) {
                    val closeIntent = Intent(this, FloatingPanelService::class.java).apply {
                        action = FloatingPanelService.ACTION_CLOSE_PANEL
                    }
                    startService(closeIntent)

                    // Notify service to update game mode state based on new foreground package.
                    // Light signal: only handle visibility + game mode. The
                    // full ACTION_REFRESH is for settings changes.
                    val refreshIntent = Intent(this, FloatingPanelService::class.java).apply {
                        action = FloatingPanelService.ACTION_FOREGROUND_CHANGED
                    }
                    startService(refreshIntent)
                }
            }
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        isRunning = false
        // Only stop the panel service when it is actually running AND no
        // engine is left to drive it: if the user has usable automation,
        // the panel keeps working without Accessibility (see
        // isEngineAvailable), so an a11y unbind must not kill it.
        if (FloatingPanelService.isRunning && !isEngineAvailable()) {
            try {
                val stopIntent = Intent(this, FloatingPanelService::class.java).apply {
                    action = FloatingPanelService.ACTION_STOP_RUNTIME
                }
                startService(stopIntent)
            } catch (_: Exception) {}
        }
        // Return true so onRebind is called if the system rebinds us: a
        // transient unbind (e.g. an accessibility-service restart) then
        // restarts the panel via ensurePanelRunning() instead of leaving
        // the sidebar stopped with no restart path (B4).
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        // Round-12 audit L-Medium: drain the cached Handler so any pending
        // postDelayed runnables (e.g. ACTION_PREVIOUS_APP's double-RECENTS)
        // can't fire after the AccessibilityService is being torn down.
        // Without this, the Looper keeps the bound lambda (capturing `this`)
        // alive until it naturally runs, even though the service is gone.
        accessibilityHandler.removeCallbacksAndMessages(null)
        // Audit fix: shutdown() alone lets queued walks still run and post
        // to a dead service. shutdownNow() drops queued walks. The callback
        // itself is owned by FloatingPanelService — it is NOT cleared here:
        // if Accessibility restarts while the picker is open, clearing it
        // would leave the picker with no snapshots at all (its 3-empty-
        // snapshot auto-exit never fires). Delivery is already gated by the
        // isRunning check at post time in collectControlsAndNotify, and
        // onUnbind sets isRunning = false.
        isRunning = false
        collectPending.set(false)
        collectExecutor.shutdownNow()
    }
}
