package com.aamsco.awardswithfriends.ui.ceremonies

/**
 * What tapping a nominee poster does. Used both to apply the tap and to describe it to
 * accessibility services before it happens.
 */
enum class PickTapEffect {
    /** The nominee becomes the pick. */
    SELECT,

    /** The tapped nominee is an unsubmitted pick and there is no submitted pick: it is removed. */
    REMOVE_PICK,

    /** The tapped nominee is a new pick made over a submitted pick: the submitted pick returns. */
    REVERT_TO_SUBMITTED,

    /**
     * The tapped nominee is the submitted pick itself: the sheet asks to remove it, and the
     * backend (`removeCeremonyVote`) deletes it once the user confirms. The draft is untouched.
     */
    REMOVE_SUBMITTED,

    /** Nothing happens: voting is closed. */
    NONE
}

/**
 * The user's pick in one category, as a submitted vote plus at most one unsubmitted draft.
 *
 * Clients may not write votes directly. A submitted pick is replaced by submitting another
 * nominee (`castCeremonyVote`) and removed only through `removeCeremonyVote`, after the user
 * confirms. The tap rules:
 * - an unsubmitted pick is removed by tapping it again;
 * - a new pick made over a submitted pick reverts to the submitted pick when tapped again;
 * - tapping the submitted pick itself asks to remove it ([PickTapEffect.REMOVE_SUBMITTED]).
 *
 * Only [draftId] is local state; [submittedId] always comes from the live vote, so a vote that
 * arrives or changes while the sheet is open is picked up without resetting the draft.
 */
data class NomineePick(
    val submittedId: String?,
    private val rawDraftId: String? = null
) {
    /** The unsubmitted pick, or null when the pick is the submitted vote (or there is none). */
    val draftId: String? = rawDraftId?.takeIf { it != submittedId }

    /** The nominee currently picked in the sheet: the draft if there is one, else the vote. */
    val selectedId: String? get() = draftId ?: submittedId

    /** True when Submit would change the stored vote. */
    val hasChanges: Boolean get() = draftId != null

    /**
     * Whether leaving the sheet should ask before discarding the draft. Not once voting has
     * closed: the draft is then hidden and cannot be submitted, so there is nothing to lose.
     */
    fun needsDiscardConfirmation(votingEnabled: Boolean): Boolean = hasChanges && votingEnabled

    fun tapEffect(nomineeId: String, votingEnabled: Boolean): PickTapEffect = when {
        !votingEnabled -> PickTapEffect.NONE
        nomineeId != selectedId -> PickTapEffect.SELECT
        draftId == null -> PickTapEffect.REMOVE_SUBMITTED // the submitted pick itself
        submittedId == null -> PickTapEffect.REMOVE_PICK
        else -> PickTapEffect.REVERT_TO_SUBMITTED
    }

    fun onTap(nomineeId: String, votingEnabled: Boolean): NomineePick =
        when (tapEffect(nomineeId, votingEnabled)) {
            PickTapEffect.SELECT -> copy(rawDraftId = nomineeId)
            PickTapEffect.REMOVE_PICK, PickTapEffect.REVERT_TO_SUBMITTED -> copy(rawDraftId = null)
            // Removing the submitted pick needs the user's confirmation and a backend call, so the
            // tap itself changes nothing here; the sheet shows the confirmation.
            PickTapEffect.REMOVE_SUBMITTED, PickTapEffect.NONE -> this
        }

    /** The same draft against a newer submitted vote. A draft equal to the new vote is dropped. */
    fun withSubmitted(newSubmittedId: String?): NomineePick =
        NomineePick(submittedId = newSubmittedId, rawDraftId = draftId)

    /**
     * The nominee to draw as the user's pick. Nothing once a winner is announced (the winner's
     * gold treatment takes over), and only the submitted vote while voting is closed, so a draft
     * left over from before a lock never looks like a stored pick.
     */
    fun displayedPickId(hasWinner: Boolean, votingEnabled: Boolean): String? = when {
        hasWinner -> null
        !votingEnabled -> submittedId
        else -> selectedId
    }
}
