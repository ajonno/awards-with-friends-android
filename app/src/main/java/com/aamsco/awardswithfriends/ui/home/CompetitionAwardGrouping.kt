package com.aamsco.awardswithfriends.ui.home

import com.aamsco.awardswithfriends.ui.ceremonies.CeremonyYearGrouping
import com.aamsco.awardswithfriends.ui.ceremonies.CeremonyYearSections
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Which award a competition belongs to: its event type and ceremony year (trimmed). */
data class AwardKey(val event: String?, val year: String) {
    companion object {
        /** Builds a key with the year trimmed of whitespace. */
        fun of(event: String?, year: String): AwardKey = AwardKey(event, year.trim())
    }
}

/**
 * The ceremony facts the Competitions screen needs, built from a Ceremony.
 * [event] is the canonical event type ID, used only to match competitions; [queryEvent] and [year]
 * are the ceremony's own values, unchanged, for Firestore queries and navigation.
 */
data class AwardCeremony(
    val id: String,
    val event: String?,
    val queryEvent: String?,
    val year: String,
    val date: Instant?,
    val isHidden: Boolean,
    val isComplete: Boolean
)

/** The award chips' selection. */
sealed interface AwardFilter {
    data object All : AwardFilter
    data class Event(val event: String?) : AwardFilter
}

/** One award chip: "All 6", "Oscars 4". */
data class AwardChip(val filter: AwardFilter, val title: String, val count: Int) {
    /** "Oscars, 4 competitions". */
    val accessibilityLabel: String
        get() = "$title, ${CompetitionAwardGrouping.competitionCountText(count)}"
}

/** One award card: its competitions and, when found, its ceremony. */
data class AwardGroup<T>(val key: AwardKey, val name: String, val ceremony: AwardCeremony?, val items: List<T>) {
    /** "Oscars 2027", or just the name when the year is empty. */
    val title: String
        get() = if (key.year.isEmpty()) name else "$name ${key.year}"
}

/** What an award card's header links to. */
enum class AwardLink { NONE, PICKS, RESULTS }

/** A competition's status as shown on the Competitions screen. */
enum class CompetitionStatusKind { ACTIVE, VOTING_CLOSED, COMPLETED, CLOSED, INACTIVE }

/** Groups the Competitions screen by award. All rules: comp-award-spec.md. */
object CompetitionAwardGrouping {
    const val UNKNOWN_EVENT_NAME = "Unknown Event"
    const val ALL_CHIP_TITLE = "All"
    const val RESULTS_TEXT = "Results"
    const val EMPTY_SEASON_MESSAGE = "Create a competition or join one with an invite code."

    /** Award chips for [items]: "All" first, then one chip per event sorted by title. Empty when fewer than two events. */
    fun <T> chips(items: List<T>, eventOf: (T) -> String?, nameOf: (String?) -> String): List<AwardChip> {
        val counts = LinkedHashMap<String?, Int>()
        for (item in items) {
            val event = eventOf(item)
            counts[event] = (counts[event] ?: 0) + 1
        }
        if (counts.size < 2) return emptyList()
        val eventChips = counts.map { (event, count) -> AwardChip(AwardFilter.Event(event), nameOf(event), count) }
        val sorted = eventChips.sortedWith(
            compareBy<AwardChip, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
                .thenBy(nullsFirst()) { (it.filter as AwardFilter.Event).event }
        )
        return listOf(AwardChip(AwardFilter.All, ALL_CHIP_TITLE, items.size)) + sorted
    }

    /** [selected] when one of [chips] has it, otherwise [AwardFilter.All]. */
    fun effectiveFilter(selected: AwardFilter, chips: List<AwardChip>): AwardFilter {
        if (selected == AwardFilter.All) return AwardFilter.All
        return if (chips.any { it.filter == selected }) selected else AwardFilter.All
    }

