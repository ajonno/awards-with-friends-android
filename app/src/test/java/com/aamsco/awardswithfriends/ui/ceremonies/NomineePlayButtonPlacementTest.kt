package com.aamsco.awardswithfriends.ui.ceremonies

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.aamsco.awardswithfriends.data.model.Category
import com.aamsco.awardswithfriends.data.model.Nominee
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Where the trailer button sits on a poster: centred and larger for a ceremony's top film award,
 * bottom-right otherwise (matches iOS).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class NomineePlayButtonPlacementTest {

    // ComponentActivity is declared only by ui-test-manifest, which is a debug dependency.
    // Registering it here lets these tests run in release unit-test variants too.
    @get:Rule(order = 0)
    val registerHostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val component = ComponentName(app, ComponentActivity::class.java)
            shadowOf(app.packageManager).apply {
                addActivityIfNotPresent(component)
                addIntentFilterForActivity(
                    component,
                    IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
                )
            }
        }
    }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val withTrailer = Nominee(id = "n1", title = "The Long Night", subtitle = "Ava Martin, producer", imageUrl = "", trailerYouTubeId = "yt1")
    private val noTrailer = Nominee(id = "n2", title = "Paper Harbour", subtitle = null, imageUrl = "")

    /** One tile, 200 dp wide, in the app theme. A null [placement] leaves the tile's default in place. */
    private fun setTile(nominee: Nominee, placement: PlayButtonPlacement?, onPlayTrailer: (() -> Unit)? = {}) {
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = false) {
                Box(Modifier.width(200.dp)) {
                    if (placement == null) {
                        NomineePosterTile(
                            nominee = nominee,
                            isPicked = false,
                            isWinner = false,
                            tapEffect = PickTapEffect.SELECT,
                            placeholderIsPerson = false,
                            onTap = {},
                            onPlayTrailer = onPlayTrailer,
                            modifier = Modifier.testTag(TILE)
                        )
                    } else {
                        NomineePosterTile(
                            nominee = nominee,
                            isPicked = false,
                            isWinner = false,
                            tapEffect = PickTapEffect.SELECT,
                            placeholderIsPerson = false,
                            onTap = {},
                            onPlayTrailer = onPlayTrailer,
                            modifier = Modifier.testTag(TILE),
                            playButtonPlacement = placement
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** The category sheet, with the grid scrolled so the first nominee's tile exists. */
    private fun setSheet(category: Category) {
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = false) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    CategorySheetContent(
                        category = category,
                        pick = NomineePick(submittedId = null),
                        canVote = true,
                        isVoting = false,
                        onTapNominee = {},
                        onDone = {},
                        onNavigateToCompetitions = {},
                        onSubmit = {},
                        onPlayTrailer = {},
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(NOMINEE_GRID_TEST_TAG).performScrollToKey("nominee:${withTrailer.id}")
    }

    private fun tileBounds(tag: String): DpRect = composeRule.onNodeWithTag(tag).getBoundsInRoot()

    private fun playButtonBounds(title: String): DpRect =
        composeRule.onNodeWithContentDescription(NomineePosterA11y.playTrailer(title)).getBoundsInRoot()

    /** The poster inside a tile: 4 dp of padding on every side, and a 2:3 aspect ratio. */
    private fun posterOf(tile: DpRect): PosterBox {
        val left = tile.left + TILE_PADDING
        val top = tile.top + TILE_PADDING
        val width = (tile.right - tile.left) - TILE_PADDING * 2f
        val height = width / NomineeGridMetrics.PosterAspectRatio
        return PosterBox(left = left, top = top, right = left + width, bottom = top + height)
    }

    private class PosterBox(val left: Dp, val top: Dp, val right: Dp, val bottom: Dp) {
        val centreX: Dp get() = (left + right) / 2f
        val centreY: Dp get() = (top + bottom) / 2f
    }

    /** Asserts that two positions agree to within [tolerance] dp, showing both values on failure. */
    private fun assertNear(expected: Dp, actual: Dp, what: String, tolerance: Float = 1f) {
        assertTrue(
            "$what: expected ${expected.value} dp but was ${actual.value} dp",
            abs(expected.value - actual.value) <= tolerance
        )
    }

    private fun assertCentred(poster: PosterBox, button: DpRect) {
        assertNear(poster.centreX, (button.left + button.right) / 2f, "button centre x")
        assertNear(poster.centreY, (button.top + button.bottom) / 2f, "button centre y")
    }

    /** The corner button's right and bottom edges sit at the poster's corner, within the touch-target inset. */
    private fun assertInBottomRightCorner(poster: PosterBox, button: DpRect) {
        assertNear(poster.right, button.right, "button right", tolerance = CORNER_EDGE_TOLERANCE)
        assertNear(poster.bottom, button.bottom, "button bottom", tolerance = CORNER_EDGE_TOLERANCE)
    }

    @Test
    fun centerPlacementPutsTheButtonInThePosterCentre() {
        setTile(withTrailer, PlayButtonPlacement.CENTER)
        val poster = posterOf(tileBounds(TILE))
        val button = playButtonBounds(withTrailer.title)
        assertCentred(poster, button)
        assertTrue(
            "button width ${(button.right - button.left).value} dp",
            (button.right - button.left).value >= NomineeGridMetrics.CenterPlayButtonSize.value - 0.5f
        )
    }

    @Test
    fun cornerPlacementPutsTheButtonInTheBottomRightCorner() {
        setTile(withTrailer, PlayButtonPlacement.CORNER)
        assertInBottomRightCorner(posterOf(tileBounds(TILE)), playButtonBounds(withTrailer.title))
    }

    @Test
    fun cornerIsTheDefault() {
        setTile(withTrailer, null)
        assertInBottomRightCorner(posterOf(tileBounds(TILE)), playButtonBounds(withTrailer.title))
    }

    @Test
    fun noTrailerMeansNoButtonEvenWhenCentred() {
        setTile(noTrailer, PlayButtonPlacement.CENTER, onPlayTrailer = null)
        composeRule.onAllNodesWithContentDescription(NomineePosterA11y.playTrailer(noTrailer.title))
            .assertCountEquals(0)
    }

    @Test
    fun centredButtonPlaysTheTrailer() {
        var plays = 0
        setTile(withTrailer, PlayButtonPlacement.CENTER, onPlayTrailer = { plays += 1 })
        composeRule.onNodeWithContentDescription(NomineePosterA11y.playTrailer(withTrailer.title))
            .performClick()
        assertEquals(1, plays)
    }

    @Test
    fun bestPictureSheetCentresTheButton() {
        setSheet(
            Category(
                id = "c-bp",
                name = "Best Motion Picture – Drama",
                nominees = listOf(withTrailer, noTrailer)
            )
        )
        val poster = posterOf(tileBounds(nomineeTileTestTag(withTrailer.id)))
        assertCentred(poster, playButtonBounds(withTrailer.title))
    }

    @Test
    fun otherCategorySheetKeepsTheCornerButton() {
        setSheet(
            Category(
                id = "c-dir",
                name = "Best Director",
                nominees = listOf(withTrailer, noTrailer)
            )
        )
        val poster = posterOf(tileBounds(nomineeTileTestTag(withTrailer.id)))
        assertInBottomRightCorner(poster, playButtonBounds(withTrailer.title))
    }

    private companion object {
        const val TILE = "tile"

        /** The padding the tile puts round its poster. */
        val TILE_PADDING = NomineeGridMetrics.TilePadding

        /**
         * IconButton keeps a 48 dp minimum touch target around its 40 dp target, so a corner button's
         * right and bottom edges can sit up to 4 dp inside the poster's edges. The tolerance covers that.
         */
        const val CORNER_EDGE_TOLERANCE = 5f
    }
}
