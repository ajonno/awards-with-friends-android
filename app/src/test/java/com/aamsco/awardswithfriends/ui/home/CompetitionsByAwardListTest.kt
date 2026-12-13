package com.aamsco.awardswithfriends.ui.home

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.aamsco.awardswithfriends.data.model.Competition
import com.aamsco.awardswithfriends.ui.ceremonies.CeremonyYearGroup
import com.aamsco.awardswithfriends.ui.ceremonies.CeremonyYearSections
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * Renders the Competitions screen's award list and checks what a user and TalkBack get from it.
 * Set COMPETITIONS_SCREENSHOT_DIR to also save light and dark screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class CompetitionsByAwardListTest {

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

    private val today: LocalDate = LocalDate.of(2026, 12, 13)
    private lateinit var originalLocale: Locale

    // --- Fixtures ---

    private val globes = AwardCeremony("c-g", "ev-globes", "ev-globes", "2027", utc(2027, 1, 10), false, false)
    private val oscars = AwardCeremony("c-o", "ev-oscars", "ev-oscars", "2027", utc(2027, 3, 14), false, false)
    private val oscars26 = AwardCeremony("c-o26", "ev-oscars", "ev-oscars", "2026", utc(2026, 3, 15), false, true)

    private val globesComp = Competition(
        id = "c1", name = "Globes with the girls", createdBy = "other", ceremonyYear = "2027",
        event = "ev-globes", inviteCode = "GLB6Q2", participantCount = 6, status = "open"
    )
    private val familyComp = Competition(
        id = "c2", name = "Family Oscars pool", createdBy = "me", ceremonyYear = "2027",
        event = "ev-oscars", inviteCode = "K7QW2P", participantCount = 12, status = "open"
    )
    private val officeComp = Competition(
        id = "c3", name = "Office Oscars 2027", createdBy = "other", ceremonyYear = "2027",
        event = "ev-oscars", inviteCode = "OFF27X", participantCount = 23, status = "locked"
    )
    private val oldComp = Competition(
        id = "c4", name = "Old test comp", createdBy = "me", ceremonyYear = "2027",
        event = "ev-oscars", inviteCode = "ZZZ111", participantCount = 1, status = "inactive"
    )
    private val rematchComp = Competition(
        id = "c5", name = "Oscars 2026 rematch", createdBy = "other", ceremonyYear = "2026",
        event = "ev-oscars", inviteCode = "REM26A", participantCount = 9, status = "complete"
    )

    private val globesGroup = AwardGroup(AwardKey.of("ev-globes", "2027"), "Golden Globes", globes, listOf(globesComp))
    private val oscarsGroup = AwardGroup(
        AwardKey.of("ev-oscars", "2027"), "Oscars", oscars, listOf(familyComp, officeComp, oldComp)
    )
    private val oscars26Group = AwardGroup(AwardKey.of("ev-oscars", "2026"), "Oscars", oscars26, listOf(rematchComp))

    private val sections = CeremonyYearSections(
        currentSeasonYear = 2027,
        current = listOf(globesGroup, oscarsGroup),
        previous = listOf(CeremonyYearGroup(2026, listOf(oscars26Group)))
    )

    /** Every callback the list fires, in order, as "name:id" strings. */
    private val events = mutableListOf<String>()

    @Before
    fun setUpLocale() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(originalLocale)
    }

    private fun utc(year: Int, month: Int, day: Int): Instant =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant()

    // --- Rendering and lookup helpers ---

    @Composable
    private fun ListUnderTest(
        sections: CeremonyYearSections<AwardGroup<Competition>>,
        expandedYears: Set<Int>,
        picks: Map<String, PicksProgress>,
        darkTheme: Boolean
    ) {
        AwardsWithFriendsTheme(darkTheme = darkTheme) {
            Surface(color = MaterialTheme.colorScheme.background) {
                CompetitionsByAwardList(
                    sections = sections,
                    expandedYears = expandedYears,
                    today = today,
                    currentUserId = "me",
                    emptySeasonTitle = "Nothing for 2027 yet",
                    eventColorOf = { "#c9a227" },
                    picksOf = { group -> group.ceremony?.let { picks[it.id] } },
                    onToggleYear = { events += "toggle:$it" },
                    onOpenCeremony = { events += "ceremony:${it.id}" },
                    onOpenCompetition = { events += "open:${it.id}" },
                    onLeaderboard = { events += "board:${it.id}" },
                    onInvite = { events += "invite:${it.id}" },
                    onCreate = { events += "create" },
                    onJoin = { events += "join" }
                )
            }
        }
    }

    private fun render(
        sections: CeremonyYearSections<AwardGroup<Competition>>,
        expandedYears: Set<Int> = emptySet(),
        picks: Map<String, PicksProgress> = mapOf("c-o" to PicksProgress(9, 27)),
        darkTheme: Boolean = false
    ) {
        composeRule.setContent {
            ListUnderTest(sections, expandedYears, picks, darkTheme)
        }
        composeRule.waitForIdle()
    }

    /** The list is a LazyColumn, so rows below the fold are not composed until it is scrolled. */
    private fun scrollListTo(matcher: SemanticsMatcher) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(matcher)
    }

    /** The node with [text], scrolled into the list first. */
    private fun textNode(text: String): SemanticsNodeInteraction {
        scrollListTo(hasText(text))
        return composeRule.onNodeWithText(text)
    }

    /** The node with [label] as its content description, scrolled into the list first. */
    private fun describedNode(label: String): SemanticsNodeInteraction {
        scrollListTo(hasContentDescription(label))
        return composeRule.onNodeWithContentDescription(label)
    }

    // --- Tests ---

    @Test
    fun showsThisSeasonAwardsWithTitlesAndDates() {
        render(sections)
        textNode("This season · 2027").assertExists()
        textNode("Golden Globes 2027").assertExists()
        textNode("Oscars 2027").assertExists()
        textNode("Sun 10 Jan · in 4 weeks").assertExists()
    }

    @Test
    fun picksLinkShowsCountsAndOpensTheCeremony() {
        render(sections)
        describedNode("Your picks for Oscars 2027: 9 of 27. Opens the ceremony.")
            .assertExists()
            .performClick()
        assertEquals(listOf("ceremony:c-o"), events)
    }

    @Test
    fun picksLinkWithoutNumbersWhileLoading() {
        render(sections, picks = emptyMap())
        describedNode("Your picks for Golden Globes 2027. Opens the ceremony.").assertExists()
    }

    @Test
    fun rowsShowStatusWordsAndOpenTheCompetition() {
        render(sections)
        describedNode("Family Oscars pool, 12 players, Yours, Active").assertExists()
        describedNode("Office Oscars 2027, 23 players, Joined, Voting Closed").assertExists()
        describedNode("Old test comp, 1 player, Yours, Inactive").assertExists()
        describedNode("Family Oscars pool, 12 players, Yours, Active").performClick()
        assertEquals(listOf("open:c2"), events)
    }

    @Test
    fun inviteCodeOnActiveRowsOnly() {
        render(sections)
        describedNode("Invite code K7QW2P. Opens copy and share.").assertExists()
        describedNode("Invite code OFF27X. Opens copy and share.").assertExists()
        describedNode("Invite code GLB6Q2. Opens copy and share.").assertExists()
        composeRule.onAllNodesWithContentDescription("Invite code", substring = true).assertCountEquals(3)
        // Scroll to the inactive row first, so the absence check runs against a composed row.
        describedNode("Leaderboard for Old test comp").assertExists()
        composeRule.onNodeWithContentDescription("Invite code ZZZ111. Opens copy and share.").assertDoesNotExist()
        describedNode("Invite code K7QW2P. Opens copy and share.").performClick()
        assertEquals(listOf("invite:c2"), events)
    }

    @Test
    fun leaderboardButtonOnEveryRow() {
        render(sections)
        describedNode("Leaderboard for Office Oscars 2027").assertExists()
        describedNode("Leaderboard for Old test comp").assertExists()
        describedNode("Leaderboard for Office Oscars 2027").performClick()
        assertEquals(listOf("board:c3"), events)
    }

    @Test
    fun previousSeasonCollapsedByDefault() {
        render(sections)
        textNode("Previous seasons").assertExists()
        textNode("1 competition").assertExists()
        composeRule.onNodeWithText("Oscars 2026").assertDoesNotExist()
        textNode("2026").performClick()
        assertEquals(listOf("toggle:2026"), events)
    }

    @Test
    fun expandedYearShowsItsAwardWithResultsLink() {
        render(sections, expandedYears = setOf(2026))
        textNode("Oscars 2026").assertExists()
        describedNode("Results for Oscars 2026. Opens the ceremony.").assertExists()
        describedNode("Oscars 2026 rematch, 9 players, Joined, Completed").assertExists()
    }

    @Test
    fun emptySeasonCardOffersCreateAndJoin() {
        render(CeremonyYearSections(2027, emptyList(), listOf(CeremonyYearGroup(2026, listOf(oscars26Group)))))
        textNode("Nothing for 2027 yet").assertExists()
        textNode("Create a competition or join one with an invite code.").assertExists()
        textNode("Create Competition").performClick()
        assertEquals(listOf("create"), events)
        textNode("Join Competition").performClick()
        assertEquals(listOf("create", "join"), events)
    }

    @Test
    fun chipsRowShowsCountsAndSelects() {
        val selectedFilters = mutableListOf<AwardFilter>()
        val chips = listOf(
            AwardChip(AwardFilter.All, "All", 5),
            AwardChip(AwardFilter.Event("ev-globes"), "Golden Globes", 1),
            AwardChip(AwardFilter.Event("ev-oscars"), "Oscars", 4)
        )
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = false) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    AwardChipsRow(
                        chips = chips,
                        selected = AwardFilter.All,
                        onSelect = { selectedFilters += it }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Oscars, 4 competitions")
            .assertExists()
            .performScrollTo()
            .performClick()
        assertEquals(listOf<AwardFilter>(AwardFilter.Event("ev-oscars")), selectedFilters)
    }

    @Test
    fun screenshots() {
        val dir = System.getenv("COMPETITIONS_SCREENSHOT_DIR") ?: return
        // One setContent per test rule, so the theme is switched through state, not a second render.
        var darkTheme by mutableStateOf(false)
        composeRule.setContent {
            ListUnderTest(
                sections = sections,
                expandedYears = setOf(2026),
                picks = mapOf("c-o" to PicksProgress(9, 27)),
                darkTheme = darkTheme
            )
        }
        composeRule.waitForIdle()
        File(dir).mkdirs()
        saveScreenshot(File(dir, "competitions-light.png"))
        darkTheme = true
        composeRule.waitForIdle()
        saveScreenshot(File(dir, "competitions-dark.png"))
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
