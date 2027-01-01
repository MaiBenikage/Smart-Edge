package com.imi.smartedge.sidebar.panel

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * The handle settings: which edge it sits on, its size and vertical
 * offset, the pill and whether it shows in landscape.
 *
 * Moved out of PanelPreferences unchanged (the getters clamp and the
 * setters behave exactly as before). It reads and writes the same
 * `side_panel_prefs` file through the [SharedPreferences] it is given,
 * under the same keys. The key names, defaults and ranges stay in
 * PanelPreferences, because export, import and reset use them too.
 */
internal class HandleStore(private val prefs: SharedPreferences) {

    var panelSide: String
        get() = prefs.getString(PanelPreferences.KEY_PANEL_SIDE, PanelPreferences.DEFAULT_SIDE) ?: PanelPreferences.DEFAULT_SIDE
        set(value) = prefs.edit { putString(PanelPreferences.KEY_PANEL_SIDE, value) }

    var handleHeight: Int
        get() = prefs.getInt(PanelPreferences.KEY_HANDLE_HEIGHT, PanelPreferences.DEFAULT_HANDLE_HEIGHT).coerceIn(PanelPreferences.RANGE_HANDLE_HEIGHT)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_HANDLE_HEIGHT, value) }

    var handleWidth: Int
        get() = prefs.getInt(PanelPreferences.KEY_HANDLE_WIDTH, PanelPreferences.DEFAULT_HANDLE_WIDTH).coerceIn(PanelPreferences.RANGE_HANDLE_WIDTH)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_HANDLE_WIDTH, value) }

    var handleVerticalOffset: Int
        get() = prefs.getInt(PanelPreferences.KEY_HANDLE_OFFSET, PanelPreferences.DEFAULT_HANDLE_OFFSET).coerceIn(PanelPreferences.RANGE_HANDLE_OFFSET)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_HANDLE_OFFSET, value.coerceIn(PanelPreferences.RANGE_HANDLE_OFFSET)) }

    var showPill: Boolean
        get() = prefs.getBoolean(PanelPreferences.KEY_SHOW_PILL, PanelPreferences.DEFAULT_SHOW_PILL)
        set(value) = prefs.edit { putBoolean(PanelPreferences.KEY_SHOW_PILL, value) }

    var pillWidth: Int
        get() = prefs.getInt(PanelPreferences.KEY_PILL_WIDTH, PanelPreferences.DEFAULT_PILL_WIDTH).coerceIn(PanelPreferences.RANGE_PILL_WIDTH)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_PILL_WIDTH, value) }

    var pillColor: String
        get() = prefs.getString(PanelPreferences.KEY_PILL_COLOR, PanelPreferences.DEFAULT_PILL_COLOR) ?: PanelPreferences.DEFAULT_PILL_COLOR
        set(value) = prefs.edit { putString(PanelPreferences.KEY_PILL_COLOR, value) }

    var showInLandscape: Boolean
        get() = prefs.getBoolean(PanelPreferences.KEY_SHOW_IN_LANDSCAPE, PanelPreferences.DEFAULT_SHOW_LANDSCAPE)
        set(value) = prefs.edit { putBoolean(PanelPreferences.KEY_SHOW_IN_LANDSCAPE, value) }
}
