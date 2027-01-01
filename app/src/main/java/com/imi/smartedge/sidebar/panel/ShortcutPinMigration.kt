package com.imi.smartedge.sidebar.panel

import android.content.Intent

/**
 * The rewrite step of the one-time shortcut pin migration, moved out of
 * AppRepository so it can run in a test without a live shortcut scan.
 * AppRepository keeps the guards and the scan; this takes the canonical
 * URIs the scan found and does the matching, the rewrite and the label
 * carry-over, exactly as before.
 */
internal object ShortcutPinMigration {

    sealed class Result {
        /** No stored pin is an intent: URI. The flag is set. */
        object NothingToMigrate : Result()

        /** The scan found nothing, maybe a transient failure. The flag stays unset. */
        object ScanEmpty : Result()

        /** The scan worked but no pin needed a rewrite. The flag is set. */
        object Unchanged : Result()

        /** [count] pins were rewritten and their labels carried over. The flag is set. */
        data class Rewritten(val count: Int) : Result()
    }

    /** [currentUris] holds one entry per live shortcut: its canonical intent URI, or null. */
    fun run(panelPrefs: PanelPreferences, currentUris: List<String?>): Result {
        val stored = panelPrefs.getPanelApps()
        val intentPins = stored.filter { it.startsWith("intent:") }
        if (intentPins.isEmpty()) {
            panelPrefs.shortcutPinsMigrated = true // nothing to migrate
            return Result.NothingToMigrate
        }
        // An empty scan may be a transient failure: leave the flag unset so
        // the next process start retries.
        if (currentUris.isEmpty()) return Result.ScanEmpty
        val rewrites = mutableMapOf<String, String>() // old URI -> canonical URI
        for (oldUri in intentPins) {
            val oldIntent = try {
                Intent.parseUri(oldUri, Intent.URI_INTENT_SCHEME)
            } catch (_: Exception) {
                continue
            }
            val matches = currentUris.filter { canonicalUri ->
                if (canonicalUri == null) return@filter false
                if (canonicalUri == oldUri) return@filter false // already canonical
                val canonical = try {
                    Intent.parseUri(canonicalUri, Intent.URI_INTENT_SCHEME)
                } catch (_: Exception) {
                    return@filter false
                }
                sameShortcutTarget(oldIntent, canonical)
            }
            if (matches.size == 1) {
                matches.single()?.let { rewrites[oldUri] = it }
            }
        }
        if (rewrites.isEmpty()) {
            panelPrefs.shortcutPinsMigrated = true // scan worked, nothing changed
            return Result.Unchanged
        }
        // Read the labels BEFORE setPanelApps: it prunes labels of ids
        // no longer pinned, so reading after the rewrite would find
        // the old keys already gone and carry nothing over.
        val labels = panelPrefs.getPanelItemLabels()
        val rewritten = stored.map { rewrites[it] ?: it }
        panelPrefs.setPanelApps(rewritten)
        // Carry display labels over to the new ids: setPanelApps
        // prunes labels of ids no longer pinned, so the old keys are
        // gone. Re-attach them under the new ids (setPanelItemLabels
        // keeps only labels of pinned ids, which these now are).
        val carried = rewrites.mapNotNull { (old, new) ->
            labels[old]?.let { new to it }
        }.toMap()
        if (carried.isNotEmpty()) panelPrefs.setPanelItemLabels(carried)
        panelPrefs.shortcutPinsMigrated = true
        return Result.Rewritten(rewrites.size)
    }

    /**
     * Whether two parsed intents plausibly address the same shortcut: same
     * action, data and component/package, and every category and extra the
     * canonical intent carries is also in the stored one. The pre-d7d4bca
     * parser leaked <categories>/<extra> from outside <intent> into the
     * launch intent, so a v1.5.5 pin's URI has the canonical parts PLUS
     * leaked ones — subset, not equality, is the match.
     */
    internal fun sameShortcutTarget(stored: android.content.Intent, canonical: android.content.Intent): Boolean {
        if (stored.action != canonical.action) return false
        if (stored.data != canonical.data) return false
        if (stored.component != canonical.component) return false
        val storedPkg = stored.component?.packageName ?: stored.`package`
        val canonicalPkg = canonical.component?.packageName ?: canonical.`package`
        if (storedPkg != canonicalPkg) return false
        val storedCategories = stored.categories ?: emptySet()
        val canonicalCategories = canonical.categories ?: emptySet()
        if (!storedCategories.containsAll(canonicalCategories)) return false
        val storedExtras = stored.extras
        val canonicalExtras = canonical.extras
        if (canonicalExtras != null) {
            if (storedExtras == null) return false
            for (key in canonicalExtras.keySet()) {
                if (storedExtras.get(key) != canonicalExtras.get(key)) return false
            }
        }
        return true
    }
}
