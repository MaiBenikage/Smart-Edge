package com.imi.smartedge.sidebar.panel

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * The user-added sidebar items (intents and URLs) and the re-sync of the
 * pinned list's order after a drag-reorder.
 *
 * Moved out of PanelPreferences unchanged. It reads and writes the same
 * `side_panel_prefs` file through the [SharedPreferences] it is given, under
 * the same key, so stored data and the backup are unaffected. The key name
 * and the shared lock stay in PanelPreferences, because export, import,
 * reset and FloatingPanelService use them too.
 */
internal class CustomItemsStore(
    private val prefs: SharedPreferences,
    private val panelApps: PanelAppsStore
) {

    /**
     * Read the persisted list of [CustomItem]s in insertion order.
     * Returns an empty list if the pref is missing, blank, or malformed.
     */
    fun getItems(): List<CustomItem> {
        val raw = prefs.getString(PanelPreferences.KEY_CUSTOM_ITEMS, null) ?: return emptyList()
        return CustomItemJson.decode(raw)
    }

    /**
     * Atomically overwrite the custom items list.
     * The list order is preserved as the user-specified display order.
     */
    fun setItems(items: List<CustomItem>) {
        prefs.edit { putString(PanelPreferences.KEY_CUSTOM_ITEMS, CustomItemJson.encode(items)) }
    }

    /** Add a new custom item. Caller is responsible for also adding the corresponding
     *  `smartedge.custom.<id>` identifier to the panel via [PanelAppsStore.add].
     *
     *  Audit U3: validate that [item] id looks like an asset-safe identifier before
     *  persisting it. Picker-generated ids are [java.util.UUID.randomUUID] (36 chars
     *  with hyphens); reject anything else so a corrupt SharedPreferences blob or a
     *  future caller bug can't smuggle arbitrary bytes into the sidebar identifiers
     *  that show up in AppInfo lookups. */
    fun add(item: CustomItem) {
        if (!CustomItemJson.UUID_PATTERN.matches(item.id)) return
        // Read-modify-write under the shared lock (like setPanelApps):
        // the picker and an import can otherwise interleave and lose one.
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
            val current = getItems().toMutableList()
            // Defensive: de-duplicate by id, then append.
            current.removeAll { it.id == item.id }
            current.add(item)
            setItems(current)
        }
    }

    /** Replace an existing custom item in-place (matched by id).
     * Returns false instead of silently dropping the edit when the id is
     * not a valid UUID or no such item exists (previously it fell back to
     * addCustomItem, which silently rejects non-UUID ids). */
    fun update(item: CustomItem): Boolean {
        if (!CustomItemJson.UUID_PATTERN.matches(item.id)) return false
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
            val current = getItems().toMutableList()
            val idx = current.indexOfFirst { it.id == item.id }
            if (idx < 0) return false
            current[idx] = item
            setItems(current)
            return true
        }
    }

    /** Remove a custom item by id. Returns the removed item, or null if not found. */
    fun remove(id: String): CustomItem? {
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
            val current = getItems().toMutableList()
            val idx = current.indexOfFirst { it.id == id }
            if (idx < 0) return null
            val removed = current.removeAt(idx)
            setItems(current)
            return removed
        }
    }

    /** Reorder the list of custom items (must contain the same ids). */
    fun reorder(items: List<CustomItem>) {
        setItems(items)
    }

    /**
     * Audit L3 — after a custom-item reorder via the picker's drag handle,
     * `PanelPreferences.KEY_CUSTOM_ITEMS` is updated, but the sidebar order is governed by
     * `KEY_PANEL_APPS` and was completely unaware of the new positions.
     * The user reorders in the URLS tab, taps the sidebar, and sees the
     * pre-drag order — a silent UX bug.
     *
     * Strategy: rebuild `KEY_PANEL_APPS` keeping every non-custom entry in
     * its existing relative position, then append the custom entries in
     * the new drag order. Newly added items not yet pinned to the sidebar
     * are intentionally skipped — they aren't in the sidebar yet, so
     * they have nothing to reorder. Items removed from the custom list
     * also fall out cleanly because their `smartedge.custom.<id>` ids
     * are no longer in `customItems`.
     */
    fun resyncPanelAppsOrder(customItems: List<CustomItem>) {
        // The read (getPanelApps) and the write (setPanelApps) must be one
        // atomic step, or a concurrent panel edit between them is clobbered.
        synchronized(PanelPreferences.PANEL_APPS_LOCK) {
        val current = panelApps.getApps().toMutableList()
        val customIdsInSidebar = current.filter { it.startsWith(PanelPreferences.CUSTOM_ID_PREFIX) }.toSet()
        val orderedCustom = customItems.mapNotNull { item ->
            val id = PanelPreferences.CUSTOM_ID_PREFIX + item.id
            if (id in customIdsInSidebar) id else null
        }
        // Splice the newly ordered custom ids back into the slots the
        // custom items already occupy, instead of appending them at the
        // end: the old `nonCustom + orderedCustom` rebuild moved every
        // custom pin to the bottom of an interleaved sidebar (app, custom,
        // app) after any drag-reorder in the CUSTOM tab.
        val ordered = orderedCustom.toMutableList()
        val result = mutableListOf<String>()
        for (id in current) {
            if (id.startsWith(PanelPreferences.CUSTOM_ID_PREFIX)) {
                // Next custom id in the new order for this slot; keep an
                // orphaned pin (not in the custom list) rather than dropping it.
                result.add(ordered.removeFirstOrNull() ?: id)
            } else {
                result.add(id)
            }
        }
        // Any ordered ids not placed above (sidebar changed underneath)
        // go at the end rather than being dropped.
        result.addAll(ordered)
        // setPanelApps takes List<String> and handles dedup + delimiter join internally.
        panelApps.setApps(result)
        }
    }
}
