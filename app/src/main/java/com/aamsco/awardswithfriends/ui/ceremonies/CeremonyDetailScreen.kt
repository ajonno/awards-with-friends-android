package com.aamsco.awardswithfriends.ui.ceremonies

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aamsco.awardswithfriends.data.model.Category
import com.aamsco.awardswithfriends.data.model.Nominee
import com.aamsco.awardswithfriends.data.model.Vote
import com.aamsco.awardswithfriends.ui.components.TrailerPlayerActivity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CeremonyDetailScreen(
    ceremonyId: String,
    ceremonyYear: String,
    event: String?,
    onNavigateBack: () -> Unit,
    onNavigateToCategory: (String) -> Unit,
    onNavigateToCompetitions: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: CeremonyDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    // Only show votes if user is in at least one non-inactive competition (matches iOS)
    val activeVotes = if (uiState.hasAnyCompetition) uiState.votes else emptyMap()
    // Hold the id, not the Category, so the open sheet follows live changes (lock, winner).
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCategory = selectedCategoryId?.let { id -> uiState.categories.find { it.id == id } }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(ceremonyId, ceremonyYear, event) {
        viewModel.initialize(ceremonyId, ceremonyYear, event)
    }

    // Show error in snackbar
    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    // Close the sheet if its category goes away (hidden or deleted) while it is open.
    LaunchedEffect(selectedCategoryId, selectedCategory, uiState.isLoading) {
        if (selectedCategoryId != null && selectedCategory == null && !uiState.isLoading) {
            selectedCategoryId = null
        }
    }

    // Bottom sheet for category details
    selectedCategory?.let { category ->
        CategoryBottomSheet(
            category = category,
            currentVote = activeVotes[category.id],
            canVote = uiState.openCompetitionCount > 0,
            isVoting = uiState.isVoting,
            sheetState = sheetState,
            onDismiss = { selectedCategoryId = null },
            onNavigateToCompetitions = {
                selectedCategoryId = null
                onNavigateToCompetitions()
            },
            onSubmitVote = { nomineeId ->
                viewModel.castCeremonyVote(
                    categoryId = category.id,
                    nomineeId = nomineeId,
                    onSuccess = { selectedCategoryId = null }
                )
            },
            onRemoveVote = {
                viewModel.removeCeremonyVote(
                    categoryId = category.id,
                    onSuccess = { selectedCategoryId = null }
                )
            }
        )
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = uiState.ceremony?.name ?: "Loading...",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (uiState.categories.isNotEmpty()) {
                            Text(
                                text = "${uiState.categories.size} categories",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            uiState.categories.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No Categories",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Categories haven't been added yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Competition prompt section
                    item {
                        CompetitionPromptCard(
                            openCompetitionCount = uiState.openCompetitionCount,
                            onClick = onNavigateToCompetitions
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Categories list
                    items(
                        items = uiState.categories,
                        key = { it.id }
                    ) { category ->
                        CategoryRow(
                            category = category,
                            vote = activeVotes[category.id],
                            onClick = { selectedCategoryId = category.id }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompetitionPromptCard(
    openCompetitionCount: Int,
    onClick: () -> Unit
) {
    val hasActiveCompetitions = openCompetitionCount > 0
    val iconTint = if (hasActiveCompetitions) Color(0xFF2196F3) else Color(0xFFFF9800) // Blue or Orange
    val textColor = if (hasActiveCompetitions) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        Color(0xFFFF9800) // Orange for "join" prompt
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                tint = iconTint
            )
            Text(
                text = if (hasActiveCompetitions) {
                    "You can vote in $openCompetitionCount active ${if (openCompetitionCount == 1) "competition" else "competitions"}"
                } else {
                    "Join a competition to vote on awards!"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    vote: Vote?,
    onClick: () -> Unit
) {
    // Find the nominee for the vote
    val votedNominee = vote?.let { v ->
        category.nominees.find { it.id == v.nomineeId }
    }
    val votedNomineeName = votedNominee?.title
    val votedNomineeSubtitle = votedNominee?.subtitle

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Show vote status or nominee count
                if (votedNomineeName != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Your pick: $votedNomineeName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    // Show movie name if available
                    if (votedNomineeSubtitle != null) {
                        Text(
                            text = votedNomineeSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 20.dp) // Align with text above
                        )
                    }
                } else {
                    Text(
                        text = "${category.nominees.size} nominees",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Winner info
                category.winner?.let { winner ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = Color(0xFFFFD700) // Gold
                        )
                        Text(
                            text = "Winner: ${winner.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF4CAF50) // Green
                        )
                    }
                }
            }

            // Status icons
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (category.isVotingLocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Voting locked",
                        modifier = Modifier.size(16.dp),
                        tint = Color(0xFFFF9800) // Orange
                    )
                }

                if (category.hasWinner) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Winner announced",
                        modifier = Modifier.size(16.dp),
                        tint = Color(0xFFFFD700) // Gold
                    )
                }

                // Vote status indicator
                if (vote != null) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Voted",
                        modifier = Modifier.size(16.dp),
                        tint = Color(0xFF4CAF50) // Green
                    )
                } else if (category.isVotingLocked) {
                    Icon(
                        imageVector = Icons.Default.Cancel,
                        contentDescription = "Not voted",
                        modifier = Modifier.size(16.dp),
                        tint = Color.Gray
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Not voted yet",
                        modifier = Modifier.size(16.dp),
                        tint = Color.Gray
                    )
                }

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryBottomSheet(
    category: Category,
    currentVote: Vote?,
    canVote: Boolean,
    isVoting: Boolean,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onNavigateToCompetitions: () -> Unit,
    onSubmitVote: (nomineeId: String) -> Unit,
    onRemoveVote: () -> Unit
) {
    // Only the unsubmitted draft is local state. The submitted pick always comes from the live
    // vote, so a vote confirmed or changed while the sheet is open does not wipe the draft.
    var draftId by rememberSaveable(category.id) { mutableStateOf<String?>(null) }
    val pick = NomineePick(submittedId = currentVote?.nomineeId, rawDraftId = draftId)
    // Drop a stored draft once it matches the vote, so it cannot come back if the vote changes again.
    LaunchedEffect(pick.draftId) {
        if (draftId != pick.draftId) draftId = pick.draftId
    }
    val votingEnabled = isVotingEnabled(category, canVote)
    val context = LocalContext.current

    // One tap handler for the life of the sheet, reading the latest pick, so tiles can skip
    // recomposition when only another tile's state changed.
    val currentPick by rememberUpdatedState(pick)
    val currentTapsEnabled by rememberUpdatedState(areTapsEnabled(category, canVote, isVoting))
    // Tapping the submitted pick asks before removing it; every other tap changes only the draft.
    var showRemoveDialog by remember { mutableStateOf(false) }
    val onTapNominee: (String) -> Unit = remember {
        { nomineeId ->
            val pickNow = currentPick
            if (pickNow.tapEffect(nomineeId, currentTapsEnabled) == PickTapEffect.REMOVE_SUBMITTED) {
                showRemoveDialog = true
            } else {
                draftId = pickNow.onTap(nomineeId, currentTapsEnabled).draftId
            }
        }
    }

    if (showRemoveDialog) {
        RemoveSubmittedPickDialog(
            categoryName = category.name,
            onConfirm = {
                showRemoveDialog = false
                onRemoveVote()
            },
            onDismiss = { showRemoveDialog = false }
        )
    }

    var showDiscardDialog by remember { mutableStateOf(false) }
    val requestDismiss: () -> Unit = {
        if (pick.needsDiscardConfirmation(votingEnabled)) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Unsaved Changes") },
            text = { Text("You have unsaved changes. Are you sure you want to discard them?") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onDismiss()
                }) {
                    Text("Discard", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = requestDismiss,
        sheetState = sheetState
    ) {
        CategorySheetContent(
            category = category,
            pick = pick,
            canVote = canVote,
            isVoting = isVoting,
            onTapNominee = onTapNominee,
            onDone = requestDismiss,
            onNavigateToCompetitions = onNavigateToCompetitions,
            onSubmit = { pick.selectedId?.let(onSubmitVote) },
            onPlayTrailer = { youTubeId ->
                val intent = Intent(context, TrailerPlayerActivity::class.java).apply {
                    putExtra(TrailerPlayerActivity.EXTRA_YOUTUBE_ID, youTubeId)
                }
                context.startActivity(intent)
            },
            modifier = Modifier.fillMaxHeight(0.95f)
        )
    }
}

/** Asks before removing the submitted pick for a category. The same wording as iOS. */
@Composable
internal fun RemoveSubmittedPickDialog(
    categoryName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(RemovePickDialogText.TITLE) },
        text = { Text(RemovePickDialogText.message(categoryName)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(RemovePickDialogText.CONFIRM, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(RemovePickDialogText.CANCEL)
            }
        }
    )
}

/** Text of [RemoveSubmittedPickDialog], shared with its tests. */
internal object RemovePickDialogText {
    const val TITLE = "Remove your pick?"
    const val CONFIRM = "Remove"
    const val CANCEL = "Cancel"
    fun message(categoryName: String): String =
        "Your pick for $categoryName will be removed from all your competitions for this " +
            "ceremony. You can pick again until voting closes."
}

/** Voting is open in the sheet only if the category is unlocked, undecided and the user can vote. */
internal fun isVotingEnabled(category: Category, canVote: Boolean): Boolean =
    !category.isVotingLocked && !category.hasWinner && canVote

/**
 * Taps change the pick only while voting is open and no vote is in flight, so the sheet never
 * shows a pick as removed or reverted while that pick is being stored.
 */
internal fun areTapsEnabled(category: Category, canVote: Boolean, isVoting: Boolean): Boolean =
    isVotingEnabled(category, canVote) && !isVoting

/**
 * Grid keys for the nominees. Prefixed so they can never equal a section key, and made unique
 * by position when ids are blank or repeated (a repeated key crashes a lazy grid, L75).
 */
internal fun nomineeGridKeys(nominees: List<Nominee>): List<String> {
    val ids = nominees.map { it.id }
    val idsUsable = ids.none { it.isBlank() } && ids.toSet().size == ids.size
    return if (idsUsable) {
        ids.map { "nominee:$it" }
    } else {
        ids.mapIndexed { index, id -> "nominee:$index:$id" }
    }
}

/**
 * The category sheet's content: header, status cards, the nominee poster grid and the submit
 * button. Separate from the modal sheet so it can be rendered and tested on its own.
 */
@Composable
internal fun CategorySheetContent(
    category: Category,
    pick: NomineePick,
    canVote: Boolean,
    isVoting: Boolean,
    onTapNominee: (nomineeId: String) -> Unit,
    onDone: () -> Unit,
    onNavigateToCompetitions: () -> Unit,
    onSubmit: () -> Unit,
    onPlayTrailer: (youTubeId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val votingEnabled = isVotingEnabled(category, canVote)
    val tapsEnabled = areTapsEnabled(category, canVote, isVoting)
    val displayedPickId = pick.displayedPickId(hasWinner = category.hasWinner, votingEnabled = votingEnabled)
    val showSubmitButton = !category.isVotingLocked && !category.hasWinner
    val peopleCategory = remember(category.name) { isPeopleCategory(category.name) }
    val playButtonPlacement = remember(category.name) {
        if (BestPictureCategory.matches(category.name)) PlayButtonPlacement.CENTER else PlayButtonPlacement.CORNER
    }
    val correctNomineeIds = remember(category) { category.resolvedCorrectNomineeIds.toSet() }
    val nomineeKeys = remember(category.nominees) { nomineeGridKeys(category.nominees) }
    val sidePadding = NomineeGridMetrics.ContentPadding

    Column(modifier = modifier.fillMaxWidth()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sidePadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            TextButton(onClick = onDone) {
                Text("Done")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = NomineeGridMetrics.MinTileWidth),
            modifier = Modifier
                .weight(1f)
                .testTag(NOMINEE_GRID_TEST_TAG),
            contentPadding = PaddingValues(
                start = sidePadding,
                end = sidePadding,
                bottom = sidePadding
            ),
            horizontalArrangement = Arrangement.spacedBy(NomineeGridMetrics.HorizontalSpacing),
            verticalArrangement = Arrangement.spacedBy(NomineeGridMetrics.VerticalSpacing)
        ) {
            // Status section
            if (category.isVotingLocked && !category.hasWinner) {
                fullWidthItem(key = "section:locked") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = lockedOrange()
                        )
                        Text(
                            text = "Voting is locked for this category",
                            color = lockedOrange()
                        )
                    }
                }
            }

            // Winner section
            category.winner?.let { winner ->
                fullWidthItem(key = "section:winner") {
                    WinnerCard(winner = winner, placeholderIsPerson = peopleCategory)
                }
            }

            // Join competition prompt (no open competition and voting is still open)
            if (!canVote && !category.isVotingLocked && !category.hasWinner) {
                fullWidthItem(key = "section:join") {
                    JoinCompetitionCard(onNavigateToCompetitions = onNavigateToCompetitions)
                }
            }

            // Nominees section header
            fullWidthItem(key = "section:nominees-header") {
                Text(
                    text = if (votingEnabled) "Select your prediction" else "Nominees",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.semantics { heading() }
                )
            }

            if (category.nominees.isEmpty()) {
                fullWidthItem(key = "section:no-nominees") {
                    Text(
                        text = "No nominees available",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                itemsIndexed(
                    items = category.nominees,
                    key = { index, _ -> nomineeKeys[index] },
                    contentType = { _, _ -> NOMINEE_CONTENT_TYPE }
                ) { _, nominee ->
                    val trailerId = nominee.trailerYouTubeId
                    NomineePosterTile(
                        nominee = nominee,
                        isPicked = displayedPickId == nominee.id,
                        isWinner = nominee.id in correctNomineeIds,
                        tapEffect = pick.tapEffect(nominee.id, tapsEnabled),
                        placeholderIsPerson = peopleCategory,
                        onTap = { onTapNominee(nominee.id) },
                        onPlayTrailer = trailerId?.let { id -> { onPlayTrailer(id) } },
                        modifier = Modifier.testTag(nomineeTileTestTag(nominee.id)),
                        playButtonPlacement = playButtonPlacement
                    )
                }
            }
        }

        // Fixed Submit Prediction button at bottom (only show if user can vote)
        if (showSubmitButton && canVote) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePadding)
                        .padding(top = 12.dp, bottom = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = onSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        enabled = pick.hasChanges && !isVoting
                    ) {
                        if (isVoting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (pick.submittedId != null) "Update Prediction" else "Submit Prediction",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

internal const val NOMINEE_GRID_TEST_TAG = "nomineePosterGrid"
internal fun nomineeTileTestTag(nomineeId: String) = "nomineeTile:$nomineeId"
private const val NOMINEE_CONTENT_TYPE = "nominee"

private fun LazyGridScope.fullWidthItem(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { content() }
}

@Composable
private fun WinnerCard(winner: Nominee, placeholderIsPerson: Boolean) {
    Card(
        // One accessibility node: "Winner -, <title>, <subtitle>".
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFFFD700).copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Winner -", fontWeight = FontWeight.SemiBold)
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = Color(0xFFFFD700)
                )
                Text(
                    text = winner.title,
                    fontWeight = FontWeight.SemiBold
                )
            }

            winner.subtitle?.let { subtitle ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (winner.imageUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                // Fixed size with the grid's placeholder, so a slow or failed load keeps the layout.
                PosterImage(
                    imageUrl = winner.imageUrl,
                    placeholderIsPerson = placeholderIsPerson,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(200.dp)
                        .aspectRatio(NomineeGridMetrics.PosterAspectRatio)
                )
            }
        }
    }
}

@Composable
private fun JoinCompetitionCard(onNavigateToCompetitions: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Join a competition to vote on awards!",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Create or join a competition with friends to start voting!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onNavigateToCompetitions) {
                Text("Go to Competitions")
            }
        }
    }
}
