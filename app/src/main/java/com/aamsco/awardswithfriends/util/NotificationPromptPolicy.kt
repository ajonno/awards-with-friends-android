package com.aamsco.awardswithfriends.util

/**
 * Decides whether the in-app "turn on notifications" prompt should be shown.
 *
 * - Android below 13 (API 33) never shows the prompt. POST_NOTIFICATIONS only became a
 *   runtime permission in Android 13. Earlier versions have notifications on by default.
 * - Signed-out users are never prompted. Notifications belong to an account.
 * - A granted permission is never prompted again.
 * - "Permanently denied" is recorded only when it is classified. The caller reads
 *   shouldShowRequestPermissionRationale just before launching the system request and again in
 *   the result callback, then classifies the result with [classifyDenial]. Only a
 *   [DenialOutcome.PERMANENTLY_DENIED] is persisted (as [Input.wasPermanentlyDenied]). The system
 *   will then no longer show its dialog, so our prompt would be a dead end and is hidden. Backing
 *   out of the dialog (Back or tapping outside) is [DenialOutcome.DISMISSED] and only snoozes the
 *   prompt. A request the system answers at once without showing its dialog (a "silent denial",
 *   see [isSilentDenial]) is also classified as permanent. After a permanent denial only system
 *   Settings can turn notifications on; the Profile notifications row opens that page
 *   (see [settingsRowState]).
 * - Snooze: each "Not now" (button, swipe, scrim tap or Back on the sheet), a first denial in the
 *   system dialog, and backing out of the system dialog snooze the prompt for 7 days. After 3 dismissals the prompt is never shown again.
 *
 * This object has no Android dependencies, so it can be unit tested on the JVM. The caller
 * reads the platform state and passes it in as an [Input].
 */
object NotificationPromptPolicy {
    /** Build.VERSION_CODES.TIRAMISU */
    const val POST_NOTIFICATIONS_MIN_SDK: Int = 33
    const val SNOOZE_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L
    const val MAX_DISMISSALS: Int = 3

    /**
     * A denied result that arrives sooner than this after the request was launched cannot have
     * come from a person answering the system dialog: the system denied without showing it (the
     * permission is already fixed to "denied", e.g. after two denials before this app tracked
     * them). On an API 36 emulator a silent denial returned about 35 ms after the launch (the
     * framework answers without starting the permission activity). A shown dialog needs its
     * enter animation plus a human reaction before Back or "Don't allow" can land, which is
     * well above this limit (an adb-scripted Back took about 3 s end to end).
     */
    const val SILENT_DENIAL_MAX_MILLIS: Long = 500L

    /** Everything [shouldShow] needs. The caller reads the platform state and passes it in. */
    data class Input(
        val sdkInt: Int,
        val isAuthenticated: Boolean,
        val isPermissionGranted: Boolean,
        /**
         * True once a system-dialog result has been classified as
         * [DenialOutcome.PERMANENTLY_DENIED] (persisted by the caller).
         */
        val wasPermanentlyDenied: Boolean,
        val shouldShowRationale: Boolean,
        val lastDismissedAtMillis: Long?,
        val dismissCount: Int,
        val nowMillis: Long
    )

    /**
     * True when a permanent denial was recorded and the system still would not show its dialog.
     * If the user later grants it in Settings, or the system resets it so rationale is true
     * again, this returns false and the prompt may show again.
     */
    fun isPermanentlyDenied(
        wasPermanentlyDenied: Boolean,
        isPermissionGranted: Boolean,
        shouldShowRationale: Boolean
    ): Boolean = wasPermanentlyDenied && !isPermissionGranted && !shouldShowRationale

    /** How a "denied" result from the system permission dialog should be treated. */
    enum class DenialOutcome {
        /** First "Don't allow": the system will ask once more. Snooze like "Not now". */
        FIRST_DENIAL,
        /** Second "Don't allow" (or "don't ask again"): the system will not show its dialog again. */
        PERMANENTLY_DENIED,
        /** Back / tap outside the dialog (or a denial we cannot classify): not a decision. Snooze like "Not now". */
        DISMISSED
    }

