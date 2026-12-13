package com.aamsco.awardswithfriends.ui.ceremonies

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.aamsco.awardswithfriends.data.model.Nominee
import com.aamsco.awardswithfriends.ui.theme.LockedOrange
import com.aamsco.awardswithfriends.ui.theme.LockedOrangeLight
import com.aamsco.awardswithfriends.ui.theme.PickGreenDark
import com.aamsco.awardswithfriends.ui.theme.PickGreenLight
import com.aamsco.awardswithfriends.ui.theme.PickTextLight
import com.aamsco.awardswithfriends.ui.theme.WinnerGold
import com.aamsco.awardswithfriends.ui.theme.WinnerGoldTextLight

/**
 * Sizes for the nominee poster grid, kept together so they can be matched against the iOS grid
 * in one place.
 */
object NomineeGridMetrics {
    /** Adaptive column width: two columns on phones, more on tablets and landscape. */
    val MinTileWidth = 140.dp
    val HorizontalSpacing = 12.dp
    val VerticalSpacing = 16.dp
    val ContentPadding = 16.dp

    /** Width / height of a poster (2:3 film poster). */
    const val PosterAspectRatio = 2f / 3f
    val PosterCornerRadius = 10.dp

    /** The pick's poster border, inside the green pick card. */
    val PickBorderWidth = 3.dp

    /** The pick card: a [PickCardBorderWidth] green border round the whole tile, over a green tint. */
    val PickCardBorderWidth = 3.dp
    const val PickCardFillAlphaLight = 0.16f
    const val PickCardFillAlphaDark = 0.18f

    /** Padding inside every tile, so the pick card's border clears the poster and all tiles line up. */
    val TilePadding = 8.dp

    /** Alpha of a faded tile's poster ([NomineeTileFade.isDimmed]). */
    const val DimmedPosterAlpha = 0.4f

    /** Alpha of the poster whose pick is being removed, under the spinner. */
    const val RemovingPosterAlpha = 0.55f

    /** Alpha of the pick card's green borders while the pick is being removed. */
    const val RemovingBorderAlpha = 0.5f

    val PickBadgeSize = 28.dp
    val PickBadgeInset = 6.dp

    /** Trailer button in the poster's bottom corner (the default). */
    val CornerPlayButtonSize = 32.dp
    val CornerPlayIconSize = 20.dp

    /** Larger trailer button in the poster's centre, for a ceremony's top film award (as on iOS). */
    val CenterPlayTouchSize = 56.dp
    val CenterPlayButtonSize = 48.dp
    val CenterPlayIconSize = 30.dp
}

/** Where the trailer button sits on a poster. */
enum class PlayButtonPlacement {
    /** Bottom-right corner (default). */
    CORNER,

    /** Centre of the poster, larger. Used for Best Picture categories ([BestPictureCategory]). */
    CENTER
}

/** Accessibility wording for the poster tiles, shared with tests. */
object NomineePosterA11y {
    const val STATE_SELECTED = "Selected"
    const val STATE_WINNER = "Winner"
    const val ACTION_PICK = "Pick this nominee"
    const val ACTION_REMOVE_PICK = "Remove your pick"
    const val ACTION_REVERT = "Remove your pick and go back to your submitted pick"
    const val ACTION_REMOVE_SUBMITTED = "Remove your submitted pick"
    fun playTrailer(title: String) = "Play trailer for $title"
}

/** The pick green for the current theme: `#30D158` on dark, `#34C759` on light. */
@Composable
@ReadOnlyComposable
fun pickGreen(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) PickGreenDark else PickGreenLight

/** The tick on the pick badge: black on both greens (about 9.5:1 on light, 10:1 on dark; white is about 2:1). */
@Composable
@ReadOnlyComposable
private fun pickBadgeTickColor(): Color = Color.Black

/** The pick card's fill: the pick green at 16% on light, 18% on dark. */
@Composable
@ReadOnlyComposable
private fun pickCardFill(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        PickGreenDark.copy(alpha = NomineeGridMetrics.PickCardFillAlphaDark)
    } else {
        PickGreenLight.copy(alpha = NomineeGridMetrics.PickCardFillAlphaLight)
    }

