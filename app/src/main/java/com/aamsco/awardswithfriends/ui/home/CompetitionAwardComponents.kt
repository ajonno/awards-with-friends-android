package com.aamsco.awardswithfriends.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.aamsco.awardswithfriends.data.model.Competition
import com.aamsco.awardswithfriends.ui.ceremonies.CeremonyYearSections
import java.time.LocalDate

/** The user's picks for an award's ceremony: null numbers while loading. */
data class PicksProgress(val picked: Int?, val total: Int?)

@Composable
fun CompetitionSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp).semantics { heading() }
    )
}

@Composable
fun AwardChipsRow(
    chips: List<AwardChip>,
    selected: AwardFilter,
    onSelect: (AwardFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (chip in chips) {
            FilterChip(
                selected = chip.filter == selected,
                onClick = { onSelect(chip.filter) },
                label = {
                    Text(
                        text = "${chip.title}  ${chip.count}",
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                },
                modifier = Modifier.semantics { contentDescription = chip.accessibilityLabel },
                // Selected: inverse of the page (charcoal in light, near-white in dark), so it never looks like the blue action buttons.
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.onSurface,
                    selectedLabelColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    }
}

@Composable
fun AwardHeaderRow(
    title: String,
    subtitle: String?,
    eventColorHex: String?,
    link: AwardLink,
    picks: PicksProgress?,
    onOpenCeremony: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stacked = LocalDensity.current.fontScale >= 1.5f
    val eventColor = CompetitionAwardColors.eventColor(eventColorHex)

    val identityPart: @Composable (Modifier) -> Unit = { identityModifier ->
        Row(
            modifier = identityModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(eventColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = eventColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = (if (stacked) Modifier else Modifier.weight(1f))
                    .semantics(mergeDescendants = true) { heading() }
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val linkPart: @Composable () -> Unit = {
        when (link) {
            AwardLink.PICKS -> AwardHeaderLink(
                text = CompetitionAwardGrouping.picksText(picks?.picked, picks?.total),
                accessibilityLabel = CompetitionAwardGrouping.linkAccessibilityLabel(
                    AwardLink.PICKS, picks?.picked, picks?.total, title
                ),
                onClick = onOpenCeremony
            )
            AwardLink.RESULTS -> AwardHeaderLink(
                text = CompetitionAwardGrouping.RESULTS_TEXT,
                accessibilityLabel = CompetitionAwardGrouping.linkAccessibilityLabel(
                    AwardLink.RESULTS, null, null, title
                ),
                onClick = onOpenCeremony
            )
            AwardLink.NONE -> Unit
        }
    }

    if (stacked) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            identityPart(Modifier)
            linkPart()
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            identityPart(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            linkPart()
        }
    }
}

@Composable
fun AwardHeaderLink(
    text: String,
    accessibilityLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = accessibilityLabel }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = CompetitionAwardColors.link(),
            modifier = Modifier.clearAndSetSemantics {}
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = CompetitionAwardColors.link(),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun InviteCodeButton(code: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = CompetitionAwardGrouping.inviteCodeAccessibilityLabel(code) },
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(CompetitionAwardColors.inviteFill())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.PersonAdd,
                contentDescription = null,
                tint = CompetitionAwardColors.link(),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = CompetitionAwardGrouping.inviteCodeText(code),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = CompetitionAwardColors.link(),
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

@Composable
fun LeaderboardIconButton(competitionName: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CompetitionAwardColors.leaderboardFill())
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Leaderboard for $competitionName" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.EmojiEvents,
            contentDescription = null,
            tint = CompetitionAwardColors.leaderboardGlyph(),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun CompetitionAwardRow(
    competition: Competition,
    isOwner: Boolean,
    onOpen: () -> Unit,
    onLeaderboard: () -> Unit,
    onInvite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kind = CompetitionAwardGrouping.statusKind(competition.status)
    val isInactive = kind == CompetitionStatusKind.INACTIVE
    val statusText = CompetitionAwardGrouping.statusText(kind)
    val detail = CompetitionAwardGrouping.rowDetail(competition.participantCount, isOwner)
    val rowLabel = "${competition.name}, ${detail.replace(" · ", ", ")}, $statusText"
    val showsInviteCode = !isInactive && competition.inviteCode.isNotEmpty()
    val statusColor = CompetitionAwardColors.status(kind)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClickLabel = "Open competition", onClick = onOpen)
                    .semantics { contentDescription = rowLabel }
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = competition.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isInactive) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clearAndSetSemantics {}
                )
                Text(
                    text = buildAnnotatedString {
                        append(detail)
                        append(" · ")
                        withStyle(SpanStyle(color = statusColor, fontWeight = FontWeight.SemiBold)) {
                            append(statusText)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
            if (showsInviteCode) {
                InviteCodeButton(code = competition.inviteCode, onClick = onInvite)
            }
        }
        Spacer(Modifier.width(12.dp))
        LeaderboardIconButton(competitionName = competition.name, onClick = onLeaderboard)
    }
}

@Composable
fun AwardCard(
    group: AwardGroup<Competition>,
    subtitle: String?,
    link: AwardLink,
    eventColorHex: String?,
    picks: PicksProgress?,
    currentUserId: String?,
    onOpenCeremony: () -> Unit,
    onOpenCompetition: (Competition) -> Unit,
    onLeaderboard: (Competition) -> Unit,
    onInvite: (Competition) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column {
            AwardHeaderRow(
                title = group.title,
                subtitle = subtitle,
                eventColorHex = eventColorHex,
                link = link,
                picks = picks,
                onOpenCeremony = onOpenCeremony
            )
            for (competition in group.items) {
                key(competition.id) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    CompetitionAwardRow(
                        competition = competition,
                        isOwner = competition.createdBy == currentUserId,
                        onOpen = { onOpenCompetition(competition) },
                        onLeaderboard = { onLeaderboard(competition) },
                        onInvite = { onInvite(competition) }
                    )
                }
            }
        }
    }
}

@Composable
fun CompetitionYearCard(
    year: Int,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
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
                    text = CompetitionAwardGrouping.competitionCountText(count),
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
    }
}

