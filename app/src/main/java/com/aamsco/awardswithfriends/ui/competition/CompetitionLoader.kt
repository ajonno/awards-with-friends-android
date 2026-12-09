package com.aamsco.awardswithfriends.ui.competition

import com.aamsco.awardswithfriends.data.model.Competition
import com.aamsco.awardswithfriends.data.model.CompetitionSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Listens to one competition document and writes what it finds into [uiState]
 * (CODE_REVIEW.md M10). Kept apart from [CompetitionViewModel] so it can be tested without Firebase.
 *
 * - A competition that exists is stored, and [onCompetition] is called with it.
 * - A missing document reported by the server sets `isUnavailable`.
 * - A missing document reported only by the cache (offline, nothing cached) changes nothing:
 *   the screen keeps waiting for the server.
 * - An error before any competition arrived sets `isUnavailable` (no snackbar: the screen says
 *   it). An error after one arrived keeps it on screen and shows the error.
 */
class CompetitionLoader(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<CompetitionDetailUiState>,
    private val source: (String) -> Flow<CompetitionSnapshot>,
    private val onCompetition: (Competition) -> Unit
) {
    private var competitionId: String? = null
    private var job: Job? = null

    /** True while a listener for [competitionId] is running. After an error ends it, this is false. */
    fun isListeningTo(competitionId: String): Boolean =
        this.competitionId == competitionId && job?.isActive == true

    /** Stops any earlier listener, resets [uiState] to a fresh state, and listens to [competitionId]. */
    fun start(competitionId: String) {
        job?.cancel()
        this.competitionId = competitionId
        uiState.value = CompetitionDetailUiState()
        job = scope.launch {
            source(competitionId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    uiState.update { onError(it, e) }
                }
                .collect { snapshot ->
                    uiState.update { onSnapshot(it, snapshot) }
                    snapshot.competition?.let(onCompetition)
                }
        }
    }

    internal companion object {
        fun onSnapshot(state: CompetitionDetailUiState, snapshot: CompetitionSnapshot): CompetitionDetailUiState {
            val competition = snapshot.competition
            return when {
                competition != null -> state.copy(competition = competition, isUnavailable = false)
                snapshot.isFromCache -> state
                else -> state.copy(competition = null, isUnavailable = true, isLoading = false)
            }
        }

        fun onError(state: CompetitionDetailUiState, error: Throwable): CompetitionDetailUiState =
            if (state.competition == null) {
                state.copy(isUnavailable = true, isLoading = false)
            } else {
                state.copy(error = error.message, isLoading = false)
            }
    }
}
