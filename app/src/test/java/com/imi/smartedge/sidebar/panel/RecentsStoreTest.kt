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

/** Pins what the Recent apps settings and launch data do today. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecentsStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("side_panel_prefs", Context.MODE_PRIVATE)

    @Before fun clear() { prefs.edit().clear().commit() }

    @Test fun defaultsWhenNothingStored() {
        val s = RecentsStore(prefs)
        assertTrue(s.enabled)
        assertEquals(128, s.historySize)
        assertEquals(8, s.maxCount)
        assertEquals("[]", s.historyJson)
        assertEquals("", s.lastPackage)
        assertEquals(0L, s.lastTime)
        assertEquals("", s.lastSource)
    }

    @Test fun historySizeIsClampedOnWriteAndRead() {
        val s = RecentsStore(prefs)
        s.historySize = 1000
        assertEquals(256, s.historySize)
        s.historySize = 1
        assertEquals(64, s.historySize)
        prefs.edit().putInt("recent_history_size", 32).commit()
        assertEquals(64, s.historySize)
    }

    @Test fun maxCountIsClampedOnRead() {
        val s = RecentsStore(prefs)
        prefs.edit().putInt("recent_max_count", 99).commit()
        assertEquals(20, s.maxCount)
        prefs.edit().putInt("recent_max_count", 1).commit()
        assertEquals(4, s.maxCount)
    }

    @Test fun saveLaunchWritesAllFourValuesTogether() {
        val s = RecentsStore(prefs)
        s.saveLaunch(listOf("a.b", "c.d"), "c.d", 1234L, "click")
        assertEquals("[\"a.b\",\"c.d\"]", s.historyJson)
        assertEquals("c.d", s.lastPackage)
        assertEquals(1234L, s.lastTime)
        assertEquals("click", s.lastSource)
    }

    @Test fun panelPreferencesDelegatesToTheSameKeys() {
        val p = PanelPreferences(context)
        p.saveRecentLaunch(listOf("x.y"), "x.y", 7L, "a11y")
        val s = RecentsStore(prefs)
        assertEquals("x.y", s.lastPackage)
        assertEquals(7L, s.lastTime)
        s.enabled = false
        assertEquals(false, p.recentEnabled)
    }
}
