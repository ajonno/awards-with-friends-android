package com.aamsco.awardswithfriends.ui.ceremonies

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import com.aamsco.awardswithfriends.ui.theme.LockedOrange
import com.aamsco.awardswithfriends.ui.theme.LockedOrangeLight
import com.aamsco.awardswithfriends.ui.theme.WinnerGold
import com.aamsco.awardswithfriends.ui.theme.WinnerGoldTextLight
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The status text colours follow the theme: darker gold and orange in light theme, the bright
 * originals in dark theme (CODE_REVIEW L82).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class StatusTextColorsTest {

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

    @Test
    fun lightThemeUsesTheDarkerTextColours() {
        var gold: Color? = null
        var orange: Color? = null
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = false) {
                gold = winnerGoldText()
                orange = lockedOrange()
            }
        }
        composeRule.waitForIdle()
        assertEquals(WinnerGoldTextLight, gold)
        assertEquals(LockedOrangeLight, orange)
    }

    @Test
    fun darkThemeKeepsTheBrightColours() {
        var gold: Color? = null
        var orange: Color? = null
        composeRule.setContent {
            AwardsWithFriendsTheme(darkTheme = true) {
                gold = winnerGoldText()
                orange = lockedOrange()
            }
        }
        composeRule.waitForIdle()
        assertEquals(WinnerGold, gold)
        assertEquals(LockedOrange, orange)
    }
}
