package com.aamsco.awardswithfriends.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Collections

/** Tests for the token-registration guard (CODE_REVIEW.md M43, L55). */
class TokenRegistrationGuardTest {

    @Test
    fun `nothing is blocked by default`() {
        val guard = TokenRegistrationGuard(FakeStorage())

        assertFalse(guard.isBlocked("a"))
        assertNull(guard.pendingDeletion())
    }

    @Test
    fun `a pending deletion blocks only that account`() = runBlocking {
        val storage = FakeStorage()
        val guard = TokenRegistrationGuard(storage)

        guard.beginDeletion("a", 1_000L, 0L)

        assertTrue(guard.isBlocked("a"))
        assertFalse(guard.isBlocked("b"))
        assertEquals(PendingDeletion("a", 1_000L), storage.value)
    }

    @Test
    fun `the deletion block survives a restart`() = runBlocking {
        val storage = FakeStorage()
        val guard1 = TokenRegistrationGuard(storage)
        guard1.beginDeletion("a", 1_000L, 0L)

        val guard2 = TokenRegistrationGuard(storage)

        assertTrue(guard2.isBlocked("a"))
        assertEquals(PendingDeletion("a", 1_000L), guard2.pendingDeletion())
    }

    @Test
    fun `endDeletion unblocks the account`() = runBlocking {
        val storage = FakeStorage()
        val guard = TokenRegistrationGuard(storage)
        guard.beginDeletion("a", 1_000L, 0L)

        guard.endDeletion()

        assertFalse(guard.isBlocked("a"))
        assertNull(storage.value)
    }

    @Test
    fun `a deletion whose block can't be saved throws and blocks nothing`() = runBlocking {
        val storage = FakeStorage()
        storage.failWrites = true
        val guard = TokenRegistrationGuard(storage)

        try {
            guard.beginDeletion("a", 1_000L, 0L)
            fail("expected beginDeletion to throw when the block can't be saved")
        } catch (e: IllegalStateException) {
            // expected
        }

        assertFalse(guard.isBlocked("a"))
    }

    @Test
    fun `endDeletionIfUnchanged keeps a newer deletion`() = runBlocking {
        val storage = FakeStorage()
        val guard = TokenRegistrationGuard(storage)
        guard.beginDeletion("a", 1_000L, 0L)
        val old = guard.pendingDeletion()!!
        guard.beginDeletion("a", 2_000L, 0L)

        assertFalse(guard.endDeletionIfUnchanged(old))
        assertEquals(PendingDeletion("a", 2_000L), guard.pendingDeletion())

        assertTrue(guard.endDeletionIfUnchanged(PendingDeletion("a", 2_000L)))
        assertNull(guard.pendingDeletion())
    }

    @Test
    fun `restartDeletionWindow moves the start of the same deletion only`() = runBlocking {
        val storage = FakeStorage()
        val guard = TokenRegistrationGuard(storage)
        guard.beginDeletion("a", 5_000L, 0L)

        val restarted = guard.restartDeletionWindow(PendingDeletion("a", 5_000L), 1_000L)

        assertEquals(PendingDeletion("a", 1_000L), restarted)
        assertEquals(PendingDeletion("a", 1_000L), storage.value)

        val stale = guard.restartDeletionWindow(PendingDeletion("a", 5_000L), 9_000L)

        assertEquals(PendingDeletion("a", 1_000L), stale)
        assertEquals(PendingDeletion("a", 1_000L), storage.value)
    }

    @Test
    fun `a sign-out blocks only that account until it ends`() = runBlocking {
        val storage = FakeStorage()
        val guard = TokenRegistrationGuard(storage)

        guard.beginSignOut("a", 0L)

        assertTrue(guard.isBlocked("a"))
        assertFalse(guard.isBlocked("b"))
        assertNull(storage.value)

        guard.endSignOut()

        assertFalse(guard.isBlocked("a"))
        assertNull(storage.value)
    }

