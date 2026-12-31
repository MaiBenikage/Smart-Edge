package com.imi.smartedge.sidebar.panel

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pins what the pinned list, its labels and the seeding flag do today. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PanelAppsStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("side_panel_prefs", Context.MODE_PRIVATE)

    @Before fun clear() { prefs.edit().clear().commit() }

    @Test fun defaultsWhenNothingStored() {
        val s = PanelAppsStore(prefs)
        assertEquals(emptyList<String>(), s.getApps())
        assertEquals(emptyMap<String, String>(), s.labels())
        assertFalse(s.seeded)
        assertNull(s.label("a"))
    }

    @Test fun setAppsDropsBlanksAndDuplicatesAndKeepsOrder() {
        val s = PanelAppsStore(prefs)
        s.setApps(listOf("b", "", "a", "b", " ", "c"))
        assertEquals(listOf("b", "a", "c"), s.getApps())
    }

    @Test fun setAppsCapsAtTheLimit() {
        val s = PanelAppsStore(prefs)
        s.setApps((1..200).map { "p$it" })
        assertEquals(PanelPreferences.MAX_PANEL_APPS, s.getApps().size)
        assertEquals("p1", s.getApps().first())
    }

    @Test fun commasInIdentifiersRoundTrip() {
        val s = PanelAppsStore(prefs)
        val id = "intent:#Intent;S.tags=a,b,c;end"
        s.setApps(listOf("x", id))
        assertEquals(listOf("x", id), s.getApps())
    }

    @Test fun addAndRemove() {
        val s = PanelAppsStore(prefs)
        assertFalse(s.add(""))
        assertTrue(s.add("a"))
        assertTrue(s.add("a"))
        assertEquals(listOf("a"), s.getApps())
        assertTrue(s.isIn("a"))
        s.remove("a")
        assertFalse(s.isIn("a"))
    }

    @Test fun addIsRefusedWhenFull() {
        val s = PanelAppsStore(prefs)
        s.setApps((1..PanelPreferences.MAX_PANEL_APPS).map { "p$it" })
        assertFalse(s.add("extra"))
        assertTrue(s.add("p1"))
    }

    @Test fun labelsForUnpinnedItemsArePrunedWithTheList() {
        val s = PanelAppsStore(prefs)
        s.setApps(listOf("a", "b"))
        s.setLabels(mapOf("a" to "Alpha", "b" to "Beta"))
        s.setApps(listOf("b", "a"))
        assertEquals(mapOf("a" to "Alpha", "b" to "Beta"), s.labels())
        s.remove("a")
        assertEquals(mapOf("b" to "Beta"), s.labels())
        assertNull(s.label("a"))
    }

    @Test fun setLabelsIgnoresBlanksAndKeepsJustWrittenOnes() {
        val s = PanelAppsStore(prefs)
        s.setApps(listOf("a"))
        s.setLabels(mapOf("a" to "Alpha", "z" to "Zed", "" to "x", "q" to " "))
        assertEquals("Alpha", s.label("a"))
        assertEquals("Zed", s.label("z"))
        assertNull(s.label("q"))
        s.setLabel("a", "Alpha 2")
        assertEquals("Alpha 2", s.label("a"))
        assertNull(s.label("z"))
    }

    @Test fun removeLabelOnlyTouchesThatLabel() {
        val s = PanelAppsStore(prefs)
        s.setApps(listOf("a", "b"))
        s.setLabels(mapOf("a" to "Alpha", "b" to "Beta"))
        s.removeLabel("a")
        assertEquals(mapOf("b" to "Beta"), s.labels())
        assertEquals(listOf("a", "b"), s.getApps())
    }

    @Test fun panelPreferencesDelegatesToTheSameKeys() {
        val p = PanelPreferences(context)
        p.setPanelApps(listOf("a", "b"))
        p.setPanelItemLabel("a", "Alpha")
        p.panelSeeded = true
        assertEquals("a,b", prefs.getString("panel_apps", null))
        assertEquals("""{"a":"Alpha"}""", prefs.getString("panel_item_labels", null))
        assertTrue(prefs.getBoolean("panel_seeded", false))
        assertTrue(p.isInPanel("a"))
        assertEquals("Alpha", p.getPanelItemLabel("a"))
        assertEquals(mapOf("a" to "Alpha"), p.getPanelItemLabels())
        p.removeApp("a")
        assertEquals(listOf("b"), p.getPanelApps())
    }
}
