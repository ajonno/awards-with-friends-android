package com.aamsco.awardswithfriends.util

/**
 * Numeric, dot-separated version comparison shared by the force-update gate.
 *
 * Rules (see FORCE_UPDATE.md in the web repo):
 *  - split on '.', parse each part as an Int, right-pad the shorter list with zeros
 *  - "1.4" == "1.4.0", "1.10.0" > "1.9.3"
 *  - anything that does not parse is treated as up to date (never lock users out on bad data)
 */
object AppVersionComparator {

    /** True when [current] is strictly older than [minimum]. False on any parse failure. */
    fun isOlder(current: String, minimum: String): Boolean {
        val a = parts(current) ?: return false
        val b = parts(minimum) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x < y
        }
        return false
    }

    /**
     * Drops a pre-release / build-metadata suffix so flavoured version names still compare.
     * "1.4.0-dev" -> "1.4.0", "1.4.0+7" -> "1.4.0", "1.4.0" -> "1.4.0".
     */
    fun stripSuffix(version: String): String =
        version.trim().takeWhile { it != '-' && it != '+' }

    private fun parts(version: String): List<Int>? {
        val trimmed = version.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.split('.').map { it.toIntOrNull() ?: return null }
    }
}
