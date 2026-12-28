package com.imi.smartedge.sidebar.panel

/**
 * The comma-delimited list format PanelPreferences uses for its stored
 * lists (panel apps, game apps, whitelist, issued shortcut IDs).
 *
 * Moved out of PanelPreferences unchanged so the facades can share it.
 * The two bytes the format reserves ('\' and ',') are escaped on write and
 * restored on read; [split] honours the backslash so only un-escaped commas
 * separate tokens.
 */
internal object DelimitedList {
    const val DELIMITER = ","

    fun encode(s: String) = s.replace("\\", "\\\\").replace(",", "\\,")

    fun decode(s: String) = s.replace("\\,", ",").replace("\\\\", "\\")

    fun split(raw: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var esc = false
        for (c in raw) {
            if (esc) { sb.append(c); esc = false }
            else when (c) {
                '\\' -> { sb.append(c); esc = true }
                ','  -> { tokens += sb.toString(); sb.clear() }
                else -> sb.append(c)
            }
        }
        tokens += sb.toString()
        return tokens
    }
}
