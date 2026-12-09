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

    @Test
    fun `isSilentDenial true for false-false result within threshold`() {
        assertTrue(NotificationPromptPolicy.isSilentDenial(false, false, 0L))
        assertTrue(
            NotificationPromptPolicy.isSilentDenial(
                false,
                false,
                NotificationPromptPolicy.SILENT_DENIAL_MAX_MILLIS - 1
            )
        )
    }

    @Test
    fun `isSilentDenial false at or after threshold`() {
        assertFalse(
            NotificationPromptPolicy.isSilentDenial(
                false,
                false,
                NotificationPromptPolicy.SILENT_DENIAL_MAX_MILLIS
            )
        )
        assertFalse(NotificationPromptPolicy.isSilentDenial(false, false, 5_000L))
    }

    @Test
    fun `isSilentDenial false when rationale was or became true`() {
        assertFalse(NotificationPromptPolicy.isSilentDenial(true, false, 10L))
        assertFalse(NotificationPromptPolicy.isSilentDenial(false, true, 10L))
        assertFalse(NotificationPromptPolicy.isSilentDenial(true, true, 10L))
    }

    @Test
    fun `isSilentDenial false for negative elapsed time`() {
        assertFalse(NotificationPromptPolicy.isSilentDenial(false, false, -1L))
    }

    @Test
    fun `classifyDenial fast false-false result is permanent`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.PERMANENTLY_DENIED,
            NotificationPromptPolicy.classifyDenial(false, false, 50L)
        )
    }

    @Test
    fun `classifyDenial slow false-false result is dismissed`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.DISMISSED,
            NotificationPromptPolicy.classifyDenial(
                false,
                false,
                NotificationPromptPolicy.SILENT_DENIAL_MAX_MILLIS
            )
        )
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.DISMISSED,
            NotificationPromptPolicy.classifyDenial(false, false, 3_000L)
        )
    }

    @Test
    fun `classifyDenial without elapsed time keeps old behaviour`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.DISMISSED,
            NotificationPromptPolicy.classifyDenial(false, false)
        )
    }

    @Test
    fun `classifyDenial fast first denial is still first denial`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.FIRST_DENIAL,
            NotificationPromptPolicy.classifyDenial(false, true, 50L)
        )
    }

    @Test
    fun `classifyDenial fast true-true back out is dismissed`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.DISMISSED,
            NotificationPromptPolicy.classifyDenial(true, true, 50L)
        )
    }

    @Test
    fun `classifyDenial true-false is permanent at any speed`() {
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.PERMANENTLY_DENIED,
            NotificationPromptPolicy.classifyDenial(true, false, 50L)
        )
        assertEquals(
            NotificationPromptPolicy.DenialOutcome.PERMANENTLY_DENIED,
            NotificationPromptPolicy.classifyDenial(true, false, 5_000L)
        )
    }

    @Test
    fun `silent denial threshold is 500 ms`() {
        assertEquals(500L, NotificationPromptPolicy.SILENT_DENIAL_MAX_MILLIS)
    }

    @Test
    fun `row is On when notifications enabled on API 33 plus`() {
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.ON,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 33,
                appNotificationsEnabled = true,
                isPermissionGranted = true,
                wasPermanentlyDenied = false,
                shouldShowRationale = false
            )
        )
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.ON,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 36,
                appNotificationsEnabled = true,
                isPermissionGranted = true,
                wasPermanentlyDenied = false,
                shouldShowRationale = false
            )
        )
    }

    @Test
    fun `row is Turn on for a fresh user on API 33 plus`() {
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.TURN_ON,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 33,
                appNotificationsEnabled = false,
                isPermissionGranted = false,
                wasPermanentlyDenied = false,
                shouldShowRationale = false
            )
        )
    }

    @Test
    fun `row is Turn on after a first denial`() {
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.TURN_ON,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 34,
                appNotificationsEnabled = false,
                isPermissionGranted = false,
                wasPermanentlyDenied = false,
                shouldShowRationale = true
            )
        )
    }

    @Test
    fun `row is Off when permanently denied`() {
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.OFF,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 33,
                appNotificationsEnabled = false,
                isPermissionGranted = false,
                wasPermanentlyDenied = true,
                shouldShowRationale = false
            )
        )
    }

    @Test
    fun `row is Turn on when a stale permanent denial has rationale again`() {
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.TURN_ON,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 33,
                appNotificationsEnabled = false,
                isPermissionGranted = false,
                wasPermanentlyDenied = true,
                shouldShowRationale = true
            )
        )
    }

    @Test
    fun `row is Off when granted but turned off in Settings`() {
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.OFF,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 33,
                appNotificationsEnabled = false,
                isPermissionGranted = true,
                wasPermanentlyDenied = false,
                shouldShowRationale = false
            )
        )
    }

    @Test
    fun `row is On below API 33 when enabled`() {
        for (sdk in listOf(30, 31, 32)) {
            assertEquals(
                "sdkInt $sdk enabled should be ON",
                NotificationPromptPolicy.SettingsRowState.ON,
                NotificationPromptPolicy.settingsRowState(
                    sdkInt = sdk,
                    appNotificationsEnabled = true,
                    isPermissionGranted = true,
                    wasPermanentlyDenied = false,
                    shouldShowRationale = false
                )
            )
        }
    }

    @Test
    fun `row is Off below API 33 when disabled`() {
        for (sdk in listOf(30, 31, 32)) {
            assertEquals(
                "sdkInt $sdk disabled should be OFF",
                NotificationPromptPolicy.SettingsRowState.OFF,
                NotificationPromptPolicy.settingsRowState(
                    sdkInt = sdk,
                    appNotificationsEnabled = false,
                    isPermissionGranted = true,
                    wasPermanentlyDenied = false,
                    shouldShowRationale = false
                )
            )
        }
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.OFF,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 30,
                appNotificationsEnabled = false,
                isPermissionGranted = false,
                wasPermanentlyDenied = false,
                shouldShowRationale = false
            )
        )
    }

    @Test
    fun `row is On when enabled even if a permanent denial was recorded`() {
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.ON,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 33,
                appNotificationsEnabled = true,
                isPermissionGranted = true,
                wasPermanentlyDenied = true,
                shouldShowRationale = false
            )
        )
    }

    @Test
    fun `row ignores the prompt snooze and dismissal limit`() {
        // Same platform state: the Profile row offers "Turn on" (the user asked explicitly),
        // while the automatic prompt is suppressed once the dismissal limit is reached.
        assertEquals(
            NotificationPromptPolicy.SettingsRowState.TURN_ON,
            NotificationPromptPolicy.settingsRowState(
                sdkInt = 33,
                appNotificationsEnabled = false,
                isPermissionGranted = false,
                wasPermanentlyDenied = false,
                shouldShowRationale = false
            )
        )
        assertFalse(
            NotificationPromptPolicy.shouldShow(
                eligible().copy(dismissCount = NotificationPromptPolicy.MAX_DISMISSALS)
            )
        )
    }
}
