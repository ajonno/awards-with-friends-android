package com.aamsco.awardswithfriends.ui.ceremonies

import com.aamsco.awardswithfriends.data.model.Category
import com.aamsco.awardswithfriends.data.model.Nominee
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the category list state: statuses, row content, poster content, filters,
 * search and summary text.
 */
class CategoryListStateTest {

    private val inComp = CategoryListContext(inCompetition = true, canVote = true)
    private val closedComp = CategoryListContext(inCompetition = true, canVote = false)
    private val noComp = CategoryListContext(inCompetition = false, canVote = false)

    private val hamnet = Nominee(
        id = "hamnet",
        title = "Hamnet",
        imageUrl = "https://image.tmdb.org/t/p/w200/hamnet.jpg"
    )
    private val sinners = Nominee(
        id = "sinners",
        title = "Sinners",
        imageUrl = "https://image.tmdb.org/t/p/w200/sinners.jpg"
    )
    private val jordan = Nominee(
        id = "jordan",
        title = "Michael B. Jordan",
        subtitle = "Sinners",
        imageUrl = ""
    )
    private val stellan = Nominee(
        id = "stellan",
        title = "Stellan Skarsgård",
        subtitle = "  Sentimental Value  ",
        imageUrl = "https://image.tmdb.org/t/p/w200/stellan.jpg"
    )

    private fun item(
        id: String = "c1",
        name: String = "Best Motion Picture – Drama",
        nominees: List<Nominee> = listOf(hamnet, sinners, jordan, stellan),
        locked: Boolean = false,
        correct: List<String> = emptyList(),
        voted: String? = null
    ) = CategoryListItem(id, name, nominees, locked, correct, voted)

    private val seven = listOf(
        item("a"),
        item("b", voted = "hamnet"),
        item("c", locked = true, voted = "hamnet"),
        item("d", locked = true),
        item("e", correct = listOf("hamnet"), voted = "hamnet"),
        item("f", correct = listOf("hamnet"), voted = "sinners"),
        item("g", correct = listOf("hamnet"))
    )

    // --- Status ---

    @Test
    fun `open no pick is TO_PICK`() {
        assertEquals(CategoryListStatus.TO_PICK, CategoryListLogic.status(item(), inComp))
    }

    @Test
    fun `open with pick hamnet is PICKED`() {
        assertEquals(CategoryListStatus.PICKED, CategoryListLogic.status(item(voted = "hamnet"), inComp))
    }

    @Test
    fun `locked with pick is LOCKED_PICKED and locked without pick is LOCKED_NO_PICK`() {
        assertEquals(
            CategoryListStatus.LOCKED_PICKED,
            CategoryListLogic.status(item(locked = true, voted = "hamnet"), inComp)
        )
        assertEquals(
            CategoryListStatus.LOCKED_NO_PICK,
            CategoryListLogic.status(item(locked = true), inComp)
        )
    }

    @Test
    fun `closed competition unlocked no vote is LOCKED_NO_PICK and voted hamnet is LOCKED_PICKED`() {
        assertEquals(CategoryListStatus.LOCKED_NO_PICK, CategoryListLogic.status(item(), closedComp))
        assertEquals(
            CategoryListStatus.LOCKED_PICKED,
            CategoryListLogic.status(item(voted = "hamnet"), closedComp)
        )
    }

    @Test
    fun `results with correct hamnet mark a hamnet vote CORRECT and a sinners vote INCORRECT`() {
        assertEquals(
            CategoryListStatus.CORRECT,
            CategoryListLogic.status(item(correct = listOf("hamnet"), voted = "hamnet"), inComp)
        )
        assertEquals(
            CategoryListStatus.INCORRECT,
            CategoryListLogic.status(item(correct = listOf("hamnet"), voted = "sinners"), inComp)
        )
        assertEquals(
            CategoryListStatus.DECIDED,
            CategoryListLogic.status(item(correct = listOf("hamnet")), inComp)
        )
    }

    @Test
    fun `tie with correct hamnet and sinners makes a sinners vote CORRECT`() {
        assertEquals(
            CategoryListStatus.CORRECT,
            CategoryListLogic.status(item(correct = listOf("hamnet", "sinners"), voted = "sinners"), inComp)
        )
    }

