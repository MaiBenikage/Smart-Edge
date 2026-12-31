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

/** Pins what the custom sidebar items and their order re-sync do today. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomItemsStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("side_panel_prefs", Context.MODE_PRIVATE)

    private val idA = "11111111-1111-4111-8111-111111111111"
    private val idB = "22222222-2222-4222-8222-222222222222"
    private val idC = "33333333-3333-4333-8333-333333333333"

    private fun item(id: String, title: String = "t$id") =
        CustomItem(id = id, isUrl = true, title = title, content = "https://example.com/$title")

    private fun stores(): Pair<PanelAppsStore, CustomItemsStore> {
        val apps = PanelAppsStore(prefs)
        return apps to CustomItemsStore(prefs, apps)
    }

    @Before fun clear() { prefs.edit().clear().commit() }

    @Test fun emptyWhenNothingStored() {
        assertEquals(emptyList<CustomItem>(), stores().second.getItems())
    }

    @Test fun addRejectsNonUuidIds() {
        val (_, c) = stores()
        c.add(item("not-a-uuid"))
        assertEquals(emptyList<CustomItem>(), c.getItems())
    }

    @Test fun addReplacesSameIdAndAppends() {
        val (_, c) = stores()
        c.add(item(idA, "one"))
        c.add(item(idB, "two"))
        c.add(item(idA, "one-again"))
        assertEquals(listOf(idB, idA), c.getItems().map { it.id })
        assertEquals("one-again", c.getItems().last().title)
    }

    @Test fun updateReplacesInPlaceAndReportsMisses() {
        val (_, c) = stores()
        c.add(item(idA, "one"))
        c.add(item(idB, "two"))
        assertTrue(c.update(item(idA, "renamed")))
        assertEquals(listOf("renamed", "two"), c.getItems().map { it.title })
        assertFalse(c.update(item(idC)))
        assertFalse(c.update(item("bad")))
    }

    @Test fun removeReturnsTheItemOrNull() {
        val (_, c) = stores()
        c.add(item(idA, "one"))
        assertEquals("one", c.remove(idA)?.title)
        assertNull(c.remove(idA))
        assertEquals(emptyList<CustomItem>(), c.getItems())
    }

    @Test fun resyncKeepsCustomPinsInTheirSlots() {
        val (apps, c) = stores()
        val a = PanelPreferences.CUSTOM_ID_PREFIX + idA
        val b = PanelPreferences.CUSTOM_ID_PREFIX + idB
        apps.setApps(listOf("app.one", a, "app.two", b, "app.three"))
        c.resyncPanelAppsOrder(listOf(item(idB), item(idA)))
        assertEquals(listOf("app.one", b, "app.two", a, "app.three"), apps.getApps())
    }

    @Test fun resyncKeepsOrphanedPins() {
        val (apps, c) = stores()
        val a = PanelPreferences.CUSTOM_ID_PREFIX + idA
        val orphan = PanelPreferences.CUSTOM_ID_PREFIX + idC
        apps.setApps(listOf(a, "app.one", orphan))
        c.resyncPanelAppsOrder(listOf(item(idA)))
        assertEquals(listOf(a, "app.one", orphan), apps.getApps())
    }

    @Test fun resyncIgnoresItemsThatAreNotPinned() {
        val (apps, c) = stores()
        apps.setApps(listOf("app.one"))
        c.resyncPanelAppsOrder(listOf(item(idA)))
        assertEquals(listOf("app.one"), apps.getApps())
    }

    @Test fun panelPreferencesDelegatesToTheSameKey() {
        val p = PanelPreferences(context)
        p.addCustomItem(item(idA, "one"))
        assertTrue(prefs.getString("custom_items_json", "")!!.contains(idA))
        assertEquals(listOf(idA), p.getCustomItems().map { it.id })
        assertEquals("one", p.removeCustomItem(idA)?.title)
        assertEquals("[]", prefs.getString("custom_items_json", null))
    }
}
