package com.aamsco.awardswithfriends.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aamsco.awardswithfriends.data.model.CeremonyStatus
import com.aamsco.awardswithfriends.data.model.Competition
import com.aamsco.awardswithfriends.ui.components.AppUpdateBanner
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToCompetition: (String) -> Unit,
    onNavigateToLeaderboard: (String) -> Unit,
    onNavigateToCreate: () -> Unit,
    onNavigateToJoin: () -> Unit,
    onNavigateToPaywall: () -> Unit,
    onShowInvite: (Competition) -> Unit,
    onNavigateToCeremony: (ceremonyId: String, ceremonyYear: String, event: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Derive filtered competitions from the observed state so it updates in real-time
    val filteredCompetitions = remember(uiState.competitions, uiState.filter, uiState.eventTypes) {
        val userId = viewModel.currentUserId
        // First filter out hidden competitions and inactive ones (unless owner)
        val visibleCompetitions = uiState.competitions
            .filter { !it.hidden }
            .filter { it.status != "inactive" || it.createdBy == userId }
        // Then apply user filter
        when (uiState.filter) {
            CompetitionFilter.ALL -> visibleCompetitions
            CompetitionFilter.MINE -> visibleCompetitions.filter { it.createdBy == userId }
            CompetitionFilter.JOINED -> visibleCompetitions.filter { it.createdBy != userId }
        }
    }

    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }

    val eventTypes = uiState.eventTypes
    val canonicalEvent: (String?) -> String? = { event ->
        event?.let { eventTypes[it]?.id?.takeIf { id -> id.isNotEmpty() } ?: it }
    }
    val eventName: (String?) -> String = { event ->
        if (event == null) CompetitionAwardGrouping.UNKNOWN_EVENT_NAME
        else eventTypes[event]?.displayName ?: CompetitionAwardGrouping.UNKNOWN_EVENT_NAME
    }
    val awardCeremonies = remember(uiState.ceremonies, eventTypes) {
        uiState.ceremonies.map { c ->
            AwardCeremony(
                id = c.id,
                event = canonicalEvent(c.event),
                queryEvent = c.event,
                year = c.year,
                date = c.date?.let { Instant.ofEpochSecond(it.seconds, it.nanoseconds.toLong()) },
                isHidden = c.hidden,
                isComplete = c.ceremonyStatus == CeremonyStatus.COMPLETED
            )
        }
    }
    val awardChips = remember(filteredCompetitions, eventTypes) {
        CompetitionAwardGrouping.chips(filteredCompetitions, { canonicalEvent(it.event) }, eventName)
    }
    val activeAward = CompetitionAwardGrouping.effectiveFilter(uiState.awardFilter, awardChips)
    val sections = remember(filteredCompetitions, awardCeremonies, activeAward, today, eventTypes) {
        val items = CompetitionAwardGrouping.filter(filteredCompetitions, activeAward) { canonicalEvent(it.event) }
        val groups = CompetitionAwardGrouping.groups(
            items = items,
            ceremonies = awardCeremonies,
            today = today,
            keyOf = { AwardKey.of(canonicalEvent(it.event), it.ceremonyYear) },
            nameOf = eventName
        )
        CompetitionAwardGrouping.sections(groups, today)
    }
    val picksTargets = remember(sections, today) {
        (sections.current + sections.previous.flatMap { it.items })
            .filter { group ->
                val allInactive = group.items.all {
                    CompetitionAwardGrouping.statusKind(it.status) == CompetitionStatusKind.INACTIVE
                }
                CompetitionAwardGrouping.link(group.ceremony, allInactive, today) == AwardLink.PICKS
            }
            .mapNotNull { it.ceremony }
            .distinctBy { it.id }
    }
    LaunchedEffect(picksTargets) { viewModel.watchPicks(picksTargets) }
    val activeAwardName = (activeAward as? AwardFilter.Event)?.let { eventName(it.event) }

    var showMenu by remember { mutableStateOf(false) }

    // Show error snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Competitions",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Create Competition") },
                            onClick = {
                                showMenu = false
                                if (viewModel.canAccessCompetitions()) {
                                    onNavigateToCreate()
                                } else {
                                    onNavigateToPaywall()
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Add, contentDescription = null)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Join Competition") },
                            onClick = {
                                showMenu = false
                                if (viewModel.canAccessCompetitions()) {
                                    onNavigateToJoin()
                                } else {
                                    onNavigateToPaywall()
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Default.PersonAdd, contentDescription = null)
                            }
                        )
                    }
                }
            }

            AppUpdateBanner(appUpdateRepository = viewModel.appUpdateRepository)

            // Filter tabs
            if (uiState.competitions.isNotEmpty()) {
                FilterTabs(
                    selectedFilter = uiState.filter,
                    onFilterSelected = { viewModel.setFilter(it) }
                )
            }

            if (!uiState.isLoading && awardChips.isNotEmpty()) {
                AwardChipsRow(
                    chips = awardChips,
                    selected = activeAward,
                    onSelect = { viewModel.setAwardFilter(it) }
                )
            }

            // Content
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.competitions.isEmpty() -> {
                    EmptyState(
                        onCreateClick = {
                            if (viewModel.canAccessCompetitions()) {
                                onNavigateToCreate()
                            } else {
                                onNavigateToPaywall()
                            }
                        },
                        onJoinClick = {
                            if (viewModel.canAccessCompetitions()) {
                                onNavigateToJoin()
                            } else {
                                onNavigateToPaywall()
                            }
                        }
                    )
                }
                filteredCompetitions.isEmpty() -> {
                    FilteredEmptyState(
                        filter = uiState.filter,
                        onActionClick = {
                            if (viewModel.canAccessCompetitions()) {
                                if (uiState.filter == CompetitionFilter.MINE) {
                                    onNavigateToCreate()
                                } else {
                                    onNavigateToJoin()
                                }
                            } else {
                                onNavigateToPaywall()
                            }
                        }
                    )
                }
                else -> {
                    CompetitionsByAwardList(
                        sections = sections,
                        expandedYears = uiState.expandedYears,
                        today = today,
                        currentUserId = viewModel.currentUserId,
                        emptySeasonTitle = CompetitionAwardGrouping.emptySeasonTitle(sections.currentSeasonYear, activeAwardName),
                        eventColorOf = { event -> event?.let { eventTypes[it]?.color } },
                        picksOf = { group -> group.ceremony?.let { uiState.picks[it.id] } },
                        onToggleYear = { viewModel.toggleYear(it) },
                        onOpenCeremony = { ceremony -> onNavigateToCeremony(ceremony.id, ceremony.year, ceremony.queryEvent) },
                        onOpenCompetition = { onNavigateToCompetition(it.id) },
                        onLeaderboard = { onNavigateToLeaderboard(it.id) },
                        onInvite = { onShowInvite(it) },
                        onCreate = {
                            if (viewModel.canAccessCompetitions()) onNavigateToCreate() else onNavigateToPaywall()
                        },
                        onJoin = {
                            if (viewModel.canAccessCompetitions()) onNavigateToJoin() else onNavigateToPaywall()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterTabs(
    selectedFilter: CompetitionFilter,
    onFilterSelected: (CompetitionFilter) -> Unit
) {
    TabRow(
        selectedTabIndex = selectedFilter.ordinal,
        modifier = Modifier.padding(horizontal = 16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        divider = {}
    ) {
        CompetitionFilter.entries.forEach { filter ->
            Tab(
                selected = selectedFilter == filter,
                onClick = { onFilterSelected(filter) },
                text = {
                    Text(
                        text = when (filter) {
                            CompetitionFilter.ALL -> "All"
                            CompetitionFilter.MINE -> "Mine"
                            CompetitionFilter.JOINED -> "Joined"
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun EmptyState(
    onCreateClick: () -> Unit,
    onJoinClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "🏆",
            style = MaterialTheme.typography.displayLarge
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "No Competitions",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Create a new competition or join one with an invite code",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onCreateClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Create Competition", style = MaterialTheme.typography.titleMedium)
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onJoinClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Join Competition", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun FilteredEmptyState(
    filter: CompetitionFilter,
    onActionClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "🏆",
            style = MaterialTheme.typography.displayLarge
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (filter == CompetitionFilter.MINE) {
                "No Competitions Created"
            } else {
                "No Competitions Joined"
            },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (filter == CompetitionFilter.MINE) {
                "You haven't created any competitions yet"
            } else {
                "You haven't joined any competitions from others"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onActionClick,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = if (filter == CompetitionFilter.MINE) {
                    "Create Competition"
                } else {
                    "Join Competition"
                }
            )
        }
    }
}
