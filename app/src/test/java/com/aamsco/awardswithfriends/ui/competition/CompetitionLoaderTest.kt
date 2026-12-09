package com.aamsco.awardswithfriends.ui.competition

import com.aamsco.awardswithfriends.data.model.Competition
import com.aamsco.awardswithfriends.data.model.CompetitionSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for loading one competition on the detail screen (CODE_REVIEW.md M10). */
class CompetitionLoaderTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val uiState = MutableStateFlow(CompetitionDetailUiState())

    /** One channel per listener started, in order, so a test can feed or fail each listener. */
    private val listeners = mutableListOf<Pair<String, Channel<CompetitionSnapshot>>>()
    private val competitionsSeen = mutableListOf<Competition>()

    private val loader = CompetitionLoader(
        scope = scope,
        uiState = uiState,
        source = { id ->
            val channel = Channel<CompetitionSnapshot>(Channel.UNLIMITED)
            listeners += id to channel
            channel.receiveAsFlow()
        },
        onCompetition = { competitionsSeen += it }
    )

    private val competitionA = Competition(id = "A", name = "Competition A", ceremonyYear = "2026")

    private fun last() = listeners.last().second
    private fun fromServer(c: Competition?) = CompetitionSnapshot(c, isFromCache = false)
    private fun fromCache(c: Competition?) = CompetitionSnapshot(c, isFromCache = true)

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `waits with a spinner before any answer`() {
        loader.start("A")

        val state = uiState.value
        assertTrue(state.isLoading)
        assertFalse(state.isUnavailable)
        assertNull(state.competition)
        assertTrue(loader.isListeningTo("A"))
    }

    @Test
    fun `missing document from the server shows not available`() {
        loader.start("missing")
        last().trySend(fromServer(null))

        val state = uiState.value
        assertTrue(state.isUnavailable)
        assertFalse(state.isLoading)
        assertNull(state.competition)
        assertNull(state.error)
        assertTrue(competitionsSeen.isEmpty())
    }

    @Test
    fun `missing document from the cache only keeps waiting`() {
        loader.start("A")
        last().trySend(fromCache(null))

        val state = uiState.value
        assertFalse(state.isUnavailable)
        assertTrue(state.isLoading)
        assertNull(state.competition)
    }

    @Test
    fun `cache miss offline then the server's answer when back online`() {
        loader.start("A")
        last().trySend(fromCache(null))
        last().trySend(fromServer(competitionA))

        val state = uiState.value
        assertEquals(competitionA, state.competition)
        assertFalse(state.isUnavailable)
        assertEquals(listOf(competitionA), competitionsSeen)
    }

    @Test
    fun `cache miss offline then server says missing shows not available`() {
        loader.start("missing")
        last().trySend(fromCache(null))
        last().trySend(fromServer(null))

        assertTrue(uiState.value.isUnavailable)
    }

    @Test
    fun `existing competition is stored and passed on`() {
        loader.start("A")
        last().trySend(fromCache(competitionA))

        val state = uiState.value
        assertEquals(competitionA, state.competition)
        assertFalse(state.isUnavailable)
        // Categories clear isLoading, not the competition itself.
        assertTrue(state.isLoading)
        assertEquals(listOf(competitionA), competitionsSeen)
    }

    @Test
    fun `cache miss after a competition was shown keeps it`() {
        loader.start("A")
        last().trySend(fromServer(competitionA))
        last().trySend(fromCache(null))

        assertEquals(competitionA, uiState.value.competition)
        assertFalse(uiState.value.isUnavailable)
    }

    @Test
    fun `competition deleted while open shows not available`() {
        loader.start("A")
        last().trySend(fromServer(competitionA))
        last().trySend(fromServer(null))

        val state = uiState.value
        assertTrue(state.isUnavailable)
        assertNull(state.competition)
        assertFalse(state.isLoading)
    }

    @Test
    fun `error before any data shows not available without a snackbar error`() {
        loader.start("A")
        last().close(RuntimeException("PERMISSION_DENIED"))

        val state = uiState.value
        assertTrue(state.isUnavailable)
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertFalse(loader.isListeningTo("A"))
    }

    @Test
    fun `error after data keeps the competition and reports the error`() {
        loader.start("A")
        last().trySend(fromServer(competitionA))
        last().close(RuntimeException("Listener failed"))

        val state = uiState.value
        assertEquals(competitionA, state.competition)
        assertFalse(state.isUnavailable)
        assertEquals("Listener failed", state.error)
    }

    @Test
    fun `same id while listening needs no restart`() {
        loader.start("A")
        last().trySend(fromServer(competitionA))

        assertTrue(loader.isListeningTo("A"))
        assertEquals(1, listeners.size)
    }

    @Test
    fun `same id after an error listens again from a clean state`() {
        loader.start("A")
        last().close(RuntimeException("offline"))
        assertTrue(uiState.value.isUnavailable)
        assertFalse(loader.isListeningTo("A"))

        loader.start("A")
        assertTrue(loader.isListeningTo("A"))
        assertEquals(listOf("A", "A"), listeners.map { it.first })
        assertFalse(uiState.value.isUnavailable)
        assertTrue(uiState.value.isLoading)

        last().trySend(fromServer(competitionA))
        assertEquals(competitionA, uiState.value.competition)
    }

    @Test
    fun `switching ids resets the state and ignores the old listener`() {
        loader.start("A")
        val oldListener = last()
        oldListener.trySend(fromServer(competitionA))
        assertEquals(competitionA, uiState.value.competition)

        loader.start("missing")
        assertEquals(CompetitionDetailUiState(), uiState.value)
        assertFalse(loader.isListeningTo("A"))
        assertTrue(loader.isListeningTo("missing"))

        // A late update from the old competition must not show on the new screen.
        oldListener.trySend(fromServer(competitionA.copy(name = "Late")))
        assertNull(uiState.value.competition)

        last().trySend(fromServer(null))
        assertTrue(uiState.value.isUnavailable)
        assertEquals(listOf(competitionA), competitionsSeen)
    }
}
