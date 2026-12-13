package com.aamsco.awardswithfriends.ui.ceremonies

import com.aamsco.awardswithfriends.data.model.Category
import com.aamsco.awardswithfriends.data.model.Nominee
import java.text.Normalizer
import java.util.Locale

/** Status of one category as shown on the category list screen. */
enum class CategoryListStatus {
    TO_PICK,
    PICKED,
    LOCKED_PICKED,
    LOCKED_NO_PICK,
    CORRECT,
    INCORRECT,
    DECIDED,
    OPEN,
    LOCKED
}

/** Colour tone of a category status pill. */
enum class CategoryStatusTone { BLUE, GREEN, ORANGE, GOLD, RED, GREY }

/** Glyph shown inside a category status pill. */
enum class CategoryStatusGlyph { PLUS, CHECK, LOCK, TROPHY, XMARK, DASH }

/** Filter chips offered above the category list. */
enum class CategoryListFilter(val label: String) {
    ALL("All"),
    TO_PICK("To pick"),
    PICKED("Picked"),
    LOCKED("Locked"),
    RESULTS("Results")
}

/** Plain input for one category row, independent of the Firestore model. */
data class CategoryListItem(
    val id: String,
    val name: String,
    val nominees: List<Nominee>,
    val isLocked: Boolean,
    val correctNomineeIds: List<String>,
    val votedNomineeId: String?
)

/** Ceremony-level facts that change how each category is read. */
data class CategoryListContext(
    val inCompetition: Boolean,
    val canVote: Boolean
)

/** Letter tile shown in place of a poster image. */
data class CategoryPosterLetter(
    val letter: String,
    val colorIndex: Int
)

/** Poster thumbnail content for a category row. */
sealed interface CategoryPosterContent {
    /** A remote poster image at the given URL. */
    data class Image(val url: String) : CategoryPosterContent

    /** A letter tile used when there is no usable image. */
    data class Letter(val tile: CategoryPosterLetter) : CategoryPosterContent

    /** No poster to show. */
    data object Empty : CategoryPosterContent
}

/** Everything one category row on the list screen needs to render. */
data class CategoryRowState(
    val id: String,
    val title: String,
    val status: CategoryListStatus,
    val pillLabel: String,
    val tone: CategoryStatusTone,
    val glyph: CategoryStatusGlyph,
    val line: String,
    val detail: String?,
    val poster: CategoryPosterContent,
    val accessibilityLabel: String
) {
    companion object {
        /** Builds the row state for one category in the given context. */
        fun from(item: CategoryListItem, context: CategoryListContext): CategoryRowState {
            val status = CategoryListLogic.status(item, context)
            val pickId = if (context.inCompetition) item.votedNomineeId else null
            val picked = pickId?.let { id -> item.nominees.firstOrNull { it.id == id } }
            val winners = CategoryListLogic.winners(item)

            val line = when (status) {
                CategoryListStatus.PICKED, CategoryListStatus.LOCKED_PICKED ->
                    if (picked != null) "Your pick: ${picked.title}" else "Pick made"
                CategoryListStatus.CORRECT, CategoryListStatus.INCORRECT, CategoryListStatus.DECIDED ->
                    CategoryListLogic.winnerText(winners)
                CategoryListStatus.LOCKED_NO_PICK -> "No pick made"
                CategoryListStatus.TO_PICK, CategoryListStatus.OPEN, CategoryListStatus.LOCKED ->
                    CategoryListLogic.nomineeCountText(item.nominees.size)
            }

            val detail = when (status) {
                CategoryListStatus.PICKED, CategoryListStatus.LOCKED_PICKED, CategoryListStatus.CORRECT ->
                    CategoryListLogic.subtitleOf(picked)
                CategoryListStatus.INCORRECT -> picked?.let { "Your pick: ${it.title}" }
                CategoryListStatus.DECIDED ->
                    if (winners.size == 1) CategoryListLogic.subtitleOf(winners[0]) else null
                CategoryListStatus.TO_PICK, CategoryListStatus.LOCKED_NO_PICK,
                CategoryListStatus.OPEN, CategoryListStatus.LOCKED -> null
            }

            val posterNominee = when (status) {
                CategoryListStatus.PICKED, CategoryListStatus.LOCKED_PICKED,
                CategoryListStatus.CORRECT, CategoryListStatus.INCORRECT -> picked ?: winners.firstOrNull()
                CategoryListStatus.DECIDED -> winners.firstOrNull()
                CategoryListStatus.TO_PICK, CategoryListStatus.LOCKED_NO_PICK,
                CategoryListStatus.OPEN, CategoryListStatus.LOCKED -> null
            }

            val poster: CategoryPosterContent = if (posterNominee == null) {
                CategoryPosterContent.Empty
            } else {
                CategoryListLogic.imageUrl(posterNominee)?.let { CategoryPosterContent.Image(it) }
                    ?: CategoryPosterContent.Letter(CategoryListLogic.posterLetter(posterNominee))
            }

            val pillLabel = CategoryListLogic.pillLabel(status)
            val tone = CategoryListLogic.tone(status)
            val glyph = CategoryListLogic.glyph(status)

            val accessibilityLabel = "${item.name}, $pillLabel, $line" +
                (if (detail != null) ", $detail" else "")

            return CategoryRowState(
                id = item.id,
                title = item.name,
                status = status,
                pillLabel = pillLabel,
                tone = tone,
                glyph = glyph,
                line = line,
                detail = detail,
                poster = poster,
                accessibilityLabel = accessibilityLabel
            )
        }
    }
}

