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
 *   prompt. After a permanent denial only system Settings can turn notifications on (the sheet's
 *   footnote says so; Profile has no working route yet, see CODE_REVIEW.md M18).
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
    fun classifyDenial(rationaleBeforeRequest: Boolean, rationaleAfterResult: Boolean): DenialOutcome = when {
        !rationaleBeforeRequest && rationaleAfterResult -> DenialOutcome.FIRST_DENIAL
        rationaleBeforeRequest && !rationaleAfterResult -> DenialOutcome.PERMANENTLY_DENIED
        else -> DenialOutcome.DISMISSED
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