    @Test
    fun `outside a competition votes are ignored`() {
        assertEquals(CategoryListStatus.OPEN, CategoryListLogic.status(item(voted = "hamnet"), noComp))
        assertEquals(CategoryListStatus.LOCKED, CategoryListLogic.status(item(locked = true), noComp))
        assertEquals(
            CategoryListStatus.DECIDED,
            CategoryListLogic.status(item(correct = listOf("hamnet"), voted = "hamnet"), noComp)
        )
    }

    @Test
    fun `every status has the expected pill label tone and glyph`() {
        assertEquals("To pick", CategoryListLogic.pillLabel(CategoryListStatus.TO_PICK))
        assertEquals(CategoryStatusTone.BLUE, CategoryListLogic.tone(CategoryListStatus.TO_PICK))
        assertEquals(CategoryStatusGlyph.PLUS, CategoryListLogic.glyph(CategoryListStatus.TO_PICK))

        assertEquals("Picked", CategoryListLogic.pillLabel(CategoryListStatus.PICKED))
        assertEquals(CategoryStatusTone.GREEN, CategoryListLogic.tone(CategoryListStatus.PICKED))
        assertEquals(CategoryStatusGlyph.CHECK, CategoryListLogic.glyph(CategoryListStatus.PICKED))

        assertEquals("Locked", CategoryListLogic.pillLabel(CategoryListStatus.LOCKED_PICKED))
        assertEquals(CategoryStatusTone.ORANGE, CategoryListLogic.tone(CategoryListStatus.LOCKED_PICKED))
        assertEquals(CategoryStatusGlyph.LOCK, CategoryListLogic.glyph(CategoryListStatus.LOCKED_PICKED))

        assertEquals("Locked", CategoryListLogic.pillLabel(CategoryListStatus.LOCKED_NO_PICK))
        assertEquals(CategoryStatusTone.ORANGE, CategoryListLogic.tone(CategoryListStatus.LOCKED_NO_PICK))
        assertEquals(CategoryStatusGlyph.LOCK, CategoryListLogic.glyph(CategoryListStatus.LOCKED_NO_PICK))

        assertEquals("Correct", CategoryListLogic.pillLabel(CategoryListStatus.CORRECT))
        assertEquals(CategoryStatusTone.GOLD, CategoryListLogic.tone(CategoryListStatus.CORRECT))
        assertEquals(CategoryStatusGlyph.TROPHY, CategoryListLogic.glyph(CategoryListStatus.CORRECT))

        assertEquals("Incorrect", CategoryListLogic.pillLabel(CategoryListStatus.INCORRECT))
        assertEquals(CategoryStatusTone.RED, CategoryListLogic.tone(CategoryListStatus.INCORRECT))
        assertEquals(CategoryStatusGlyph.XMARK, CategoryListLogic.glyph(CategoryListStatus.INCORRECT))

        assertEquals("Decided", CategoryListLogic.pillLabel(CategoryListStatus.DECIDED))
        assertEquals(CategoryStatusTone.GREY, CategoryListLogic.tone(CategoryListStatus.DECIDED))
        assertEquals(CategoryStatusGlyph.TROPHY, CategoryListLogic.glyph(CategoryListStatus.DECIDED))

        assertEquals("Open", CategoryListLogic.pillLabel(CategoryListStatus.OPEN))
        assertEquals(CategoryStatusTone.GREY, CategoryListLogic.tone(CategoryListStatus.OPEN))
        assertEquals(CategoryStatusGlyph.DASH, CategoryListLogic.glyph(CategoryListStatus.OPEN))

        assertEquals("Locked", CategoryListLogic.pillLabel(CategoryListStatus.LOCKED))
        assertEquals(CategoryStatusTone.GREY, CategoryListLogic.tone(CategoryListStatus.LOCKED))
        assertEquals(CategoryStatusGlyph.LOCK, CategoryListLogic.glyph(CategoryListStatus.LOCKED))
    }

    // --- Row state ---

