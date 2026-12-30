package com.imi.smartedge.sidebar.panel

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pins what the issued-shortcut-ID set does today. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShortcutIdStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("side_panel_prefs", Context.MODE_PRIVATE)

    @Test fun issuedIdIsRecognised() {
        val store = ShortcutIdStore(prefs)
        val id = store.issue()
        assertTrue(store.isIssued(id))
    }

    @Test fun unknownNullAndBlankAreRejected() {
        val store = ShortcutIdStore(prefs)
        store.issue()
        assertFalse(store.isIssued("not-issued"))
        assertFalse(store.isIssued(null))
        assertFalse(store.isIssued(""))
        assertFalse(store.isIssued("  "))
    }

    @Test fun setIsCappedAtNewest64() {
        val store = ShortcutIdStore(prefs)
        val ids = (1..70).map { store.issue() }
        assertFalse(store.isIssued(ids.first()))
        assertFalse(store.isIssued(ids[5]))
        assertTrue(store.isIssued(ids[6]))
        assertTrue(store.isIssued(ids.last()))
        val stored = prefs.getString("issued_shortcut_ids", "") ?: ""
        assertEquals(64, DelimitedList.split(stored).size)
    }

    @Test fun anotherInstanceOnSamePrefsSeesTheIds() {
        val id = ShortcutIdStore(prefs).issue()
        assertTrue(ShortcutIdStore(prefs).isIssued(id))
        assertTrue(PanelPreferences(context).isIssuedShortcutId(id))
    }

    @Test fun panelPreferencesDelegatesToTheSameStorage() {
        val id = PanelPreferences(context).issueShortcutId()
        assertTrue(ShortcutIdStore(prefs).isIssued(id))
    }
}
