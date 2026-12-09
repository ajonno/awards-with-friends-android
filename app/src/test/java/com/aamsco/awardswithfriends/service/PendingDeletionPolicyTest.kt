package com.aamsco.awardswithfriends.service

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for settling a pending account deletion (CODE_REVIEW.md M43). */
class PendingDeletionPolicyTest {

    private val window = PendingDeletionPolicy.STILL_RUNNING_WINDOW_MS
    private val start = 1_000_000L
    private val pending = PendingDeletion("a", start)

    @Test
    fun `nobody signed in clears the deletion`() {
        assertEquals(
            PendingDeletionDecision.CLEAR,
            PendingDeletionPolicy.decide(pending, null, start, AccountCheck.UNKNOWN)
        )
    }

    @Test
    fun `another account signed in clears the deletion`() {
        assertEquals(
            PendingDeletionDecision.CLEAR,
            PendingDeletionPolicy.decide(pending, "b", start, AccountCheck.GONE)
        )
    }

    @Test
    fun `a gone account signs out`() {
        assertEquals(
            PendingDeletionDecision.SIGN_OUT_AND_CLEAR,
            PendingDeletionPolicy.decide(pending, "a", start, AccountCheck.GONE)
        )
    }

    @Test
    fun `an unknown answer keeps blocking however long it has been`() {
        assertEquals(
            PendingDeletionDecision.KEEP_BLOCKED,
            PendingDeletionPolicy.decide(pending, "a", start + 10 * window, AccountCheck.UNKNOWN)
        )
    }

    @Test
    fun `an existing account inside the window keeps blocking`() {
        assertEquals(
            PendingDeletionDecision.KEEP_BLOCKED,
            PendingDeletionPolicy.decide(pending, "a", start, AccountCheck.EXISTS)
        )
        assertEquals(
            PendingDeletionDecision.KEEP_BLOCKED,
            PendingDeletionPolicy.decide(pending, "a", start + window - 1, AccountCheck.EXISTS)
        )
    }

    @Test
    fun `an existing account after the window clears`() {
        assertEquals(
            PendingDeletionDecision.CLEAR,
            PendingDeletionPolicy.decide(pending, "a", start + window, AccountCheck.EXISTS)
        )
        assertEquals(
            PendingDeletionDecision.CLEAR,
            PendingDeletionPolicy.decide(pending, "a", start + 2 * window, AccountCheck.EXISTS)
        )
    }

    @Test
    fun `a clock behind the start keeps blocking`() {
        assertEquals(
            PendingDeletionDecision.KEEP_BLOCKED,
            PendingDeletionPolicy.decide(pending, "a", start - 60_000L, AccountCheck.EXISTS)
        )
    }

    @Test
    fun `the rechecks outlast the window`() {
        assertTrue(PendingDeletionPolicy.RECHECK_DELAYS_MS.all { it > 0L })
        assertTrue(PendingDeletionPolicy.RECHECK_DELAYS_MS.sum() > window)
    }

