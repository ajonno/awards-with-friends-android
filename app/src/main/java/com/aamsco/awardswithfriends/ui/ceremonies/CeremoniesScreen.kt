package com.aamsco.awardswithfriends.ui.ceremonies

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aamsco.awardswithfriends.data.model.Ceremony
import com.aamsco.awardswithfriends.data.model.CeremonyStatus
import com.aamsco.awardswithfriends.ui.components.AppUpdateBanner
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.util.*

@Composable
fun CeremoniesScreen(
    onNavigateToCeremony: (ceremonyId: String, ceremonyYear: String, event: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CeremoniesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Helper to get event display name from the cached event types
    fun getEventDisplayName(eventId: String?): String {
        if (eventId == null) return "Unknown Event"
        return uiState.eventTypes[eventId]?.displayName ?: "Unknown Event"
    }

    // Derive filtered ceremonies from the observed state so it updates in real-time
    val filteredCeremonies = remember(uiState.ceremonies, uiState.selectedEvent, uiState.eventTypes) {
        val visibleCeremonies = uiState.ceremonies.filter { !it.hidden }
        if (uiState.selectedEvent == null) {
            visibleCeremonies
        } else {
            visibleCeremonies.filter { getEventDisplayName(it.event) == uiState.selectedEvent }
        }
    }

    // Today's date for grouping; refreshed on resume so a new day (or 1 July) regroups the list.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }

    val sections = remember(filteredCeremonies, today) {
        CeremonyYearGrouping.sections(
            items = filteredCeremonies,
            today = today,
            dateOf = { c -> c.date?.let { Instant.ofEpochSecond(it.seconds, it.nanoseconds.toLong()) } },
            fallbackYearOf = { c -> c.year }
        )
    }

    val eventNames = remember(uiState.ceremonies, uiState.eventTypes) {
        uiState.ceremonies
            .filter { !it.hidden }
            .map { getEventDisplayName(it.event) }
            .distinct()
            .sorted()
    }

    Scaffold(
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header
            Text(
                text = "Award Ceremonies",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            AppUpdateBanner(appUpdateRepository = viewModel.appUpdateRepository)

            // Event filter chips
            if (uiState.ceremonies.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.selectedEvent == null,
                        onClick = { viewModel.setEventFilter(null) },
                        label = { Text("All") }
                    )

                    eventNames.forEach { eventName ->
                        FilterChip(
                            selected = uiState.selectedEvent == eventName,
                            onClick = { viewModel.setEventFilter(eventName) },
                            label = { Text(eventName) }
                        )
                    }
                }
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
                uiState.ceremonies.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No Ceremonies",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No ceremonies available yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                filteredCeremonies.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No ceremonies for this event",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "current-header") {
                            SectionLabel(text = "This season · ${sections.currentSeasonYear}")
                        }
                        if (sections.current.isEmpty()) {
                            item(key = "current-empty") {
                                CurrentSeasonEmptyCard(
                                    year = sections.currentSeasonYear,
                                    eventName = uiState.selectedEvent
                                )
                            }
                        } else {
                            items(
                                items = sections.current,
                                key = { it.id }
                            ) { ceremony ->
                                CeremonyRow(
                                    ceremony = ceremony,
                                    eventDisplayName = getEventDisplayName(ceremony.event),
                                    fetchedCategoryCount = uiState.fetchedCategoryCounts[ceremony.id],
                                    onClick = { onNavigateToCeremony(ceremony.id, ceremony.year, ceremony.event) }
                                )
                            }
                        }
                        if (sections.previous.isNotEmpty()) {
                            item(key = "previous-header") {
                                SectionLabel(
                                    text = "Previous seasons",
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                            items(
                                items = sections.previous,
                                key = { "year-${it.year}" }
                            ) { group ->
                                CeremonyYearGroupCard(
                                    year = group.year,
                                    count = group.items.size,
                                    expanded = group.year in uiState.expandedYears,
                                    onToggle = { viewModel.toggleYear(group.year) }
                                ) {
                                    group.items.forEach { ceremony ->
                                        key(ceremony.id) {
                                            CeremonyRow(
                                                ceremony = ceremony,
                                                eventDisplayName = getEventDisplayName(ceremony.event),
                                                fetchedCategoryCount = uiState.fetchedCategoryCounts[ceremony.id],
                                                onClick = { onNavigateToCeremony(ceremony.id, ceremony.year, ceremony.event) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun CurrentSeasonEmptyCard(year: Int, eventName: String?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (eventName == null) "Nothing announced yet" else "Nothing this season yet",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = if (eventName == null) {
                    "$year ceremonies will show here as soon as they are added."
                } else {
                    "No $eventName ceremony in $year so far."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CeremonyYearGroupCard(
    year: Int,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = if (expanded) "Collapse $year" else "Expand $year",
                    role = Role.Button,
                    onClick = onToggle
                )
                .semantics {
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = year.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (count == 1) "1 ceremony" else "$count ceremonies",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                label = "yearChevron"
            )
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(rotation)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
private fun CeremonyRow(
    ceremony: Ceremony,
    eventDisplayName: String,
    fetchedCategoryCount: Int?,
    onClick: () -> Unit
) {
    // Use stored categoryCount or fetched count
    val categoryCount = ceremony.categoryCount ?: fetchedCategoryCount

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Trophy icon - darker gold in light mode for better visibility
            val trophyColor = if (isSystemInDarkTheme()) {
                Color(0xFFFFD700) // Bright gold for dark mode
            } else {
                Color(0xFFD4A800) // Darker gold for light mode
            }
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = trophyColor
            )

            // Ceremony info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ceremony.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = eventDisplayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ceremony.date?.let { timestamp ->
                    Text(
                        text = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                            .format(Date(timestamp.seconds * 1000)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (categoryCount != null && categoryCount > 0) {
                        Text(
                            text = "$categoryCount categories",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    CeremonyStatusBadge(status = ceremony.ceremonyStatus)
                }
            }
        }
    }
}

@Composable
private fun CeremonyStatusBadge(status: CeremonyStatus) {
    val (text, backgroundColor, textColor) = when (status) {
        CeremonyStatus.UPCOMING -> Triple(
            "Upcoming",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        CeremonyStatus.LIVE -> Triple(
            "Live",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        CeremonyStatus.COMPLETED -> Triple(
            "Completed",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = backgroundColor
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}