    /** The items that pass [filter], in input order. */
    fun <T> filter(items: List<T>, filter: AwardFilter, eventOf: (T) -> String?): List<T> =
        when (filter) {
            AwardFilter.All -> items
            is AwardFilter.Event -> items.filter { eventOf(it) == filter.event }
        }

    /** The ceremony for an award: not hidden, same event, same trimmed year; the latest date wins. */
    fun ceremonyFor(key: AwardKey, ceremonies: List<AwardCeremony>): AwardCeremony? {
        val event = key.event ?: return null
        var best: AwardCeremony? = null
        for (candidate in ceremonies) {
            if (candidate.isHidden || candidate.event != event || candidate.year.trim() != key.year) continue
            val current = best
            val replace = when {
                current == null -> true
                candidate.date != null && current.date == null -> true
                candidate.date != null && current.date != null -> candidate.date.isAfter(current.date)
                else -> false
            }
            if (replace) best = candidate
        }
        return best
    }

    /** Award cards for [items] (already filtered and sorted), in display order. */
    fun <T> groups(
        items: List<T>,
        ceremonies: List<AwardCeremony>,
        today: LocalDate,
        keyOf: (T) -> AwardKey,
        nameOf: (String?) -> String
    ): List<AwardGroup<T>> {
        val buckets = LinkedHashMap<AwardKey, MutableList<T>>()
        for (item in items) {
            buckets.getOrPut(keyOf(item)) { mutableListOf() }.add(item)
        }
        val built = buckets.map { (key, list) ->
            AwardGroup(key, nameOf(key.event), ceremonyFor(key, ceremonies), list.toList())
        }
        val order = Comparator<AwardGroup<T>> { a, b ->
            val dateA = a.ceremony?.date
            val dateB = b.ceremony?.date
            val rankA = when {
                dateA == null -> 1
                daysUntil(dateA, today) >= 0 -> 0
                else -> 2
            }
            val rankB = when {
                dateB == null -> 1
                daysUntil(dateB, today) >= 0 -> 0
                else -> 2
            }
            var result = rankA.compareTo(rankB)
            if (result == 0 && dateA != null && dateB != null) {
                result = when (rankA) {
                    0 -> dateA.compareTo(dateB)
                    2 -> dateB.compareTo(dateA)
                    else -> 0
                }
            }
            if (result == 0) result = String.CASE_INSENSITIVE_ORDER.compare(a.name, b.name)
            if (result == 0) {
                val yearA = a.key.year.toIntOrNull() ?: 0
                val yearB = b.key.year.toIntOrNull() ?: 0
                result = yearB.compareTo(yearA)
            }
            if (result == 0) result = compareValues(a.key.event, b.key.event)
            result
        }
        return built.sortedWith(order)
    }

    /** This season's award cards, and earlier years grouped. */
    fun <T> sections(groups: List<AwardGroup<T>>, today: LocalDate): CeremonyYearSections<AwardGroup<T>> =
        CeremonyYearGrouping.sections(
            groups,
            today,
            dateOf = { it.ceremony?.date },
            fallbackYearOf = { it.key.year }
        )

    /** Days from [today] to the ceremony's day (read in UTC). Negative when it has passed. */
    fun daysUntil(date: Instant, today: LocalDate): Int {
        val day = date.atZone(ZoneOffset.UTC).toLocalDate()
        return ChronoUnit.DAYS.between(today, day).toInt()
    }

    /** "Today", "Tomorrow", "in 5 days", "in 3 weeks", "in 3 months"; null when it has passed. */
    fun countdownText(daysUntil: Int): String? =
        when {
            daysUntil < 0 -> null
            daysUntil == 0 -> "Today"
            daysUntil == 1 -> "Tomorrow"
            daysUntil in 2..13 -> "in $daysUntil days"
            daysUntil in 14..62 -> "in ${daysUntil / 7} weeks"
            else -> "in ${daysUntil / 30} months"
        }

