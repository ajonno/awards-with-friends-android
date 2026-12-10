package com.aamsco.awardswithfriends.ui.ceremonies

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** One earlier year on the Ceremonies screen, shown as a single collapsible card. */
data class CeremonyYearGroup<T>(val year: Int, val items: List<T>)

/** The Ceremonies list split for display: this season listed one by one, earlier years grouped. */
data class CeremonyYearSections<T>(
    /** The year whose ceremonies count as "this season". */
    val currentSeasonYear: Int,
    /** Ceremonies in open years (see rules), in input order. */
    val current: List<T>,
    /** Closed years, newest first; input order kept inside each year. */
    val previous: List<CeremonyYearGroup<T>>
)

/** Groups ceremonies by the year they are held for the Ceremonies screen. */
object CeremonyYearGrouping {
    /** Month (1–12) on whose first day next year's ceremonies become "this season". */
    const val SWITCH_OVER_MONTH = 7

    /** Today's year before 1 July, next year from 1 July. */
    fun currentSeasonYear(today: LocalDate): Int =
        if (today.monthValue < SWITCH_OVER_MONTH) today.year else today.year + 1

    /**
     * Splits [items] (already filtered and sorted) into this season and earlier years.
     * [dateOf] is the ceremony date (read in UTC); [fallbackYearOf] is its `year` string, used only
     * when the date is null.
     */
    fun <T> sections(
        items: List<T>,
        today: LocalDate,
        dateOf: (T) -> Instant?,
        fallbackYearOf: (T) -> String?
    ): CeremonyYearSections<T> {
        val seasonYear = currentSeasonYear(today)

        // Pass 1: the group year of each ceremony, and the years that hold an upcoming ceremony.
        val groupYears = ArrayList<Int?>(items.size)
        val yearsWithUpcoming = HashSet<Int>()
        for (item in items) {
            val date = dateOf(item)
            if (date != null) {
                val ceremonyDay = date.atZone(ZoneOffset.UTC).toLocalDate()
                groupYears.add(ceremonyDay.year)
                if (!ceremonyDay.isBefore(today)) {
                    yearsWithUpcoming.add(ceremonyDay.year)
                }
            } else {
                groupYears.add(fallbackYearOf(item)?.trim()?.toIntOrNull())
            }
        }

        // Pass 2: this season's ceremonies stay in input order; closed years are bucketed.
        val current = mutableListOf<T>()
        val buckets = LinkedHashMap<Int, MutableList<T>>()
        for (i in items.indices) {
            val item = items[i]
            val year = groupYears[i]
            if (year == null || year >= seasonYear || year in yearsWithUpcoming) {
                current.add(item)
            } else {
                buckets.getOrPut(year) { mutableListOf() }.add(item)
            }
        }

        val previous = buckets.keys
            .sortedDescending()
            .map { year -> CeremonyYearGroup(year, buckets.getValue(year).toList()) }

        return CeremonyYearSections(
            currentSeasonYear = seasonYear,
            current = current.toList(),
            previous = previous
        )
    }

    /** [expandedYears] with [year] added if absent, or removed if present. */
    fun toggled(expandedYears: Set<Int>, year: Int): Set<Int> =
        if (year in expandedYears) expandedYears - year else expandedYears + year
}
