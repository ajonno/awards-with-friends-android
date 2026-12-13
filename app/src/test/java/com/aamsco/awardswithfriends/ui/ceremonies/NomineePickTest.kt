package com.aamsco.awardswithfriends.ui.ceremonies

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pick and unpick rules for the nominee poster grid. A submitted pick is replaced by submitting
 * another nominee, and removed only through the backend's removeCeremonyVote after the user confirms.
 */
class NomineePickTest {

    private val open = true
    private val closed = false

    // --- Picking with no submitted vote ---

    @Test
    fun `first tap with no vote picks the nominee as an unsubmitted pick`() {
        val pick = NomineePick(submittedId = null).onTap("a", open)
        assertEquals("a", pick.selectedId)
        assertEquals("a", pick.draftId)
        assertTrue(pick.hasChanges)
    }

    @Test
    fun `tapping an unsubmitted pick again removes it`() {
        val pick = NomineePick(submittedId = null).onTap("a", open)
        assertEquals(PickTapEffect.REMOVE_PICK, pick.tapEffect("a", open))
        val removed = pick.onTap("a", open)
        assertNull(removed.selectedId)
        assertNull(removed.draftId)
        assertFalse(removed.hasChanges)
    }

    @Test
    fun `tapping another nominee moves an unsubmitted pick`() {
        val pick = NomineePick(submittedId = null).onTap("a", open).onTap("b", open)
        assertEquals("b", pick.selectedId)
        assertTrue(pick.hasChanges)
    }

    @Test
    fun `pick, remove, pick again works`() {
        val pick = NomineePick(submittedId = null)
            .onTap("a", open).onTap("a", open).onTap("a", open)
        assertEquals("a", pick.selectedId)
    }

    // --- With a submitted vote ---

    @Test
    fun `the submitted vote is the pick when there is no draft`() {
        val pick = NomineePick(submittedId = "s")
        assertEquals("s", pick.selectedId)
        assertNull(pick.draftId)
        assertFalse(pick.hasChanges)
    }

    @Test
    fun `tapping the submitted pick itself asks to remove it`() {
        val pick = NomineePick(submittedId = "s")
        assertEquals(PickTapEffect.REMOVE_SUBMITTED, pick.tapEffect("s", open))
        assertEquals(pick, pick.onTap("s", open))
        assertEquals("s", pick.onTap("s", open).selectedId)
    }

    @Test
    fun `tapping the submitted pick asks to remove it and leaves the selection alone`() {
        val pick = NomineePick(submittedId = "s")
        assertEquals(PickTapEffect.REMOVE_SUBMITTED, pick.tapEffect("s", open))
        assertEquals(pick, pick.onTap("s", open))
        assertEquals("s", pick.onTap("s", open).selectedId)
        assertFalse(pick.onTap("s", open).hasChanges)
    }

    @Test
    fun `a new pick over a submitted pick is a draft`() {
        val pick = NomineePick(submittedId = "s").onTap("n", open)
        assertEquals("n", pick.selectedId)
        assertEquals("n", pick.draftId)
        assertTrue(pick.hasChanges)
    }

    @Test
    fun `tapping a new pick made over a submitted pick reverts to the submitted pick`() {
        val pick = NomineePick(submittedId = "s").onTap("n", open)
        assertEquals(PickTapEffect.REVERT_TO_SUBMITTED, pick.tapEffect("n", open))
        val reverted = pick.onTap("n", open)
        assertEquals("s", reverted.selectedId)
        assertNull(reverted.draftId)
        assertFalse(reverted.hasChanges)
    }

    @Test
    fun `tapping the submitted nominee while a draft is elsewhere goes back to the vote`() {
        val pick = NomineePick(submittedId = "s").onTap("n", open)
        assertEquals(PickTapEffect.SELECT, pick.tapEffect("s", open))
        val back = pick.onTap("s", open)
        assertEquals("s", back.selectedId)
        assertFalse(back.hasChanges)
    }

    @Test
    fun `a submitted pick under a draft is reselected, not removed`() {
        val pick = NomineePick(submittedId = "s", rawDraftId = "d")
        assertEquals(PickTapEffect.SELECT, pick.tapEffect("s", open))
        assertEquals("s", pick.onTap("s", open).selectedId)
        assertEquals(PickTapEffect.REVERT_TO_SUBMITTED, pick.tapEffect("d", open))
    }

    @Test
    fun `a submitted pick can never be removed, whatever the tap sequence`() {
        val taps = listOf("s", "n", "n", "s", "s", "m", "n", "n", "s", "m", "m")
        var pick = NomineePick(submittedId = "s")
        for (tap in taps) {
            pick = pick.onTap(tap, open)
            assertEquals("after tap $tap", true, pick.selectedId != null)
        }
    }

