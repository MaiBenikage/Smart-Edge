package com.imi.smartedge.sidebar.panel

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * The look of the panel: theme, accent, icon shape and pack, opacity,
 * columns, corner radius, background, blur and the home button style.
 *
 * Moved out of PanelPreferences unchanged (each getter clamps and each
 * setter behaves exactly as before). It reads and writes the same
 * `side_panel_prefs` file through the [SharedPreferences] it is given,
 * under the same keys. The key names, defaults and ranges stay in
 * PanelPreferences, because export, import and reset use them too.
 */
internal class AppearanceStore(private val prefs: SharedPreferences) {

    var accentColor: String
        get() = prefs.getString(PanelPreferences.KEY_ACCENT_COLOR, PanelPreferences.DEFAULT_ACCENT_COLOR) ?: PanelPreferences.DEFAULT_ACCENT_COLOR
        set(value) = prefs.edit { putString(PanelPreferences.KEY_ACCENT_COLOR, value) }

    var useCustomAccent: Boolean
        get() = prefs.getBoolean(PanelPreferences.KEY_USE_CUSTOM_ACCENT, PanelPreferences.DEFAULT_USE_CUSTOM_ACCENT)
        set(value) = prefs.edit { putBoolean(PanelPreferences.KEY_USE_CUSTOM_ACCENT, value) }

    var uiTheme: String
        get() = prefs.getString(PanelPreferences.KEY_UI_THEME, PanelPreferences.DEFAULT_THEME) ?: PanelPreferences.DEFAULT_THEME
        set(value) = prefs.edit { putString(PanelPreferences.KEY_UI_THEME, value) }

    var themeMode: Int
        get() = prefs.getInt(PanelPreferences.KEY_THEME_MODE, PanelPreferences.DEFAULT_THEME_MODE)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_THEME_MODE, value) }

    var iconShape: String
        get() = prefs.getString(PanelPreferences.KEY_ICON_SHAPE, PanelPreferences.DEFAULT_ICON_SHAPE) ?: PanelPreferences.DEFAULT_ICON_SHAPE
        set(value) = prefs.edit { putString(PanelPreferences.KEY_ICON_SHAPE, value) }

    var panelOpacity: Int
        get() = prefs.getInt(PanelPreferences.KEY_PANEL_OPACITY, PanelPreferences.DEFAULT_OPACITY).coerceIn(PanelPreferences.RANGE_PANEL_OPACITY)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_PANEL_OPACITY, value) }

    var panelColumns: Int
        get() = (prefs.getInt(PanelPreferences.KEY_PANEL_COLUMNS, PanelPreferences.DEFAULT_PANEL_COLS)).coerceIn(PanelPreferences.RANGE_PANEL_COLUMNS)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_PANEL_COLUMNS, value.coerceIn(PanelPreferences.RANGE_PANEL_COLUMNS)) }

    var panelCornerRadius: Int
        get() = prefs.getInt(PanelPreferences.KEY_PANEL_RADIUS, PanelPreferences.DEFAULT_PANEL_RADIUS).coerceIn(PanelPreferences.RANGE_PANEL_RADIUS)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_PANEL_RADIUS, value) }

    var panelBackgroundColor: String
        get() = prefs.getString(PanelPreferences.KEY_PANEL_BG_COLOR, PanelPreferences.DEFAULT_PANEL_BG) ?: PanelPreferences.DEFAULT_PANEL_BG
        set(value) = prefs.edit { putString(PanelPreferences.KEY_PANEL_BG_COLOR, value) }

    var hideBackground: Boolean
        get() = prefs.getBoolean(PanelPreferences.KEY_HIDE_BG, PanelPreferences.DEFAULT_HIDE_BG)
        set(value) = prefs.edit { putBoolean(PanelPreferences.KEY_HIDE_BG, value) }

    var blurEnabled: Boolean
        get() = prefs.getBoolean(PanelPreferences.KEY_BLUR_ENABLED, false)
        set(value) = prefs.edit { putBoolean(PanelPreferences.KEY_BLUR_ENABLED, value) }

    var blurAmount: Int
        get() = prefs.getInt(PanelPreferences.KEY_BLUR_AMOUNT, PanelPreferences.DEFAULT_BLUR_AMOUNT).coerceIn(PanelPreferences.RANGE_BLUR_AMOUNT)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_BLUR_AMOUNT, value) }

    var selectedIconPack: String
        get() = prefs.getString(PanelPreferences.KEY_ICON_PACK, PanelPreferences.DEFAULT_ICON_PACK) ?: PanelPreferences.DEFAULT_ICON_PACK
        set(value) = prefs.edit { putString(PanelPreferences.KEY_ICON_PACK, value) }

    var iconPackLabel: String
        // Empty means "none" (or never chosen): no literal "System
        // Default" is persisted — display sites resolve the localised
        // default string, and third-party labels, at display time.
        get() = prefs.getString(PanelPreferences.KEY_ICON_PACK_LABEL, "") ?: ""
        set(value) = prefs.edit {
            if (value.isEmpty()) remove(PanelPreferences.KEY_ICON_PACK_LABEL) else putString(PanelPreferences.KEY_ICON_PACK_LABEL, value)
        }

    var homeButtonStyle: String
        get() = prefs.getString(PanelPreferences.KEY_HOME_BUTTON_STYLE, PanelPreferences.DEFAULT_HOME_BUTTON_STYLE) ?: PanelPreferences.DEFAULT_HOME_BUTTON_STYLE
        set(value) = prefs.edit { putString(PanelPreferences.KEY_HOME_BUTTON_STYLE, value) }
}
