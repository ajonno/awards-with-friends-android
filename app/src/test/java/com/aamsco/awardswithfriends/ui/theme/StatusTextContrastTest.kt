package com.aamsco.awardswithfriends.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG contrast of the winner and locked status text in both themes (CODE_REVIEW L82).
 * AA needs 4.5:1 for text of this size.
 */
class StatusTextContrastTest {

    private val lightBackgrounds = listOf(lightColorScheme().surfaceContainerLow, LightSurface, LightBackground)
    private val darkBackgrounds = listOf(darkColorScheme().surfaceContainerLow, DarkSurface, DarkBackground)

    /** WCAG 2 contrast ratio between two opaque colours. */
    private fun contrast(foreground: Color, background: Color): Double {
        val a = foreground.luminance().toDouble()
        val b = background.luminance().toDouble()
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** The "Winner" badge fill as drawn: the badge tint over the winner tile's tint over [sheet]. */
    private fun winnerBadgeOver(sheet: Color): Color =
        WinnerGold.copy(alpha = 0.2f).compositeOver(WinnerGold.copy(alpha = 0.1f).compositeOver(sheet))

    /** Hex form of a colour's ARGB value, for assertion messages. */
    private fun hexOf(color: Color): String =
        Integer.toHexString(color.value.toLong().ushr(32).toInt())

    @Test
    fun winnerTextPassesAaInLightTheme() {
        for (bg in lightBackgrounds) {
            val r = contrast(WinnerGoldTextLight, winnerBadgeOver(bg))
            assertTrue(
                "winner text on sheet ${hexOf(bg)}: ratio ${"%.2f".format(r)}, need 4.50",
                r >= 4.5
            )
        }
    }

    @Test
    fun lockedTextPassesAaInLightTheme() {
        for (bg in lightBackgrounds) {
            val r = contrast(LockedOrangeLight, bg)
            assertTrue(
                "locked text on sheet ${hexOf(bg)}: ratio ${"%.2f".format(r)}, need 4.50",
                r >= 4.5
            )
        }
    }

    @Test
    fun winnerTextPassesAaInDarkTheme() {
        for (bg in darkBackgrounds) {
            val r = contrast(WinnerGold, winnerBadgeOver(bg))
            assertTrue(
                "winner text on sheet ${hexOf(bg)}: ratio ${"%.2f".format(r)}, need 4.50",
                r >= 4.5
            )
        }
    }

    @Test
    fun lockedTextPassesAaInDarkTheme() {
        for (bg in darkBackgrounds) {
            val r = contrast(LockedOrange, bg)
            assertTrue(
                "locked text on sheet ${hexOf(bg)}: ratio ${"%.2f".format(r)}, need 4.50",
                r >= 4.5
            )
        }
    }

    // Documents why the light variants exist: the bright colours fail as text on a light sheet.
    @Test
    fun brightColoursFailAsTextInLightTheme() {
        val gold = contrast(WinnerGold, winnerBadgeOver(LightSurface))
        val orange = contrast(LockedOrange, LightSurface)
        assertTrue("bright gold should fail AA on light: ratio ${"%.2f".format(gold)}", gold < 4.5)
        assertTrue("bright orange should fail AA on light: ratio ${"%.2f".format(orange)}", orange < 4.5)
    }

    @Test
    fun fillsAndIconsKeepTheBrightColours() {
        assertEquals(Color(0xFFFFD700), WinnerGold)
        assertEquals(Color(0xFFFF9800), LockedOrange)
    }
}
