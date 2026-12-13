package com.aamsco.awardswithfriends.ui.home

import com.aamsco.awardswithfriends.data.model.Ceremony
import com.aamsco.awardswithfriends.data.model.CeremonyStatus

/** Which ceremonies Create Competition offers, and which one it selects. */
object CreateCompetitionCeremonies {

    /**
     * Ceremonies a competition can be created for, in the given order. Hidden ceremonies are for
     * testing and completed ones are over, so neither is offered.
     */
    fun offered(ceremonies: List<Ceremony>): List<Ceremony> =
        ceremonies.filter { !it.hidden && it.ceremonyStatus != CeremonyStatus.COMPLETED }

    /**
     * The ceremony to select: the current one while it is still offered, otherwise the first one
     * offered; null when none is offered.
     */
    fun selection(currentId: String?, offered: List<Ceremony>): String? =
        currentId?.takeIf { id -> offered.any { it.id == id } } ?: offered.firstOrNull()?.id
}