    /**
     * Classifies a "denied" result from the system permission dialog. The caller reads
     * shouldShowRequestPermissionRationale just before launching the request
     * ([rationaleBeforeRequest]) and again in the result callback ([rationaleAfterResult]).
     *
     * On Android 11+ the rationale flag moves like this:
     * - Before any decision it is false.
     * - After a first "Don't allow" it becomes true, so the system will ask once more.
     * - After a second "Don't allow" (or "don't ask again") it becomes false again, so the
     *   system will not show its dialog.
     * - Dismissing the dialog without choosing (Back or tapping outside) leaves it unchanged:
     *   false -> false, or true -> true. An unchanged flag means [DenialOutcome.DISMISSED].
     *   Backing out on the second ask (true -> true) is also DISMISSED.
     */
    fun classifyDenial(
        rationaleBeforeRequest: Boolean,
        rationaleAfterResult: Boolean,
        elapsedMillis: Long = Long.MAX_VALUE
    ): DenialOutcome = when {
        !rationaleBeforeRequest && rationaleAfterResult -> DenialOutcome.FIRST_DENIAL
        rationaleBeforeRequest && !rationaleAfterResult -> DenialOutcome.PERMANENTLY_DENIED
        isSilentDenial(rationaleBeforeRequest, rationaleAfterResult, elapsedMillis) ->
            DenialOutcome.PERMANENTLY_DENIED
        else -> DenialOutcome.DISMISSED
    }

    /**
     * True when the system denied the request without showing its dialog: the rationale flag was
     * false before and after, and the result came back within [SILENT_DENIAL_MAX_MILLIS] of the
     * launch ([elapsedMillis], measured with a monotonic clock). Backing out of a dialog that was
     * shown also leaves the flag false -> false, but takes longer. A negative [elapsedMillis]
     * (bad input) is not treated as silent. The caller should open the app's notification
     * settings, because tapping "Turn on" again would do nothing.
     */
    fun isSilentDenial(
        rationaleBeforeRequest: Boolean,
        rationaleAfterResult: Boolean,
        elapsedMillis: Long
    ): Boolean = !rationaleBeforeRequest && !rationaleAfterResult &&
        elapsedMillis in 0 until SILENT_DENIAL_MAX_MILLIS

    /** What the Profile notifications row shows, and what tapping it does. */
    enum class SettingsRowState {
        /** Notifications are on. Shows "On"; a tap opens the app's notification settings. */
        ON,
        /** API 33+, not granted, and the system will still show its dialog. Shows "Turn on notifications"; a tap runs the system request directly. */
        TURN_ON,
        /** Off and the system will not ask (permanently denied, or turned off in Settings). Shows "Off" with a hint; a tap opens the app's notification settings. */
        OFF
    }

    /**
     * Maps platform state to the Profile notifications row. Rules in order, first match wins:
     * 1. [appNotificationsEnabled] (NotificationManagerCompat.areNotificationsEnabled) -> [SettingsRowState.ON].
     *    On API 33+ this is false whenever POST_NOTIFICATIONS is not granted.
     * 2. API 33+, not granted and not [isPermanentlyDenied] -> [SettingsRowState.TURN_ON]. The
     *    row ignores the prompt's snooze and dismissal limit: the user asked explicitly.
     * 3. Anything else -> [SettingsRowState.OFF]: permanently denied, turned off in Settings
     *    while granted, or turned off on API 30-32 (where there is no runtime permission).
     */
    fun settingsRowState(
        sdkInt: Int,
        appNotificationsEnabled: Boolean,
        isPermissionGranted: Boolean,
        wasPermanentlyDenied: Boolean,
        shouldShowRationale: Boolean
    ): SettingsRowState = when {
        appNotificationsEnabled -> SettingsRowState.ON
        sdkInt >= POST_NOTIFICATIONS_MIN_SDK && !isPermissionGranted &&
            !isPermanentlyDenied(wasPermanentlyDenied, isPermissionGranted, shouldShowRationale) ->
            SettingsRowState.TURN_ON
        else -> SettingsRowState.OFF
    }

    /** Returns true when the prompt should be shown. Rules are checked in order; first match wins. */
    fun shouldShow(input: Input): Boolean {
        // 1. Before Android 13, POST_NOTIFICATIONS is not a runtime permission, so never prompt.
        if (input.sdkInt < POST_NOTIFICATIONS_MIN_SDK) return false

        // 2. Notifications belong to a signed-in user, so do not prompt before sign-in.
        if (!input.isAuthenticated) return false

        // 3. Permission already granted, so there is nothing to ask for.
        if (input.isPermissionGranted) return false

        // 4. A classified permanent denial was persisted and the system still will not show its
        //    dialog, so our prompt would be a dead end.
        if (isPermanentlyDenied(
                input.wasPermanentlyDenied,
                input.isPermissionGranted,
                input.shouldShowRationale
            )
        ) return false

        // 5. The user has dismissed the prompt too many times.
        if (input.dismissCount >= MAX_DISMISSALS) return false

        // 6. Snoozed after a recent dismissal. A negative difference (clock moved backwards)
        //    also returns false, so the prompt stays snoozed.
        val lastDismissed = input.lastDismissedAtMillis
        if (lastDismissed != null && (input.nowMillis - lastDismissed) < SNOOZE_MILLIS) return false

        // 7. No rule matched, so show the prompt.
        return true
    }
}