/** Progress totals shown in the category list header. */
data class CategoryListSummary(
    val pickedCount: Int,
    val total: Int,
    val decidedWithPick: Int,
    val correctCount: Int
) {
    /** Share of categories that have a pick, from 0 to 1. */
    val fraction: Float
        get() = if (total == 0) 0f else pickedCount.toFloat() / total

    /** Text such as "2 of 5 picked". */
    val pickedText: String
        get() = "$pickedCount of $total picked"

    /** Text such as "3 of 4 correct", or null when no decided category had a pick. */
    val correctText: String?
        get() = if (decidedWithPick > 0) "$correctCount of $decidedWithPick correct" else null

    companion object {
        /** Computes the progress totals for the given items in the context. */
        fun from(items: List<CategoryListItem>, context: CategoryListContext): CategoryListSummary {
            val statuses = items.map { CategoryListLogic.status(it, context) }
            return CategoryListSummary(
                pickedCount = statuses.count { it in PICK_STATUSES },
                total = items.size,
                decidedWithPick = statuses.count {
                    it == CategoryListStatus.CORRECT || it == CategoryListStatus.INCORRECT
                },
                correctCount = statuses.count { it == CategoryListStatus.CORRECT }
            )
        }
    }
}

/** Converts a [Category] into the list item used by the category list screen. */
fun Category.toListItem(votedNomineeId: String?): CategoryListItem = CategoryListItem(
    id = id,
    name = name,
    nominees = nominees,
    isLocked = isVotingLocked,
    correctNomineeIds = resolvedCorrectNomineeIds,
    votedNomineeId = votedNomineeId
)

/** Statuses that count as having a pick. Shared by the logic object and the summary. */
private val PICK_STATUSES = setOf(
    CategoryListStatus.PICKED,
    CategoryListStatus.LOCKED_PICKED,
    CategoryListStatus.CORRECT,
    CategoryListStatus.INCORRECT
)

/** Pure logic behind the category list: statuses, filters, search and summary text. */
object CategoryListLogic {

    /** Works out the status of an item for the given context. */
    fun status(item: CategoryListItem, context: CategoryListContext): CategoryListStatus {
        val pick = if (context.inCompetition) item.votedNomineeId else null
        if (item.correctNomineeIds.isNotEmpty()) {
            return when {
                pick == null -> CategoryListStatus.DECIDED
                item.correctNomineeIds.contains(pick) -> CategoryListStatus.CORRECT
                else -> CategoryListStatus.INCORRECT
            }
        }
        if (!context.inCompetition) {
            return if (item.isLocked) CategoryListStatus.LOCKED else CategoryListStatus.OPEN
        }
        if (item.isLocked || !context.canVote) {
            return if (pick == null) CategoryListStatus.LOCKED_NO_PICK else CategoryListStatus.LOCKED_PICKED
        }
        return if (pick == null) CategoryListStatus.TO_PICK else CategoryListStatus.PICKED
    }

