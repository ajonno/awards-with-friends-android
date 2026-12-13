package com.aamsco.awardswithfriends.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class CompetitionAwardGroupingTest {

    private data class Comp(val id: String, val event: String?, val year: String)

    // ---- fixtures ----

    private val today = day(2026, 12, 13)
    private val australia = Locale.forLanguageTag("en-AU")

    private val globes27 = AwardCeremony("c-globes-27", "ev-globes", "ev-globes", "2027", utc(2027, 1, 10), isHidden = false, isComplete = false)
    private val oscars27 = AwardCeremony("c-oscars-27", "ev-oscars", "ev-oscars", "2027", utc(2027, 3, 14), isHidden = false, isComplete = false)
    private val oscars26 = AwardCeremony("c-oscars-26", "ev-oscars", "ev-oscars", "2026", utc(2026, 3, 15), isHidden = false, isComplete = true)
    private val bafta27 = AwardCeremony("c-bafta-27", "ev-bafta", "ev-bafta", "2027", null, isHidden = false, isComplete = false)
    private val oscars27Hidden = AwardCeremony("c-oscars-27-hidden", "ev-oscars", "ev-oscars", "2027", utc(2027, 3, 20), isHidden = true, isComplete = false)
    private val allCeremonies = listOf(globes27, oscars27, oscars26, bafta27, oscars27Hidden)

    private val o27a = Comp("o27a", "ev-oscars", "2027")
    private val o27b = Comp("o27b", "ev-oscars", "2027")
    private val g27 = Comp("g27", "ev-globes", "2027")
    private val b27 = Comp("b27", "ev-bafta", "2027")
    private val o26 = Comp("o26", "ev-oscars", "2026")

    // ---- helpers ----

    private fun name(e: String?): String = when {
        e == null -> "Unknown Event"
        e == "ev-oscars" -> "Oscars"
        e == "ev-globes" -> "Golden Globes"
        e == "ev-bafta" -> "BAFTA"
        else -> e
    }

    private fun keyOf(c: Comp) = AwardKey.of(c.event, c.year)

    private fun utc(y: Int, m: Int, d: Int): Instant =
        LocalDate.of(y, m, d).atStartOfDay(ZoneOffset.UTC).toInstant()

    private fun day(y: Int, m: Int, d: Int): LocalDate = LocalDate.of(y, m, d)

    private fun fixtureChips() =
        CompetitionAwardGrouping.chips(listOf(o27a, g27, o27b, o26), { it.event }, ::name)

    private fun orderedGroups(): List<AwardGroup<Comp>> =
        CompetitionAwardGrouping.groups(listOf(o27a, b27, o26, g27, o27b), allCeremonies, today, ::keyOf, ::name)

    // ---- chips ----

    @Test
    fun chipsAllFirstThenAToZWithCounts() {
        val result = CompetitionAwardGrouping.chips(listOf(o27a, g27, o27b, o26), { it.event }, ::name)
        assertEquals(
            listOf(
                AwardChip(AwardFilter.All, "All", 4),
                AwardChip(AwardFilter.Event("ev-globes"), "Golden Globes", 1),
                AwardChip(AwardFilter.Event("ev-oscars"), "Oscars", 3),
            ),
            result,
        )
    }

    @Test
    fun chipsHiddenWithOnlyOneAward() {
        assertTrue(CompetitionAwardGrouping.chips(listOf(o27a, o26), { it.event }, ::name).isEmpty())
        assertTrue(CompetitionAwardGrouping.chips(emptyList<Comp>(), { it.event }, ::name).isEmpty())
    }

    @Test
    fun chipsIncludeUnknownEvent() {
        val result = CompetitionAwardGrouping.chips(listOf(o27a, Comp("x", null, "2027")), { it.event }, ::name)
        assertEquals(
            listOf(
                AwardChip(AwardFilter.All, "All", 2),
                AwardChip(AwardFilter.Event("ev-oscars"), "Oscars", 1),
                AwardChip(AwardFilter.Event(null), "Unknown Event", 1),
            ),
            result,
        )
    }

    @Test
    fun chipAccessibilityLabels() {
        assertEquals("All, 4 competitions", AwardChip(AwardFilter.All, "All", 4).accessibilityLabel)
        assertEquals(
            "Golden Globes, 1 competition",
            AwardChip(AwardFilter.Event("ev-globes"), "Golden Globes", 1).accessibilityLabel,
        )
    }

    @Test
    fun effectiveFilter() {
        val chipList = fixtureChips()
        assertEquals(
            AwardFilter.Event("ev-oscars"),
            CompetitionAwardGrouping.effectiveFilter(AwardFilter.Event("ev-oscars"), chipList),
        )
        assertEquals(
            AwardFilter.All,
            CompetitionAwardGrouping.effectiveFilter(AwardFilter.Event("ev-bafta"), chipList),
        )
        assertEquals(AwardFilter.All, CompetitionAwardGrouping.effectiveFilter(AwardFilter.All, chipList))
        assertEquals(
            AwardFilter.All,
            CompetitionAwardGrouping.effectiveFilter(AwardFilter.Event("ev-oscars"), emptyList<AwardChip>()),
        )
    }

    @Test
    fun filterKeepsOrder() {
        val items = listOf(o27a, g27, o27b, o26)
        assertEquals(items, CompetitionAwardGrouping.filter(items, AwardFilter.All) { it.event })
        assertEquals(
            listOf(o27a, o27b, o26),
            CompetitionAwardGrouping.filter(items, AwardFilter.Event("ev-oscars")) { it.event },
        )
        assertTrue(CompetitionAwardGrouping.filter(items, AwardFilter.Event(null)) { it.event }.isEmpty())
    }

    // ---- ceremony matching ----

    @Test
    fun ceremonyMatchSkipsHiddenAndTrimsYear() {
        assertEquals(
            oscars27,
            CompetitionAwardGrouping.ceremonyFor(AwardKey.of("ev-oscars", " 2027 "), allCeremonies),
        )
    }

    @Test
    fun ceremonyMatchNullEventOrMissing() {
        assertNull(CompetitionAwardGrouping.ceremonyFor(AwardKey.of(null, "2027"), allCeremonies))
        assertNull(CompetitionAwardGrouping.ceremonyFor(AwardKey.of("ev-emmys", "2027"), allCeremonies))
    }

    @Test
    fun ceremonyMatchLatestDateWinsAndDatedBeatsUndated() {
        val a = AwardCeremony("a", "ev-x", "ev-x", "2027", utc(2027, 2, 1), isHidden = false, isComplete = false)
        val b = AwardCeremony("b", "ev-x", "ev-x", "2027", utc(2027, 2, 5), isHidden = false, isComplete = false)
        val c = AwardCeremony("c", "ev-x", "ev-x", "2027", null, isHidden = false, isComplete = false)
        val key = AwardKey.of("ev-x", "2027")
        assertEquals("b", CompetitionAwardGrouping.ceremonyFor(key, listOf(a, b, c))?.id)
        assertEquals("a", CompetitionAwardGrouping.ceremonyFor(key, listOf(c, a))?.id)
    }

    // ---- groups ----

    @Test
    fun groupsOrderUpcomingThenUndatedThenPast() {
        val groups = orderedGroups()
        assertEquals(
            listOf("Golden Globes 2027", "Oscars 2027", "BAFTA 2027", "Oscars 2026"),
            groups.map { it.title },
        )
        assertEquals(listOf(o27a, o27b), groups[1].items)
        assertEquals(oscars27, groups[1].ceremony)
        assertEquals(bafta27, groups[2].ceremony)
    }

    @Test
    fun groupsPastNewestFirst() {
        val globes26 = AwardCeremony("c-globes-26", "ev-globes", "ev-globes", "2026", utc(2026, 1, 11), isHidden = false, isComplete = true)
        val groups = CompetitionAwardGrouping.groups(
            listOf(Comp("g26", "ev-globes", "2026"), o26),
            allCeremonies + globes26,
            today,
            ::keyOf,
            ::name,
        )
        assertEquals(listOf("Oscars 2026", "Golden Globes 2026"), groups.map { it.title })
    }

    @Test
    fun groupsTodayCountsAsUpcomingAndTiesByName() {
        val t1 = AwardCeremony("t1", "ev-bafta", "ev-bafta", "2026", utc(2026, 12, 13), isHidden = false, isComplete = false)
        val t2 = AwardCeremony("t2", "ev-globes", "ev-globes", "2026", utc(2026, 12, 13), isHidden = false, isComplete = false)
        val t3 = AwardCeremony("t3", "ev-oscars", "ev-oscars", "2026", utc(2026, 12, 20), isHidden = false, isComplete = false)
        val groups = CompetitionAwardGrouping.groups(
            listOf(
                Comp("o", "ev-oscars", "2026"),
                Comp("g", "ev-globes", "2026"),
                Comp("b", "ev-bafta", "2026"),
            ),
            listOf(t1, t2, t3),
            today,
            ::keyOf,
            ::name,
        )
        assertEquals(listOf("BAFTA 2026", "Golden Globes 2026", "Oscars 2026"), groups.map { it.title })
    }

    @Test
    fun groupWithoutCeremonyIsUndated() {
        val groups = CompetitionAwardGrouping.groups(
            listOf(Comp("e", "ev-emmys", "2027"), o27a),
            allCeremonies,
            today,
            ::keyOf,
            ::name,
        )
        assertEquals(listOf("Oscars 2027", "ev-emmys 2027"), groups.map { it.title })
        assertNull(groups[1].ceremony)
    }

    @Test
    fun sectionsSplitThisSeasonAndPrevious() {
        val result = CompetitionAwardGrouping.sections(orderedGroups(), today)
        assertEquals(2027, result.currentSeasonYear)
        assertEquals(
            listOf("Golden Globes 2027", "Oscars 2027", "BAFTA 2027"),
            result.current.map { it.title },
        )
        assertEquals(1, result.previous.size)
        assertEquals(2026, result.previous[0].year)
        assertEquals(listOf("Oscars 2026"), result.previous[0].items.map { it.title })
    }

    @Test
    fun groupTitle() {
        val withYear = AwardGroup(AwardKey.of("ev-oscars", "2027"), "Oscars", null, emptyList<Comp>())
        assertEquals("Oscars 2027", withYear.title)
        val noYear = AwardGroup(AwardKey.of("ev-oscars", ""), "Oscars", null, emptyList<Comp>())
        assertEquals("Oscars", noYear.title)
    }

    // ---- countdown and dates ----

    @Test
    fun daysUntil() {
        assertEquals(28, CompetitionAwardGrouping.daysUntil(utc(2027, 1, 10), today))
        assertEquals(0, CompetitionAwardGrouping.daysUntil(utc(2026, 12, 13), today))
        assertEquals(-1, CompetitionAwardGrouping.daysUntil(utc(2026, 12, 12), today))
        assertEquals(
            0,
            CompetitionAwardGrouping.daysUntil(Instant.parse("2026-12-14T23:30:00Z"), day(2026, 12, 14)),
        )
    }

    @Test
    fun countdownText() {
        assertEquals("Today", CompetitionAwardGrouping.countdownText(0))
        assertEquals("Tomorrow", CompetitionAwardGrouping.countdownText(1))
        assertEquals("in 2 days", CompetitionAwardGrouping.countdownText(2))
        assertEquals("in 13 days", CompetitionAwardGrouping.countdownText(13))
        assertEquals("in 2 weeks", CompetitionAwardGrouping.countdownText(14))
        assertEquals("in 2 weeks", CompetitionAwardGrouping.countdownText(20))
        assertEquals("in 3 weeks", CompetitionAwardGrouping.countdownText(21))
        assertEquals("in 8 weeks", CompetitionAwardGrouping.countdownText(62))
        assertEquals("in 2 months", CompetitionAwardGrouping.countdownText(63))
        assertEquals("in 3 months", CompetitionAwardGrouping.countdownText(91))
        assertNull(CompetitionAwardGrouping.countdownText(-1))
    }

    @Test
    fun dateTextIsUTCAndFixedPattern() {
        assertEquals("Sun 14 Mar", CompetitionAwardGrouping.dateText(utc(2027, 3, 14), australia))
        assertEquals("Sun 14 Mar", CompetitionAwardGrouping.dateText(utc(2027, 3, 14), Locale.US))
        assertEquals(
            "Sun 14 Mar",
            CompetitionAwardGrouping.dateText(Instant.parse("2027-03-14T23:30:00Z"), Locale.US),
        )
    }

    @Test
    fun subtitles() {
        assertEquals("Sun 10 Jan · in 4 weeks", CompetitionAwardGrouping.subtitle(globes27, today, australia))
        assertEquals("Sun 14 Mar · in 3 months", CompetitionAwardGrouping.subtitle(oscars27, today, australia))
        assertEquals("Sun 15 Mar", CompetitionAwardGrouping.subtitle(oscars26, today, australia))
        assertNull(CompetitionAwardGrouping.subtitle(bafta27, today, australia))
        assertNull(CompetitionAwardGrouping.subtitle(null, today, australia))
    }

    @Test
    fun subtitleOnTheDay() {
        val onTheDay = AwardCeremony("today", "ev-x", "ev-x", "2026", utc(2026, 12, 13), isHidden = false, isComplete = false)
        assertEquals("Sun 13 Dec · Today", CompetitionAwardGrouping.subtitle(onTheDay, today, australia))
    }

    // ---- links ----

    @Test
    fun linkKinds() {
        assertEquals(AwardLink.NONE, CompetitionAwardGrouping.link(null, false, today))
        assertEquals(AwardLink.NONE, CompetitionAwardGrouping.link(oscars27, true, today))
        assertEquals(AwardLink.RESULTS, CompetitionAwardGrouping.link(oscars26, false, today))
        val past = AwardCeremony("p", "ev-x", "ev-x", "2026", utc(2026, 12, 1), isHidden = false, isComplete = false)
        assertEquals(AwardLink.RESULTS, CompetitionAwardGrouping.link(past, false, today))
        assertEquals(AwardLink.PICKS, CompetitionAwardGrouping.link(oscars27, false, today))
        assertEquals(AwardLink.PICKS, CompetitionAwardGrouping.link(bafta27, false, today))
        val onTheDay = AwardCeremony("today", "ev-x", "ev-x", "2026", utc(2026, 12, 13), isHidden = false, isComplete = false)
        assertEquals(AwardLink.PICKS, CompetitionAwardGrouping.link(onTheDay, false, today))
    }

    @Test
    fun pickedCount() {
        assertEquals(2, CompetitionAwardGrouping.pickedCount(listOf("a", "b", "c"), setOf("a", "c", "z")))
        assertEquals(0, CompetitionAwardGrouping.pickedCount(emptyList<String>(), emptySet<String>()))
    }

    @Test
    fun picksText() {
        assertEquals("Picks 9/27", CompetitionAwardGrouping.picksText(9, 27))
        assertEquals("Picks 0/24", CompetitionAwardGrouping.picksText(0, 24))
        assertEquals("Picks", CompetitionAwardGrouping.picksText(null, null))
        assertEquals("Picks", CompetitionAwardGrouping.picksText(0, 0))
        assertEquals("Picks", CompetitionAwardGrouping.picksText(5, null))
    }

    @Test
    fun linkAccessibilityLabels() {
        assertEquals(
            "Your picks for Oscars 2027: 9 of 27. Opens the ceremony.",
            CompetitionAwardGrouping.linkAccessibilityLabel(AwardLink.PICKS, 9, 27, "Oscars 2027"),
        )
        assertEquals(
            "Your picks for Oscars 2027. Opens the ceremony.",
            CompetitionAwardGrouping.linkAccessibilityLabel(AwardLink.PICKS, null, null, "Oscars 2027"),
        )
        assertEquals(
            "Results for Oscars 2026. Opens the ceremony.",
            CompetitionAwardGrouping.linkAccessibilityLabel(AwardLink.RESULTS, null, null, "Oscars 2026"),
        )
        assertEquals("", CompetitionAwardGrouping.linkAccessibilityLabel(AwardLink.NONE, null, null, "Oscars 2027"))
    }

    // ---- rows and counts ----

    @Test
    fun countsAndRowDetail() {
        assertEquals("1 competition", CompetitionAwardGrouping.competitionCountText(1))
        assertEquals("5 competitions", CompetitionAwardGrouping.competitionCountText(5))
        assertEquals("1 player · Yours", CompetitionAwardGrouping.rowDetail(1, true))
        assertEquals("12 players · Joined", CompetitionAwardGrouping.rowDetail(12, false))
        assertEquals("0 players · Yours", CompetitionAwardGrouping.rowDetail(0, true))
    }

    @Test
    fun inviteCodeText() {
        assertEquals("Code K7QW2P", CompetitionAwardGrouping.inviteCodeText("K7QW2P"))
        assertEquals(
            "Invite code K7QW2P. Opens copy and share.",
            CompetitionAwardGrouping.inviteCodeAccessibilityLabel("K7QW2P"),
        )
    }

    @Test
    fun emptySeasonText() {
        assertEquals("Nothing for 2027 yet", CompetitionAwardGrouping.emptySeasonTitle(2027, null))
        assertEquals(
            "No Oscars competitions for 2027 yet",
            CompetitionAwardGrouping.emptySeasonTitle(2027, "Oscars"),
        )
        assertEquals(
            "Create a competition or join one with an invite code.",
            CompetitionAwardGrouping.EMPTY_SEASON_MESSAGE,
        )
        assertEquals("Results", CompetitionAwardGrouping.RESULTS_TEXT)
        assertEquals("All", CompetitionAwardGrouping.ALL_CHIP_TITLE)
        assertEquals("Unknown Event", CompetitionAwardGrouping.UNKNOWN_EVENT_NAME)
    }

    // ---- status ----

    @Test
    fun statusKindReadsBackendStrings() {
        assertEquals(CompetitionStatusKind.ACTIVE, CompetitionAwardGrouping.statusKind("open"))
        assertEquals(CompetitionStatusKind.ACTIVE, CompetitionAwardGrouping.statusKind(""))
        assertEquals(CompetitionStatusKind.VOTING_CLOSED, CompetitionAwardGrouping.statusKind("locked"))
        assertEquals(CompetitionStatusKind.COMPLETED, CompetitionAwardGrouping.statusKind("complete"))
        assertEquals(CompetitionStatusKind.COMPLETED, CompetitionAwardGrouping.statusKind("completed"))
        assertEquals(CompetitionStatusKind.CLOSED, CompetitionAwardGrouping.statusKind("closed"))
        assertEquals(CompetitionStatusKind.INACTIVE, CompetitionAwardGrouping.statusKind("inactive"))
        assertEquals(CompetitionStatusKind.CLOSED, CompetitionAwardGrouping.statusKind(" Closed "))
        assertEquals(CompetitionStatusKind.ACTIVE, CompetitionAwardGrouping.statusKind("weird"))
    }

    @Test
    fun statusTexts() {
        assertEquals("Active", CompetitionAwardGrouping.statusText(CompetitionStatusKind.ACTIVE))
        assertEquals("Voting Closed", CompetitionAwardGrouping.statusText(CompetitionStatusKind.VOTING_CLOSED))
        assertEquals("Completed", CompetitionAwardGrouping.statusText(CompetitionStatusKind.COMPLETED))
        assertEquals("Closed", CompetitionAwardGrouping.statusText(CompetitionStatusKind.CLOSED))
        assertEquals("Inactive", CompetitionAwardGrouping.statusText(CompetitionStatusKind.INACTIVE))
    }
}
