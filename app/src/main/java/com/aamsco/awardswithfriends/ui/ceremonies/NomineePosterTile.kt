package com.aamsco.awardswithfriends.ui.ceremonies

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    /** Thick, so the user's pick stands out at a glance. */
    val PickBorderWidth = 6.dp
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

/** The pick green for the current theme: `#30D158` on dark, `#1F9D45` on light. */
@Composable
@ReadOnlyComposable
fun pickGreen(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) PickGreenDark else PickGreenLight

/** The colour of the tick on the pick badge, chosen for contrast against [pickGreen]. */
@Composable
@ReadOnlyComposable
private fun pickBadgeTickColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.Black else Color.White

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
 * - The user's pick has a 6 dp [pickGreen] border and a 28 dp tick badge.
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
    playButtonPlacement: PlayButtonPlacement = PlayButtonPlacement.CORNER
) {
    val posterShape = RoundedCornerShape(NomineeGridMetrics.PosterCornerRadius)
    val tileShape = RoundedCornerShape(NomineeGridMetrics.PosterCornerRadius + 4.dp)
    val green = pickGreen()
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
                    isPicked -> stateDescription = NomineePosterA11y.STATE_SELECTED
                    isWinner -> stateDescription = NomineePosterA11y.STATE_WINNER
                }
            }
            .padding(4.dp)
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
                modifier = Modifier.matchParentSize()
            )

            if (isPicked) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(NomineeGridMetrics.PickBorderWidth, green, posterShape)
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

            if (onPlayTrailer != null) {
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
            color = MaterialTheme.colorScheme.onSurface
        )
        nominee.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = textMaxLines,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