    /** Returns the text shown in the status pill for a status. */
    fun pillLabel(status: CategoryListStatus): String = when (status) {
        CategoryListStatus.TO_PICK -> "To pick"
        CategoryListStatus.PICKED -> "Picked"
        CategoryListStatus.LOCKED_PICKED -> "Locked"
        CategoryListStatus.LOCKED_NO_PICK -> "Locked"
        CategoryListStatus.CORRECT -> "Correct"
        CategoryListStatus.INCORRECT -> "Incorrect"
        CategoryListStatus.DECIDED -> "Decided"
        CategoryListStatus.OPEN -> "Open"
        CategoryListStatus.LOCKED -> "Locked"
    }

    /** Returns the colour tone of the status pill for a status. */
    fun tone(status: CategoryListStatus): CategoryStatusTone = when (status) {
        CategoryListStatus.TO_PICK -> CategoryStatusTone.BLUE
        CategoryListStatus.PICKED -> CategoryStatusTone.GREEN
        CategoryListStatus.LOCKED_PICKED -> CategoryStatusTone.ORANGE
        CategoryListStatus.LOCKED_NO_PICK -> CategoryStatusTone.ORANGE
        CategoryListStatus.CORRECT -> CategoryStatusTone.GOLD
        CategoryListStatus.INCORRECT -> CategoryStatusTone.RED
        CategoryListStatus.DECIDED -> CategoryStatusTone.GREY
        CategoryListStatus.OPEN -> CategoryStatusTone.GREY
        CategoryListStatus.LOCKED -> CategoryStatusTone.GREY
    }

    /** Returns the glyph shown in the status pill for a status. */
    fun glyph(status: CategoryListStatus): CategoryStatusGlyph = when (status) {
        CategoryListStatus.TO_PICK -> CategoryStatusGlyph.PLUS
        CategoryListStatus.PICKED -> CategoryStatusGlyph.CHECK
        CategoryListStatus.LOCKED_PICKED -> CategoryStatusGlyph.LOCK
        CategoryListStatus.LOCKED_NO_PICK -> CategoryStatusGlyph.LOCK
        CategoryListStatus.CORRECT -> CategoryStatusGlyph.TROPHY
        CategoryListStatus.INCORRECT -> CategoryStatusGlyph.XMARK
        CategoryListStatus.DECIDED -> CategoryStatusGlyph.TROPHY
        CategoryListStatus.OPEN -> CategoryStatusGlyph.DASH
        CategoryListStatus.LOCKED -> CategoryStatusGlyph.LOCK
    }

    /** Returns "1 nominee" for one nominee, otherwise "N nominees". */
    fun nomineeCountText(count: Int): String =
        if (count == 1) "1 nominee" else "$count nominees"

    /** Returns the nominees whose ids are in the resolved correct list, in that list's order. */
    fun winners(item: CategoryListItem): List<Nominee> =
        item.correctNomineeIds.mapNotNull { id -> item.nominees.firstOrNull { it.id == id } }

    /** Returns the winner line: "Winner announced", "Winner: X" or "Winners: X, Y". */
    fun winnerText(winners: List<Nominee>): String = when {
        winners.isEmpty() -> "Winner announced"
        winners.size == 1 -> "Winner: ${winners[0].title}"
        else -> "Winners: " + winners.joinToString(", ") { it.title }
    }

    /** Returns the trimmed subtitle of a nominee, or null when it is missing or blank. */
    fun subtitleOf(nominee: Nominee?): String? =
        nominee?.subtitle?.trim()?.takeIf { it.isNotEmpty() }

    /** Returns the trimmed image URL when it is a non-empty http or https URL, otherwise null. */
    fun imageUrl(nominee: Nominee): String? {
        val t = nominee.imageUrl.trim()
        val lower = t.lowercase(Locale.ROOT)
        val valid = listOf("http://", "https://").any { prefix ->
            lower.startsWith(prefix) && t.length > prefix.length
        }
        return if (valid) t else null
    }

    /** Returns the letter tile for a nominee, with a colour index derived from its film name. */
    fun posterLetter(nominee: Nominee): CategoryPosterLetter {
        val raw = subtitleOf(nominee) ?: nominee.title.trim()
        val film = raw.trim('"', '“', '”').trim()
        var h = 0
        for (c in film) {
            h = (h * 31 + c.code) % 9973
        }
        var rest = when {
            film.startsWith("The ") -> film.removePrefix("The ")
            film.startsWith("A ") -> film.removePrefix("A ")
            else -> film
        }
        rest = rest.trimStart('"', '“', '”')
        val letter = rest.firstOrNull()?.uppercase() ?: "?"
        return CategoryPosterLetter(letter, h % 8)
    }