    @Test
    fun `a picked row shows the pick with its subtitle and poster`() {
        val row = CategoryRowState.from(item(voted = "stellan"), inComp)
        assertEquals("Your pick: Stellan Skarsgård", row.line)
        assertEquals("Sentimental Value", row.detail)
        assertEquals(
            CategoryPosterContent.Image("https://image.tmdb.org/t/p/w200/stellan.jpg"),
            row.poster
        )
        assertEquals(
            "Best Motion Picture – Drama, Picked, Your pick: Stellan Skarsgård, Sentimental Value",
            row.accessibilityLabel
        )
    }

    @Test
    fun `a pick whose nominee is missing shows pick made with no detail and an empty poster`() {
        val row = CategoryRowState.from(item(voted = "gone"), inComp)
        assertEquals(CategoryListStatus.PICKED, row.status)
        assertEquals("Pick made", row.line)
        assertNull(row.detail)
        assertEquals(CategoryPosterContent.Empty, row.poster)
    }

    @Test
    fun `an incorrect row shows the winner line, the pick detail and the pick poster`() {
        val row = CategoryRowState.from(item(correct = listOf("sinners"), voted = "hamnet"), inComp)
        assertEquals("Winner: Sinners", row.line)
        assertEquals("Your pick: Hamnet", row.detail)
        assertEquals(
            CategoryPosterContent.Image("https://image.tmdb.org/t/p/w200/hamnet.jpg"),
            row.poster
        )
    }

    @Test
    fun `a correct row without an image shows a letter tile`() {
        val row = CategoryRowState.from(item(correct = listOf("jordan"), voted = "jordan"), inComp)
        assertEquals("Winner: Michael B. Jordan", row.line)
        assertEquals("Sinners", row.detail)
        assertEquals(
            CategoryPosterContent.Letter(CategoryPosterLetter("S", 0)),
            row.poster
        )
    }

    @Test
    fun `a decided tie lists both winners with no detail and the first winner poster`() {
        val row = CategoryRowState.from(item(correct = listOf("hamnet", "sinners")), inComp)
        assertEquals("Winners: Hamnet, Sinners", row.line)
        assertNull(row.detail)
        assertEquals(
            CategoryPosterContent.Image("https://image.tmdb.org/t/p/w200/hamnet.jpg"),
            row.poster
        )
    }

    @Test
    fun `a decided category with an unknown winner says winner announced`() {
        val row = CategoryRowState.from(item(correct = listOf("nobody")), inComp)
        assertEquals("Winner announced", row.line)
        assertNull(row.detail)
        assertEquals(CategoryPosterContent.Empty, row.poster)
    }

    @Test
    fun `a to pick row counts its nominees`() {
        val row = CategoryRowState.from(item(), inComp)
        assertEquals("4 nominees", row.line)
        assertNull(row.detail)
        assertEquals(CategoryPosterContent.Empty, row.poster)
        assertEquals("Best Motion Picture – Drama, To pick, 4 nominees", row.accessibilityLabel)
        assertEquals("1 nominee", CategoryRowState.from(item(nominees = listOf(hamnet)), inComp).line)
    }

    @Test
    fun `a locked row with no pick says locked and no pick made`() {
        val row = CategoryRowState.from(item(locked = true), inComp)
        assertEquals(CategoryListStatus.LOCKED_NO_PICK, row.status)
        assertEquals("Locked", row.pillLabel)
        assertEquals(CategoryStatusTone.ORANGE, row.tone)
        assertEquals(CategoryStatusGlyph.LOCK, row.glyph)
        assertEquals("No pick made", row.line)
        assertNull(row.detail)
        assertEquals(CategoryPosterContent.Empty, row.poster)
        assertEquals("Best Motion Picture – Drama, Locked, No pick made", row.accessibilityLabel)

        val closed = CategoryRowState.from(item(), closedComp)
        assertEquals(CategoryListStatus.LOCKED_NO_PICK, closed.status)
        assertEquals("Locked", closed.pillLabel)
        assertEquals("No pick made", closed.line)

        val outside = CategoryRowState.from(item(locked = true), noComp)
        assertEquals(CategoryListStatus.LOCKED, outside.status)
        assertEquals("Locked", outside.pillLabel)
        assertEquals(CategoryStatusTone.GREY, outside.tone)
        assertEquals("4 nominees", outside.line)
    }

