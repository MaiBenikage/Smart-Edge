package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins what the preference backup does today. These tests describe current
 * behaviour; they do not decide what it should be. If one fails on a clean
 * master, that is a finding to report, not a test to loosen.
 *
 * The fixture is a real v1.5.9 export with the personal data replaced
 * (package names by com.example.*, URLs by example.com), keeping every key,
 * type and escaping exactly as the app wrote them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PreferencesBackupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun fixture(): String =
        javaClass.classLoader!!.getResourceAsStream("backup_v1_5_9_sanitised.json")!!
            .bufferedReader().use { it.readText() }

    private fun newPrefs(): PanelPreferences {
        context.getSharedPreferences(PanelPreferences.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        return PanelPreferences(context)
    }

    /** Parsed JSON, so a different but equivalent escaping does not matter. */
    private fun normalised(value: Any?): String = when (value) {
        is String -> try {
            val t = value.trim()
            if (t.startsWith("[")) JSONArray(t).toString() else if (t.startsWith("{")) JSONObject(t).toString() else value
        } catch (_: Exception) {
            value
        }
        else -> value.toString()
    }

    @Test
    fun `fixture imports successfully`() {
        assertTrue(newPrefs().importFromJson(fixture()))
    }

    @Test
    fun `import then export keeps every scalar value of the fixture`() {
        val prefs = newPrefs()
        assertTrue(prefs.importFromJson(fixture()))
        val before = JSONObject(fixture())
        val after = JSONObject(prefs.exportToJson())
        // panel_item_labels is pruned against the pinned list on import, so it
        // is compared separately, not here.
        val skipped = setOf("panel_item_labels")
        val mismatches = mutableListOf<String>()
        for (key in before.keys().asSequence().toList()) {
            if (key in skipped) continue
            if (!after.has(key)) {
                mismatches += "$key missing after export"
                continue
            }
            val a = before.get(key)
            val b = after.get(key)
            val same = if (a is Number && b is Number) a.toDouble() == b.toDouble()
            else normalised(a) == normalised(b)
            if (!same) mismatches += "$key: $a -> $b"
        }
        assertEquals("keys that changed on import then export", emptyList<String>(), mismatches)
    }

    @Test
    fun `export import export is stable`() {
        val first = newPrefs()
        assertTrue(first.importFromJson(fixture()))
        val exportOne = first.exportToJson()

        val second = newPrefs()
        assertTrue(second.importFromJson(exportOne))
        val exportTwo = second.exportToJson()

        assertEquals(JSONObject(exportOne).toString(), JSONObject(exportTwo).toString())
    }

    @Test
    fun `fixture values land in the matching preferences`() {
        val prefs = newPrefs()
        assertTrue(prefs.importFromJson(fixture()))
        assertEquals(2, prefs.panelColumns)
        assertEquals(128, prefs.recentHistorySize)
        assertEquals(1f, prefs.scaleFactor, 0f)
        // 1 tool + 26 apps + 6 custom items
        assertEquals(33, prefs.getPanelApps().size)
        assertEquals(6, prefs.getCustomItems().size)
        assertEquals(5, prefs.getTextActions().size)
    }

    @Test
    fun `out of range ints are clamped`() {
        val prefs = newPrefs()
        val json = JSONObject()
            .put("panel_opacity", 500)
            .put("panel_columns", 0)
            .put("handle_offset", -9999)
            .put("recent_history_size", 1)
            .toString()
        assertTrue(prefs.importFromJson(json))
        assertEquals(100, prefs.panelOpacity)
        assertEquals(1, prefs.panelColumns)
        assertEquals(-500, prefs.handleVerticalOffset)
        assertEquals(64, prefs.recentHistorySize)
    }

    @Test
    fun `values outside the whitelist keep the current setting`() {
        val prefs = newPrefs()
        val sideBefore = prefs.panelSide
        val accentBefore = prefs.accentColor
        val json = JSONObject()
            .put("panel_side", "middle")
            .put("accent_color", "not-a-colour")
            .toString()
        assertTrue(prefs.importFromJson(json))
        assertEquals(sideBefore, prefs.panelSide)
        assertEquals(accentBefore, prefs.accentColor)
    }

    @Test
    fun `unknown keys and wrong types do not abort the import`() {
        val prefs = newPrefs()
        val json = JSONObject()
            .put("some_future_key", 42)
            .put("panel_opacity", "loud")
            .put("panel_columns", 1)
            .toString()
        assertTrue(prefs.importFromJson(json))
        assertEquals(1, prefs.panelColumns)
    }

    @Test
    fun `invalid and oversized input is rejected`() {
        val prefs = newPrefs()
        assertFalse(prefs.importFromJson("not json"))
        assertFalse(prefs.importFromJson("x".repeat(PanelPreferences.IMPORT_MAX_CHARS + 1)))
    }

    @Test
    fun `intent pins lose URI grant flags on import`() {
        val prefs = newPrefs()
        val pin = "intent:#Intent;action=android.intent.action.VIEW;launchFlags=0x1;end"
        val json = JSONObject().put("panel_apps", pin).toString()
        assertTrue(prefs.importFromJson(json))
        val pinned = prefs.getPanelApps().single { it.startsWith("intent:") }
        val flags = Intent.parseUri(pinned, Intent.URI_INTENT_SCHEME).flags
        assertEquals(0, flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Test
    fun `text actions with a non web URL are dropped and web ones kept`() {
        val prefs = newPrefs()
        val actions = JSONArray()
            .put(
                JSONObject().put("id", "a1").put("name", "Bad").put("type", "OPEN_URL")
                    .put("urlTemplate", "file:///sdcard/{encoded}")
            )
            .put(
                JSONObject().put("id", "a2").put("name", "Good").put("type", "OPEN_URL")
                    .put("urlTemplate", "https://example.com/?q={encoded}")
            )
        val json = JSONObject().put("text_actions_json", actions.toString()).toString()
        assertTrue(prefs.importFromJson(json))
        assertEquals(listOf("Good"), prefs.getTextActions().map { it.name })
    }
}
