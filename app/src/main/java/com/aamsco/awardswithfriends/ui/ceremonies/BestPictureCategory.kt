package com.aamsco.awardswithfriends.ui.ceremonies

import java.util.Locale

/**
 * Decides whether a category is a ceremony's top film award ("Best Picture" or its equivalent).
 * Its posters get a larger, centred trailer button. Matches the iOS `BestPictureCategory`.
 */
object BestPictureCategory {
    /** Every dash character that [normalized] turns into an ASCII hyphen. */
    private val DASHES: Set<Char> = setOf('‐', '‑', '‒', '–', '—', '―', '−')

    /** Category names that count as the top film award, matched after [normalized]. */
    val NAMES: List<String> = listOf(
        "Best Picture",
        "Best Motion Picture – Drama",
        "Best Motion Picture – Musical or Comedy",
        "Best Film",
    )

    /** The normalised form of each entry in [NAMES], built once for membership checks. */
    private val normalizedNames: Set<String> = NAMES.map { normalized(it) }.toSet()

    /** True when [categoryName] is one of [NAMES], ignoring case, extra whitespace and the kind of dash. */
    fun matches(categoryName: String): Boolean = normalized(categoryName) in normalizedNames

    /** The comparison form of a name: dashes unified, spaced and lowercased. */
    fun normalized(name: String): String {
        // Step 1: each dash character becomes an ASCII hyphen.
        val unified = buildString {
            for (c in name) append(if (c in DASHES) '-' else c)
        }
        // Step 2: every hyphen gets a space on each side.
        val spaced = unified.replace("-", " - ")
        // Step 3: split on whitespace (including Unicode spaces), drop empty pieces, join with a single space.
        val words = spaced.split(Regex("[\\s\\p{Z}]+")).filter { it.isNotEmpty() }
        // Step 4: lowercase.
        return words.joinToString(" ").lowercase(Locale.ROOT)
    }
}
