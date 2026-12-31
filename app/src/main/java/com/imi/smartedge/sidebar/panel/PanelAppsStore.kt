package com.imi.smartedge.sidebar.panel

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * The pinned sidebar list, its display labels and the first-run seeding flag.
 *
 * Moved out of PanelPreferences unchanged. It reads and writes the same
 * `side_panel_prefs` file through the [SharedPreferences] it is given, under
 * the same keys, so stored data and the backup are unaffected. The key
 * names and limits stay in PanelPreferences, because export, import and
 * reset use them too. The shared lock stays there as well: the text
 * actions and custom items take it, and FloatingPanelService uses it.
 */
internal class PanelAppsStore(private val prefs: SharedPreferences) {

    fun getApps(): List<String> {
        val raw = prefs.getString(PanelPreferences.KEY_PANEL_APPS, "") ?: ""
        return if (raw.isBlank()) emptyList()
        else DelimitedList.split(raw)
            .filter { it.isNotBlank() }
            .map { DelimitedList.decode(it) }
            .distinct()
    }

    fun setApps(identifiers: List<String>) {
        // Audit fix: read-modify-write on the panel list must be atomic
        // across PanelPreferences instances. Every caller (service,
        // picker, settings) creates its own instance, so an instance
        // lock would not protect anything; PanelPreferences.PANEL_APPS_LOCK is shared
        // (companion object) and synchronized() is re-entrant, so add/
        // remove calling setApps() under the same lock is safe.
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
            val unique = identifiers.filter { it.isNotBlank() }.distinct().take(PanelPreferences.MAX_PANEL_APPS)
            // Drop display labels for identifiers no longer pinned
            // (reorder / bulk replace / uninstall) — folded into the
            // same single edit as the list itself (was a second edit).
            var prunedLabels: String? = null
            val rawLabels = prefs.getString(PanelPreferences.KEY_PANEL_LABELS, null)
            if (!rawLabels.isNullOrBlank()) {
                try {
                    val obj = org.json.JSONObject(rawLabels)
                    val pinned = unique.toSet()
                    var changed = false
                    for (k in obj.keys().asSequence().toList()) {
                        if (k !in pinned) {
                            obj.remove(k)
                            changed = true
                        }
                    }
                    if (changed) prunedLabels = obj.toString()
                } catch (_: Exception) {}
            }
            prefs.edit {
                putString(PanelPreferences.KEY_PANEL_APPS, unique.joinToString(DelimitedList.DELIMITER) { DelimitedList.encode(it) })
                if (prunedLabels != null) putString(PanelPreferences.KEY_PANEL_LABELS, prunedLabels)
            }
        }
    }

    fun add(identifier: String): Boolean {
        if (identifier.isBlank()) return false
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
            val current = getApps().toMutableList()
            if (current.contains(identifier)) return true
            if (current.size >= PanelPreferences.MAX_PANEL_APPS) return false
            current.add(identifier)
            setApps(current)
            return true
        }
    }

    fun remove(identifier: String) {
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
            val current = getApps().toMutableList()
            current.remove(identifier)
            setApps(current)
        }
        // No separate removeLabel() call: setApps() already
        // prunes labels for unpinned ids in the same edit.
    }

    fun isIn(identifier: String): Boolean = getApps().contains(identifier)

    /**
     * Display labels for pinned intent:/activity/shortcut identifiers.
     * Re-resolving an intent URI via PackageManager often returns the *app*
     * label instead of the shortcut shortLabel the user selected in the picker.
     */
    fun label(identifier: String): String? {
        if (identifier.isBlank()) return null
        val raw = prefs.getString(PanelPreferences.KEY_PANEL_LABELS, null) ?: return null
        return try {
            val obj = org.json.JSONObject(raw)
            obj.optString(identifier, "").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * All pinned-item display labels in one JSON parse. Prefer this over
     * calling [label] in a loop (e.g.
     * `AppRepository.getAppsForIdentifiers`): the per-identifier version
     * re-parses the whole labels JSON for every identifier (O(n²)).
     */
    fun labels(): Map<String, String> {
        val raw = prefs.getString(PanelPreferences.KEY_PANEL_LABELS, null) ?: return emptyMap()
        return try {
            val obj = org.json.JSONObject(raw)
            val out = LinkedHashMap<String, String>()
            for (key in obj.keys()) {
                val value = obj.optString(key, "")
                if (value.isNotBlank()) out[key] = value
            }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun setLabel(identifier: String, label: String) {
        if (identifier.isBlank() || label.isBlank()) return
        setLabels(mapOf(identifier to label))
    }

    /**
     * Set several panel-item labels in one JSON parse + one edit. The
     * per-label [setLabel] re-parses the whole labels JSON per
     * call; the label backfill (which can fill many at once) uses this.
     * Held under [PanelPreferences.PANEL_APPS_LOCK] like [setApps]: the labels JSON is
     * a read-modify-write, and an unsynchronised write could interleave
     * with setApps() and lose updates or resurrect pruned labels.
     */
    fun setLabels(labels: Map<String, String>) {
        val valid = labels.filter { (id, label) -> id.isNotBlank() && label.isNotBlank() }
        if (valid.isEmpty()) return
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
            val raw = prefs.getString(PanelPreferences.KEY_PANEL_LABELS, null)
            val obj = try {
                if (raw.isNullOrBlank()) org.json.JSONObject() else org.json.JSONObject(raw)
            } catch (_: Exception) {
                org.json.JSONObject()
            }
            for ((id, label) in valid) obj.put(id, label)
            // Drop labels for identifiers no longer pinned (keep the ones just written).
            val pinned = getApps().toSet()
            val keys = obj.keys().asSequence().toList()
            for (k in keys) {
                if (k !in pinned && k !in valid.keys) obj.remove(k)
            }
            prefs.edit { putString(PanelPreferences.KEY_PANEL_LABELS, obj.toString()) }
        }
    }

    fun removeLabel(identifier: String) {
        if (identifier.isBlank()) return
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
            val raw = prefs.getString(PanelPreferences.KEY_PANEL_LABELS, null) ?: return
            try {
                val obj = org.json.JSONObject(raw)
                if (!obj.has(identifier)) return
                obj.remove(identifier)
                prefs.edit { putString(PanelPreferences.KEY_PANEL_LABELS, obj.toString()) }
            } catch (_: Exception) {}
        }
    }

    /**
     * Whether the first-run sidebar seeding has happened. The seed (top 5
     * apps) runs only once: without this, a user who deliberately unpins
     * everything gets 5 apps re-pinned on the next service start or
     * refresh, making an empty sidebar impossible.
     */
    var seeded: Boolean
        get() = prefs.getBoolean(PanelPreferences.KEY_PANEL_SEEDED, false)
        set(value) = prefs.edit { putBoolean(PanelPreferences.KEY_PANEL_SEEDED, value) }
}
