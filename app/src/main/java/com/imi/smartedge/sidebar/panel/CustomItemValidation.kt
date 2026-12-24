package com.imi.smartedge.sidebar.panel

/**
 * Pure validation gate for user-created custom sidebar items (bare URLs
 * and raw `intent:#Intent;...` URIs).
 *
 * Extracted from `AppPickerPanelView` so it is unit-testable on the JVM
 * (see IsValidCustomTest) — the view delegates to [isValidCustom].
 * No Android dependency.
 *
 * The scheme allowlist (`intent:`, `http://`, `https://`) and the
 * length caps (title 64, content 2048) defend against an attacker
 * pasting a `file://` / `javascript:` URI into a custom item.
 */
object CustomItemValidation {

    /** Max custom-item title length. */
    const val MAX_TITLE_LEN = 64

    /** Max custom-item content length. */
    const val MAX_CONTENT_LEN = 2048

    /** URI schemes the content may use. Anything else is rejected on save. */
    val ALLOWED_SCHEMES = listOf("intent:", "http://", "https://")

    /**
     * Scheme + length validation for a custom URL/intent the user is editing.
     * Returns true if the inputs are acceptable to persist.
     *
     * `intent:` must be lowercase (see below); `http://` / `https://` are
     * matched case-insensitively with [java.util.Locale.ROOT].
     */
    fun isValidCustom(title: String, content: String): Boolean {
        if (title.isBlank()) return false
        if (content.isBlank()) return false
        if (title.length > MAX_TITLE_LEN) return false
        if (content.length > MAX_CONTENT_LEN) return false
        val trimmed = content.trim()
        // `intent:` is matched case-sensitively: the launch path only
        // recognises the lowercase prefix (startsWith("intent:")), so an
        // `INTENT:` item that passed validation could be saved but never
        // launch. http(s) schemes are matched case-insensitively (Locale.ROOT:
        // a Turkish-locale lowercase() turns "I" into a dotless i).
        if (trimmed.startsWith("intent:")) return true
        val s = trimmed.lowercase(java.util.Locale.ROOT)
        return s.startsWith("http://") || s.startsWith("https://")
    }
}
