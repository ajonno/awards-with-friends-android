package com.aamsco.awardswithfriends.data.model

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class EventTypeNamesTest {

    // EventTypeNames is a global object, so each test starts and ends with nothing loaded.
    @Before
    fun clearNames() {
        EventTypeNames.update(emptyList())
    }

    @After
    fun resetNames() {
        EventTypeNames.update(emptyList())
    }

    private fun type(id: String, slug: String, name: String) = EventTypeData(id = id, slug = slug, displayName = name)

    @Test
    fun unknownEventIsNull() {
        assertNull(EventTypeNames.displayName("oscars"))
    }

    @Test
    fun nullEventIsNull() {
        EventTypeNames.update(listOf(type("abc123", "oscars", "Oscars")))
        assertNull(EventTypeNames.displayName(null))
    }

    @Test
    fun findsNameBySlugAndById() {
        EventTypeNames.update(listOf(type("abc123", "oscars", "Oscars")))
        assertEquals("Oscars", EventTypeNames.displayName("oscars"))
        assertEquals("Oscars", EventTypeNames.displayName("abc123"))
    }

    @Test
    fun ignoresTypesWithoutDisplayName() {
        EventTypeNames.update(listOf(type("x1", "emmys", "")))
        assertNull(EventTypeNames.displayName("emmys"))
        assertNull(EventTypeNames.displayName("x1"))
    }

    @Test
    fun emptySlugIsNotAKey() {
        EventTypeNames.update(listOf(type("id1", "", "Golden Globes")))
        assertNull(EventTypeNames.displayName(""))
        assertEquals("Golden Globes", EventTypeNames.displayName("id1"))
    }

    @Test
    fun updateReplacesOldNames() {
        EventTypeNames.update(listOf(type("a", "oscars", "Oscars")))
        EventTypeNames.update(listOf(type("b", "globes", "Golden Globes")))
        assertNull(EventTypeNames.displayName("oscars"))
        assertEquals("Golden Globes", EventTypeNames.displayName("globes"))
    }

    @Test
    fun competitionPrefersCeremonyName() {
        EventTypeNames.update(listOf(type("abc123", "oscars", "Oscars")))
        assertEquals(
            "Academy Awards",
            Competition(event = "oscars", ceremonyName = "Academy Awards").eventDisplayName
        )
    }

    @Test
    fun competitionFallsBackToEventTypeName() {
        EventTypeNames.update(listOf(type("abc123", "oscars", "Oscars")))
        assertEquals("Oscars", Competition(event = "oscars").eventDisplayName)
        assertEquals("Oscars", Competition(event = "abc123").eventDisplayName)
    }

    @Test
    fun competitionWithUnknownEventSaysUnknownEvent() {
        EventTypeNames.update(listOf(type("abc123", "oscars", "Oscars")))
        assertEquals("Unknown Event", Competition(event = "baftas").eventDisplayName)
        assertEquals("Unknown Event", Competition(event = null).eventDisplayName)
    }
}