    @Test
    fun `no tap ever leaves a draft equal to the submitted vote`() {
        val ids = listOf("s", "a", "b")
        var pick = NomineePick(submittedId = "s")
        for (i in 0 until 50) {
            pick = pick.onTap(ids[(i * 7 + i / 3) % ids.size], open)
            assertTrue(pick.draftId != "s")
            assertEquals(pick.draftId != null, pick.hasChanges)
        }
    }

    // --- Voting closed ---

    @Test
    fun `taps do nothing while voting is closed`() {
        val none = NomineePick(submittedId = null)
        assertEquals(PickTapEffect.NONE, none.tapEffect("a", closed))
        assertEquals(none, none.onTap("a", closed))

        val voted = NomineePick(submittedId = "s")
        assertEquals(PickTapEffect.NONE, voted.tapEffect("a", closed))
        assertEquals(voted, voted.onTap("a", closed))
    }

    @Test
    fun `a draft cannot be removed while voting is closed`() {
        val draft = NomineePick(submittedId = null).onTap("a", open)
        assertEquals(PickTapEffect.NONE, draft.tapEffect("a", closed))
        assertEquals(draft, draft.onTap("a", closed))
    }

    @Test
    fun `removing the submitted pick never happens while voting is closed`() {
        assertEquals(PickTapEffect.NONE, NomineePick(submittedId = "s").tapEffect("s", closed))
    }

    // --- Live vote changes ---

    @Test
    fun `a vote arriving for the draft nominee clears the draft`() {
        val draft = NomineePick(submittedId = null).onTap("a", open)
        val confirmed = draft.withSubmitted("a")
        assertEquals("a", confirmed.selectedId)
        assertNull(confirmed.draftId)
        assertFalse(confirmed.hasChanges)
        // After confirmation, tapping it asks to remove it (it is now the submitted pick).
        assertEquals(PickTapEffect.REMOVE_SUBMITTED, confirmed.tapEffect("a", open))
    }

    @Test
    fun `a different vote arriving keeps the draft`() {
        val draft = NomineePick(submittedId = "s").onTap("n", open)
        val updated = draft.withSubmitted("t")
        assertEquals("t", updated.submittedId)
        assertEquals("n", updated.selectedId)
        assertTrue(updated.hasChanges)
        assertEquals(PickTapEffect.REVERT_TO_SUBMITTED, updated.tapEffect("n", open))
        assertEquals("t", updated.onTap("n", open).selectedId)
    }

    @Test
    fun `a vote arriving with no draft becomes the pick`() {
        val pick = NomineePick(submittedId = null).withSubmitted("s")
        assertEquals("s", pick.selectedId)
        assertFalse(pick.hasChanges)
    }

    @Test
    fun `a raw draft equal to the vote is treated as no draft`() {
        val pick = NomineePick(submittedId = "s", rawDraftId = "s")
        assertNull(pick.draftId)
        assertFalse(pick.hasChanges)
        assertEquals(PickTapEffect.REMOVE_SUBMITTED, pick.tapEffect("s", open))
    }

    // --- What is drawn as the pick ---

    @Test
    fun `no pick is shown once a winner is announced`() {
        val voted = NomineePick(submittedId = "s")
        assertNull(voted.displayedPickId(hasWinner = true, votingEnabled = false))
        assertNull(voted.displayedPickId(hasWinner = true, votingEnabled = true))
        val draft = NomineePick(submittedId = null).onTap("a", open)
        assertNull(draft.displayedPickId(hasWinner = true, votingEnabled = false))
    }

    @Test
    fun `while voting is closed only the submitted pick is shown`() {
        val draft = NomineePick(submittedId = "s").onTap("n", open)
        assertEquals("s", draft.displayedPickId(hasWinner = false, votingEnabled = false))
        val unsubmitted = NomineePick(submittedId = null).onTap("a", open)
        assertNull(unsubmitted.displayedPickId(hasWinner = false, votingEnabled = false))
    }

    @Test
    fun `while voting is open the selected nominee is shown`() {
        assertEquals("n", NomineePick("s").onTap("n", open).displayedPickId(false, true))
        assertEquals("s", NomineePick("s").displayedPickId(false, true))
        assertNull(NomineePick(null).displayedPickId(false, true))
    }

    // --- Leaving the sheet ---

    @Test
    fun `leaving asks before discarding a draft while voting is open`() {
        val draft = NomineePick(submittedId = "s").onTap("n", open)
        assertTrue(draft.needsDiscardConfirmation(votingEnabled = true))
    }

