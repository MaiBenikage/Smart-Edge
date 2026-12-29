package com.imi.smartedge.sidebar.panel

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * The set of home-screen shortcut IDs this install issued through
 * ToggleActivity's ACTION_CREATE_SHORTCUT flow. See
 * [PanelPreferences.issueShortcutId] for why the set exists.
 *
 * Moved out of PanelPreferences unchanged. It reads and writes the same
 * `side_panel_prefs` file through the [SharedPreferences] it is given, under
 * the same key, so stored data and the backup are unaffected.
 */
internal class ShortcutIdStore(private val prefs: SharedPreferences) {

    companion object {
        /**
         * Lock for the read-modify-write on the issued-shortcut-ID set. It is
         * shared by every instance (PanelPreferences is created freshly in
         * many places), exactly as it was inside PanelPreferences' companion.
         */
        private val lock = Any()

        private const val KEY_ISSUED_SHORTCUT_IDS = "issued_shortcut_ids"
    }

    fun issue(): String {
        val id = java.util.UUID.randomUUID().toString()
        synchronized(lock) {
            val ids = issued().toList().takeLast(63) + id
            prefs.edit { putString(KEY_ISSUED_SHORTCUT_IDS, ids.joinToString(DelimitedList.DELIMITER) { DelimitedList.encode(it) }) }
        }
        return id
    }

    fun isIssued(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        return issued().contains(id)
    }

    private fun issued(): Set<String> {
        val raw = prefs.getString(KEY_ISSUED_SHORTCUT_IDS, "") ?: ""
        if (raw.isBlank()) return emptySet()
        return DelimitedList.split(raw).filter { it.isNotBlank() }.map { DelimitedList.decode(it) }.toSet()
    }
}
