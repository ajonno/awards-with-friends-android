package com.aamsco.awardswithfriends.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Tests for the push-token registration retries (CODE_REVIEW.md M23). */
class RetryWithDelaysTest {

    @Test
    fun `returns at once when the first attempt succeeds`() = runBlocking {
        val sleeps = mutableListOf<Long>()
        var calls = 0

        val result = retryWithDelays(listOf(10L, 20L), sleep = { ms -> sleeps.add(ms) }) {
            calls++
            "ok"
        }

        assertEquals("ok", result)
        assertEquals(1, calls)
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `retries after each delay until an attempt succeeds`() = runBlocking {
        val sleeps = mutableListOf<Long>()
        var calls = 0

        val result = retryWithDelays(listOf(10L, 20L, 30L), sleep = { ms -> sleeps.add(ms) }) {
            calls++
            if (calls < 3) throw IllegalStateException("fail $calls")
            "ok"
        }

        assertEquals("ok", result)
        assertEquals(3, calls)
        assertEquals(listOf(10L, 20L), sleeps)
    }

    @Test
    fun `throws the last failure when every attempt fails`() = runBlocking {
        val sleeps = mutableListOf<Long>()
        var calls = 0

        try {
            retryWithDelays<String>(listOf(10L, 20L), sleep = { ms -> sleeps.add(ms) }) {
                calls++
                throw IllegalStateException("fail $calls")
            }
            fail("expected an exception")
        } catch (e: IllegalStateException) {
            assertEquals("fail 3", e.message)
        }

        assertEquals(3, calls)
        assertEquals(listOf(10L, 20L), sleeps)
    }

    @Test
    fun `no delays means one attempt`() = runBlocking {
        val sleeps = mutableListOf<Long>()
        var calls = 0

        try {
            retryWithDelays<String>(emptyList(), sleep = { ms -> sleeps.add(ms) }) {
                calls++
                throw IllegalStateException("only")
            }
            fail("expected an exception")
        } catch (e: IllegalStateException) {
            assertEquals("only", e.message)
        }

        assertEquals(1, calls)
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `does not retry when shouldRetry is false`() = runBlocking {
        val sleeps = mutableListOf<Long>()
        var calls = 0

        try {
            retryWithDelays<String>(
                listOf(10L),
                shouldRetry = { false },
                sleep = { ms -> sleeps.add(ms) }
            ) {
                calls++
                throw IllegalStateException("fail $calls")
            }
            fail("expected an exception")
        } catch (e: IllegalStateException) {
            assertEquals("fail 1", e.message)
        }

        assertEquals(1, calls)
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `stops after the wait when shouldRetry turns false`() = runBlocking {
        val sleeps = mutableListOf<Long>()
        var calls = 0
        var wanted = true

        try {
            retryWithDelays<String>(
                listOf(10L, 20L),
                shouldRetry = { wanted },
                sleep = { ms ->
                    sleeps.add(ms)
                    wanted = false
                }
            ) {
                calls++
                throw IllegalStateException("fail $calls")
            }
            fail("expected an exception")
        } catch (e: IllegalStateException) {
            assertEquals("fail 1", e.message)
        }

        assertEquals(1, calls)
        assertEquals(listOf(10L), sleeps)
    }

    @Test
    fun `cancellation is rethrown and never retried`() = runBlocking {
        val sleeps = mutableListOf<Long>()
        var calls = 0

        try {
            retryWithDelays<String>(listOf(10L, 20L), sleep = { ms -> sleeps.add(ms) }) {
                calls++
                throw CancellationException("stop")
            }
            fail("expected a CancellationException")
        } catch (e: CancellationException) {
            assertEquals("stop", e.message)
        }

        assertEquals(1, calls)
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `the default sleep waits for the delay before retrying`() = runBlocking {
        val attemptTimesNanos = mutableListOf<Long>()

        val result = retryWithDelays(listOf(100L)) {
            attemptTimesNanos.add(System.nanoTime())
            if (attemptTimesNanos.size == 1) throw IllegalStateException("first attempt")
            7
        }

        assertEquals(7, result)
        assertEquals(2, attemptTimesNanos.size)
        val waitedMillis = (attemptTimesNanos[1] - attemptTimesNanos[0]) / 1_000_000
        assertTrue("waited only $waitedMillis ms", waitedMillis >= 90)
    }
}
