package com.aamsco.awardswithfriends.ui.home

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.aamsco.awardswithfriends.data.model.Competition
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
import java.io.File
import kotlin.math.abs

/**
 * Checks the Competitions action bar: both buttons work, they sit side by side at normal text size
 * and stack at large text size. Set COMPETITIONS_SCREENSHOT_DIR to also save screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class CompetitionActionBarTest {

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

    /** Every callback the action bar fires, in order, as names. */
    private val events = mutableListOf<String>()

    @Composable
    private fun BarUnderTest(fontScale: Float = 1f, darkTheme: Boolean = false) {
        AwardsWithFriendsTheme(darkTheme = darkTheme) {
            Surface(color = MaterialTheme.colorScheme.background) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    CompetitionActionBar(onCreate = { events += "create" }, onJoin = { events += "join" })
                }
            }
        }
    }

    private fun render(fontScale: Float = 1f) {
        composeRule.setContent { BarUnderTest(fontScale = fontScale) }
        composeRule.waitForIdle()
    }

    @Test
    fun showsBothButtons() {
        render()
        composeRule.onNodeWithText("New competition").assertIsDisplayed()
        composeRule.onNodeWithText("Join with code").assertIsDisplayed()
    }

    @Test
    fun newCompetitionCallsOnCreate() {
        render()
        composeRule.onNodeWithText("New competition").performClick()
        assertEquals(listOf("create"), events)
    }

    @Test
    fun joinWithCodeCallsOnJoin() {
        render()
        composeRule.onNodeWithText("Join with code").performClick()
        assertEquals(listOf("join"), events)
    }

    @Test
    fun buttonsSitSideBySideAtNormalTextSize() {
        render()
        val create = composeRule.onNodeWithText("New competition").getUnclippedBoundsInRoot()
        val join = composeRule.onNodeWithText("Join with code").getUnclippedBoundsInRoot()
        assertEquals(create.top.value, join.top.value, 0.5f)
        assertTrue(join.left.value >= create.right.value)
    }

    @Test
    fun buttonsStackAtLargeTextSize() {
        render(fontScale = 2f)
        val create = composeRule.onNodeWithText("New competition").getUnclippedBoundsInRoot()
        val join = composeRule.onNodeWithText("Join with code").getUnclippedBoundsInRoot()
        assertTrue(join.top.value >= create.bottom.value)
        assertEquals(create.left.value, join.left.value, 0.5f)
    }

    @Test
    fun buttonsAreAtLeast48dpTall() {
        render()
        composeRule.onNodeWithText("New competition").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Join with code").assertHeightIsAtLeast(48.dp)
    }

    /** Renders at [fontScale] and returns the bounds of the "New competition" and "Join with code" buttons. */
    private fun bounds(fontScale: Float): Pair<DpRect, DpRect> {
        render(fontScale = fontScale)
        val create = composeRule.onNodeWithText("New competition").getUnclippedBoundsInRoot()
        val join = composeRule.onNodeWithText("Join with code").getUnclippedBoundsInRoot()
        return create to join
    }

    /**
     * The buttons are either side by side (same top and height, join to the right of create) or stacked
     * (join below create, same left and width). Each button must be under 60dp tall, so its label is on one line.
     */
    private fun assertTidy(create: DpRect, join: DpRect, label: String) {
        val sideBySide = join.left >= create.right
        println("TIDY $label: ${if (sideBySide) "side by side" else "stacked"} create=$create join=$join")
        val createHeight = (create.bottom - create.top).value
        val joinHeight = (join.bottom - join.top).value
        assertTrue("$label: 'New competition' is ${createHeight}dp tall, so its label wrapped", createHeight < 60f)
        assertTrue("$label: 'Join with code' is ${joinHeight}dp tall, so its label wrapped", joinHeight < 60f)
        if (sideBySide) {
            assertTrue(
                "$label: tops differ, create=$create join=$join",
                abs(create.top.value - join.top.value) <= 0.5f
            )
            assertTrue(
                "$label: heights differ, create=$create join=$join",
                abs(createHeight - joinHeight) <= 0.5f
            )
        } else {
            assertTrue(
                "$label: join is not below create, create=$create join=$join",
                join.top.value >= create.bottom.value
            )
            assertTrue(
                "$label: lefts differ, create=$create join=$join",
                abs(create.left.value - join.left.value) <= 0.5f
            )
            val createWidth = (create.right - create.left).value
            val joinWidth = (join.right - join.left).value
            assertTrue(
                "$label: widths differ, create=$create join=$join",
                abs(createWidth - joinWidth) <= 0.5f
            )
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xxhdpi")
    fun tidyAt360dpScale1_0() {
        val (create, join) = bounds(1f)
        assertTidy(create, join, "360dp scale 1.0")
        assertEquals(create.top.value, join.top.value, 0.5f)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xxhdpi")
    fun tidyAt360dpScale1_15() {
        val (create, join) = bounds(1.15f)
        assertTidy(create, join, "360dp scale 1.15")
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xxhdpi")
    fun tidyAt360dpScale1_3() {
        val (create, join) = bounds(1.3f)
        assertTidy(create, join, "360dp scale 1.3")
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xxhdpi")
    fun tidyAt360dpScale1_45() {
        val (create, join) = bounds(1.45f)
        assertTidy(create, join, "360dp scale 1.45")
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xxhdpi")
    fun tidyAt360dpScale2_0() {
        val (create, join) = bounds(2f)
        assertTidy(create, join, "360dp scale 2.0")
        assertTrue(
            "360dp scale 2.0: expected stacked, create=$create join=$join",
            join.top.value >= create.bottom.value
        )
    }

    @Test
    fun tidyAt411dpScale1_15() {
        val (create, join) = bounds(1.15f)
        assertTidy(create, join, "411dp scale 1.15")
    }

    @Test
    fun tidyAt411dpScale1_3() {
        val (create, join) = bounds(1.3f)
        assertTidy(create, join, "411dp scale 1.3")
    }

    @Test
    fun screenshots() {
        val dir = System.getenv("COMPETITIONS_SCREENSHOT_DIR") ?: return
        // One setContent, switched through state: the theme and font scale change without a second render.
        var darkTheme by mutableStateOf(false)
        var fontScale by mutableStateOf(1f)
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = darkTheme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = "Competitions",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                            CompetitionActionBar(onCreate = {}, onJoin = {})
                            AwardChipsRow(
                                chips = listOf(
                                    AwardChip(AwardFilter.All, "All", 5),
                                    AwardChip(AwardFilter.Event("ev-globes"), "Golden Globes", 1),
                                    AwardChip(AwardFilter.Event("ev-oscars"), "Oscars", 4)
                                ),
                                selected = AwardFilter.All,
                                onSelect = {}
                            )
                            CompetitionAwardRow(
                                competition = Competition(
                                    id = "c2", name = "Family Oscars pool", createdBy = "me", ceremonyYear = "2027",
                                    event = "ev-oscars", inviteCode = "K7QW2P", participantCount = 12, status = "open"
                                ),
                                isOwner = true,
                                onOpen = {},
                                onLeaderboard = {},
                                onInvite = {}
                            )
                            CompetitionAwardRow(
                                competition = Competition(
                                    id = "c4", name = "Old test comp", createdBy = "me", ceremonyYear = "2027",
                                    event = "ev-oscars", inviteCode = "ZZZ111", participantCount = 1, status = "inactive"
                                ),
                                isOwner = true,
                                onOpen = {},
                                onLeaderboard = {},
                                onInvite = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        File(dir).mkdirs()
        saveScreenshot(File(dir, "actionbar-light.png"))
        darkTheme = true
        composeRule.waitForIdle()
        saveScreenshot(File(dir, "actionbar-dark.png"))
        darkTheme = false
        fontScale = 2f
        composeRule.waitForIdle()
        saveScreenshot(File(dir, "actionbar-large.png"))
    }

    /**
     * Draws the whole window in software (Robolectric native graphics) and writes it as a PNG.
     * captureToImage() is not used: under Robolectric its forced redraw never completes.
     */
    private fun saveScreenshot(file: File) {
        composeRule.waitForIdle()
        val root = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        composeRule.runOnUiThread { root.draw(Canvas(bitmap)) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
