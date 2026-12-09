package com.aamsco.awardswithfriends.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Runs [block] and, while it throws, runs it again after each delay in [delaysMs], so it makes at
 * most `delaysMs.size + 1` attempts. Returns the first successful result.
 *
 * [shouldRetry] is checked before and after each wait. Once it returns false (for example, the
 * user signed out), no further attempt is made.
 *
 * @throws Exception the last failure, when every attempt failed or [shouldRetry] stopped the retries.
 *   Cancellation is never retried: it is rethrown at once.
 */
suspend fun <T> retryWithDelays(
    delaysMs: List<Long>,
    shouldRetry: () -> Boolean = { true },
    sleep: suspend (Long) -> Unit = { delay(it) },
    block: suspend () -> T
): T {
    var retriesDone = 0
    while (true) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (retriesDone >= delaysMs.size || !shouldRetry()) throw e
            sleep(delaysMs[retriesDone])
            retriesDone++
            if (!shouldRetry()) throw e
        }
    }
}