    /** Returns whether an item belongs to the given filter chip in the context. */
    fun matches(filter: CategoryListFilter, item: CategoryListItem, context: CategoryListContext): Boolean {
        val s = status(item, context)
        return when (filter) {
            CategoryListFilter.ALL -> true
            CategoryListFilter.TO_PICK -> s == CategoryListStatus.TO_PICK
            CategoryListFilter.PICKED -> s in PICK_STATUSES
            CategoryListFilter.LOCKED -> s in setOf(
                CategoryListStatus.LOCKED_PICKED,
                CategoryListStatus.LOCKED_NO_PICK,
                CategoryListStatus.LOCKED
            )
            CategoryListFilter.RESULTS -> s in setOf(
                CategoryListStatus.CORRECT,
                CategoryListStatus.INCORRECT,
                CategoryListStatus.DECIDED
            )
        }
    }

    /**
     * Returns how many items match the given filter and the search query, so a chip's count
     * equals the rows it shows. An empty query counts every item under the filter.
     */
    fun count(
        filter: CategoryListFilter,
        items: List<CategoryListItem>,
        context: CategoryListContext,
        query: String = ""
    ): Int = items.count { matches(filter, it, context) && matchesSearch(query, it) }

    /** Returns the filter chips to show, in declaration order, hiding empty ones. */
    fun visibleFilters(
        items: List<CategoryListItem>,
        selected: CategoryListFilter,
        context: CategoryListContext
    ): List<CategoryListFilter> = CategoryListFilter.entries.filter { f ->
        f == CategoryListFilter.ALL ||
            f == selected ||
            ((f == CategoryListFilter.TO_PICK || f == CategoryListFilter.PICKED) &&
                context.inCompetition && count(f, items, context) > 0) ||
            ((f == CategoryListFilter.LOCKED || f == CategoryListFilter.RESULTS) &&
                count(f, items, context) > 0)
    }

    /** Normalises text for search: strips diacritics, lowercases and trims. */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)
            .trim()

    /** Returns whether a query matches an item's name or any nominee title or subtitle. */
    fun matchesSearch(query: String, item: CategoryListItem): Boolean {
        val q = normalize(query)
        if (q.isEmpty()) return true
        if (normalize(item.name).contains(q)) return true
        return item.nominees.any { nominee ->
            normalize(nominee.title).contains(q) || normalize(nominee.subtitle ?: "").contains(q)
        }
    }

    /** Returns the items that match both the filter and the search query, in their original order. */
    fun visibleItems(
        items: List<CategoryListItem>,
        filter: CategoryListFilter,
        query: String,
        context: CategoryListContext
    ): List<CategoryListItem> = items.filter { matches(filter, it, context) && matchesSearch(query, it) }

    /** Returns the title for the empty state of the list. */
    fun emptyTitle(query: String, filter: CategoryListFilter): String = when {
        query.trim().isNotEmpty() -> "No matches"
        filter == CategoryListFilter.TO_PICK -> "All picked"
        else -> "Nothing here yet"
    }

    /** Returns the message for the empty state of the list. */
    fun emptyMessage(query: String, filter: CategoryListFilter): String {
        val q = query.trim()
        return when {
            q.isNotEmpty() -> "No category or nominee matches “$q”" +
                (if (filter != CategoryListFilter.ALL) " in ${filter.label}." else ".")
            filter == CategoryListFilter.TO_PICK -> "You have a pick in every open category."
            else -> "No categories in ${filter.label} yet."
        }
    }

    /** Returns the link text for the competitions entry point. */
    fun competitionLinkText(openCompetitionCount: Int): String = when {
        openCompetitionCount <= 0 -> "View your competitions"
        openCompetitionCount == 1 -> "Voting in 1 competition"
        else -> "Voting in $openCompetitionCount competitions"
    }

    /** Returns the header subtitle: the picked text in a competition, otherwise the category count. */
    fun headerSubtitle(items: List<CategoryListItem>, context: CategoryListContext): String {
        if (context.inCompetition) return CategoryListSummary.from(items, context).pickedText
        return if (items.size == 1) "1 category" else "${items.size} categories"
    }
}
