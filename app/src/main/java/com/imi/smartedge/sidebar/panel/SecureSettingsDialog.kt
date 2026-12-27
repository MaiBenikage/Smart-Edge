// Shizuku 11/12's `newProcess(Array<String>, Array<String>?, String?)` overload
// is marked deprecated in Shizuku 13 in favor of a signature that refines the
// Kotlin nullability annotations on the platform types. The migration is gated
// on a major Shizuku version bump; for now suppress the file-wide DEPRECATION
// warnings at the three call sites (shizukuListener, onGrant, onRevoke).
@file:Suppress("DEPRECATION")

package com.imi.smartedge.sidebar.panel

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SecureSettingsDialog : BottomSheetDialogFragment() {

    private lateinit var tvStatus: TextView
    private lateinit var tvAutoStatus: TextView

    // Theme colors (resolved from the app theme, not hardcoded dark
    // values): the sheet must follow Light/Dark/System like the rest of
    // the app. Resolved lazily — requireContext() isn't available until
    // the fragment is attached.
    private val surfaceColor: Int
        get() = requireContext().resolveThemeColor(com.google.android.material.R.attr.colorSurface)
    private val onSurfaceColor: Int
        get() = requireContext().resolveThemeColor(com.google.android.material.R.attr.colorOnSurface)
    private val onSurfaceVariantColor: Int
        get() = requireContext().resolveThemeColor(com.google.android.material.R.attr.colorOnSurfaceVariant)
    private val outlineColor: Int
        get() = requireContext().resolveThemeColor(com.google.android.material.R.attr.colorOutline)
    private val surfaceContainerColor: Int
        get() = requireContext().resolveThemeColor(com.google.android.material.R.attr.colorSurfaceContainer)
    private val primaryColor: Int
        get() = requireContext().resolveThemeColor(com.google.android.material.R.attr.colorPrimary)
    private val onPrimaryColor: Int
        get() = requireContext().resolveThemeColor(com.google.android.material.R.attr.colorOnPrimary)
    /** One success green (light + night variants in colors_m3.xml). */
    private val successColor: Int
        get() = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.md_theme_success)
    /** Primary at 10% alpha, for tinted icon backgrounds. */
    private val primaryTintColor: Int
        get() = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 26)

    /** Last automation state seen by refreshUI: the grant result + dismiss fire only on a false -> true transition. */
    private var lastAutomationPossible: Boolean? = null

    private val shizukuListener = rikka.shizuku.Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == 1001 && grantResult == PackageManager.PERMISSION_GRANTED) {
            // The Shizuku permission grant runs on the main thread — the
            // blocking `pm grant` must not run here (it froze the sheet).
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val packageName = requireContext().packageName
                    val sh = "pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
                    val process = rikka.shizuku.Shizuku.newProcess(arrayOf("sh", "-c", sh), null, null)
                    if (!waitBounded(process)) notifyGrantFailed()
                } catch (e: Exception) { notifyGrantFailed() }
                withContext(Dispatchers.Main) { refreshAfterGrant() }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            rikka.shizuku.Shizuku.addRequestPermissionResultListener(shizukuListener)
        } catch (e: Exception) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            rikka.shizuku.Shizuku.removeRequestPermissionResultListener(shizukuListener)
        } catch (e: Exception) {}
    }

    companion object {
        const val TAG = "SecureSettingsDialog"

        /**
         * Fragment-result key for the automation-granted event. Reported
         * via setFragmentResult (not a callback field): a plain field is
         * lost when the FragmentManager recreates the dialog on rotation,
         * so granting after a rotation never flipped the caller's switch.
         * Hosts register in onCreate via [registerResultListener] so a
         * recreated host picks up a pending result.
         */
        const val REQUEST_KEY = "SecureSettingsDialogResult"

        fun registerResultListener(activity: androidx.fragment.app.FragmentActivity, onPermissionGranted: () -> Unit) {
            activity.supportFragmentManager.setFragmentResultListener(REQUEST_KEY, activity) { _, _ ->
                onPermissionGranted()
            }
        }

        fun registerResultListener(fragment: androidx.fragment.app.Fragment, onPermissionGranted: () -> Unit) {
            fragment.parentFragmentManager.setFragmentResultListener(REQUEST_KEY, fragment) { _, _ ->
                onPermissionGranted()
            }
        }

        fun show(context: Context) {
            val activity = context as? androidx.fragment.app.FragmentActivity
                ?: throw IllegalArgumentException("SecureSettingsDialog.show requires a FragmentActivity context")
            // Audit M-H (rotation during the root/Shizuku prompt): a
            // result callback can reach show() after its Activity was
            // destroyed (rotation); showing on a destroyed
            // FragmentManager throws IllegalStateException. Callers
            // guard first; this is the backstop, so a missed call site
            // degrades to a no-op instead of a crash.
            if (activity.isFinishing || activity.isDestroyed) return
            SecureSettingsDialog().show(activity.supportFragmentManager, TAG)
        }
    }

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val density = ctx.resources.displayMetrics.density
        val packageName = ctx.packageName
        val adbCommand = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (24 * density).toInt(),
                (12 * density).toInt(),
                (24 * density).toInt(),
                (28 * density).toInt()
            )
        }

        // Drag handle
        val handle = View(ctx).apply {
            val lp = LinearLayout.LayoutParams((40 * density).toInt(), (4 * density).toInt())
            lp.gravity = Gravity.CENTER_HORIZONTAL
            lp.bottomMargin = (20 * density).toInt()
            layoutParams = lp
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8 * density
                setColor(outlineColor)
            }
        }
        root.addView(handle)

        // Header
        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (24 * density).toInt() }
        }

        val iconBg = FrameLayout(ctx).apply {
            val size = (48 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = (16 * density).toInt() }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14 * density
                setColor(primaryTintColor)
            }
        }
        val iconView = ImageView(ctx).apply {
            setImageResource(android.R.drawable.ic_menu_manage)
            imageTintList = android.content.res.ColorStateList.valueOf(primaryColor)
            val pad = (12 * density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        iconBg.addView(iconView)
        headerRow.addView(iconBg)

        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvTitle = TextView(ctx).apply {
            text = getString(R.string.dialog_native_gesture_engine)
            textSize = 20f
            setTextColor(onSurfaceColor)
            typeface = Typeface.DEFAULT_BOLD
        }

        val isGranted = ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
        tvStatus = TextView(ctx).apply {
            text = if (isGranted) getString(R.string.permission_granted_status) else getString(R.string.permission_missing_status)
            textSize = 12f
            setTextColor(if (isGranted) successColor else onSurfaceVariantColor)
            if (isGranted) typeface = Typeface.DEFAULT_BOLD
        }
        titleCol.addView(tvTitle)
        titleCol.addView(tvStatus)

        // Add Automation Status
        tvAutoStatus = TextView(ctx).apply {
            val autoStatus = when {
                AutomationManager.isRootAvailable() -> getString(R.string.engine_root_active)
                AutomationManager.isShizukuAvailable() -> getString(R.string.engine_shizuku_active)
                else -> getString(R.string.engine_not_running)
            }
            text = autoStatus
            textSize = 11f
            val isAutoActive = AutomationManager.isAutomationPossible()
            setTextColor(if (isAutoActive) successColor else onSurfaceVariantColor)
            if (isAutoActive) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, (2 * density).toInt(), 0, 0)
        }
        titleCol.addView(tvAutoStatus)
        headerRow.addView(titleCol)
        root.addView(headerRow)

        val tvDesc = TextView(ctx).apply {
            text = getString(R.string.dialog_native_gesture_engine_desc)
            textSize = 14f
            setTextColor(onSurfaceVariantColor)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (24 * density).toInt() }
        }
        root.addView(tvDesc)

        // Divider
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (1 * density).toInt()).apply {
                bottomMargin = (24 * density).toInt()
            }
            setBackgroundColor(surfaceContainerColor)
        })

        // Audit S2: explanatory banner for WRITE_SECURE_SETTINGS. ADB-routed,
        // not app-level. Most users don't realise what this permission can touch.
        // Smart Edge uses it for rotation + system flags only — not user data.
        val tvExplainer = TextView(ctx).apply {
            text = getString(R.string.write_secure_settings_explainer)
            textSize = 11f
            setTextColor(onSurfaceVariantColor)
            setLineSpacing(0f, 1.15f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (16 * density).toInt()
            }
        }
        root.addView(tvExplainer)

        // Shizuku Row
        root.addView(createAutomationRow(ctx, density, getString(R.string.automation_shizuku_title), getString(R.string.automation_shizuku_desc),
            onGrant = {
                // Blocking `pm grant` runs on Dispatchers.IO: this is a
                // button callback (main thread) and waitFor() froze the sheet.
                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        if (rikka.shizuku.Shizuku.pingBinder()) {
                            if (rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                                val sh = "pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
                                val process = rikka.shizuku.Shizuku.newProcess(arrayOf("sh", "-c", sh), null, null)
                                if (!waitBounded(process)) notifyGrantFailed()
                            } else {
                                withContext(Dispatchers.Main) {
                                    rikka.shizuku.Shizuku.requestPermission(1001)
                                }
                                return@launch
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                context?.let {
                                    Toast.makeText(it, R.string.toast_shizuku_not_running, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    } catch (e: Exception) { notifyGrantFailed() }
                    withContext(Dispatchers.Main) { refreshAfterGrant() }
                }
            },
            onRevoke = {
                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        if (rikka.shizuku.Shizuku.pingBinder()) {
                            if (rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                                val sh = "pm revoke $packageName android.permission.WRITE_SECURE_SETTINGS"
                                val process = rikka.shizuku.Shizuku.newProcess(arrayOf("sh", "-c", sh), null, null)
                                waitBounded(process)
                            }
                        }
                    } catch (e: Exception) {}
                    withContext(Dispatchers.Main) { refreshAfterGrant() }
                }
            }
        ))

        // Root Row
        root.addView(createAutomationRow(ctx, density, getString(R.string.automation_root_title), getString(R.string.automation_root_desc),
            onGrant = {
                AutomationManager.requestRootPermission { success ->
                    if (success) {
                        // Blocking `pm grant` runs on Dispatchers.IO: the
                        // requestRootPermission callback is on the main thread.
                        lifecycleScope.launch(Dispatchers.IO) {
                            try {
                                val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"))
                                if (!waitBounded(p)) notifyGrantFailed()
                            } catch (e: Exception) { notifyGrantFailed() }
                            withContext(Dispatchers.Main) { refreshAfterGrant() }
                        }
                    }
                }
            },
            onRevoke = {
                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "pm revoke $packageName android.permission.WRITE_SECURE_SETTINGS"))
                        waitBounded(p)
                    } catch (e: Exception) {}
                    withContext(Dispatchers.Main) { refreshAfterGrant() }
                }
            }
        ))

        // ADB Section
        val adbHeaderRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (20 * density).toInt(); bottomMargin = (8 * density).toInt() }
        }

        val adbTitle = TextView(ctx).apply {
            text = getString(R.string.dialog_manual_setup_adb_upper)
            textSize = 11f
            setTextColor(onSurfaceVariantColor)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.1f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        adbHeaderRow.addView(adbTitle)

        val btnCopy = TextView(ctx).apply {
            text = getString(R.string.xml_copy)
            setTextColor(primaryColor)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 4 * density
                setColor(primaryTintColor)
            }
            setOnClickListener {
                val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("ADB Command", adbCommand))
                root.showModernToast(getString(R.string.toast_command_copied))
            }
        }
        adbHeaderRow.addView(btnCopy)
        root.addView(adbHeaderRow)

        val adbBox = TextView(ctx).apply {
            text = adbCommand
            textSize = 10f
            setTextColor(onSurfaceColor)
            typeface = Typeface.MONOSPACE
            setPadding((16 * density).toInt(), (16 * density).toInt(), (16 * density).toInt(), (16 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12 * density
                setColor(surfaceContainerColor)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("ADB Command", adbCommand))
                root.showModernToast(getString(R.string.toast_command_copied))
            }
        }
        root.addView(adbBox)

        // Close Button
        val btnClose = Button(ctx).apply {
            text = ctx.getString(android.R.string.ok)
            setTextColor(onPrimaryColor)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14 * density
                setColor(primaryColor)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (54 * density).toInt()
            ).apply { topMargin = (28 * density).toInt() }
            setOnClickListener { dismiss() }
        }
        root.addView(btnClose)

        // Tall content with no ScrollView: on a small screen (or with a
        // large font) the bottom buttons were unreachable. Wrap in a
        // NestedScrollView so the sheet scrolls instead of clipping.
        return androidx.core.widget.NestedScrollView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            root.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(root)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Baseline: the grant result fires only on a false -> true
        // transition, so the opening state must be recorded when the sheet
        // opens — previously nothing called refreshUI() here, so the first
        // post-grant refresh saw a null baseline and only recorded it.
        refreshUI()
        // Live updates: refreshUI reads the cached isAutomationPossible(),
        // which refresh() updates asynchronously (5 s throttle). Observe
        // the engine StateFlow so every state change re-runs refreshUI
        // instead of relying on a single stale cache read after a grant.
        // Collected inside repeatOnLifecycle(STARTED): a plain
        // lifecycleScope launch keeps collecting while the dialog is
        // stopped, and refreshUI() dismisses on a false -> true
        // transition — dismiss() after onSaveInstanceState throws
        // IllegalStateException. (See AutomationManager.engineState.)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                AutomationManager.engineState.collect { refreshUI() }
            }
        }
    }

    /**
     * Re-run after a grant/revoke: force a fresh engine probe (the cache
     * is throttled and stale otherwise) and refresh the UI now for the
     * permission status; the engineState collection above re-runs
     * refreshUI again when the probe lands.
     */
    /**
     * Waits for a pm grant/revoke process for at most 15 s, then destroys it.
     * An unbounded waitFor() on the IO thread could hang forever if Shizuku or
     * su stalled. Returns true only on a clean exit (code 0).
     */
    private fun waitBounded(process: Process): Boolean {
        return try {
            if (process.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
                process.exitValue() == 0
            } else {
                process.destroy()
                false
            }
        } catch (_: Exception) {
            try { process.destroy() } catch (_: Exception) {}
            false
        }
    }

    /** Tells the user a grant did not go through (timeout or non-zero exit). */
    private suspend fun notifyGrantFailed() {
        withContext(Dispatchers.Main) {
            context?.let {
                Toast.makeText(it, R.string.toast_grant_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun refreshAfterGrant() {
        AutomationManager.refresh(force = true)
        refreshUI()
    }

    private fun createAutomationRow(
        ctx: Context,
        density: Float,
        title: String,
        subtitle: String,
        onGrant: () -> Unit,
        onRevoke: () -> Unit
    ): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (20 * density).toInt() }
        }

        val textCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        textCol.addView(TextView(ctx).apply {
            text = title
            textSize = 16f
            setTextColor(onSurfaceColor)
            typeface = Typeface.DEFAULT_BOLD
        })
        textCol.addView(TextView(ctx).apply {
            text = subtitle
            textSize = 12f
            setTextColor(onSurfaceVariantColor)
        })
        row.addView(textCol)

        val btnRevoke = Button(ctx).apply {
            text = getString(R.string.xml_revoke)
            setTextColor(Color.parseColor("#FF5252"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 19 * density
                setStroke((1 * density).toInt(), Color.parseColor("#FF5252"))
                setColor(Color.TRANSPARENT)
            }
            layoutParams = LinearLayout.LayoutParams((80 * density).toInt(), (38 * density).toInt()).apply {
                marginEnd = (12 * density).toInt()
            }
            setOnClickListener { onRevoke() }
        }
        row.addView(btnRevoke)

        val btnGrant = Button(ctx).apply {
            text = getString(R.string.xml_grant)
            setTextColor(primaryColor)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 19 * density
                setStroke((1 * density).toInt(), primaryColor)
                setColor(Color.TRANSPARENT)
            }
            layoutParams = LinearLayout.LayoutParams((80 * density).toInt(), (38 * density).toInt())
            setOnClickListener { onGrant() }
        }
        row.addView(btnGrant)
        return row
    }

    private fun refreshUI() {
        if (!::tvStatus.isInitialized || !::tvAutoStatus.isInitialized) return

        val ctx = requireContext()
        val isGranted = ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
        tvStatus.text = if (isGranted) getString(R.string.permission_granted_status) else getString(R.string.permission_missing_status)
        tvStatus.setTextColor(if (isGranted) successColor else onSurfaceVariantColor)
        tvStatus.typeface = if (isGranted) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

        val isAutomationPossible = AutomationManager.isAutomationPossible()
        tvAutoStatus.text = if (isAutomationPossible) {
            when {
                AutomationManager.isRootAvailable() -> getString(R.string.engine_root_active)
                AutomationManager.isShizukuAvailable() -> getString(R.string.engine_shizuku_active)
                else -> getString(R.string.engine_active)
            }
        } else {
            getString(R.string.engine_not_running)
        }
        tvAutoStatus.setTextColor(if (isAutomationPossible) successColor else onSurfaceVariantColor)
        tvAutoStatus.typeface = if (isAutomationPossible) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

        if (isAutomationPossible) {
            // Report the grant + dismiss, but only on a false -> true
            // transition: the first refreshUI call just records the
            // baseline, so opening the sheet when automation is already
            // possible neither fires a spurious result nor dismisses it.
            // Previously refreshUI() fired the callback but never
            // dismissed, so after a successful grant the user had to
            // notice the status change and tap Close themselves.
            if (lastAutomationPossible == false) {
                parentFragmentManager.setFragmentResult(REQUEST_KEY, android.os.Bundle.EMPTY)
                // refreshUI() is also called from refreshAfterGrant(),
                // which runs from plain lifecycleScope coroutines after a
                // grant/revoke — lifecycleScope survives a stop, so this
                // can run after onSaveInstanceState, where dismiss()
                // throws IllegalStateException. Only dismiss while the
                // dialog is at least STARTED; the result above is already
                // set, so a stopped dialog is dismissed by the normal
                // lifecycle instead.
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    dismiss()
                }
            }
        }
        lastAutomationPossible = isAutomationPossible

        // Notify background service to re-evaluate engine status
        applyOnly()
    }

    private fun applyOnly() {
        try {
            // Same guard as the settings screens' applyOnly(): no refresh
            // while the service is off (it would flash its notification).
            if (!PanelPreferences(requireContext()).serviceEnabled) return
            val intent = Intent(requireContext(), FloatingPanelService::class.java).apply {
                action = FloatingPanelService.ACTION_REFRESH
            }
            requireContext().startService(intent)
        } catch (e: Exception) {}
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): android.app.Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            bottomSheet?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                val density = resources.displayMetrics.density
                cornerRadii = floatArrayOf(
                    24 * density, 24 * density,
                    24 * density, 24 * density,
                    0f, 0f, 0f, 0f
                )
                setColor(surfaceColor)
            }
        }
        return dialog
    }
}