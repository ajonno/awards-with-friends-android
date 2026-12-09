package com.aamsco.awardswithfriends.ui.navigation

import android.os.Bundle

/**
 * Where a tapped push notification takes the user, read from the notification's data payload.
 *
 * player_joined carries competitionId. new_ceremony and voting_locked carry ceremonyId, plus
 * ceremonyYear and event from backends that send them; without a year the Ceremonies tab opens.
 */
sealed interface PushRoute {
    data class Competition(val competitionId: String) : PushRoute

    data class Ceremony(
        val ceremonyId: String,
        val ceremonyYear: String,
        val event: String?
    ) : PushRoute

    data object CeremoniesTab : PushRoute

    companion object {
        fun fromExtras(extras: Bundle?): PushRoute? {
            if (extras == null) return null

            extras.nonBlankString("competitionId")?.let { return Competition(it) }

            val ceremonyId = extras.nonBlankString("ceremonyId") ?: return null
            val ceremonyYear = extras.nonBlankString("ceremonyYear") ?: return CeremoniesTab
            return Ceremony(ceremonyId, ceremonyYear, extras.nonBlankString("event"))
        }

        private fun Bundle.nonBlankString(key: String): String? =
            getString(key)?.takeIf { it.isNotBlank() }
    }
}
