package com.picxy.dialer

/**
 * Pure dialer formatting & matching — no Android dependencies (unit-testable on JVM).
 */
object DialerLogic {

    /** "alice Smith" → "A"; blank → "?" */
    fun initials(name: String): String =
        name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    /** Call-log seconds → "1m 5s"; non-positive → "" (row hides the badge). */
    fun formatCallDuration(seconds: Long): String {
        if (seconds <= 0) return ""
        return "${seconds / 60}m ${seconds % 60}s"
    }

    /** Case-insensitive contact search across name and number; blank query matches all. */
    fun matchesQuery(query: String, name: String, number: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return name.contains(q, ignoreCase = true) || number.contains(q, ignoreCase = true)
    }
}