    @Test
    fun `image url must be a non empty http or https url`() {
        assertNull(CategoryListLogic.imageUrl(Nominee(imageUrl = "ftp://x/y.jpg")))
        assertNull(CategoryListLogic.imageUrl(Nominee(imageUrl = "   ")))
        assertNull(CategoryListLogic.imageUrl(Nominee(imageUrl = "")))
        assertNull(CategoryListLogic.imageUrl(Nominee(imageUrl = "https://")))
        assertEquals(
            "HTTPS://image.tmdb.org/a.jpg",
            CategoryListLogic.imageUrl(Nominee(imageUrl = "HTTPS://image.tmdb.org/a.jpg"))
        )
        assertEquals(
            "https://image.tmdb.org/a.jpg",
            CategoryListLogic.imageUrl(Nominee(imageUrl = " https://image.tmdb.org/a.jpg "))
        )
    }

    @Test
    fun `poster letters are exact for each title rule`() {
        assertEquals(
            CategoryPosterLetter("H", 3),
            CategoryListLogic.posterLetter(Nominee(title = "Hamnet"))
        )
        assertEquals(
            CategoryPosterLetter("S", 0),
            CategoryListLogic.posterLetter(Nominee(title = "Michael B. Jordan", subtitle = "Sinners"))
        )
        assertEquals(
            CategoryPosterLetter("K", 0),
            CategoryListLogic.posterLetter(Nominee(title = "\"Golden\"", subtitle = "KPop Demon Hunters"))
        )
        assertEquals(
            CategoryPosterLetter("P", 6),
            CategoryListLogic.posterLetter(Nominee(title = "The Pitt"))
        )
        assertEquals(
            CategoryPosterLetter("C", 3),
            CategoryListLogic.posterLetter(Nominee(title = "A Complete Unknown"))
        )
        assertEquals(
            CategoryPosterLetter("?", 0),
            CategoryListLogic.posterLetter(Nominee(title = ""))
        )
        assertEquals(
            CategoryPosterLetter("E", 3),
            CategoryListLogic.posterLetter(Nominee(title = "Emilia Pérez", subtitle = "  "))
        )
        assertEquals(
            CategoryPosterLetter("D", 1),
            CategoryListLogic.posterLetter(Nominee(title = "“Dreams as One”"))
        )
        assertEquals(
            CategoryPosterLetter("A", 3),
            CategoryListLogic.posterLetter(Nominee(title = "Anora", subtitle = ""))
        )
    }

    // --- Filters ---

    @Test
    fun `filter counts for the seven category fixture`() {
        assertEquals(7, CategoryListLogic.count(CategoryListFilter.ALL, seven, inComp))
        assertEquals(1, CategoryListLogic.count(CategoryListFilter.TO_PICK, seven, inComp))
        assertEquals(4, CategoryListLogic.count(CategoryListFilter.PICKED, seven, inComp))
        assertEquals(2, CategoryListLogic.count(CategoryListFilter.LOCKED, seven, inComp))
        assertEquals(3, CategoryListLogic.count(CategoryListFilter.RESULTS, seven, inComp))

        assertEquals(0, CategoryListLogic.count(CategoryListFilter.TO_PICK, seven, closedComp))
        assertEquals(4, CategoryListLogic.count(CategoryListFilter.PICKED, seven, closedComp))
        assertEquals(4, CategoryListLogic.count(CategoryListFilter.LOCKED, seven, closedComp))
        assertEquals(3, CategoryListLogic.count(CategoryListFilter.RESULTS, seven, closedComp))

        assertEquals(0, CategoryListLogic.count(CategoryListFilter.TO_PICK, seven, noComp))
        assertEquals(0, CategoryListLogic.count(CategoryListFilter.PICKED, seven, noComp))
        assertEquals(2, CategoryListLogic.count(CategoryListFilter.LOCKED, seven, noComp))
        assertEquals(3, CategoryListLogic.count(CategoryListFilter.RESULTS, seven, noComp))
    }

