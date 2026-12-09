package com.aamsco.awardswithfriends.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPromptPolicyTest {

    private val NOW = 1_800_000_000_000L

    private fun eligible(): NotificationPromptPolicy.Input = NotificationPromptPolicy.Input(
        sdkInt = 33,
        isAuthenticated = true,
        isPermissionGranted = false,
        wasPermanentlyDenied = false,
        shouldShowRationale = false,
        lastDismissedAtMillis = null,
        dismissCount = 0,
        nowMillis = NOW
    )

    @Test
    fun `shows for a fresh signed-in user on API 33`() {
        assertTrue(NotificationPromptPolicy.shouldShow(eligible()))
    }

    @Test
    fun `shows on API 36`() {
        assertTrue(NotificationPromptPolicy.shouldShow(eligible().copy(sdkInt = 36)))
    }

    @Test
    fun `never shows below API 33`() {
        for (sdk in listOf(30, 31, 32)) {
            assertFalse(
                "sdkInt $sdk should not show",
                NotificationPromptPolicy.shouldShow(eligible().copy(sdkInt = sdk))
            )
        }
    }

    @Test
    fun `does not show when signed out`() {
        assertFalse(NotificationPromptPolicy.shouldShow(eligible().copy(isAuthenticated = false)))
    }

    @Test
    fun `does not show when permission already granted`() {
        assertFalse(NotificationPromptPolicy.shouldShow(eligible().copy(isPermissionGranted = true)))
    }

    @Test
    fun `does not show when granted even after a permanent denial was recorded`() {
        assertFalse(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(isPermissionGranted = true, wasPermanentlyDenied = true)
            )
        )
    }

    @Test
    fun `shows after first system denial once snooze has passed`() {
        assertTrue(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(
                    wasPermanentlyDenied = false,
                    shouldShowRationale = true,
                    dismissCount = 1,
                    lastDismissedAtMillis = NOW - NotificationPromptPolicy.SNOOZE_MILLIS
                )
            )
        )
    }

    @Test
    fun `does not show when permanently denied`() {
        assertFalse(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(wasPermanentlyDenied = true, shouldShowRationale = false)
            )
        )
    }

    @Test
    fun `shows again if rationale returns after a recorded permanent denial`() {
        assertTrue(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(wasPermanentlyDenied = true, shouldShowRationale = true)
            )
        )
    }

    @Test
    fun `backing out of the system dialog only snoozes`() {
        assertTrue(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(
                    wasPermanentlyDenied = false,
                    shouldShowRationale = false,
                    dismissCount = 1,
                    lastDismissedAtMillis = NOW - NotificationPromptPolicy.SNOOZE_MILLIS
                )
            )
        )
    }

    @Test
    fun `rationale false without a recorded permanent denial still shows`() {
        assertTrue(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(wasPermanentlyDenied = false, shouldShowRationale = false)
            )
        )
    }

    @Test
    fun `does not show within snooze window`() {
        assertFalse(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(
                    dismissCount = 1,
                    lastDismissedAtMillis = NOW - NotificationPromptPolicy.SNOOZE_MILLIS + 1
                )
            )
        )
    }

    @Test
    fun `shows exactly when snooze window ends`() {
        assertTrue(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(
                    dismissCount = 1,
                    lastDismissedAtMillis = NOW - NotificationPromptPolicy.SNOOZE_MILLIS
                )
            )
        )
    }

    @Test
    fun `does not show right after dismissal`() {
        assertFalse(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(dismissCount = 1, lastDismissedAtMillis = NOW)
            )
        )
    }

    @Test
    fun `stays snoozed if clock went backwards`() {
        assertFalse(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(dismissCount = 1, lastDismissedAtMillis = NOW + 60_000L)
            )
        )
    }

    @Test
    fun `shows after two dismissals once snoozed out`() {
        assertTrue(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(
                    dismissCount = 2,
                    lastDismissedAtMillis = NOW - NotificationPromptPolicy.SNOOZE_MILLIS * 2
                )
            )
        )
    }

    @Test
    fun `never shows after max dismissals`() {
        assertFalse(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(
                    dismissCount = 3,
                    lastDismissedAtMillis = NOW - NotificationPromptPolicy.SNOOZE_MILLIS * 10
                )
            )
        )
    }

    @Test
    fun `never shows after more than max dismissals`() {
        assertFalse(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(dismissCount = 5, lastDismissedAtMillis = null)
            )
        )
    }

    @Test
    fun `snooze constant is seven days`() {
        assertEquals(604_800_000L, NotificationPromptPolicy.SNOOZE_MILLIS)
    }

    @Test
    fun `isPermanentlyDenied truth table`() {
        // Arguments: (wasPermanentlyDenied, isPermissionGranted, shouldShowRationale)
        // Only (true, false, false) is a permanent denial.
        assertFalse(NotificationPromptPolicy.isPermanentlyDenied(false, false, false))
        assertFalse(NotificationPromptPolicy.isPermanentlyDenied(false, false, true))
        assertFalse(NotificationPromptPolicy.isPermanentlyDenied(false, true, false))
        assertFalse(NotificationPromptPolicy.isPermanentlyDenied(false, true, true))
        assertTrue(NotificationPromptPolicy.isPermanentlyDenied(true, false, false))
        assertFalse(NotificationPromptPolicy.isPermanentlyDenied(true, false, true))
        assertFalse(NotificationPromptPolicy.isPermanentlyDenied(true, true, false))
        assertFalse(NotificationPromptPolicy.isPermanentlyDenied(true, true, true))
    }

    @Test
    fun `classifyDenial first denial`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.FIRST_DENIAL,
            NotificationPromptPolicy.classifyDenial(false, true)
        )
    }

    @Test
    fun `classifyDenial second denial is permanent`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.PERMANENTLY_DENIED,
            NotificationPromptPolicy.classifyDenial(true, false)
        )
    }

    @Test
    fun `classifyDenial back out before any decision is dismissed`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.DISMISSED,
            NotificationPromptPolicy.classifyDenial(false, false)
        )
    }

    @Test
    fun `classifyDenial back out on second ask is dismissed`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.DISMISSED,
            NotificationPromptPolicy.classifyDenial(true, true)
        )
    }
}