    @Test
    fun `no pending deletion allows sending without checking`() = runBlocking {
        val storage = FakePendingStorage()
        val guard = TokenRegistrationGuard(storage)
        var checks = 0
        var signOuts = 0

        val result = PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start },
            checkAccount = { checks++; AccountCheck.EXISTS },
            signOutLocally = { signOuts++ }
        )

        assertEquals(ResolveResult.ALLOW, result)
        assertEquals(0, checks)
        assertEquals(0, signOuts)
    }

    @Test
    fun `a deletion of another account is cleared without checking`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        var checks = 0
        var signOuts = 0

        val result = PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { "b" },
            nowMillis = { start },
            checkAccount = { checks++; AccountCheck.EXISTS },
            signOutLocally = { signOuts++ }
        )

        assertEquals(ResolveResult.ALLOW, result)
        assertNull(storage.value)
        assertEquals(0, checks)
        assertEquals(0, signOuts)
    }

    @Test
    fun `a deletion with nobody signed in is cleared without checking`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        var checks = 0
        var signOuts = 0

        val result = PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { null },
            nowMillis = { start },
            checkAccount = { checks++; AccountCheck.EXISTS },
            signOutLocally = { signOuts++ }
        )

        assertEquals(ResolveResult.ALLOW, result)
        assertNull(storage.value)
        assertEquals(0, checks)
        assertEquals(0, signOuts)
    }

    @Test
    fun `a gone account is signed out and the deletion cleared`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        var signOuts = 0

        val result = PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start + 1_000L },
            checkAccount = { AccountCheck.GONE },
            signOutLocally = { signOuts++ }
        )

        assertEquals(ResolveResult.SIGNED_OUT, result)
        assertEquals(1, signOuts)
        assertNull(storage.value)
    }

    @Test
    fun `the block stays until the device is signed out`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        var signOuts = 0
        var blockedDuringSignOut = false

        PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start + 1_000L },
            checkAccount = { AccountCheck.GONE },
            signOutLocally = { signOuts++; blockedDuringSignOut = guard.isBlocked("a") }
        )

        assertEquals(1, signOuts)
        assertTrue(blockedDuringSignOut)
    }

    @Test
    fun `an unknown answer keeps the deletion`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        var signOuts = 0

        val result = PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start + 1_000L },
            checkAccount = { AccountCheck.UNKNOWN },
            signOutLocally = { signOuts++ }
        )

        assertEquals(ResolveResult.STILL_PENDING, result)
        assertEquals(pending, storage.value)
        assertEquals(0, signOuts)
    }

    @Test
    fun `an existing account inside the window keeps the deletion`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)

        val result = PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start + window - 1 },
            checkAccount = { AccountCheck.EXISTS },
            signOutLocally = { }
        )

        assertEquals(ResolveResult.STILL_PENDING, result)
        assertEquals(pending, storage.value)
    }

    @Test
    fun `an existing account after the window is cleared`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        var signOuts = 0

        val result = PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start + window },
            checkAccount = { AccountCheck.EXISTS },
            signOutLocally = { signOuts++ }
        )

        assertEquals(ResolveResult.ALLOW, result)
        assertNull(storage.value)
        assertEquals(0, signOuts)
    }

    @Test
    fun `a clock behind the start restarts the wait from now`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)

        val result = PendingDeletionPolicy.resolveOnce(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { 400_000L },
            checkAccount = { AccountCheck.EXISTS },
            signOutLocally = { }
        )

        assertEquals(ResolveResult.STILL_PENDING, result)
        assertEquals(PendingDeletion("a", 400_000L), storage.value)
    }

    @Test
    fun `rechecks until the account is gone`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        val answers = listOf(AccountCheck.UNKNOWN, AccountCheck.UNKNOWN, AccountCheck.GONE)
        var answerIndex = 0
        var signOuts = 0
        val sleeps = mutableListOf<Long>()

        val result = PendingDeletionPolicy.resolve(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start },
            checkAccount = { answers[answerIndex++] },
            signOutLocally = { signOuts++ },
            delaysMs = listOf(1L, 2L, 3L),
            sleep = { sleeps.add(it) }
        )

        assertEquals(ResolveResult.SIGNED_OUT, result)
        assertEquals(listOf(1L, 2L), sleeps)
        assertEquals(1, signOuts)
    }

    @Test
    fun `gives up still blocked when it never gets an answer`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        var checks = 0
        val sleeps = mutableListOf<Long>()

        val result = PendingDeletionPolicy.resolve(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start },
            checkAccount = { checks++; AccountCheck.UNKNOWN },
            signOutLocally = { },
            delaysMs = listOf(1L, 2L, 3L),
            sleep = { sleeps.add(it) }
        )

        assertEquals(ResolveResult.STILL_PENDING, result)
        assertEquals(listOf(1L, 2L, 3L), sleeps)
        assertEquals(4, checks)
        assertEquals(pending, storage.value)
    }

    @Test
    fun `no rechecks when nothing is pending`() = runBlocking {
        val storage = FakePendingStorage()
        val guard = TokenRegistrationGuard(storage)
        var checks = 0
        val sleeps = mutableListOf<Long>()

        val result = PendingDeletionPolicy.resolve(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { start },
            checkAccount = { checks++; AccountCheck.UNKNOWN },
            signOutLocally = { },
            delaysMs = listOf(1L, 2L, 3L),
            sleep = { sleeps.add(it) }
        )

        assertEquals(ResolveResult.ALLOW, result)
        assertTrue(sleeps.isEmpty())
        assertEquals(0, checks)
    }

    @Test
    fun `clears a deletion that failed once the window has passed`() = runBlocking {
        val storage = FakePendingStorage(pending)
        val guard = TokenRegistrationGuard(storage)
        var now = start
        val sleeps = mutableListOf<Long>()

        val result = PendingDeletionPolicy.resolve(
            guard = guard,
            currentUid = { "a" },
            nowMillis = { now },
            checkAccount = { AccountCheck.EXISTS },
            signOutLocally = { },
            delaysMs = listOf(window / 2, window / 2, window / 2),
            sleep = { sleeps.add(it); now += it }
        )

        assertEquals(ResolveResult.ALLOW, result)
        assertEquals(2, sleeps.size)
        assertNull(storage.value)
    }
}

private class FakePendingStorage(var value: PendingDeletion? = null) : PendingDeletionStorage {
    override fun read(): PendingDeletion? = value
    override fun write(value: PendingDeletion?): Boolean {
        this.value = value
        return true
    }
}
