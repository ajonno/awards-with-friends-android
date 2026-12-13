package com.aamsco.awardswithfriends.ui.ceremonies

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.aamsco.awardswithfriends.ui.theme.CategoryCardBorderLight
import com.aamsco.awardswithfriends.ui.theme.CategoryChipOutline
import com.aamsco.awardswithfriends.ui.theme.CategoryChipSelectedDark
import com.aamsco.awardswithfriends.ui.theme.CategoryChipSelectedLight
import com.aamsco.awardswithfriends.ui.theme.CategoryPosterTileColors
import com.aamsco.awardswithfriends.ui.theme.CategoryTrackDark
import com.aamsco.awardswithfriends.ui.theme.StatusBlueDark
import com.aamsco.awardswithfriends.ui.theme.StatusBlueLight
import com.aamsco.awardswithfriends.ui.theme.StatusGreenDark
import com.aamsco.awardswithfriends.ui.theme.StatusGreenLight
import com.aamsco.awardswithfriends.ui.theme.StatusRedDark
import com.aamsco.awardswithfriends.ui.theme.StatusRedLight

private val CategoryCardShape = RoundedCornerShape(16.dp)
private val PosterShape = RoundedCornerShape(10.dp)

/** True when the theme background is dark. */
@Composable
@ReadOnlyComposable
private fun isDarkCategoryTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The text and icon colour for a status tone, chosen for contrast in the current theme. */
@Composable
@ReadOnlyComposable
fun categoryToneColor(tone: CategoryStatusTone): Color = when (tone) {
    CategoryStatusTone.BLUE -> if (isDarkCategoryTheme()) StatusBlueDark else StatusBlueLight
    CategoryStatusTone.GREEN -> if (isDarkCategoryTheme()) StatusGreenDark else StatusGreenLight
    CategoryStatusTone.ORANGE -> lockedOrange()
    CategoryStatusTone.GOLD -> winnerGoldText()
    CategoryStatusTone.RED -> if (isDarkCategoryTheme()) StatusRedDark else StatusRedLight
    CategoryStatusTone.GREY -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** The translucent background tint of a status pill for a tone. */
@Composable
@ReadOnlyComposable
fun categoryToneTint(tone: CategoryStatusTone): Color =
    categoryToneColor(tone).copy(alpha = if (isDarkCategoryTheme()) 0.16f else 0.10f)

/** The accent colour used for links, the progress fill and the cursor. */
@Composable
@ReadOnlyComposable
fun categoryAccent(): Color = if (isDarkCategoryTheme()) StatusBlueDark else StatusBlueLight

/** The fill colour of a category card. */
@Composable
@ReadOnlyComposable
private fun categoryCardColor(): Color =
    if (isDarkCategoryTheme()) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface

/** The outline of a category card: none in dark theme, a light outline in light theme. */
@Composable
@ReadOnlyComposable
private fun categoryCardBorder(): BorderStroke? =
    if (isDarkCategoryTheme()) null else BorderStroke(1.dp, CategoryCardBorderLight)

/** Maps a status glyph to its icon. */
private fun categoryGlyphIcon(glyph: CategoryStatusGlyph): ImageVector = when (glyph) {
    CategoryStatusGlyph.PLUS -> Icons.Default.Add
    CategoryStatusGlyph.CHECK -> Icons.Default.Check
    CategoryStatusGlyph.LOCK -> Icons.Default.Lock
    CategoryStatusGlyph.TROPHY -> Icons.Default.EmojiEvents
    CategoryStatusGlyph.XMARK -> Icons.Default.Close
    CategoryStatusGlyph.DASH -> Icons.Default.Remove
}

/** Status pill: a tinted capsule with a glyph and a label in the tone colour. */
@Composable
fun CategoryStatusPill(
    label: String,
    glyph: CategoryStatusGlyph,
    tone: CategoryStatusTone,
    modifier: Modifier = Modifier
) {
    val color = categoryToneColor(tone)
    // 18 (larger than the old 16dp row icons), growing with the font scale so it stays in
    // proportion to the label.
    val iconSize = with(LocalDensity.current) { 18.sp.toDp() }
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(categoryToneTint(tone))
            .padding(start = 8.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            categoryGlyphIcon(glyph),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(iconSize)
        )
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** Poster thumbnail: a remote image, a letter tile, or a dashed placeholder with a status glyph. */
@Composable
fun CategoryPosterThumb(
    poster: CategoryPosterContent,
    tone: CategoryStatusTone,
    glyph: CategoryStatusGlyph,
    modifier: Modifier = Modifier
) {
    Box(
        modifier.size(width = 64.dp, height = 96.dp).clip(PosterShape),
        contentAlignment = Alignment.Center
    ) {
        when (poster) {
            is CategoryPosterContent.Image -> {
                Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceVariant)) {}
                val context = LocalContext.current
                val request = remember(poster.url) {
                    ImageRequest.Builder(context).data(poster.url).crossfade(true).build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is CategoryPosterContent.Letter -> {
                val tiles = CategoryPosterTileColors
                Box(
                    Modifier
                        .matchParentSize()
                        .background(tiles[Math.floorMod(poster.tile.colorIndex, tiles.size)])
                ) {}
                Text(
                    poster.tile.letter,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = with(LocalDensity.current) { 30.dp.toSp() }
                )
            }
            CategoryPosterContent.Empty -> {
                val color = categoryToneColor(tone)
                Box(
                    Modifier
                        .matchParentSize()
                        .drawBehind {
                            drawRoundRect(
                                color = color.copy(alpha = 0.7f),
                                style = Stroke(
                                    width = 2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(5.dp.toPx(), 4.dp.toPx())
                                    )
                                ),
                                cornerRadius = CornerRadius(10.dp.toPx()),
                                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx())
                            )
                        }
                ) {}
                Icon(
                    categoryGlyphIcon(glyph),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/** One category row on the list: poster, status pill, title, result or pick line, and a chevron. */
@Composable
fun CategoryCardRow(
    state: CategoryRowState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(CategoryCardShape)
            .clickable(onClickLabel = "Show nominees", role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = state.accessibilityLabel },
        shape = CategoryCardShape,
        colors = CardDefaults.cardColors(containerColor = categoryCardColor()),
        border = categoryCardBorder()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryPosterThumb(state.poster, state.tone, state.glyph)
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CategoryStatusPill(state.pillLabel, state.glyph, state.tone)
                // No maxLines anywhere: names must wrap fully at large font scales.
                Text(
                    state.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    state.line,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                state.detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Search field for categories and nominees, with a clear button when it has text. */
@Composable
fun CategorySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val fieldColor = MaterialTheme.colorScheme.surfaceVariant
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        placeholder = { Text("Search categories and nominees") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                }
            }
        } else {
            null
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fieldColor,
            unfocusedContainerColor = fieldColor,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedPlaceholderColor = hintColor,
            unfocusedPlaceholderColor = hintColor,
            focusedLeadingIconColor = hintColor,
            unfocusedLeadingIconColor = hintColor,
            focusedTrailingIconColor = hintColor,
            unfocusedTrailingIconColor = hintColor,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = categoryAccent()
        )
    )
}

/** Horizontally scrolling filter chips, each showing its count; the selected chip gets a check. */
@Composable
fun CategoryFilterChips(
    filters: List<CategoryListFilter>,
    counts: Map<CategoryListFilter, Int>,
    selected: CategoryListFilter,
    onSelect: (CategoryListFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isDarkCategoryTheme()
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        filters.forEach { filter ->
            val isSelected = filter == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(filter) },
                label = {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
                                append(filter.label)
                            }
                            append(" ")
                            append((counts[filter] ?: 0).toString())
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier.heightIn(min = 36.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = if (dark) CategoryChipSelectedDark else CategoryChipSelectedLight,
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSurface
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = CategoryChipOutline,
                    selectedBorderColor = Color.Transparent,
                    borderWidth = 1.dp,
                    selectedBorderWidth = 0.dp
                )
            )
        }
    }
}

/** Header card with the picked and correct totals, a progress bar and the competitions link. */
@Composable
fun CategoryProgressCard(
    summary: CategoryListSummary,
    linkText: String,
    onLinkClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccent()
    val track = if (isDarkCategoryTheme()) CategoryTrackDark else CategoryCardBorderLight
    Card(
        modifier.fillMaxWidth(),
        shape = CategoryCardShape,
        colors = CardDefaults.cardColors(containerColor = categoryCardColor()),
        border = categoryCardBorder()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    summary.pickedText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                summary.correctText?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(track)
                    .semantics {
                        contentDescription = "Categories picked"
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            summary.fraction.coerceIn(0f, 1f),
                            0f..1f
                        )
                    }
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(summary.fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent)
                ) {}
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onLinkClick),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Groups,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    linkText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Card that invites the user to join a competition before they can make picks. */
@Composable
fun CategoryJoinCompetitionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val orange = lockedOrange()
    Card(
        modifier
            .fillMaxWidth()
            .clip(CategoryCardShape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = CategoryCardShape,
        colors = CardDefaults.cardColors(containerColor = categoryCardColor()),
        border = categoryCardBorder()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Groups, contentDescription = null, tint = orange)
            Text(
                "Join a competition to make picks",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = orange,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Empty state for the category list, with a button that clears the search and filter. */
@Composable
fun CategoryListEmptyState(
    title: String,
    message: String,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(44.dp)
        )
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        TextButton(onClick = onShowAll, modifier = Modifier.padding(top = 8.dp)) {
            Text(
                "Show all categories",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                color = categoryAccent()
            )
        }
    }
}
