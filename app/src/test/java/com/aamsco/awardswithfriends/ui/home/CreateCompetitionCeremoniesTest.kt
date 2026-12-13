package com.aamsco.awardswithfriends.ui.home

import com.aamsco.awardswithfriends.data.model.Ceremony
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CreateCompetitionCeremoniesTest {

    private fun ceremony(id: String, status: String = "upcoming", hidden: Boolean = false) =
        Ceremony(id = id, name = id, year = "2027", event = "ev-oscars", status = status, hidden = hidden)

    private val oscars27 = ceremony("oscars-27")
    private val globes27Live = ceremony("globes-27", status = "live")
    private val oscars26Completed = ceremony("oscars-26", status = "completed")
    private val bafta26Complete = ceremony("bafta-26", status = "complete")
    private val codexHidden = ceremony("codex-26", hidden = true)
    private val oldHiddenCompleted = ceremony("old-hidden", status = "completed", hidden = true)

    private fun ids(ceremonies: List<Ceremony>) = ceremonies.map { it.id }

    // ---- offered ----

    @Test
    fun hiddenUpcomingCeremonyIsNotOffered() {
        assertEquals(listOf("oscars-27"), ids(CreateCompetitionCeremonies.offered(listOf(codexHidden, oscars27))))
    }

    @Test
    fun completedCeremoniesAreNotOfferedInEitherSpelling() {
        val offered = CreateCompetitionCeremonies.offered(listOf(oscars26Completed, bafta26Complete, oscars27))
        assertEquals(listOf("oscars-27"), ids(offered))
    }

    @Test
    fun hiddenAndCompletedCeremonyIsNotOffered() {
        assertEquals(emptyList<String>(), ids(CreateCompetitionCeremonies.offered(listOf(oldHiddenCompleted))))
    }

    @Test
    fun upcomingAndLiveVisibleCeremoniesAreOfferedInTheGivenOrder() {
        val all = listOf(globes27Live, codexHidden, oscars26Completed, oscars27, bafta26Complete)
        assertEquals(listOf("globes-27", "oscars-27"), ids(CreateCompetitionCeremonies.offered(all)))
    }

    @Test
    fun unknownStatusCountsAsUpcomingAndIsOffered() {
        val odd = ceremony("odd", status = "draft")
        assertEquals(listOf("odd"), ids(CreateCompetitionCeremonies.offered(listOf(odd))))
    }

    @Test
    fun emptyListOffersNothing() {
        assertEquals(emptyList<String>(), ids(CreateCompetitionCeremonies.offered(emptyList())))
    }

    // ---- selection ----

    @Test
    fun noCurrentSelectionPicksTheFirstOffered() {
        assertEquals("globes-27", CreateCompetitionCeremonies.selection(null, listOf(globes27Live, oscars27)))
    }

    @Test
    fun currentSelectionIsKeptWhileStillOffered() {
        assertEquals("oscars-27", CreateCompetitionCeremonies.selection("oscars-27", listOf(globes27Live, oscars27)))
    }

    @Test
    fun currentSelectionNoLongerOfferedFallsBackToTheFirstOffered() {
        // The selected ceremony was hidden or completed in a later snapshot.
        assertEquals("globes-27", CreateCompetitionCeremonies.selection("codex-26", listOf(globes27Live, oscars27)))
    }

    @Test
    fun nothingOfferedSelectsNothing() {
        assertNull(CreateCompetitionCeremonies.selection(null, emptyList()))
        assertNull(CreateCompetitionCeremonies.selection("oscars-27", emptyList()))
    }

    @Test
    fun hiddenCeremonyListedFirstIsNeverTheDefault() {
        // The DEV bug: a hidden upcoming ceremony first in the list was preselected.
        val offered = CreateCompetitionCeremonies.offered(listOf(codexHidden, oscars26Completed, oscars27))
        assertEquals("oscars-27", CreateCompetitionCeremonies.selection(null, offered))
    }
}
