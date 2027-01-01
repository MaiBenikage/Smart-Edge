package com.imi.smartedge.sidebar.panel

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pins what the handle settings do today. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HandleStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("side_panel_prefs", Context.MODE_PRIVATE)

    @Before fun clear() { prefs.edit().clear().commit() }

    @Test fun defaultsWhenNothingStored() {
        val s = HandleStore(prefs)
        assertEquals(PanelPreferences.DEFAULT_SIDE, s.panelSide)
        assertEquals(PanelPreferences.DEFAULT_HANDLE_HEIGHT, s.handleHeight)
        assertEquals(PanelPreferences.DEFAULT_HANDLE_WIDTH, s.handleWidth)
        assertEquals(PanelPreferences.DEFAULT_HANDLE_OFFSET, s.handleVerticalOffset)
        assertEquals(PanelPreferences.DEFAULT_SHOW_PILL, s.showPill)
        assertEquals(PanelPreferences.DEFAULT_PILL_WIDTH, s.pillWidth)
        assertEquals(PanelPreferences.DEFAULT_PILL_COLOR, s.pillColor)
        assertEquals(PanelPreferences.DEFAULT_SHOW_LANDSCAPE, s.showInLandscape)
    }

    @Test fun valuesRoundTripUnderTheirKeys() {
        val s = HandleStore(prefs)
        s.panelSide = PanelPreferences.SIDE_LEFT
        s.handleHeight = 120
        s.handleWidth = 20
        s.handleVerticalOffset = -40
        s.showPill = false
        s.pillWidth = 7
        s.pillColor = "#112233"
        s.showInLandscape = false
        assertEquals(PanelPreferences.SIDE_LEFT, prefs.getString("panel_side", null))
        assertEquals(120, prefs.getInt("handle_height", -1))
        assertEquals(20, prefs.getInt("handle_width", -1))
        assertEquals(-40, prefs.getInt("handle_offset", 0))
        assertEquals(false, prefs.getBoolean("show_pill", true))
        assertEquals(7, prefs.getInt("pill_width", -1))
        assertEquals("#112233", prefs.getString("pill_color", null))
        assertEquals(false, prefs.getBoolean("show_in_landscape", true))
    }

    @Test fun gettersClampStoredValuesToTheirRanges() {
        prefs.edit().putInt("handle_height", 9999).putInt("handle_width", 1)
            .putInt("handle_offset", -9999).putInt("pill_width", 99).commit()
        val s = HandleStore(prefs)
        assertEquals(400, s.handleHeight)
        assertEquals(5, s.handleWidth)
        assertEquals(-500, s.handleVerticalOffset)
        assertEquals(10, s.pillWidth)
    }

    @Test fun offsetSetterClampsButHeightSetterDoesNot() {
        val s = HandleStore(prefs)
        s.handleVerticalOffset = 9999
        assertEquals(500, prefs.getInt("handle_offset", 0))
        s.handleHeight = 9999
        assertEquals(9999, prefs.getInt("handle_height", 0))
        assertEquals(400, s.handleHeight)
    }

    @Test fun panelPreferencesDelegatesToTheSameKeys() {
        val p = PanelPreferences(context)
        p.handleWidth = 30
        p.showPill = false
        assertEquals(30, prefs.getInt("handle_width", -1))
        assertTrue(!prefs.getBoolean("show_pill", true))
        assertEquals(30, p.handleWidth)
    }
}
