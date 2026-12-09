package com.aamsco.awardswithfriends.service

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Tests for sending the push token through the guard (CODE_REVIEW.md M23, M43, L55). */
class RegisterTokenGuardedTest {

    @Test
    fun `sends once when allowed`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        val sends = mutableListOf<String>()
        val sleeps = mutableListOf<Long>()

        val result = registerTokenGuarded(
            uid = "a",
            currentUid = { "a" },
            guard = guard,
            delaysMs = listOf(5L, 10L),
            sleep = { sleeps.add(it) },
            fetchToken = { "t1" },
            send = { token -> sends.add(token) }
        )

        assertTrue(result)
        assertEquals(listOf("t1"), sends)
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `sends nothing while the account's deletion is pending`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        guard.beginDeletion("a", 1_000L, 0L)
        var fetches = 0
        val sends = mutableListOf<String>()
        val sleeps = mutableListOf<Long>()

        val result = registerTokenGuarded(
            uid = "a",
            currentUid = { "a" },
            guard = guard,
            delaysMs = listOf(5L, 10L),
            sleep = { sleeps.add(it) },
            fetchToken = { fetches++; "t1" },
            send = { token -> sends.add(token) }
        )

        assertFalse(result)
        assertEquals(0, fetches)
        assertTrue(sends.isEmpty())
    }

    @Test
    fun `sends nothing while the account is signing out`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        guard.beginSignOut("a", 0L)
        var fetches = 0
        val sends = mutableListOf<String>()
        val sleeps = mutableListOf<Long>()

        val result = registerTokenGuarded(
            uid = "a",
            currentUid = { "a" },
            guard = guard,
            delaysMs = listOf(5L, 10L),
            sleep = { sleeps.add(it) },
            fetchToken = { fetches++; "t1" },
            send = { token -> sends.add(token) }
        )

        assertFalse(result)
        assertEquals(0, fetches)
        assertTrue(sends.isEmpty())
    }

    @Test
    fun `sends nothing for another account's session`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        var fetches = 0
        val sends = mutableListOf<String>()
        val sleeps = mutableListOf<Long>()

        val result = registerTokenGuarded(
            uid = "a",
            currentUid = { "b" },
            guard = guard,
            delaysMs = listOf(5L, 10L),
            sleep = { sleeps.add(it) },
            fetchToken = { fetches++; "t1" },
            send = { token -> sends.add(token) }
        )

        assertFalse(result)
        assertEquals(0, fetches)
        assertTrue(sends.isEmpty())
    }

    @Test
    fun `another account's pending deletion does not block this one`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        guard.beginDeletion("b", 1_000L, 0L)
        val sends = mutableListOf<String>()
        val sleeps = mutableListOf<Long>()

        val result = registerTokenGuarded(
            uid = "a",
            currentUid = { "a" },
            guard = guard,
            delaysMs = listOf(5L, 10L),
            sleep = { sleeps.add(it) },
            fetchToken = { "t1" },
            send = { token -> sends.add(token) }
        )

        assertTrue(result)
        assertEquals(listOf("t1"), sends)
    }

    @Test
    fun `a deletion that starts during a retry wait stops the retries`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        var attempts = 0
        val sleeps = mutableListOf<Long>()

        try {
            registerTokenGuarded(
                uid = "a",
                currentUid = { "a" },
                guard = guard,
                delaysMs = listOf(5L, 10L),
                sleep = { sleeps.add(it); guard.beginDeletion("a", 1_000L, 0L) },
                fetchToken = { "t1" },
                send = { attempts++; throw IllegalStateException("offline") }
            )
            fail("expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("offline", e.message)
        }

        assertEquals(1, attempts)
        assertEquals(listOf(5L), sleeps)
    }

    @Test
    fun `a sign-out that starts between fetching and sending skips the send`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        val sends = mutableListOf<String>()
        val sleeps = mutableListOf<Long>()

        val result = registerTokenGuarded(
            uid = "a",
            currentUid = { "a" },
            guard = guard,
            delaysMs = listOf(5L, 10L),
            sleep = { sleeps.add(it) },
            fetchToken = { guard.beginSignOut("a", 0L); "t1" },
            send = { token -> sends.add(token) }
        )

        assertFalse(result)
        assertTrue(sends.isEmpty())
    }

    @Test
    fun `retries after a failure while still allowed`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        var attempts = 0
        val sends = mutableListOf<String>()
        val sleeps = mutableListOf<Long>()

        val result = registerTokenGuarded(
            uid = "a",
            currentUid = { "a" },
            guard = guard,
            delaysMs = listOf(5L, 10L),
            sleep = { sleeps.add(it) },
            fetchToken = { "t1" },
            send = { token ->
                attempts++
                if (attempts == 1) throw IllegalStateException("first")
                sends.add(token)
            }
        )

        assertTrue(result)
        assertEquals(2, attempts)
        assertEquals(listOf(5L), sleeps)
        assertEquals(listOf("t1"), sends)
    }

    @Test
    fun `stops when another account signs in during a retry wait`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        var current = "a"
        var attempts = 0
        val sleeps = mutableListOf<Long>()

        try {
            registerTokenGuarded(
                uid = "a",
                currentUid = { current },
                guard = guard,
                delaysMs = listOf(5L, 10L),
                sleep = { sleeps.add(it); current = "b" },
                fetchToken = { "t1" },
                send = { attempts++; throw IllegalStateException("offline") }
            )
            fail("expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("offline", e.message)
        }

        assertEquals(1, attempts)
    }

    @Test
    fun `throws the last failure when every attempt fails`() = runBlocking {
        val storage = FakeTokenStorage()
        val guard = TokenRegistrationGuard(storage)
        var attempts = 0
        val sleeps = mutableListOf<Long>()

        try {
            registerTokenGuarded(
                uid = "a",
                currentUid = { "a" },
                guard = guard,
                delaysMs = listOf(1L, 1L),
                sleep = { sleeps.add(it) },
                fetchToken = { "t1" },
                send = { attempts++; throw IllegalStateException("fail $attempts") }
            )
            fail("expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("fail 3", e.message)
        }

        assertEquals(3, attempts)
    }
}

private class FakeTokenStorage(var value: PendingDeletion? = null) : PendingDeletionStorage {
    override fun read(): PendingDeletion? = value
    override fun write(value: PendingDeletion?): Boolean {
        this.value = value
        return true
    }
}