    /** "Sun 14 Mar": the ceremony's day, read in UTC. */
    fun dateText(date: Instant, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern("EEE d MMM", locale).withZone(ZoneOffset.UTC).format(date)

    /** "Sun 10 Jan · in 4 weeks"; just the date once it has passed; null without a ceremony date. */
    fun subtitle(ceremony: AwardCeremony?, today: LocalDate, locale: Locale = Locale.getDefault()): String? {
        val date = ceremony?.date ?: return null
        val text = dateText(date, locale)
        val days = daysUntil(date, today)
        if (days < 0) return text
        val countdown = countdownText(days) ?: return text
        return "$text · $countdown"
    }

    /** What the award card's header links to. */
    fun link(ceremony: AwardCeremony?, allInactive: Boolean, today: LocalDate): AwardLink {
        if (ceremony == null) return AwardLink.NONE
        if (allInactive) return AwardLink.NONE
        if (ceremony.isComplete) return AwardLink.RESULTS
        val date = ceremony.date
        if (date != null && daysUntil(date, today) < 0) return AwardLink.RESULTS
        return AwardLink.PICKS
    }

    /** How many of [categoryIds] have a vote. */
    fun pickedCount(categoryIds: List<String>, votedCategoryIds: Set<String>): Int =
        categoryIds.count { it in votedCategoryIds }

    /** "Picks 9/27", or "Picks" while the numbers are unknown or there are no categories. */
    fun picksText(picked: Int?, total: Int?): String =
        if (picked != null && total != null && total > 0) "Picks $picked/$total" else "Picks"

    /** TalkBack label for the header link. */
    fun linkAccessibilityLabel(link: AwardLink, picked: Int?, total: Int?, awardTitle: String): String =
        when (link) {
            AwardLink.NONE -> ""
            AwardLink.RESULTS -> "Results for $awardTitle. Opens the ceremony."
            AwardLink.PICKS ->
                if (picked != null && total != null && total > 0) {
                    "Your picks for $awardTitle: $picked of $total. Opens the ceremony."
                } else {
                    "Your picks for $awardTitle. Opens the ceremony."
                }
        }

    /** "1 competition", "5 competitions". */
    fun competitionCountText(count: Int): String =
        if (count == 1) "1 competition" else "$count competitions"

    /** "12 players · Yours", "1 player · Joined". */
    fun rowDetail(participantCount: Int, isOwner: Boolean): String {
        val players = if (participantCount == 1) "1 player" else "$participantCount players"
        val owner = if (isOwner) "Yours" else "Joined"
        return "$players · $owner"
    }

    /** "Code K7QW2P". */
    fun inviteCodeText(code: String): String = "Code $code"

    /** "Invite code K7QW2P. Opens copy and share." */
    fun inviteCodeAccessibilityLabel(code: String): String = "Invite code $code. Opens copy and share."

    /** "Nothing for 2027 yet", or "No Oscars competitions for 2027 yet" when an award is selected. */
    fun emptySeasonTitle(year: Int, filterName: String?): String =
        if (filterName == null) "Nothing for $year yet" else "No $filterName competitions for $year yet"

    /** Reads a raw Firestore status string. */
    fun statusKind(rawStatus: String): CompetitionStatusKind =
        when (rawStatus.trim().lowercase()) {
            "locked" -> CompetitionStatusKind.VOTING_CLOSED
            "complete", "completed" -> CompetitionStatusKind.COMPLETED
            "closed" -> CompetitionStatusKind.CLOSED
            "inactive" -> CompetitionStatusKind.INACTIVE
            else -> CompetitionStatusKind.ACTIVE
        }

    /** The word shown for a status. */
    fun statusText(kind: CompetitionStatusKind): String =
        when (kind) {
            CompetitionStatusKind.ACTIVE -> "Active"
            CompetitionStatusKind.VOTING_CLOSED -> "Voting Closed"
            CompetitionStatusKind.COMPLETED -> "Completed"
            CompetitionStatusKind.CLOSED -> "Closed"
            CompetitionStatusKind.INACTIVE -> "Inactive"
        }
}