    @Test
    fun `leaving does not ask once voting has closed, as the draft is hidden`() {
        val draft = NomineePick(submittedId = null).onTap("a", open)
        assertFalse(draft.needsDiscardConfirmation(votingEnabled = false))
    }

    @Test
    fun `leaving does not ask when there is no draft`() {
        assertFalse(NomineePick(submittedId = "s").needsDiscardConfirmation(votingEnabled = true))
        assertFalse(NomineePick(submittedId = null).needsDiscardConfirmation(votingEnabled = true))
    }

    // --- Pick card and fading (NomineeTileFade) ---

    @Test
    fun `gridShowsPick is false without a displayed pick`() {
        assertFalse(NomineeTileFade.gridShowsPick(null, listOf("a", "b")))
        assertFalse(NomineeTileFade.gridShowsPick(null, emptyList()))
    }

    @Test
    fun `gridShowsPick is false for an id that is not in the grid`() {
        assertFalse(NomineeTileFade.gridShowsPick("zzz", listOf("a", "b")))
        assertFalse(NomineeTileFade.gridShowsPick("a", emptyList()))
    }

    @Test
    fun `gridShowsPick is true for a nominee in the grid`() {
        assertTrue(NomineeTileFade.gridShowsPick("b", listOf("a", "b", "c")))
    }

    @Test
    fun `isDimmed follows the fade table`() {
        // Columns: name, isPicked, isWinner, gridShowsPick, expected
        data class FadeCase(
            val name: String,
            val isPicked: Boolean,
            val isWinner: Boolean,
            val gridShowsPick: Boolean,
            val expected: Boolean
        )
        val cases = listOf(
            FadeCase("no pick shown", false, false, false, false),
            FadeCase("this is the pick", true, false, true, false),
            FadeCase("another nominee is the pick", false, false, true, true),
            FadeCase("winner tile while a pick is shown", false, true, true, false),
            FadeCase("pick that is also the winner", true, true, true, false),
            FadeCase("winner announced, other tile", false, false, false, false)
        )
        for (fade in cases) {
            assertEquals(
                fade.name,
                fade.expected,
                NomineeTileFade.isDimmed(
                    isPicked = fade.isPicked,
                    isWinner = fade.isWinner,
                    gridShowsPick = fade.gridShowsPick
                )
            )
        }
    }

    @Test
    fun `open with a pick fades the other nominees`() {
        val ids = listOf("a", "b", "c")
        val winnerId: String? = null
        val pick = NomineePick(submittedId = null, rawDraftId = "b")
        val displayed = pick.displayedPickId(hasWinner = false, votingEnabled = true)
        val shows = NomineeTileFade.gridShowsPick(displayed, ids)
        val dimmed = ids.filter {
            NomineeTileFade.isDimmed(isPicked = displayed == it, isWinner = it == winnerId, gridShowsPick = shows)
        }.toSet()
        val card = ids.filter { displayed == it && it != winnerId }.toSet()
        assertEquals(setOf("b"), card)
        assertEquals(setOf("a", "c"), dimmed)
    }

    @Test
    fun `not in a competition fades nothing`() {
        val ids = listOf("a", "b", "c")
        val winnerId: String? = null
        val pick = NomineePick(submittedId = null)
        val displayed = pick.displayedPickId(hasWinner = false, votingEnabled = false)
        val shows = NomineeTileFade.gridShowsPick(displayed, ids)
        val dimmed = ids.filter {
            NomineeTileFade.isDimmed(isPicked = displayed == it, isWinner = it == winnerId, gridShowsPick = shows)
        }.toSet()
        val card = ids.filter { displayed == it && it != winnerId }.toSet()
        assertEquals(emptySet<String>(), card)
        assertEquals(emptySet<String>(), dimmed)
    }

    @Test
    fun `locked shows the submitted pick, not the draft`() {
        val ids = listOf("a", "b", "c")
        val winnerId: String? = null
        val pick = NomineePick(submittedId = "b", rawDraftId = "c")
        val displayed = pick.displayedPickId(hasWinner = false, votingEnabled = false)
        val shows = NomineeTileFade.gridShowsPick(displayed, ids)
        val dimmed = ids.filter {
            NomineeTileFade.isDimmed(isPicked = displayed == it, isWinner = it == winnerId, gridShowsPick = shows)
        }.toSet()
        val card = ids.filter { displayed == it && it != winnerId }.toSet()
        assertEquals(setOf("b"), card)
        assertEquals(setOf("a", "c"), dimmed)
    }

