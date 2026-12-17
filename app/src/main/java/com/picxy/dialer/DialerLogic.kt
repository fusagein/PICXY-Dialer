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

object DialerFormat {
    /**
     * Pretty-print dialer input. USSD/service codes (*#) stay untouched.
     * National 10–11 digits → "912 345 6789" / "0xxx xxx xxxx";
     * "+cc" → "+cc 4-3-…"; otherwise groups of 3 from the left.
     */
    fun formatNumber(raw: String): String {
        if (raw.isEmpty()) return ""
        if (raw.any { it == '*' || it == '#' }) return raw
        val plus = raw.startsWith("+")
        val d = raw.filter { it.isDigit() }
        if (d.isEmpty()) return raw
        if (plus) {
            val ccLen = when {
                d.length >= 11 -> 3
                d.length >= 9 -> 2
                else -> 1
            }
            val cc = d.take(ccLen)
            val rest = d.drop(ccLen)
            val parts = mutableListOf<String>()
            var i = 0
            while (i < rest.length) {
                val size = if (i == 0) 4 else 3
                parts += rest.substring(i, minOf(i + size, rest.length))
                i += size
            }
            return "+" + cc + parts.joinToString(" ", " ")
        }
        if (d.length > 10) {
            val body = d.drop(1) // trunk 0
            if (body.length >= 9) {
                return "0" + body.take(3) + " " + body.drop(3).take(3) + " " + body.drop(6)
            }
        }
        // 3-3-rest grouping: "9123456789" → "912 345 6789", "12345" → "123 45"
        if (d.length <= 3) return d
        val head = d.take(3)
        val rem = d.drop(3)
        return if (rem.length <= 3) "$head $rem" else "$head ${rem.take(3)} ${rem.drop(3)}"
    }
}
