package com.aamsco.awardswithfriends.ui.ceremonies

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.size.Dimension
import coil.size.Size
import com.aamsco.awardswithfriends.data.model.Category
import com.aamsco.awardswithfriends.data.model.Nominee
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import com.aamsco.awardswithfriends.ui.theme.PickGreenDark
import com.aamsco.awardswithfriends.ui.theme.PickGreenLight
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import android.os.Looper
import org.robolectric.Shadows.shadowOf

/**
 * Renders the category sheet's poster grid and checks what a user and TalkBack get from it.
 * Robolectric draws with the native graphics backend, so the pick colours can be checked on real
 * pixels. Set NOMINEE_GRID_SCREENSHOT_DIR to also save light and dark screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class NomineePosterGridTest {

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

    private val nominees = listOf(
        Nominee(id = "n1", title = "The Long Night", subtitle = "Ava Martin, producer", imageUrl = "https://example.test/n1.jpg", trailerYouTubeId = "yt1"),
        Nominee(id = "n2", title = "Paper Harbour", subtitle = "Leo Chen, producer", imageUrl = "https://example.test/n2.jpg"),
        Nominee(id = "n3", title = "Glass Orchard", subtitle = "Sam Okafor, producer", imageUrl = "https://example.test/n3.jpg", trailerYouTubeId = "yt3"),
        Nominee(id = "n4", title = "A Quiet Signal That Runs Long Enough To Wrap", subtitle = "Mia Rossi, producer", imageUrl = "https://example.test/n4.jpg"),
        Nominee(id = "n5", title = "Northbound", subtitle = null, imageUrl = "")
    )

    private val openCategory = Category(id = "best-picture", name = "Best Picture", nominees = nominees)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val loader = ImageLoader.Builder(context)
            .components { add(FakePosterInterceptor(context)) }
            .dispatcher(Dispatchers.Main.immediate)
            .crossfade(false)
            .build()
        Coil.setImageLoader(loader)
    }

    @After
    fun tearDown() {
        Coil.reset()
    }

    /** The sheet content with the same tap wiring as the real sheet. */
    private fun setSheet(
        category: Category,
        submittedId: String?,
        canVote: Boolean = true,
        isVoting: Boolean = false,
        darkTheme: Boolean = false,
        initialDraft: String? = null,
        onPick: (NomineePick) -> Unit = {}
    ) {
        var draftId by mutableStateOf(initialDraft)
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = darkTheme) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    val pick = NomineePick(submittedId = submittedId, rawDraftId = draftId)
                    onPick(pick)
                    val tapsEnabled = areTapsEnabled(category, canVote, isVoting)
                    CategorySheetContent(
                        category = category,
                        pick = pick,
                        canVote = canVote,
                        isVoting = isVoting,
                        onTapNominee = { id -> draftId = pick.onTap(id, tapsEnabled).draftId },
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

    private fun tile(title: String): androidx.compose.ui.test.SemanticsNodeInteraction {
        val nominee = nominees.first { it.title == title }
        // Scroll the lazy grid so the tile exists before it is looked up.
        composeRule.onNodeWithTag(NOMINEE_GRID_TEST_TAG).performScrollToKey("nominee:${nominee.id}")
        return composeRule.onNodeWithTag(nomineeTileTestTag(nominee.id))
    }

    /**
     * Taps a tile below its poster, on the title. A Best Picture poster has its trailer button in
     * the centre, which is where performClick() would land.
     */
    private fun tapTile(title: String) {
        tile(title).performTouchInput { click(Offset(centerX, bottom - 8.dp.toPx())) }
    }

    private fun clickLabel(title: String): String? =
        tile(title).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label

    private fun isSelected(title: String): Boolean =
        tile(title).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    private fun stateOf(title: String): String? =
        tile(title).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    // --- Accessibility and tap rules ---

    @Test
    fun noVote_tapPicks_thenTapAgainRemoves() {
        setSheet(openCategory, submittedId = null)
        assertEquals(NomineePosterA11y.ACTION_PICK, clickLabel("Paper Harbour"))
        assertTrue(!isSelected("Paper Harbour"))

        tapTile("Paper Harbour")
        assertTrue(isSelected("Paper Harbour"))
        assertEquals(NomineePosterA11y.STATE_SELECTED, stateOf("Paper Harbour"))
        assertEquals(NomineePosterA11y.ACTION_REMOVE_PICK, clickLabel("Paper Harbour"))
        composeRule.onNodeWithText("Submit Prediction").assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))

        tapTile("Paper Harbour")
        assertTrue(!isSelected("Paper Harbour"))
        assertNull(stateOf("Paper Harbour"))
        assertEquals(NomineePosterA11y.ACTION_PICK, clickLabel("Paper Harbour"))
    }

    @Test
    fun submittedPick_isSelected_andTappingItOffersRemoval() {
        var latest: NomineePick? = null
        setSheet(openCategory, submittedId = "n2", onPick = { latest = it })
        assertTrue(isSelected("Paper Harbour"))
        assertEquals(NomineePosterA11y.STATE_SELECTED, stateOf("Paper Harbour"))
        // The tap asks before removing the submitted pick, so TalkBack offers it with its own label.
        assertEquals(NomineePosterA11y.ACTION_REMOVE_SUBMITTED, clickLabel("Paper Harbour"))
        // The tap itself leaves the pick as it is; the sheet's dialog does the removing.
        tapTile("Paper Harbour")
        composeRule.onNodeWithText("Update Prediction").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Disabled, Unit)
        )
        assertEquals("n2", latest?.selectedId)
    }

    @Test
    fun newPickOverSubmitted_revertsWhenTappedAgain() {
        var latest: NomineePick? = null
        setSheet(openCategory, submittedId = "n2", onPick = { latest = it })

        tapTile("Glass Orchard")
        assertTrue(isSelected("Glass Orchard"))
        assertTrue(!isSelected("Paper Harbour"))
        assertEquals(NomineePosterA11y.ACTION_REVERT, clickLabel("Glass Orchard"))
        assertEquals(true, latest?.hasChanges)

        tapTile("Glass Orchard")
        assertTrue(isSelected("Paper Harbour"))
        assertTrue(!isSelected("Glass Orchard"))
        assertEquals(false, latest?.hasChanges)
    }

    @Test
    fun winnerAnnounced_showsNoPick_andWinnerState() {
        val decided = openCategory.copy(winnerId = "n3", votingLocked = true)
        setSheet(decided, submittedId = "n2")
        nominees.forEach { assertTrue("${it.title} selected", !isSelected(it.title)) }
        assertEquals(NomineePosterA11y.STATE_WINNER, stateOf("Glass Orchard"))
        assertNull(clickLabel("Paper Harbour"))
    }

    @Test
    fun locked_showsOnlySubmittedPick_andNoTaps() {
        val locked = openCategory.copy(votingLocked = true)
        setSheet(locked, submittedId = "n2", initialDraft = "n4")
        assertTrue(isSelected("Paper Harbour"))
        assertTrue(!isSelected("A Quiet Signal That Runs Long Enough To Wrap"))
        nominees.forEach { assertNull(clickLabel(it.title)) }
    }

    @Test
    fun trailerButton_isItsOwnLabelledAction() {
        setSheet(openCategory, submittedId = null)
        composeRule.onNodeWithContentDescriptionCompat(NomineePosterA11y.playTrailer("The Long Night"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
    }

    @Test
    fun voteInFlight_tapsDoNothing() {
        var latest: NomineePick? = null
        setSheet(openCategory, submittedId = null, isVoting = true, initialDraft = "n2", onPick = { latest = it })
        assertTrue(isSelected("Paper Harbour"))
        nominees.forEach { assertNull("${it.title} click", clickLabel(it.title)) }
        tapTile("Paper Harbour")
        tapTile("Glass Orchard")
        assertEquals("n2", latest?.selectedId)
    }

    @Test
    fun locked_unpickedTilesHaveNoSelectionState() {
        setSheet(openCategory.copy(votingLocked = true), submittedId = "n2")
        val node = tile("The Long Night").fetchSemanticsNode()
        assertNull(node.config.getOrNull(SemanticsProperties.Selected))
        assertNull(node.config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test
    fun sectionTitles_areHeadings() {
        setSheet(openCategory, submittedId = null)
        composeRule.onNodeWithText("Best Picture").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithText("Select your prediction").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun nomineeIdsThatClashWithSectionsOrRepeat_doNotCrash() {
        val awkward = Category(
            id = "c",
            name = "Best Picture",
            winnerId = "winner",
            votingLocked = true,
            nominees = listOf(
                Nominee(id = "winner", title = "Winner"),
                Nominee(id = "locked", title = "Locked"),
                Nominee(id = "dup", title = "Twin One"),
                Nominee(id = "dup", title = "Twin Two"),
                Nominee(id = "", title = "No Id")
            )
        )
        setSheet(awkward, submittedId = null)
        composeRule.onNodeWithText("Twin Two").assertExists()
        composeRule.onNodeWithText("No Id").assertExists()
    }

    @Test
    fun nomineeGridKeys_areUniqueAndNeverSectionKeys() {
        val keys = nomineeGridKeys(nominees)
        assertEquals(nominees.map { "nominee:${it.id}" }, keys)
        val repeated = nomineeGridKeys(listOf(Nominee(id = "a"), Nominee(id = "a"), Nominee(id = "")))
        assertEquals(3, repeated.toSet().size)
        assertTrue(repeated.none { it.startsWith("section:") })
    }

    @Test
    fun posters_areDecodedAtTileSize_notSourceSize() {
        FakePosterInterceptor.requestedSizes.clear()
        setSheet(openCategory, submittedId = null)
        val tileWidthPx = tile("The Long Night").fetchSemanticsNode().size.width
        val sizes = FakePosterInterceptor.requestedSizes.toList()
        assertTrue("no image requests", sizes.isNotEmpty())
        sizes.forEach { size ->
            val width = (size.width as? Dimension.Pixels)?.px
            assertTrue("width not bounded: $size", width != null && width <= tileWidthPx)
        }
    }

    // --- Colours, on rendered pixels ---

    @Test
    fun pickGreen_isUsedInLightTheme() = assertPickColour(darkTheme = false, expected = PickGreenLight.toArgb(), other = PickGreenDark.toArgb())

    @Test
    fun pickGreen_isUsedInDarkTheme() = assertPickColour(darkTheme = true, expected = PickGreenDark.toArgb(), other = PickGreenLight.toArgb())

    private fun assertPickColour(darkTheme: Boolean, expected: Int, other: Int) {
        setSheet(openCategory, submittedId = "n2", darkTheme = darkTheme)
        val picked = capture(tile("Paper Harbour"))
        val unpicked = capture(tile("The Long Night"))
        assertTrue("pick border pixels", countPixels(picked, expected) > 500)
        assertEquals(0, countPixels(picked, other))
        assertEquals(0, countPixels(unpicked, expected))
    }

    /**
     * Lets image loads and Coil's crossfade finish. The crossfade runs on SystemClock, which
     * Robolectric only moves when the main looper is idled forward.
     */
    private fun settleImages() {
        repeat(8) {
            composeRule.waitForIdle()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
            composeRule.mainClock.advanceTimeBy(500)
        }
        composeRule.waitForIdle()
    }

    /** Draws the whole window in software (Robolectric native graphics) and returns it. */
    private fun captureWindow(): Bitmap {
        settleImages()
        val root = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        composeRule.runOnUiThread { root.draw(Canvas(bitmap)) }
        return bitmap
    }

    /** The window capture cropped to one node's bounds. */
    private fun capture(node: androidx.compose.ui.test.SemanticsNodeInteraction): Bitmap {
        val bounds = node.fetchSemanticsNode().boundsInWindow
        val window = captureWindow()
        val left = bounds.left.toInt().coerceIn(0, window.width - 1)
        val top = bounds.top.toInt().coerceIn(0, window.height - 1)
        val width = bounds.width.toInt().coerceAtMost(window.width - left)
        val height = bounds.height.toInt().coerceAtMost(window.height - top)
        return Bitmap.createBitmap(window, left, top, width, height)
    }

    private fun countPixels(bitmap: Bitmap, argb: Int): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count { it == argb }
    }

    // --- Screenshots (only when NOMINEE_GRID_SCREENSHOT_DIR is set) ---

    @Test
    fun screenshots() {
        val dir = System.getenv("NOMINEE_GRID_SCREENSHOT_DIR") ?: return
        val scenarios = listOf(
            Triple("voting-submitted-pick", openCategory, "n2"),
            Triple("winner-announced", openCategory.copy(winnerId = "n3", votingLocked = true), "n2")
        )
        // One setContent per test rule, so render each scenario/theme via a fresh rule-less pass.
        var index by mutableStateOf(0)
        val variants = scenarios.flatMap { s -> listOf(s to false, s to true) }
        composeRule.setContent {
            val (scenario, dark) = variants[index]
            // A fresh composition per variant, so the grid starts at the top each time.
            key(index) { AwardsWithFriendsTheme(darkTheme = dark) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    val pick = NomineePick(submittedId = scenario.third)
                    CategorySheetContent(
                        category = scenario.second,
                        pick = pick,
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
            } }
        }
        File(dir).mkdirs()
        variants.forEachIndexed { i, (scenario, dark) ->
            index = i
            val bitmap = captureWindow()
            val name = "${scenario.first}-${if (dark) "dark" else "light"}.png"
            File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onNodeWithContentDescriptionCompat(label: String) =
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(label)), useUnmergedTree = false)
}

/** Answers every image request with a generated poster, so tests need no network. */
private class FakePosterInterceptor(private val context: Application) : Interceptor {
    private val colours = listOf(
        0xFF7C3AED.toInt() to 0xFF1E1B4B.toInt(),
        0xFF0EA5E9.toInt() to 0xFF0C4A6E.toInt(),
        0xFFF59E0B.toInt() to 0xFF7C2D12.toInt(),
        0xFFEF4444.toInt() to 0xFF450A0A.toInt(),
        0xFF10B981.toInt() to 0xFF064E3B.toInt()
    )

    companion object {
        /** The size Coil asked for on each request, to check posters are decoded at tile size. */
        val requestedSizes = java.util.Collections.synchronizedList(mutableListOf<Size>())
    }

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        requestedSizes += chain.size
        val key = chain.request.data.toString()
        val (top, bottom) = colours[(key.hashCode() and 0x7fffffff) % colours.size]
        val bitmap = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, 300f, top, bottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, 200f, 300f, paint)
        return SuccessResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            request = chain.request,
            // Reported as a memory-cache hit, so Coil skips the crossfade and captures are stable.
            dataSource = DataSource.MEMORY_CACHE
        )
    }
}