    @Test
    fun `winner announced fades nothing`() {
        val ids = listOf("a", "b", "c")
        val winnerId: String? = "a"
        val pick = NomineePick(submittedId = "b", rawDraftId = "b")
        val displayed = pick.displayedPickId(hasWinner = true, votingEnabled = false)
        val shows = NomineeTileFade.gridShowsPick(displayed, ids)
        val dimmed = ids.filter {
            NomineeTileFade.isDimmed(isPicked = displayed == it, isWinner = it == winnerId, gridShowsPick = shows)
        }.toSet()
        val card = ids.filter { displayed == it && it != winnerId }.toSet()
        assertEquals(emptySet<String>(), card)
        assertEquals(emptySet<String>(), dimmed)
    }

    @Test
    fun `a stale pick fades nothing`() {
        val ids = listOf("a", "b", "c")
        val winnerId: String? = null
        val pick = NomineePick(submittedId = null, rawDraftId = "zzz")
        val displayed = pick.displayedPickId(hasWinner = false, votingEnabled = true)
        val shows = NomineeTileFade.gridShowsPick(displayed, ids)
        val dimmed = ids.filter {
            NomineeTileFade.isDimmed(isPicked = displayed == it, isWinner = it == winnerId, gridShowsPick = shows)
        }.toSet()
        val card = ids.filter { displayed == it && it != winnerId }.toSet()
        assertEquals(emptySet<String>(), card)
        assertEquals(emptySet<String>(), dimmed)
    }

    // --- Removing a submitted pick (PickSheet) ---

    @Test
    fun `submit button shows the label, a spinner, or the removing text`() {
        // Columns: name, isVoting, isRemoving, hasSubmittedVote, expected
        data class ButtonCase(
            val name: String,
            val isVoting: Boolean,
            val isRemoving: Boolean,
            val hasSubmittedVote: Boolean,
            val expected: SubmitButtonContent
        )
        val cases = listOf(
            ButtonCase("no vote yet", false, false, false, SubmitButtonContent.Label("Submit Prediction")),
            ButtonCase("has a vote", false, false, true, SubmitButtonContent.Label("Update Prediction")),
            ButtonCase("saving", true, false, true, SubmitButtonContent.Spinner(null)),
            ButtonCase("removing while saving", true, true, true, SubmitButtonContent.Spinner("Removing your pick…")),
            ButtonCase("removing", false, true, true, SubmitButtonContent.Spinner("Removing your pick…"))
        )
        for (case in cases) {
            assertEquals(
                case.name,
                case.expected,
                PickSheet.submitButton(
                    isVoting = case.isVoting,
                    isRemoving = case.isRemoving,
                    hasSubmittedVote = case.hasSubmittedVote
                )
            )
        }
    }

    @Test
    fun `the pick removed notice shows only after a removal with no new pick`() {
        assertTrue(PickSheet.showsPickRemovedNotice(justRemoved = true, selectedId = null))
        assertFalse(PickSheet.showsPickRemovedNotice(justRemoved = true, selectedId = "n2"))
        assertFalse(PickSheet.showsPickRemovedNotice(justRemoved = false, selectedId = null))
        assertFalse(PickSheet.showsPickRemovedNotice(justRemoved = false, selectedId = "n2"))
    }

    @Test
    fun `the removing overlay shows only on a picked tile that is not a winner`() {
        // Columns: name, isRemoving, isPicked, isWinner, expected
        data class OverlayCase(
            val name: String,
            val isRemoving: Boolean,
            val isPicked: Boolean,
            val isWinner: Boolean,
            val expected: Boolean
        )
        val cases = listOf(
            OverlayCase("the pick being removed", true, true, false, true),
            OverlayCase("not removing", false, true, false, false),
            OverlayCase("removing, but this tile is not the pick", true, false, false, false),
            OverlayCase("removing, but this tile is a winner", true, false, true, false),
            OverlayCase("removing a winning pick", true, true, true, false)
        )
        for (case in cases) {
            assertEquals(
                case.name,
                case.expected,
                PickSheet.showsRemovingOverlay(
                    isRemoving = case.isRemoving,
                    isPicked = case.isPicked,
                    isWinner = case.isWinner
                )
            )
        }
    }

    @Test
    fun `removal wording matches iOS`() {
        assertEquals("Removing your pick", PickRemovalText.REMOVING_SUBTITLE)
        assertEquals("Removing your pick…", PickRemovalText.REMOVING_BUTTON)
        assertEquals("Pick removed. You can choose another nominee.", PickRemovalText.REMOVED_NOTICE)
    }
}