/** Title and subtitle colour on the pick card: [PickGreenDark] on dark, [PickTextLight] on light. */
@Composable
@ReadOnlyComposable
private fun pickTextColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) PickGreenDark else PickTextLight

/** The colour of "Winner" text: [WinnerGold] on dark, the darker [WinnerGoldTextLight] on light. */
@Composable
@ReadOnlyComposable
internal fun winnerGoldText(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) WinnerGold else WinnerGoldTextLight

/** The colour of the locked banner's icon and text: [LockedOrange] on dark, [LockedOrangeLight] on light. */
@Composable
@ReadOnlyComposable
internal fun lockedOrange(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) LockedOrange else LockedOrangeLight

/**
 * One nominee in the poster grid: poster, title and subtitle.
 *
 * - The user's pick is a green card: a [pickGreen] border round the tile over a green tint, a
 *   3 dp poster border, a tick badge, and the title and subtitle in [pickTextColor].
 * - When another nominee is the pick ([isDimmed]), the poster fades to 40% and the title turns
 *   onSurfaceVariant. The tile can still be tapped.
 * - While the pick is being removed ([isRemoving]), its poster dims under a spinner, its
 *   borders fade, its play button hides and its subtitle reads "Removing your pick".
 * - The winner keeps the existing gold treatment (gold-tinted tile and "Winner" badge).
 * - The whole tile is one accessibility node: "Selected" when picked, "Winner" when it won, and
 *   an action label describing what a tap does. A tap that would do nothing has no action.
 */
