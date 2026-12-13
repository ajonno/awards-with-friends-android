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

/**
 * Fading the other nominees once one is drawn as the pick. Matches iOS `NomineePick.showsPick`
 * and `NomineePosterCellState.isDimmed`.
 */
object NomineeTileFade {
    /** Whether the grid draws a pick: the displayed pick is one of the category's nominees. A stale id fades nothing. */
    fun gridShowsPick(displayedPickId: String?, nomineeIds: List<String>): Boolean =
        displayedPickId != null && displayedPickId in nomineeIds

    /**
     * Whether a tile fades: the grid shows a pick and this nominee is neither the pick nor a
     * winner. Only the poster fades and the title turns grey; the tile can still be tapped.
     */
    fun isDimmed(isPicked: Boolean, isWinner: Boolean, gridShowsPick: Boolean): Boolean =
        gridShowsPick && !isPicked && !isWinner
}

/** Wording for removing a submitted pick. iOS's `PickRemovalText` uses the same text. */
object PickRemovalText {
    /** The subtitle and state description of the tile being removed. */
    const val REMOVING_SUBTITLE = "Removing your pick"

    /** The sheet's bottom button while the pick is being removed. */
    const val REMOVING_BUTTON = "Removing your pick…"

    /** The notice once the pick is gone. The sheet stays open. */
    const val REMOVED_NOTICE = "Pick removed. You can choose another nominee."
}

/** What the sheet's bottom button shows. */
sealed interface SubmitButtonContent {
    /** A spinner, with [label] beside it when there is one. */
    data class Spinner(val label: String?) : SubmitButtonContent

    /** The button's normal text. */
    data class Label(val text: String) : SubmitButtonContent
}

/** Rules for the category sheet around saving and removing a pick. Matches iOS's `PickSheet`. */
object PickSheet {
    /**
     * The bottom button: "Removing your pick…" with a spinner while removing, a spinner alone
     * while saving, otherwise "Update Prediction" or "Submit Prediction".
     */
    fun submitButton(isVoting: Boolean, isRemoving: Boolean, hasSubmittedVote: Boolean): SubmitButtonContent = when {
        isRemoving -> SubmitButtonContent.Spinner(PickRemovalText.REMOVING_BUTTON)
        isVoting -> SubmitButtonContent.Spinner(null)
        else -> SubmitButtonContent.Label(if (hasSubmittedVote) "Update Prediction" else "Submit Prediction")
    }

    /** The "Pick removed" notice shows after a removal until the user picks another nominee. */
    fun showsPickRemovedNotice(justRemoved: Boolean, selectedId: String?): Boolean =
        justRemoved && selectedId == null

    /** Whether a tile shows the removing spinner: its pick is being removed, and it is not a winner. */
    fun showsRemovingOverlay(isRemoving: Boolean, isPicked: Boolean, isWinner: Boolean): Boolean =
        isRemoving && isPicked && !isWinner
}
