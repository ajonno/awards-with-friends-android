package com.aamsco.awardswithfriends.ui.profile

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Tests for the Profile sign-out flag (CODE_REVIEW.md H9). */
class SignOutStateTest {

    @Test
    fun `not signing out initially`() {
        assertFalse(SignOutState().isSigningOut.value)
    }

    @Test
    fun `flag is set while the sign-out runs and cleared when it succeeds`() = runBlocking {
        val state = SignOutState()
        val release = CompletableDeferred<Unit>()
        val job = async(start = CoroutineStart.UNDISPATCHED) {
            state.run { release.await() }
        }
        assertTrue(state.isSigningOut.value)

        release.complete(Unit)
        val result = job.await()

        assertTrue(result!!.isSuccess)
        assertFalse(state.isSigningOut.value)
    }

    @Test
    fun `sign out, sign in as another account, then sign out again runs`() = runBlocking {
        val state = SignOutState()
        var calls = 0

        // Account A signs out.
        assertTrue(state.run { calls++ }!!.isSuccess)
        state.onAuthStateChanged(signedIn = false)
        // Account B signs in on the same (Activity-scoped) ViewModel.
        state.onAuthStateChanged(signedIn = true)
        assertFalse(state.isSigningOut.value)

        // Account B signs out.
        val second = state.run { calls++ }

        assertTrue(second!!.isSuccess)
        assertEquals(2, calls)
        assertFalse(state.isSigningOut.value)
    }

    @Test
    fun `an exception clears the flag and is returned`() = runBlocking {
        val state = SignOutState()
        val error = IllegalStateException("network down")

        val result = state.run { throw error }

        assertSame(error, result!!.exceptionOrNull())
        assertFalse(state.isSigningOut.value)
    }

    @Test
    fun `a timeout clears the flag and is rethrown`() = runBlocking {
        val state = SignOutState()

        try {
            withTimeout(50) {
                state.run { awaitCancellation() }
            }
            fail("Expected a timeout")
        } catch (e: TimeoutCancellationException) {
            // expected
        }

        assertFalse(state.isSigningOut.value)
        // And the next sign-out still runs.
        assertTrue(state.run { }!!.isSuccess)
    }

    @Test
    fun `cancelling the caller clears the flag`() = runBlocking {
        val state = SignOutState()
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            state.run { awaitCancellation() }
        }
        assertTrue(state.isSigningOut.value)

        job.cancel()
        job.join()

        assertFalse(state.isSigningOut.value)
    }

    @Test
    fun `a second tap while signing out is ignored`() = runBlocking {
        val state = SignOutState()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        val first = async(start = CoroutineStart.UNDISPATCHED) {
            state.run { calls++; release.await() }
        }

        val second = state.run { calls++ }

        assertNull(second)
        assertEquals(1, calls)
        assertTrue(state.isSigningOut.value)

        release.complete(Unit)
        assertTrue(first.await()!!.isSuccess)
        assertFalse(state.isSigningOut.value)
    }

    @Test
    fun `signed out clears a flag left by a sign-out that never finished`() = runBlocking {
        val state = SignOutState()
        val stuck = launch(start = CoroutineStart.UNDISPATCHED) {
            state.run { awaitCancellation() }
        }
        assertTrue(state.isSigningOut.value)

        state.onAuthStateChanged(signedIn = false)
        state.onAuthStateChanged(signedIn = true)

        assertFalse(state.isSigningOut.value)
        var ran = false
        assertTrue(state.run { ran = true }!!.isSuccess)
        assertTrue(ran)

        stuck.cancel()
        stuck.join()
        assertFalse(state.isSigningOut.value)
    }

    @Test
    fun `signed in does not clear a sign-out in progress`() = runBlocking {
        val state = SignOutState()
        val release = CompletableDeferred<Unit>()
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            state.run { release.await() }
        }

        state.onAuthStateChanged(signedIn = true)
        yield()

        assertTrue(state.isSigningOut.value)
        release.complete(Unit)
        job.join()
        assertFalse(state.isSigningOut.value)
    }
}