@Composable
fun NomineePosterTile(
    nominee: Nominee,
    isPicked: Boolean,
    isWinner: Boolean,
    tapEffect: PickTapEffect,
    placeholderIsPerson: Boolean,
    onTap: () -> Unit,
    onPlayTrailer: (() -> Unit)?,
    modifier: Modifier = Modifier,
    playButtonPlacement: PlayButtonPlacement = PlayButtonPlacement.CORNER,
    isDimmed: Boolean = false,
    isRemoving: Boolean = false
) {
    val posterShape = RoundedCornerShape(NomineeGridMetrics.PosterCornerRadius)
    val tileShape = RoundedCornerShape(NomineeGridMetrics.PosterCornerRadius + 4.dp)
    val green = pickGreen()
    // The pick card is for the pick only; a winner keeps its gold treatment.
    val showsPickCard = isPicked && !isWinner
    val showsRemovingOverlay = PickSheet.showsRemovingOverlay(isRemoving, isPicked, isWinner)
    val pickBorderColor = if (showsRemovingOverlay) green.copy(alpha = NomineeGridMetrics.RemovingBorderAlpha) else green
    val posterAlpha by animateFloatAsState(
        targetValue = when {
            isDimmed -> NomineeGridMetrics.DimmedPosterAlpha
            showsRemovingOverlay -> NomineeGridMetrics.RemovingPosterAlpha
            else -> 1f
        },
        animationSpec = tween(durationMillis = 200),
        label = "posterAlpha"
    )
    // Two lines keep the grid tidy; at large font scales show the whole text instead.
    val textMaxLines = if (LocalDensity.current.fontScale > 1.3f) Int.MAX_VALUE else 2

    val clickLabel = when (tapEffect) {
        PickTapEffect.SELECT -> NomineePosterA11y.ACTION_PICK
        PickTapEffect.REMOVE_PICK -> NomineePosterA11y.ACTION_REMOVE_PICK
        PickTapEffect.REVERT_TO_SUBMITTED -> NomineePosterA11y.ACTION_REVERT
        PickTapEffect.REMOVE_SUBMITTED -> NomineePosterA11y.ACTION_REMOVE_SUBMITTED
        PickTapEffect.NONE -> null
    }

    Column(
        modifier = modifier
            .clip(tileShape)
            .then(
                if (isWinner) Modifier.background(WinnerGold.copy(alpha = 0.1f)) else Modifier
            )
            .then(
                if (showsPickCard) {
                    Modifier
                        .background(pickCardFill())
                        .border(NomineeGridMetrics.PickCardBorderWidth, pickBorderColor, tileShape)
                } else {
                    Modifier
                }
            )
            .then(
                if (clickLabel != null) {
                    Modifier.clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onTap)
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                // Only tiles that are picked or can be picked carry a selection state, so locked
                // and decided tiles are not each read out as "Not selected".
                if (isPicked || tapEffect != PickTapEffect.NONE) selected = isPicked
                when {
                    showsRemovingOverlay -> stateDescription = PickRemovalText.REMOVING_SUBTITLE
                    isPicked -> stateDescription = NomineePosterA11y.STATE_SELECTED
                    isWinner -> stateDescription = NomineePosterA11y.STATE_WINNER
                }
            }
            .padding(NomineeGridMetrics.TilePadding)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(NomineeGridMetrics.PosterAspectRatio)
        ) {
            PosterImage(
                imageUrl = nominee.imageUrl,
                placeholderIsPerson = placeholderIsPerson,
                shape = posterShape,
                modifier = Modifier.matchParentSize().alpha(posterAlpha)
            )

            if (isPicked) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(NomineeGridMetrics.PickBorderWidth, pickBorderColor, posterShape)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(NomineeGridMetrics.PickBadgeInset)
                        .size(NomineeGridMetrics.PickBadgeSize)
                        .background(green, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = pickBadgeTickColor(),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (showsRemovingOverlay) {
                // A spinner over the poster: white on 60% black, 5.7:1 or more over any poster.
                // The tile's state description already says "Removing your pick", so it is hidden
                // from TalkBack.
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        .padding(12.dp)
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                }
            }

            if (onPlayTrailer != null && !showsRemovingOverlay) {
                val centred = playButtonPlacement == PlayButtonPlacement.CENTER
                IconButton(
                    onClick = onPlayTrailer,
                    modifier = if (centred) {
                        Modifier
                            .align(Alignment.Center)
                            .size(NomineeGridMetrics.CenterPlayTouchSize)
                    } else {
                        Modifier.align(Alignment.BottomEnd)
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(
                                if (centred) NomineeGridMetrics.CenterPlayButtonSize
                                else NomineeGridMetrics.CornerPlayButtonSize
                            )
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = NomineePosterA11y.playTrailer(nominee.title),
                            tint = Color.White,
                            modifier = Modifier.size(
                                if (centred) NomineeGridMetrics.CenterPlayIconSize
                                else NomineeGridMetrics.CornerPlayIconSize
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = nominee.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = textMaxLines,
            overflow = TextOverflow.Ellipsis,
            color = when {
                showsPickCard -> pickTextColor()
                isDimmed -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
        (if (showsRemovingOverlay) PickRemovalText.REMOVING_SUBTITLE else nominee.subtitle?.takeIf { it.isNotBlank() })?.let { subtitle ->
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = textMaxLines,
                overflow = TextOverflow.Ellipsis,
                color = if (showsPickCard) pickTextColor() else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isWinner) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = WinnerGold.copy(alpha = 0.2f),
                shape = RoundedCornerShape(6.dp),
                // The tile's state already says "Winner"; don't read it twice.
                modifier = Modifier.clearAndSetSemantics {}
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = WinnerGold
                    )
                    Text(
                        text = "Winner",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = winnerGoldText()
                    )
                }
            }
        }
    }
}

/**
 * The poster, over a neutral placeholder with a film or person icon. The placeholder shows while
 * the image loads, when it fails and when there is no URL. Coil sizes the request from the tile's
 * fixed aspect-ratio constraints, so a large source poster is decoded at tile size, and uses its
 * default memory and disk caches.
 */
@Composable
internal fun PosterImage(
    imageUrl: String,
    placeholderIsPerson: Boolean,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (placeholderIsPerson) Icons.Default.Person else Icons.Default.Movie,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(40.dp)
        )
        if (imageUrl.isNotBlank()) {
            val context = LocalContext.current
            val request = remember(imageUrl) {
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Whether a category's nominees are people, for the placeholder icon. Matches the old row heuristic. */
fun isPeopleCategory(categoryName: String): Boolean = categoryName.lowercase().let {
    it.contains("actor") || it.contains("actress") || it.contains("director") ||
        it.contains("performer") || it.contains("supporting")
}