@Composable
fun CompetitionSeasonEmptyCard(
    title: String,
    message: String,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stacked = LocalDensity.current.fontScale >= 1.5f

    val createButton: @Composable () -> Unit = {
        Button(
            onClick = onCreate,
            colors = ButtonDefaults.buttonColors(
                containerColor = CompetitionAwardColors.CreateButtonFill,
                contentColor = Color.White
            )
        ) {
            Text("Create Competition")
        }
    }
    val joinButton: @Composable () -> Unit = {
        OutlinedButton(
            onClick = onJoin,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = CompetitionAwardColors.link()
            )
        ) {
            Text("Join Competition")
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    createButton()
                    joinButton()
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    createButton()
                    joinButton()
                }
            }
        }
    }
}

@Composable
fun CompetitionsByAwardList(
    sections: CeremonyYearSections<AwardGroup<Competition>>,
    expandedYears: Set<Int>,
    today: LocalDate,
    currentUserId: String?,
    emptySeasonTitle: String,
    eventColorOf: (String?) -> String?,
    picksOf: (AwardGroup<Competition>) -> PicksProgress?,
    onToggleYear: (Int) -> Unit,
    onOpenCeremony: (AwardCeremony) -> Unit,
    onOpenCompetition: (Competition) -> Unit,
    onLeaderboard: (Competition) -> Unit,
    onInvite: (Competition) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val awardGroupCard: @Composable (AwardGroup<Competition>) -> Unit = { group ->
        AwardCard(
            group = group,
            subtitle = CompetitionAwardGrouping.subtitle(group.ceremony, today),
            link = CompetitionAwardGrouping.link(
                ceremony = group.ceremony,
                allInactive = group.items.all {
                    CompetitionAwardGrouping.statusKind(it.status) == CompetitionStatusKind.INACTIVE
                },
                today = today
            ),
            eventColorHex = eventColorOf(group.key.event),
            picks = picksOf(group),
            currentUserId = currentUserId,
            onOpenCeremony = { group.ceremony?.let(onOpenCeremony) },
            onOpenCompetition = onOpenCompetition,
            onLeaderboard = onLeaderboard,
            onInvite = onInvite
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "current-header") {
            CompetitionSectionLabel(text = "This season · ${sections.currentSeasonYear}")
        }
        if (sections.current.isEmpty()) {
            item(key = "current-empty") {
                CompetitionSeasonEmptyCard(
                    title = emptySeasonTitle,
                    message = CompetitionAwardGrouping.EMPTY_SEASON_MESSAGE,
                    onCreate = onCreate,
                    onJoin = onJoin
                )
            }
        } else {
            items(sections.current, key = { "award-${it.key.event}-${it.key.year}" }) { group ->
                awardGroupCard(group)
            }
        }
        if (sections.previous.isNotEmpty()) {
            item(key = "previous-header") {
                CompetitionSectionLabel(text = "Previous seasons", modifier = Modifier.padding(top = 8.dp))
            }
            for (yearGroup in sections.previous) {
                item(key = "year-${yearGroup.year}") {
                    CompetitionYearCard(
                        year = yearGroup.year,
                        count = yearGroup.items.sumOf { it.items.size },
                        expanded = yearGroup.year in expandedYears,
                        onToggle = { onToggleYear(yearGroup.year) }
                    )
                }
                if (yearGroup.year in expandedYears) {
                    items(yearGroup.items, key = { "award-${it.key.event}-${it.key.year}" }) { group ->
                        awardGroupCard(group)
                    }
                }
            }
        }
    }
}

/** "New competition" and "Join with code": side by side when both labels fit on one line in half the width, otherwise stacked. */
@Composable
fun CompetitionActionBar(
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
    ) {
        val textMeasurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        val density = LocalDensity.current
        val widestLabelPx = listOf("New competition", "Join with code").maxOf { label ->
            textMeasurer.measure(label, style = labelStyle, maxLines = 1, softWrap = false).size.width
        }
        // A button's content: 12dp padding + 18dp icon + 6dp gap + label + 12dp padding.
        val chromePx = with(density) { (12 + 18 + 6 + 12).dp.roundToPx() }
        val halfWidthPx = with(density) { ((maxWidth - 10.dp) / 2).toPx() }
        val stacked = widestLabelPx + chromePx > halfWidthPx

        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CompetitionActionButton(
                    text = "New competition",
                    icon = Icons.Default.Add,
                    onClick = onCreate,
                    containerColor = CompetitionAwardColors.CreateButtonFill,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                )
                CompetitionActionButton(
                    text = "Join with code",
                    icon = Icons.Default.PersonAdd,
                    onClick = onJoin,
                    containerColor = CompetitionAwardColors.inviteFill(),
                    contentColor = CompetitionAwardColors.link(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompetitionActionButton(
                    text = "New competition",
                    icon = Icons.Default.Add,
                    onClick = onCreate,
                    containerColor = CompetitionAwardColors.CreateButtonFill,
                    contentColor = Color.White,
                    modifier = Modifier.weight(1f)
                )
                CompetitionActionButton(
                    text = "Join with code",
                    icon = Icons.Default.PersonAdd,
                    onClick = onJoin,
                    containerColor = CompetitionAwardColors.inviteFill(),
                    contentColor = CompetitionAwardColors.link(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CompetitionActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}
