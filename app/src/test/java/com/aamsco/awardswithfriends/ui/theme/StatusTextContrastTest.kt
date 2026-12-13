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

    // --- Ceremony category list (poster cards) ---

    private val categoryLightTones = listOf(
        "blue" to StatusBlueLight,
        "green" to StatusGreenLight,
        "orange" to LockedOrangeLight,
        "gold" to WinnerGoldTextLight,
        "red" to StatusRedLight,
        "grey" to TextSecondaryLight
    )

    private val categoryDarkTones = listOf(
        "blue" to StatusBlueDark,
        "green" to StatusGreenDark,
        "orange" to LockedOrange,
        "gold" to WinnerGold,
        "red" to StatusRedDark,
        "grey" to TextSecondary
    )

    /** Asserts the WCAG contrast of [foreground] on [background] is at least [minimum]. */
    private fun assertAa(name: String, foreground: Color, background: Color, minimum: Double = 4.5) {
        val r = contrast(foreground, background)
        assertTrue(
            "$name: ${hexOf(foreground)} on ${hexOf(background)} ratio ${"%.2f".format(r)}, need ${"%.2f".format(minimum)}",
            r >= minimum
        )
    }

    @Test
    fun categoryPillTextPassesAaInLightTheme() {
        for ((name, tone) in categoryLightTones) {
            assertAa("$name on card", tone, LightSurface)
            assertAa("$name on pill", tone, tone.copy(alpha = 0.10f).compositeOver(LightSurface))
        }
    }

    @Test
    fun categoryPillTextPassesAaInDarkTheme() {
        for ((name, tone) in categoryDarkTones) {
            assertAa("$name on card", tone, DarkSurfaceVariant)
            assertAa("$name on pill", tone, tone.copy(alpha = 0.16f).compositeOver(DarkSurfaceVariant))
        }
    }

    @Test
    fun categorySecondaryTextPassesAa() {
        assertAa("secondary light on page", TextSecondaryLight, LightBackground)
        assertAa("secondary light on search field", TextSecondaryLight, LightSurfaceVariant)
        assertAa("secondary dark on page", TextSecondary, DarkBackground)
        assertAa("secondary dark on card", TextSecondary, DarkSurfaceVariant)
    }

    @Test
    fun categoryAccentTextPassesAa() {
        assertAa("accent light on page", StatusBlueLight, LightBackground)
        assertAa("accent light on card", StatusBlueLight, LightSurface)
        assertAa("accent dark on page", StatusBlueDark, DarkBackground)
        assertAa("accent dark on card", StatusBlueDark, DarkSurfaceVariant)
    }

    @Test
    fun categorySelectedChipTextPassesAa() {
        assertAa("selected chip light", TextPrimaryLight, CategoryChipSelectedLight)
        assertAa("selected chip dark", TextPrimary, CategoryChipSelectedDark)
    }

    @Test
    fun categoryChipOutlineMeetsNonTextContrast() {
        assertAa("chip outline light", CategoryChipOutline, LightBackground, minimum = 3.0)
        assertAa("chip outline dark", CategoryChipOutline, DarkBackground, minimum = 3.0)
    }

    @Test
    fun categoryPosterTilesPassAaWithWhiteLetter() {
        assertEquals(8, CategoryPosterTileColors.size)
        for (tile in CategoryPosterTileColors) {
            assertAa("tile", Color.White, tile)
        }
    }
}