    @Test
    fun `filter counts follow the search query`() {
        val items = listOf(
            item("p1", name = "Best Motion Picture – Drama", voted = "hamnet"),
            item("p2", name = "Best Male Actor in a Motion Picture – Drama", voted = "hamnet"),
            item("p3", name = "Best Female Actor in a Motion Picture – Drama", voted = "sinners"),
            item("p4", name = "Best Motion Picture – Musical or Comedy", voted = "sinners"),
            item("t1", name = "Best Supporting Female Actor"),
            item("l1", name = "Best Director", locked = true)
        )

        assertEquals(4, CategoryListLogic.count(CategoryListFilter.PICKED, items, inComp))
        assertEquals(4, CategoryListLogic.count(CategoryListFilter.PICKED, items, inComp, ""))
        assertEquals(2, CategoryListLogic.count(CategoryListFilter.PICKED, items, inComp, "actor"))
        assertEquals(3, CategoryListLogic.count(CategoryListFilter.ALL, items, inComp, "actor"))
        assertEquals(1, CategoryListLogic.count(CategoryListFilter.TO_PICK, items, inComp, "actor"))
        assertEquals(0, CategoryListLogic.count(CategoryListFilter.LOCKED, items, inComp, "actor"))
        assertEquals(1, CategoryListLogic.count(CategoryListFilter.LOCKED, items, inComp, "director"))
        assertEquals(2, CategoryListLogic.count(CategoryListFilter.PICKED, items, inComp, "  ACTOR "))
        assertEquals(6, CategoryListLogic.count(CategoryListFilter.ALL, items, inComp, "skarsgard"))

        for (filter in CategoryListFilter.entries) {
            assertEquals("filter $filter", 0, CategoryListLogic.count(filter, items, inComp, "zzz"))
        }

        for (filter in CategoryListFilter.entries) {
            for (query in listOf("", "actor", "director", "zzz")) {
                val expected = CategoryListLogic.visibleItems(items, filter, query, inComp).size
                assertEquals(
                    "filter $filter query '$query'",
                    expected,
                    CategoryListLogic.count(filter, items, inComp, query)
                )
            }
        }
    }

    @Test
    fun `visible filters hide empty chips`() {
        assertEquals(
            listOf(
                CategoryListFilter.ALL,
                CategoryListFilter.TO_PICK,
                CategoryListFilter.PICKED,
                CategoryListFilter.LOCKED,
                CategoryListFilter.RESULTS
            ),
            CategoryListLogic.visibleFilters(seven, CategoryListFilter.ALL, inComp)
        )
        assertEquals(
            listOf(CategoryListFilter.ALL, CategoryListFilter.LOCKED, CategoryListFilter.RESULTS),
            CategoryListLogic.visibleFilters(seven, CategoryListFilter.ALL, noComp)
        )
        assertEquals(
            listOf(CategoryListFilter.ALL, CategoryListFilter.TO_PICK),
            CategoryListLogic.visibleFilters(listOf(item("a")), CategoryListFilter.ALL, inComp)
        )
        assertEquals(
            listOf(CategoryListFilter.ALL, CategoryListFilter.TO_PICK, CategoryListFilter.RESULTS),
            CategoryListLogic.visibleFilters(listOf(item("a")), CategoryListFilter.RESULTS, inComp)
        )
    }

    // --- Search ---

    @Test
    fun `search folds case and accents`() {
        val candidate = item()
        assertTrue(CategoryListLogic.matchesSearch("skarsgard", candidate))
        assertTrue(CategoryListLogic.matchesSearch("SKARSGÅRD", candidate))
        assertTrue(CategoryListLogic.matchesSearch("  sinners  ", candidate))
        assertTrue(CategoryListLogic.matchesSearch("sentimental", candidate))
        assertTrue(CategoryListLogic.matchesSearch("drama", candidate))
        assertTrue(CategoryListLogic.matchesSearch("", candidate))
        assertFalse(CategoryListLogic.matchesSearch("zzz", candidate))

        val goransson = item(nominees = listOf(Nominee(id = "l", title = "Ludwig Göransson")))
        assertTrue(CategoryListLogic.matchesSearch("goransson", goransson))
    }

    @Test
    fun `normalize strips accents, lowercases and trims`() {
        assertEquals("emilia perez", CategoryListLogic.normalize("  Émilia PÉREZ "))
    }

