package com.imi.smartedge.sidebar.panel

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins how the shortcut pin migration decides that an old stored shortcut pin
 * and a freshly parsed shortcut are the same target: same action, data and
 * component or package, and every category and extra of the canonical intent
 * is also in the stored one.
 *
 * These tests describe current behaviour. A failure on a clean master is a
 * finding to report, not a test to loosen. The migration run itself is
 * covered by ShortcutPinMigrationTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShortcutTargetMatchTest {

    private fun same(stored: Intent, canonical: Intent): Boolean =
        ShortcutPinMigration.sameShortcutTarget(stored, canonical)

    private fun base() = Intent("android.intent.action.VIEW").apply {
        data = Uri.parse("https://example.com/a")
        component = ComponentName("com.example.app", "com.example.app.Main")
    }

    @Test
    fun `identical intents match`() {
        assertTrue(same(base(), base()))
    }

    @Test
    fun `stored intent with leaked extra categories and extras still matches`() {
        val stored = base().apply {
            addCategory("android.intent.category.DEFAULT")
            putExtra("leaked", "x")
        }
        assertTrue(same(stored, base()))
    }

    @Test
    fun `canonical category missing from stored does not match`() {
        val canonical = base().apply { addCategory("android.intent.category.DEFAULT") }
        assertFalse(same(base(), canonical))
    }

    @Test
    fun `canonical extra missing from stored does not match`() {
        val canonical = base().apply { putExtra("k", "v") }
        assertFalse(same(base(), canonical))
    }

    @Test
    fun `canonical extra with a different value does not match`() {
        val canonical = base().apply { putExtra("k", "v") }
        val stored = base().apply { putExtra("k", "other") }
        assertFalse(same(stored, canonical))
    }

    @Test
    fun `canonical extra present with the same value matches`() {
        val canonical = base().apply { putExtra("k", "v") }
        val stored = base().apply { putExtra("k", "v"); putExtra("more", 1) }
        assertTrue(same(stored, canonical))
    }

    @Test
    fun `different action does not match`() {
        val other = base().apply { action = "android.intent.action.SEND" }
        assertFalse(same(base(), other))
    }

    @Test
    fun `different data does not match`() {
        val other = base().apply { data = Uri.parse("https://example.com/b") }
        assertFalse(same(base(), other))
    }

    @Test
    fun `different component does not match`() {
        val other = base().apply { component = ComponentName("com.example.app", "com.example.app.Other") }
        assertFalse(same(base(), other))
    }

    @Test
    fun `different package does not match`() {
        val other = base().apply { component = ComponentName("com.example.other", "com.example.other.Main") }
        assertFalse(same(base(), other))
    }
}
