package com.aamsco.awardswithfriends.ui.ceremonies

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ported from the iOS BestPictureCategoryTests; both apps must agree on which categories get the
 * centred trailer button.
 */
class BestPictureCategoryTest {

    // Names list

    @Test
    fun namesList() {
        assertEquals(
            listOf(
                "Best Picture",
                "Best Motion Picture – Drama",
                "Best Motion Picture – Musical or Comedy",
                "Best Film",
            ),
            BestPictureCategory.NAMES,
        )
    }

    // Matches the real DEV category names

    @Test
    fun matchesExactDevNames() {
        val names = listOf(
            // Oscars and Critics Choice
            "Best Picture",
            // Golden Globes
            "Best Motion Picture – Drama",
            "Best Motion Picture – Musical or Comedy",
            // BAFTA
            "Best Film",
        )
        for (name in names) {
            assertTrue("name: $name", BestPictureCategory.matches(name))
        }
    }

    // Ignores case and whitespace

    @Test
    fun matchesIgnoringCaseAndWhitespace() {
        val names = listOf(
            "best picture",
            "BEST PICTURE",
            "  Best   Picture \n",
            "Best\u00A0Picture",
        )
        for (name in names) {
            assertTrue("name: $name", BestPictureCategory.matches(name))
        }
    }

    // Accepts any dash style

    @Test
    fun matchesAnyDashStyle() {
        val names = listOf(
            "Best Motion Picture - Drama",
            "Best Motion Picture — Drama",
            "Best Motion Picture–Drama",
            "Best Motion Picture -Musical or Comedy",
        )
        for (name in names) {
            assertTrue("name: $name", BestPictureCategory.matches(name))
        }
    }

    // Does not match other film categories

    @Test
    fun doesNotMatchOtherFilmCategories() {
        val names = listOf(
            "Best Motion Picture – Animated",
            "Best Motion Picture – Non-English Language",
            "Best Director – Motion Picture",
            "Best Female Actor in a Motion Picture – Drama",
            "Outstanding British Film",
            "Film Not in the English Language",
            "Animated Film",
            "British Short Film",
            "Best Short Film",
            "Best Animated Feature",
            "Best Foreign Language Film",
            "Animated Feature Film",
            "International Feature Film",
            "Outstanding Producer of Theatrical Motion Pictures",
            "Outstanding Performance by a Cast in a Motion Picture",
            "Best Actor",
            "Directing",
        )
        for (name in names) {
            assertFalse("name: $name", BestPictureCategory.matches(name))
        }
    }

    // Does not match partial or empty names

    @Test
    fun doesNotMatchPartialOrEmpty() {
        val names = listOf(
            "",
            "Best",
            "Picture",
            "Best Pictures",
            "The Best Picture",
            "Best Picture Award",
        )
        for (name in names) {
            assertFalse("name: $name", BestPictureCategory.matches(name))
        }
    }

    // Normalized form

    @Test
    fun normalizedExamples() {
        assertEquals(
            "best motion picture - drama",
            BestPictureCategory.normalized("Best Motion Picture – Drama"),
        )
        assertEquals(
            "best picture",
            BestPictureCategory.normalized("  BEST   picture\n"),
        )
        assertEquals(
            "best motion picture - drama",
            BestPictureCategory.normalized("Best Motion Picture—Drama"),
        )
        assertEquals(
            "best motion picture - non - english language",
            BestPictureCategory.normalized("Best Motion Picture - Non-English Language"),
        )
        assertEquals("", BestPictureCategory.normalized(""))
    }

    @Test
    fun everyListedNameMatchesItself() {
        for (name in BestPictureCategory.NAMES) assertTrue(name, BestPictureCategory.matches(name))
    }
}
