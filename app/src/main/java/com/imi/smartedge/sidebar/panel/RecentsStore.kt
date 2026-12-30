package com.imi.smartedge.sidebar.panel

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * The "Recent apps" settings and runtime data: the on/off switch, the two
 * size limits, the launch history and the debounce state.
 *
 * Moved out of PanelPreferences unchanged. It reads and writes the same
 * `side_panel_prefs` file through the [SharedPreferences] it is given, under
 * the same keys, so stored data and the backup are unaffected. The key
 * names, defaults and ranges stay in PanelPreferences, because export,
 * import and reset use them too.
 */
internal class RecentsStore(private val prefs: SharedPreferences) {

    var enabled: Boolean
        get() = prefs.getBoolean(PanelPreferences.KEY_RECENT_ENABLED, PanelPreferences.DEFAULT_RECENT_ENABLED)
        set(value) = prefs.edit { putBoolean(PanelPreferences.KEY_RECENT_ENABLED, value) }

    var historySize: Int
        // One range everywhere (64..256): the getter/import used to allow
        // 1..1024 while recordLaunch enforced 64..256, so a stored 32 or
        // 1024 was shown one way and enforced another.
        get() = prefs.getInt(PanelPreferences.KEY_RECENT_HISTORY_SIZE, PanelPreferences.DEFAULT_RECENT_HISTORY_SIZE)
            .coerceIn(PanelPreferences.RANGE_RECENT_HISTORY_SIZE)
        set(value) = prefs.edit {
            putInt(PanelPreferences.KEY_RECENT_HISTORY_SIZE, value.coerceIn(PanelPreferences.RANGE_RECENT_HISTORY_SIZE))
        }

    var maxCount: Int
        get() = prefs.getInt(PanelPreferences.KEY_RECENT_MAX_COUNT, PanelPreferences.DEFAULT_RECENT_MAX_COUNT)
            .coerceIn(PanelPreferences.RANGE_RECENT_MAX_COUNT)
        set(value) = prefs.edit { putInt(PanelPreferences.KEY_RECENT_MAX_COUNT, value) }

    var historyJson: String
        get() = prefs.getString(PanelPreferences.KEY_RECENT_HISTORY, "[]") ?: "[]"
        set(value) = prefs.edit { putString(PanelPreferences.KEY_RECENT_HISTORY, value) }

    var lastPackage: String
        get() = prefs.getString(PanelPreferences.KEY_RECENT_LAST_PACKAGE, "") ?: ""
        set(value) = prefs.edit { putString(PanelPreferences.KEY_RECENT_LAST_PACKAGE, value) }

    var lastTime: Long
        get() = prefs.getLong(PanelPreferences.KEY_RECENT_LAST_TIME, 0L)
        set(value) = prefs.edit { putLong(PanelPreferences.KEY_RECENT_LAST_TIME, value) }

    var lastSource: String
        get() = prefs.getString(PanelPreferences.KEY_RECENT_LAST_SOURCE, "") ?: ""
        set(value) = prefs.edit { putString(PanelPreferences.KEY_RECENT_LAST_SOURCE, value) }

    /**
     * Persist a recorded launch atomically in a single SharedPreferences
     * edit: history JSON + last package/time/source together.
     */
    fun saveLaunch(history: List<String>, pkg: String, time: Long, source: String) {
        val arr = org.json.JSONArray()
        for (item in history) arr.put(item)
        prefs.edit {
            putString(PanelPreferences.KEY_RECENT_HISTORY, arr.toString())
            putString(PanelPreferences.KEY_RECENT_LAST_PACKAGE, pkg)
            putLong(PanelPreferences.KEY_RECENT_LAST_TIME, time)
            putString(PanelPreferences.KEY_RECENT_LAST_SOURCE, source)
        }
    }
}
