package com.imi.smartedge.sidebar.panel

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pins what the appearance settings do today. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppearanceStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("side_panel_prefs", Context.MODE_PRIVATE)

    @Before fun clear() { prefs.edit().clear().commit() }

    @Test fun defaultsWhenNothingStored() {
        val s = AppearanceStore(prefs)
        assertEquals(PanelPreferences.DEFAULT_ACCENT_COLOR, s.accentColor)
        assertEquals(PanelPreferences.DEFAULT_USE_CUSTOM_ACCENT, s.useCustomAccent)
        assertEquals(PanelPreferences.DEFAULT_THEME, s.uiTheme)
        assertEquals(PanelPreferences.DEFAULT_THEME_MODE, s.themeMode)
        assertEquals(PanelPreferences.DEFAULT_ICON_SHAPE, s.iconShape)
        assertEquals(PanelPreferences.DEFAULT_OPACITY, s.panelOpacity)
        assertEquals(PanelPreferences.DEFAULT_PANEL_COLS, s.panelColumns)
        assertEquals(PanelPreferences.DEFAULT_PANEL_RADIUS, s.panelCornerRadius)
        assertEquals(PanelPreferences.DEFAULT_PANEL_BG, s.panelBackgroundColor)
        assertEquals(PanelPreferences.DEFAULT_HIDE_BG, s.hideBackground)
        assertFalse(s.blurEnabled)
        assertEquals(PanelPreferences.DEFAULT_BLUR_AMOUNT, s.blurAmount)
        assertEquals(PanelPreferences.DEFAULT_ICON_PACK, s.selectedIconPack)
        assertEquals("", s.iconPackLabel)
        assertEquals(PanelPreferences.DEFAULT_HOME_BUTTON_STYLE, s.homeButtonStyle)
    }

    @Test fun valuesRoundTripUnderTheirKeys() {
        val s = AppearanceStore(prefs)
        s.accentColor = "#112233"
        s.useCustomAccent = true
        s.uiTheme = "custom-theme"
        s.themeMode = 2
        s.iconShape = PanelPreferences.SHAPE_CIRCLE
        s.panelOpacity = 55
        s.panelColumns = 2
        s.panelCornerRadius = 30
        s.panelBackgroundColor = "#445566"
        s.hideBackground = true
        s.blurEnabled = true
        s.blurAmount = 20
        s.selectedIconPack = "com.example.pack"
        s.iconPackLabel = "Example"
        s.homeButtonStyle = "home"
        assertEquals("#112233", prefs.getString("accent_color", null))
        assertTrue(prefs.getBoolean("use_custom_accent", false))
        assertEquals("custom-theme", prefs.getString("ui_theme", null))
        assertEquals(2, prefs.getInt("theme_mode", -1))
        assertEquals(PanelPreferences.SHAPE_CIRCLE, prefs.getString("icon_shape", null))
        assertEquals(55, prefs.getInt("panel_opacity", -1))
        assertEquals(2, prefs.getInt("panel_columns", -1))
        assertEquals(30, prefs.getInt("panel_radius", -1))
        assertEquals("#445566", prefs.getString("panel_bg_color", null))
        assertTrue(prefs.getBoolean("hide_bg", false))
        assertTrue(prefs.getBoolean("blur_enabled", false))
        assertEquals(20, prefs.getInt("blur_amount", -1))
        assertEquals("com.example.pack", prefs.getString("selected_icon_pack", null))
        assertEquals("Example", prefs.getString("selected_icon_pack_label", null))
        assertEquals("home", prefs.getString("home_button_style", null))
    }

    @Test fun gettersClampStoredValuesToTheirRanges() {
        prefs.edit().putInt("panel_opacity", 1).putInt("panel_columns", 9)
            .putInt("panel_radius", 999).putInt("blur_amount", 1).commit()
        val s = AppearanceStore(prefs)
        assertEquals(10, s.panelOpacity)
        assertEquals(2, s.panelColumns)
        assertEquals(60, s.panelCornerRadius)
        assertEquals(5, s.blurAmount)
    }

    @Test fun onlyTheColumnsSetterClampsOnWrite() {
        val s = AppearanceStore(prefs)
        s.panelColumns = 9
        assertEquals(2, prefs.getInt("panel_columns", 0))
        s.panelOpacity = 1
        assertEquals(1, prefs.getInt("panel_opacity", 0))
        assertEquals(10, s.panelOpacity)
        s.themeMode = 99
        assertEquals(99, s.themeMode)
    }

    @Test fun emptyIconPackLabelRemovesTheKey() {
        val s = AppearanceStore(prefs)
        s.iconPackLabel = "Example"
        assertTrue(prefs.contains("selected_icon_pack_label"))
        s.iconPackLabel = ""
        assertFalse(prefs.contains("selected_icon_pack_label"))
        assertEquals("", s.iconPackLabel)
    }

    @Test fun panelPreferencesDelegatesToTheSameKeys() {
        val p = PanelPreferences(context)
        p.accentColor = "#AABBCC"
        p.blurEnabled = true
        assertEquals("#AABBCC", prefs.getString("accent_color", null))
        assertTrue(prefs.getBoolean("blur_enabled", false))
        assertEquals("#AABBCC", p.accentColor)
    }
}
