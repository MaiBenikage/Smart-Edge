package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IconPackPickerDialog : BottomSheetDialogFragment() {

    private lateinit var panelPrefs: PanelPreferences
    private lateinit var iconPackManager: IconPackManager

    // The adapter and the "none" entry survive onCreateView so
    // onViewCreated can append the installed packs once the IO query
    // finishes (the query runs off the main thread — see below).
    private var packAdapter: PackAdapter? = null
    private var noneEntry: IconPackInfo? = null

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

    companion object {
        const val TAG = "IconPackPickerDialog"

        /**
         * Fragment-result key for the pack-picked event. The dialog reports
         * via setFragmentResult (not a callback field): a plain field is
         * lost when the FragmentManager recreates the dialog on rotation,
         * so picking a pack after a rotation never ran the caller's label
         * update. Hosts register in onCreate via [registerResultListener]
         * so a recreated host picks up a pending result.
         */
        const val REQUEST_KEY = "IconPackPickerDialogResult"

        fun registerResultListener(activity: androidx.fragment.app.FragmentActivity, onSelected: () -> Unit) {
            activity.supportFragmentManager.setFragmentResultListener(REQUEST_KEY, activity) { _, _ ->
                onSelected()
            }
        }

        fun show(context: Context) {
            val activity = context as? androidx.fragment.app.FragmentActivity
                ?: throw IllegalArgumentException("IconPackPickerDialog.show requires a FragmentActivity context")
            IconPackPickerDialog().show(activity.supportFragmentManager, TAG)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val density = ctx.resources.displayMetrics.density
        panelPrefs = PanelPreferences(ctx)
        iconPackManager = IconPackManager(ctx)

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
                setColor(Color.parseColor("#1A4A9EFF"))
            }
        }
        val iconView = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_section_appearance)
            imageTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#4A9EFF"))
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
            text = getString(R.string.dialog_select_icon_pack)
            textSize = 20f
            setTextColor(onSurfaceColor)
            typeface = Typeface.DEFAULT_BOLD
        }
        val tvStatus = TextView(ctx).apply {
            text = getString(R.string.dialog_current_icon_pack, panelPrefs.iconPackDisplayLabel(ctx))
            textSize = 12f
            setTextColor(onSurfaceVariantColor)
        }
        titleCol.addView(tvTitle)
        titleCol.addView(tvStatus)
        headerRow.addView(titleCol)
        root.addView(headerRow)

        // Search Bar
        val searchContainer = com.google.android.material.textfield.TextInputLayout(ctx).apply {
            boxBackgroundMode = com.google.android.material.textfield.TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(14 * density, 14 * density, 14 * density, 14 * density)
            hint = getString(R.string.dialog_search_icon_packs)
            setPadding(0, 0, 0, (16 * density).toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val etSearch = com.google.android.material.textfield.TextInputEditText(ctx).apply {
            setSingleLine()
            setTextColor(onSurfaceColor)
            textSize = 14f
        }
        searchContainer.addView(etSearch)
        root.addView(searchContainer)

        // List — height capped at half the screen (max 450dp): the old
        // fixed 450dp overflowed the sheet on a small screen and pushed
        // the search row off. The list scrolls internally.
        val rv = RecyclerView(ctx).apply {
            id = View.generateViewId()
            layoutManager = LinearLayoutManager(ctx)
            val listHeightDp = minOf(450f, ctx.resources.displayMetrics.heightPixels / density * 0.5f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (listHeightDp * density).toInt()
            )
        }

        val allPacks = mutableListOf<IconPackInfo>()
        // The "none" entry has no real icon: fall back to the generic app
        // icon instead of force-unwrapping (getDrawable can return null).
        val noneIcon = ctx.getDrawable(android.R.drawable.sym_def_app_icon)
            ?: android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        val noneEntry = IconPackInfo("none", ctx.getString(R.string.icon_pack_default), noneIcon)
        allPacks.add(noneEntry)
        this.noneEntry = noneEntry

        val adapter = PackAdapter(allPacks) { item ->
            panelPrefs.selectedIconPack = item.packageName
            // "none" has no label to persist (its display string is
            // resolved at display time); a real pack stores its label
            // as a fallback for when the pack is uninstalled.
            panelPrefs.iconPackLabel = if (item.packageName == "none") "" else item.label

            // Only poke the overlay when it is enabled: starting it
            // while the user has it off would raise a foreground
            // service that should not run. A start the system refuses
            // must not crash the picker either.
            if (panelPrefs.serviceEnabled) {
                val intent = Intent(ctx, FloatingPanelService::class.java).apply {
                    action = FloatingPanelService.ACTION_REFRESH
                }
                try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        ctx.startForegroundService(intent)
                    } else {
                        ctx.startService(intent)
                    }
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "Could not refresh the overlay service", e)
                }
            }
            parentFragmentManager.setFragmentResult(REQUEST_KEY, android.os.Bundle.EMPTY)
            dismiss()
        }
        rv.adapter = adapter
        packAdapter = adapter
        root.addView(rv)

        etSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                adapter.filter(s.toString())
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // PackageManager.queryIntentActivities + loadLabel/loadIcon is
        // binder IPC that can take hundreds of ms with many icon packs
        // installed: it ran on the main thread in onCreateView and
        // froze the sheet open. Load it on IO; the list starts with
        // just the "none" entry and fills in when the query returns.
        viewLifecycleOwner.lifecycleScope.launch {
            val packs = withContext(Dispatchers.IO) {
                runCatching { iconPackManager.getInstalledIconPacks() }.getOrDefault(emptyList())
            }
            val none = noneEntry ?: return@launch
            packAdapter?.updateItems(listOf(none) + packs)
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): android.app.Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            bottomSheet?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                val density = resources.displayMetrics.density
                cornerRadii = floatArrayOf(
                    28 * density, 28 * density,
                    28 * density, 28 * density,
                    0f, 0f, 0f, 0f
                )
                setColor(surfaceColor)
            }
        }
        return dialog
    }

    inner class PackAdapter(
        private var allItems: List<IconPackInfo>,
        private val onSelect: (IconPackInfo) -> Unit
    ) : RecyclerView.Adapter<PackAdapter.VH>() {

        private var displayItems = allItems.toList()
        private var currentQuery = ""

        fun filter(query: String) {
            currentQuery = query
            displayItems = if (query.isEmpty()) allItems
            else allItems.filter { it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true) }
            notifyDataSetChanged()
        }

        /** Replace the full list (the installed packs arrive async) and
         *  re-apply the query the user may already have typed. */
        fun updateItems(items: List<IconPackInfo>) {
            allItems = items
            filter(currentQuery)
        }

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val icon: ImageView = v.findViewById(android.R.id.icon)
            val name: TextView = v.findViewById(android.R.id.text1)
            val pkg: TextView = v.findViewById(android.R.id.text2)
            val radio: android.widget.RadioButton = v.findViewById(android.R.id.checkbox)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val density = ctx.resources.displayMetrics.density
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((16 * density).toInt(), (14 * density).toInt(), (16 * density).toInt(), (14 * density).toInt())
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (4 * density).toInt()
                }

                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 16 * density
                    setColor(Color.TRANSPARENT)
                }

                val outValue = android.util.TypedValue()
                ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                foreground = ctx.getDrawable(outValue.resourceId)
                isClickable = true
                isFocusable = true
            }

            val iconView = ImageView(ctx).apply {
                id = android.R.id.icon
                val size = (42 * density).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = (16 * density).toInt() }
            }
            row.addView(iconView)

            val textCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvName = TextView(ctx).apply {
                id = android.R.id.text1
                textSize = 15f
                setTextColor(onSurfaceColor)
                typeface = Typeface.DEFAULT_BOLD
            }
            val tvPkg = TextView(ctx).apply {
                id = android.R.id.text2
                textSize = 11f
                setTextColor(onSurfaceVariantColor)
            }
            textCol.addView(tvName)
            textCol.addView(tvPkg)
            row.addView(textCol)

            val rb = android.widget.RadioButton(ctx).apply {
                id = android.R.id.checkbox
                isClickable = false
                isFocusable = false
                buttonTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#4A9EFF"))
            }
            row.addView(rb)

            return VH(row)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = displayItems[position]
            val isSelected = item.packageName == panelPrefs.selectedIconPack
            val density = holder.itemView.context.resources.displayMetrics.density

            holder.icon.setImageDrawable(item.icon)
            holder.name.text = item.label
            holder.pkg.text = if (item.packageName == "none") getString(R.string.default_app_icons) else item.packageName
            holder.radio.isChecked = isSelected

            // Highlight background for selected item
            (holder.itemView.background as? GradientDrawable)?.apply {
                if (isSelected) {
                    setColor(Color.parseColor("#1A4A9EFF"))
                    setStroke((1 * density).toInt(), Color.parseColor("#334A9EFF"))
                } else {
                    setColor(Color.TRANSPARENT)
                    setStroke(0, Color.TRANSPARENT)
                }
            }

            holder.itemView.setOnClickListener {
                onSelect(item)
            }
        }

        override fun getItemCount() = displayItems.size
    }
}
