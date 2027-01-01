package com.imi.smartedge.sidebar.panel

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins what the one-time shortcut pin migration does with the pins and labels
 * it is given. The live shortcut scan is replaced by a list of canonical URIs.
 * These tests describe current behaviour.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShortcutPinMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("side_panel_prefs", Context.MODE_PRIVATE)

    @Before fun clear() { prefs.edit().clear().commit() }

    private fun base() = Intent("android.intent.action.VIEW").apply {
        data = Uri.parse("https://example.com/a")
        component = ComponentName("com.example.app", "com.example.app.Main")
    }

    private fun uri(i: Intent) = i.toUri(Intent.URI_INTENT_SCHEME)

    private fun canonicalUri() = uri(base())

    private fun leakedUri() = uri(base().apply { addCategory("android.intent.category.DEFAULT") })

    @Test fun leakedPinIsRewrittenAndItsLabelCarriedOver() {
        val p = PanelPreferences(context)
        p.setPanelApps(listOf("com.other", leakedUri()))
        p.setPanelItemLabels(mapOf(leakedUri() to "My shortcut"))
        val r = ShortcutPinMigration.run(p, listOf(canonicalUri()))
        assertEquals(ShortcutPinMigration.Result.Rewritten(1), r)
        assertEquals(listOf("com.other", canonicalUri()), p.getPanelApps())
        assertEquals(mapOf(canonicalUri() to "My shortcut"), p.getPanelItemLabels())
        assertTrue(p.shortcutPinsMigrated)
    }

    @Test fun pinMatchingNoCurrentShortcutIsLeftAlone() {
        val p = PanelPreferences(context)
        val other = uri(Intent("android.intent.action.SEND").apply {
            component = ComponentName("com.example.app", "com.example.app.Other")
        })
        p.setPanelApps(listOf(leakedUri()))
        val r = ShortcutPinMigration.run(p, listOf(other))
        assertEquals(ShortcutPinMigration.Result.Unchanged, r)
        assertEquals(listOf(leakedUri()), p.getPanelApps())
        assertTrue(p.shortcutPinsMigrated)
    }

    @Test fun ambiguousPinMatchingTwoShortcutsIsLeftAlone() {
        val p = PanelPreferences(context)
        val a = uri(base().apply { addCategory("cat.a") })
        val b = uri(base().apply { addCategory("cat.b") })
        val stored = uri(base().apply { addCategory("cat.a"); addCategory("cat.b") })
        p.setPanelApps(listOf(stored))
        val r = ShortcutPinMigration.run(p, listOf(a, b))
        assertEquals(ShortcutPinMigration.Result.Unchanged, r)
        assertEquals(listOf(stored), p.getPanelApps())
    }

    @Test fun alreadyCanonicalPinIsSkipped() {
        val p = PanelPreferences(context)
        p.setPanelApps(listOf(canonicalUri()))
        val r = ShortcutPinMigration.run(p, listOf(canonicalUri()))
        assertEquals(ShortcutPinMigration.Result.Unchanged, r)
        assertEquals(listOf(canonicalUri()), p.getPanelApps())
        assertTrue(p.shortcutPinsMigrated)
    }

    @Test fun emptyScanLeavesTheFlagUnset() {
        val p = PanelPreferences(context)
        p.setPanelApps(listOf(leakedUri()))
        val r = ShortcutPinMigration.run(p, emptyList())
        assertEquals(ShortcutPinMigration.Result.ScanEmpty, r)
        assertFalse(p.shortcutPinsMigrated)
        assertEquals(listOf(leakedUri()), p.getPanelApps())
    }

    @Test fun noIntentPinsSetsTheFlagWithoutScanning() {
        val p = PanelPreferences(context)
        p.setPanelApps(listOf("com.a", "com.b"))
        val r = ShortcutPinMigration.run(p, emptyList())
        assertEquals(ShortcutPinMigration.Result.NothingToMigrate, r)
        assertTrue(p.shortcutPinsMigrated)
        assertEquals(listOf("com.a", "com.b"), p.getPanelApps())
    }

    @Test fun nullUrisInTheScanAreIgnored() {
        val p = PanelPreferences(context)
        p.setPanelApps(listOf(leakedUri()))
        val r = ShortcutPinMigration.run(p, listOf(null, canonicalUri(), null))
        assertEquals(ShortcutPinMigration.Result.Rewritten(1), r)
        assertEquals(listOf(canonicalUri()), p.getPanelApps())
    }

    @Test fun runningAgainAfterARewriteChangesNothing() {
        val p = PanelPreferences(context)
        p.setPanelApps(listOf(leakedUri()))
        ShortcutPinMigration.run(p, listOf(canonicalUri()))
        val r = ShortcutPinMigration.run(p, listOf(canonicalUri()))
        assertEquals(ShortcutPinMigration.Result.Unchanged, r)
        assertEquals(listOf(canonicalUri()), p.getPanelApps())
    }
}
