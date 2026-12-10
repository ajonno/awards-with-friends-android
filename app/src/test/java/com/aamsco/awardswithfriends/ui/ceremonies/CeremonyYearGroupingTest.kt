package com.aamsco.awardswithfriends.ui.ceremonies

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone

class CeremonyYearGroupingTest {

    private data class Item(val name: String, val date: Instant?, val year: String?)

    // Named sample ceremonies from the shared test table. All are dated, so year is null.
    private val a = Item("A", utc(2027, 3, 14), null)
    private val b = Item("B", utc(2027, 1, 10), null)
    private val c = Item("C", utc(2026, 3, 15), null)
    private val d = Item("D", utc(2026, 1, 11), null)
    private val e = Item("E", utc(2025, 3, 2), null)
    private val f = Item("F", utc(2024, 3, 10), null)

    // X from case 6, the upcoming ceremony.
    private val x = Item("X", utc(2026, 9, 20), null)

    // ---- helpers ----

    private fun utc(y: Int, m: Int, d: Int): Instant =
        LocalDate.of(y, m, d).atStartOfDay(ZoneOffset.UTC).toInstant()

    private fun day(y: Int, m: Int, d: Int): LocalDate = LocalDate.of(y, m, d)

    private fun undated(year: String?): Item = Item("undated", null, year)

    private fun sections(items: List<Item>, today: LocalDate): CeremonyYearSections<Item> =
        CeremonyYearGrouping.sections(items, today, { it.date }, { it.year })

    private fun CeremonyYearSections<Item>.currentNames(): List<String> =
        current.map { it.name }

    private fun CeremonyYearSections<Item>.previousYears(): List<Int> =
        previous.map { it.year }

    private fun CeremonyYearSections<Item>.previousNames(): List<List<String>> =
        previous.map { group -> group.items.map { it.name } }