    @Test
    fun `visible items combine filter and search`() {
        val items = listOf(
            item("a", name = "Best Score", nominees = listOf(sinners)),
            item("b", name = "Best Song", nominees = listOf(hamnet), voted = "hamnet"),
            item("c", name = "Best Director", nominees = listOf(sinners), voted = "sinners")
        )
        assertEquals(
            listOf("c"),
            CategoryListLogic.visibleItems(items, CategoryListFilter.PICKED, "sinners", inComp)
                .map { it.id }
        )
        assertEquals(
            listOf("a", "c"),
            CategoryListLogic.visibleItems(items, CategoryListFilter.ALL, "sinners", inComp)
                .map { it.id }
        )
        assertEquals(
            listOf("a"),
            CategoryListLogic.visibleItems(items, CategoryListFilter.TO_PICK, "", inComp)
                .map { it.id }
        )
    }

    // --- Summary and text ---

    @Test
    fun `summary totals for the seven category fixture`() {
        val summary = CategoryListSummary.from(seven, inComp)
        assertEquals(4, summary.pickedCount)
        assertEquals(7, summary.total)
        assertEquals(2, summary.decidedWithPick)
        assertEquals(1, summary.correctCount)
        assertEquals("4 of 7 picked", summary.pickedText)
        assertEquals("1 of 2 correct", summary.correctText)
        assertEquals(4f / 7f, summary.fraction, 0.0001f)
    }

    @Test
    fun `summary has no correct text without decided picks and a zero fraction when empty`() {
        val summary = CategoryListSummary.from(listOf(item("a"), item("b", voted = "hamnet")), inComp)
        assertNull(summary.correctText)
        assertEquals(0f, CategoryListSummary.from(emptyList(), inComp).fraction, 0.0001f)
    }

    @Test
    fun `header subtitle is the picked text in a competition and the category count otherwise`() {
        assertEquals("4 of 7 picked", CategoryListLogic.headerSubtitle(seven, inComp))
        assertEquals("7 categories", CategoryListLogic.headerSubtitle(seven, noComp))
        assertEquals("1 category", CategoryListLogic.headerSubtitle(listOf(item("a")), noComp))
    }

    @Test
    fun `empty state title and message`() {
        assertEquals("No matches", CategoryListLogic.emptyTitle("sinners", CategoryListFilter.ALL))
        assertEquals("All picked", CategoryListLogic.emptyTitle("", CategoryListFilter.TO_PICK))
        assertEquals("Nothing here yet", CategoryListLogic.emptyTitle("  ", CategoryListFilter.RESULTS))

        assertEquals(
            "No category or nominee matches “emmy”.",
            CategoryListLogic.emptyMessage(" emmy ", CategoryListFilter.ALL)
        )
        assertEquals(
            "No category or nominee matches “emmy” in To pick.",
            CategoryListLogic.emptyMessage("emmy", CategoryListFilter.TO_PICK)
        )
        assertEquals(
            "You have a pick in every open category.",
            CategoryListLogic.emptyMessage("", CategoryListFilter.TO_PICK)
        )
        assertEquals(
            "No categories in Locked yet.",
            CategoryListLogic.emptyMessage("", CategoryListFilter.LOCKED)
        )
    }

    @Test
    fun `competition link text`() {
        assertEquals("View your competitions", CategoryListLogic.competitionLinkText(0))
        assertEquals("View your competitions", CategoryListLogic.competitionLinkText(-1))
        assertEquals("Voting in 1 competition", CategoryListLogic.competitionLinkText(1))
        assertEquals("Voting in 3 competitions", CategoryListLogic.competitionLinkText(3))
    }

    @Test
    fun `toListItem maps a category with the winner first`() {
        val category = Category(
            id = "cat",
            name = "Best Director",
            nominees = listOf(hamnet, sinners),
            winnerId = "sinners",
            correctNomineeIds = listOf("hamnet"),
            votingLocked = true
        )
        assertEquals(
            CategoryListItem(
                "cat",
                "Best Director",
                listOf(hamnet, sinners),
                true,
                listOf("sinners", "hamnet"),
                "hamnet"
            ),
            category.toListItem("hamnet")
        )
    }
}
