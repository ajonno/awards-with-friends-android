package com.aamsco.awardswithfriends.ui.ceremonies

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.aamsco.awardswithfriends.data.model.Category
import com.aamsco.awardswithfriends.data.model.Nominee
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Removing a submitted pick: the tile offers it while voting is open, and the dialog asks before
 * the backend removes the vote.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class RemoveSubmittedPickTest {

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

    // No image URLs and no trailers: the posters are placeholders and a tap lands on the tile.
    private val category = Category(
        id = "c1",
        name = "Best Director",
        nominees = listOf(
            Nominee(id = "n1", title = "Paper Harbour", subtitle = null, imageUrl = ""),
            Nominee(id = "n2", title = "Glass Orchard", subtitle = null, imageUrl = "")
        )
    )

    /** The sheet content for [category] with a fixed pick and a recorder for taps on tiles. */
    private fun renderSheet(
        category: Category,
        pick: NomineePick,
        onTapNominee: (nomineeId: String) -> Unit,
        isRemoving: Boolean = false,
        justRemovedPick: Boolean = false
    ) {
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = false) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    CategorySheetContent(
                        category = category,
                        pick = pick,
                        canVote = true,
                        isVoting = false,
                        isRemoving = isRemoving,
                        justRemovedPick = justRemovedPick,
                        onTapNominee = onTapNominee,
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
    }

    private fun tile(title: String): SemanticsNodeInteraction {
        val nominee = category.nominees.first { it.title == title }
        // Scroll the lazy grid so the tile exists before it is looked up.
        composeRule.onNodeWithTag(NOMINEE_GRID_TEST_TAG).performScrollToKey("nominee:${nominee.id}")
        return composeRule.onNodeWithTag(nomineeTileTestTag(nominee.id))
    }

    /** Taps a tile below its poster, on the title. */
    private fun tapTile(title: String) {
        tile(title).performTouchInput { click(Offset(centerX, bottom - 8.dp.toPx())) }
    }

    private fun clickLabel(title: String): String? =
        tile(title).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label

    // --- Confirmation dialog ---

    @Test
    fun dialogShowsTitleMessageAndButtons() {
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = false) {
                RemoveSubmittedPickDialog("Best Director", {}, {})
            }
        }
        composeRule.onNodeWithText(RemovePickDialogText.TITLE).assertIsDisplayed()
        composeRule.onNodeWithText(RemovePickDialogText.message("Best Director")).assertIsDisplayed()
        composeRule.onNodeWithText(RemovePickDialogText.CONFIRM).assertIsDisplayed()
        composeRule.onNodeWithText(RemovePickDialogText.CANCEL).assertIsDisplayed()
        assertTrue(RemovePickDialogText.message("Best Director").contains("Best Director"))
    }

    @Test
    fun confirmCallsOnConfirmOnly() {
        var confirms = 0
        var dismisses = 0
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = false) {
                RemoveSubmittedPickDialog(
                    categoryName = "Best Director",
                    onConfirm = { confirms++ },
                    onDismiss = { dismisses++ }
                )
            }
        }
        composeRule.onNodeWithText(RemovePickDialogText.CONFIRM).performClick()
        composeRule.waitForIdle()
        assertEquals(1, confirms)
        assertEquals(0, dismisses)
    }

    @Test
    fun cancelCallsOnDismissOnly() {
        var confirms = 0
        var dismisses = 0
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = false) {
                RemoveSubmittedPickDialog(
                    categoryName = "Best Director",
                    onConfirm = { confirms++ },
                    onDismiss = { dismisses++ }
                )
            }
        }
        composeRule.onNodeWithText(RemovePickDialogText.CANCEL).performClick()
        composeRule.waitForIdle()
        assertEquals(0, confirms)
        assertEquals(1, dismisses)
    }

    // --- Tile behaviour in the sheet ---

    @Test
    fun submittedPickTileOffersRemoval() {
        val tapped = mutableListOf<String>()
        renderSheet(
            category = category,
            pick = NomineePick(submittedId = "n1"),
            onTapNominee = { tapped += it }
        )
        assertEquals(NomineePosterA11y.ACTION_REMOVE_SUBMITTED, clickLabel("Paper Harbour"))
        tapTile("Paper Harbour")
        composeRule.waitForIdle()
        assertEquals(listOf("n1"), tapped)
    }

    @Test
    fun submittedPickTileIsNotClickableWhileVotingClosed() {
        renderSheet(
            category = category.copy(votingLocked = true),
            pick = NomineePick(submittedId = "n1"),
            onTapNominee = {}
        )
        tile("Paper Harbour").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun otherTileStillOffersPick() {
        renderSheet(
            category = category,
            pick = NomineePick(submittedId = "n1"),
            onTapNominee = {}
        )
        assertEquals(NomineePosterA11y.ACTION_PICK, clickLabel("Glass Orchard"))
    }

    // --- Removing in progress, and the sheet after removal ---

    @Test
    fun removingShowsProgressOnTheTileAndButton() {
        renderSheet(
            category = category,
            pick = NomineePick(submittedId = "n1"),
            onTapNominee = {},
            isRemoving = true
        )
        composeRule.onNodeWithText("Removing your pick…").assertExists()
        tile("Paper Harbour").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Removing your pick")
        )
    }

    @Test
    fun notRemovingShowsNoRemovingText() {
        renderSheet(
            category = category,
            pick = NomineePick(submittedId = "n1"),
            onTapNominee = {}
        )
        composeRule.onNodeWithText("Removing your pick…").assertDoesNotExist()
        composeRule.onNodeWithText("Removing your pick").assertDoesNotExist()
    }

    @Test
    fun afterRemovalTheNoticeShowsAndTheSheetOffersPicks() {
        renderSheet(
            category = category,
            pick = NomineePick(submittedId = null),
            onTapNominee = {},
            justRemovedPick = true
        )
        composeRule.onNodeWithText("Pick removed. You can choose another nominee.").assertExists()
        assertEquals(NomineePosterA11y.ACTION_PICK, clickLabel("Glass Orchard"))
    }

    @Test
    fun noticeHidesOnceANewNomineeIsPicked() {
        renderSheet(
            category = category,
            pick = NomineePick(submittedId = null, rawDraftId = "n2"),
            onTapNominee = {},
            justRemovedPick = true
        )
        composeRule.onNodeWithText("Pick removed. You can choose another nominee.").assertDoesNotExist()
    }

    @Test
    fun noNoticeWithoutARemoval() {
        renderSheet(
            category = category,
            pick = NomineePick(submittedId = null),
            onTapNominee = {}
        )
        composeRule.onNodeWithText("Pick removed. You can choose another nominee.").assertDoesNotExist()
    }
}