    @Test
    fun `sendIfAllowed skips an account whose deletion is pending`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())
        guard.beginDeletion("a", 1_000L, 0L)
        var sent = false

        val ran = guard.sendIfAllowed("a", { true }) { sent = true }

        assertFalse(ran)
        assertFalse(sent)
    }

    @Test
    fun `sendIfAllowed skips an account that is signing out`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())
        guard.beginSignOut("a", 0L)
        var sent = false

        val ran = guard.sendIfAllowed("a", { true }) { sent = true }

        assertFalse(ran)
        assertFalse(sent)
    }

    @Test
    fun `sendIfAllowed skips when the account is no longer the signed-in one`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())
        var sent = false

        val ran = guard.sendIfAllowed("a", isCurrentAccount = { false }) { sent = true }

        assertFalse(ran)
        assertFalse(sent)
    }

    @Test
    fun `sendIfAllowed sends when allowed`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())
        var sendCount = 0

        val ran = guard.sendIfAllowed("a", { true }) { sendCount++ }

        assertTrue(ran)
        assertEquals(1, sendCount)
    }

    @Test
    fun `sendIfAllowed rethrows a failed send`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())

        try {
            guard.sendIfAllowed("a", { true }) { throw IllegalStateException("send failed") }
            fail("expected the send failure to be rethrown")
        } catch (e: IllegalStateException) {
            assertEquals("send failed", e.message)
        }
    }

    @Test
    fun `a deletion waits for a send already under way`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())
        val events = Collections.synchronizedList(mutableListOf<String>())
        val gate = CompletableDeferred<Unit>()

        val sendJob = launch {
            guard.sendIfAllowed("a", { true }) {
                events.add("send started")
                gate.await()
                events.add("send finished")
            }
        }
        while (!events.contains("send started")) yield()

        val deleteJob = launch {
            guard.beginDeletion("a", 1_000L, 60_000L)
            events.add("deletion started")
        }
        repeat(10) { yield() }

        assertEquals(listOf("send started"), events.toList())

        gate.complete(Unit)
        deleteJob.join()
        sendJob.join()

        assertEquals(listOf("send started", "send finished", "deletion started"), events.toList())
    }

    @Test
    fun `a sign-out waits for a send already under way`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())
        val events = Collections.synchronizedList(mutableListOf<String>())
        val gate = CompletableDeferred<Unit>()

        val sendJob = launch {
            guard.sendIfAllowed("a", { true }) {
                events.add("send started")
                gate.await()
                events.add("send finished")
            }
        }
        while (!events.contains("send started")) yield()

        val signOutJob = launch {
            guard.beginSignOut("a", 60_000L)
            events.add("sign-out started")
        }
        repeat(10) { yield() }

        assertEquals(listOf("send started"), events.toList())

        gate.complete(Unit)
        signOutJob.join()
        sendJob.join()

        assertEquals(listOf("send started", "send finished", "sign-out started"), events.toList())
    }

    @Test
    fun `a deletion stops waiting after maxWaitMillis`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())
        val events = Collections.synchronizedList(mutableListOf<String>())
        val gate = CompletableDeferred<Unit>()

        val sendJob = launch {
            guard.sendIfAllowed("a", { true }) {
                events.add("send started")
                gate.await()
                events.add("send finished")
            }
        }
        while (!events.contains("send started")) yield()

        guard.beginDeletion("a", 1_000L, 50L)
        events.add("deletion started")

        assertEquals(listOf("send started", "deletion started"), events.toList())

        gate.complete(Unit)
        sendJob.join()

        assertEquals(listOf("send started", "deletion started", "send finished"), events.toList())
    }

    @Test
    fun `cancelling the caller does not stop a send already under way`() = runBlocking {
        val guard = TokenRegistrationGuard(FakeStorage())
        val events = Collections.synchronizedList(mutableListOf<String>())
        val gate = CompletableDeferred<Unit>()

        val job = launch {
            guard.sendIfAllowed("a", { true }) {
                events.add("started")
                gate.await()
                events.add("finished")
            }
        }
        while (!events.contains("started")) yield()

        job.cancel()
        gate.complete(Unit)
        job.join()

        assertEquals(listOf("started", "finished"), events.toList())
    }
}

private class FakeStorage(var value: PendingDeletion? = null) : PendingDeletionStorage {
    var failWrites = false
    override fun read(): PendingDeletion? = value
    override fun write(value: PendingDeletion?): Boolean {
        if (failWrites) return false
        this.value = value
        return true
    }
}
