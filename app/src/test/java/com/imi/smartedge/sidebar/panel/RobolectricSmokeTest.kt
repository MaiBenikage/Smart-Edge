package com.imi.smartedge.sidebar.panel

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Smoke test for the Robolectric setup, not for app behaviour: it proves the
 * toolchain (AGP, Kotlin, JDK 17, SDK 34) can start an Android environment on
 * the JVM, load the merged resources and use SharedPreferences. The preference
 * backup and shortcut-migration tests build on this.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RobolectricSmokeTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `application context has the app package`() {
        assertEquals("com.imi.smartedge.sidebar.panel", context.packageName)
    }

    @Test
    fun `merged resources are available`() {
        assertEquals("Smart Edge", context.getString(R.string.app_name))
    }

    @Test
    fun `shared preferences round trip`() {
        val prefs = context.getSharedPreferences("side_panel_prefs", Context.MODE_PRIVATE)
        prefs.edit().putInt("smoke_key", 7).commit()
        assertEquals(7, prefs.getInt("smoke_key", 0))
    }
}