    /** Runs [block] with the JVM default time zone set to [zoneId], then restores the original. */
    private fun withDefaultTimeZone(zoneId: String, block: () -> Unit) {
        val original = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(zoneId))
        try {
            block()
        } finally {
            TimeZone.setDefault(original)
        }
    }

    // ---- 1. season year ----

    @Test
    fun `season year is this year before 1 July`() {
        assertEquals(2026, CeremonyYearGrouping.currentSeasonYear(day(2026, 6, 30)))
    }

    @Test
    fun `season year is next year from 1 July`() {
        assertEquals(2027, CeremonyYearGrouping.currentSeasonYear(day(2026, 7, 1)))
    }

    @Test
    fun `season year is next year in December`() {
        assertEquals(2027, CeremonyYearGrouping.currentSeasonYear(day(2026, 12, 10)))
    }

    @Test
    fun `season year in early January is that year`() {
        assertEquals(2027, CeremonyYearGrouping.currentSeasonYear(day(2027, 1, 1)))
    }

    // ---- 2. basic split ----

    @Test
    fun `basic split keeps this season flat`() {
        val result = sections(listOf(a, b, c, d, e, f), day(2026, 12, 10))
        assertEquals(listOf("A", "B"), result.currentNames())
        assertEquals(listOf(2026, 2025, 2024), result.previousYears())
        assertEquals(listOf(listOf("C", "D"), listOf("E"), listOf("F")), result.previousNames())
        assertEquals(2027, result.currentSeasonYear)
    }

    // ---- 3. order ----

    @Test
    fun `input order is kept inside a year group`() {
        val result = sections(listOf(d, c), day(2026, 12, 10))
        assertEquals(listOf(2026), result.previousYears())
        assertEquals(listOf(listOf("D", "C")), result.previousNames())
    }

    @Test
    fun `previous years are newest first whatever the input order`() {
        val result = sections(listOf(f, c, e), day(2026, 12, 10))
        assertEquals(listOf(2026, 2025, 2024), result.previousYears())
        assertEquals(listOf(listOf("C"), listOf("E"), listOf("F")), result.previousNames())
    }

    // ---- 4. before switch-over ----

    @Test
    fun `before 1 July the current year is still this season`() {
        val result = sections(listOf(c, e), day(2026, 6, 30))
        assertEquals(listOf("C"), result.currentNames())
        assertEquals(listOf(2025), result.previousYears())
        assertEquals(listOf(listOf("E")), result.previousNames())
    }

    // ---- 5. on switch-over day ----

    @Test
    fun `on 1 July the current year closes and next year opens`() {
        val result = sections(listOf(c, e), day(2026, 7, 1))
        assertEquals(emptyList<String>(), result.currentNames())
        assertEquals(listOf(2026, 2025), result.previousYears())
        assertEquals(listOf(listOf("C"), listOf("E")), result.previousNames())
    }

    // ---- 6. upcoming keeps its year open ----

    @Test
    fun `upcoming ceremony opens its whole year`() {
        val result = sections(listOf(x, c), day(2026, 8, 1))
        assertEquals(listOf("X", "C"), result.currentNames())
        assertEquals(emptyList<Int>(), result.previousYears())
    }

    @Test
    fun `ceremony on today counts as upcoming`() {
        val result = sections(listOf(x, c), day(2026, 9, 20))
        assertEquals(listOf("X", "C"), result.currentNames())
        assertEquals(emptyList<Int>(), result.previousYears())
    }

    @Test
    fun `ceremony the day before today is not upcoming and its year closes`() {
        val result = sections(listOf(x, c), day(2026, 9, 21))
        assertEquals(emptyList<String>(), result.currentNames())
        assertEquals(listOf(2026), result.previousYears())
        assertEquals(listOf(listOf("X", "C")), result.previousNames())
    }

    // ---- 7. no date, fallback to year string ----

    @Test
    fun `undated ceremony with year 2026 goes to previous 2026`() {
        val result = sections(listOf(undated("2026")), day(2026, 12, 10))
        assertEquals(listOf(2026), result.previousYears())
        assertEquals(listOf(listOf("undated")), result.previousNames())
        assertEquals(emptyList<String>(), result.currentNames())
    }

    @Test
    fun `undated ceremony with year 2027 is current`() {
        val result = sections(listOf(undated("2027")), day(2026, 12, 10))
        assertEquals(listOf("undated"), result.currentNames())
        assertEquals(emptyList<Int>(), result.previousYears())
    }

    @Test
    fun `undated ceremony with padded year 2025 goes to previous 2025`() {
        val result = sections(listOf(undated(" 2025 ")), day(2026, 12, 10))
        assertEquals(listOf(2025), result.previousYears())
        assertEquals(listOf(listOf("undated")), result.previousNames())
    }

    @Test
    fun `undated ceremony with non numeric year stays current`() {
        val result = sections(listOf(undated("abc")), day(2026, 12, 10))
        assertEquals(listOf("undated"), result.currentNames())
        assertEquals(emptyList<Int>(), result.previousYears())
    }

    @Test
    fun `undated ceremony with empty year stays current`() {
        val result = sections(listOf(undated("")), day(2026, 12, 10))
        assertEquals(listOf("undated"), result.currentNames())
        assertEquals(emptyList<Int>(), result.previousYears())
    }

    @Test
    fun `undated ceremony with null year stays current`() {
        val result = sections(listOf(undated(null)), day(2026, 12, 10))
        assertEquals(listOf("undated"), result.currentNames())
        assertEquals(emptyList<Int>(), result.previousYears())
    }

    // ---- 8. device behind UTC ----

    @Test
    fun `ceremony date is read in UTC so a New Year ceremony stays in its own year`() {
        val newYear = Item("newYear", Instant.parse("2027-01-01T00:00:00Z"), null)
        val result = sections(listOf(newYear), LocalDate.of(2027, 8, 1))
        assertEquals(listOf(2027), result.previousYears())
        assertEquals(listOf(listOf("newYear")), result.previousNames())
    }

    // ---- 9. empty input ----

    @Test
    fun `empty input gives the season year with no sections`() {
        val result = sections(emptyList(), day(2026, 12, 10))
        assertEquals(2027, result.currentSeasonYear)
        assertEquals(emptyList<Item>(), result.current)
        assertEquals(emptyList<CeremonyYearGroup<Item>>(), result.previous)
    }

    // ---- 10. only past years ----

    @Test
    fun `only past years gives no current ceremonies`() {
        val result = sections(listOf(c, d), day(2026, 12, 10))
        assertEquals(emptyList<String>(), result.currentNames())
        assertEquals(listOf(2026), result.previousYears())
        assertEquals(listOf(listOf("C", "D")), result.previousNames())
    }

    // ---- 11. a later year beyond the season ----

    @Test
    fun `year beyond the season is current`() {
        val later = Item("later", utc(2028, 2, 1), null)
        val result = sections(listOf(later), day(2026, 12, 10))
        assertEquals(listOf("later"), result.currentNames())
        assertEquals(emptyList<Int>(), result.previousYears())
    }

    // ---- 12. toggling expanded years (Android only) ----

    @Test
    fun `toggling a closed year adds it`() {
        assertEquals(setOf(2026), CeremonyYearGrouping.toggled(emptySet(), 2026))
    }

    @Test
    fun `toggling an expanded year removes it`() {
        assertEquals(emptySet<Int>(), CeremonyYearGrouping.toggled(setOf(2026), 2026))
    }

    @Test
    fun `toggling keeps other expanded years`() {
        assertEquals(setOf(2025, 2026), CeremonyYearGrouping.toggled(setOf(2025), 2026))
    }

    @Test
    fun `toggled does not change the argument set`() {
        val expanded = mutableSetOf(2025)
        CeremonyYearGrouping.toggled(expanded, 2026)
        assertEquals(setOf(2025), expanded)
    }

    // ---- constants ----

    @Test
    fun `switch over month is July`() {
        assertEquals(7, CeremonyYearGrouping.SWITCH_OVER_MONTH)
    }

    // ---- device time zone behind UTC ----

    @Test
    fun `ceremony day is read in UTC when the device is behind UTC`() {
        // x is 2026-09-20 00:00 UTC, the evening of 19 Sept in New York. Read in UTC it is today.
        withDefaultTimeZone("America/New_York") {
            val result = sections(listOf(x, c), day(2026, 9, 20))
            assertEquals(listOf("X", "C"), result.currentNames())
            assertEquals(emptyList<Int>(), result.previousYears())
        }
    }

    @Test
    fun `new year ceremony keeps its year when the device is behind UTC`() {
        withDefaultTimeZone("America/New_York") {
            val newYear = Item("newYear", Instant.parse("2027-01-01T00:00:00Z"), null)
            val result = sections(listOf(newYear), day(2027, 8, 1))
            assertEquals(listOf(2027), result.previousYears())
            assertEquals(listOf(listOf("newYear")), result.previousNames())
        }
    }
}
