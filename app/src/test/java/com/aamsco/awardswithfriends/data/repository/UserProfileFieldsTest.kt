package com.aamsco.awardswithfriends.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the sign-in profile write (CODE_REVIEW.md M12, M23). */
class UserProfileFieldsTest {

    @Test
    fun `new document gets every field`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = null,
            uid = "u1",
            email = "ann@example.com",
            authDisplayName = "Ann Lee",
            photoUrl = "https://p/1.jpg"
        )

        assertEquals(
            mapOf(
                "uid" to "u1",
                "email" to "ann@example.com",
                "displayName" to "Ann Lee",
                "photoUrl" to "https://p/1.jpg"
            ),
            result
        )
    }

    @Test
    fun `new document without a name uses the email prefix`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = null,
            uid = "u1",
            email = "jane.doe@example.com",
            authDisplayName = null,
            photoUrl = null
        )

        assertEquals(
            mapOf(
                "uid" to "u1",
                "email" to "jane.doe@example.com",
                "displayName" to "jane.doe"
            ),
            result
        )
        assertFalse(result.containsKey("photoUrl"))
    }

    @Test
    fun `new document without name or email is called User`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = null,
            uid = "u1",
            email = null,
            authDisplayName = null,
            photoUrl = null
        )

        assertEquals(mapOf("uid" to "u1", "displayName" to "User"), result)
    }

    @Test
    fun `an edited display name is never replaced`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = mapOf(
                "uid" to "u1",
                "email" to "ann@example.com",
                "displayName" to "Edited Name",
                "photoUrl" to "https://p/old.jpg"
            ),
            uid = "u1",
            email = "ann@example.com",
            authDisplayName = "Google Name",
            photoUrl = "https://p/new.jpg"
        )

        assertEquals(emptyMap<String, String>(), result)
    }

    @Test
    fun `a blank stored display name is filled in`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = mapOf(
                "uid" to "u1",
                "email" to "ann@example.com",
                "displayName" to "   "
            ),
            uid = "u1",
            email = "ann@example.com",
            authDisplayName = "Ann Lee",
            photoUrl = null
        )

        assertEquals(mapOf("displayName" to "Ann Lee"), result)
    }

    @Test
    fun `a stored photo is never replaced`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = mapOf("photoUrl" to "https://p/old.jpg"),
            uid = "u1",
            email = null,
            authDisplayName = null,
            photoUrl = "https://p/new.jpg"
        )

        assertFalse(result.containsKey("photoUrl"))
        assertEquals(mapOf("uid" to "u1", "displayName" to "User"), result)
    }

    @Test
    fun `fcmTokens is never written`() {
        val existing = UserProfileFields.fieldsToWrite(
            stored = mapOf<String, Any?>("fcmTokens" to listOf("tok-1")),
            uid = "u1",
            email = "a@b.c",
            authDisplayName = "A",
            photoUrl = "https://p/1.jpg"
        )

        assertFalse(existing.containsKey("fcmTokens"))
        assertEquals(4, existing.size)

        val created = UserProfileFields.fieldsToWrite(
            stored = null,
            uid = "u1",
            email = "a@b.c",
            authDisplayName = "A",
            photoUrl = "https://p/1.jpg"
        )

        assertFalse(created.containsKey("fcmTokens"))
    }

    @Test
    fun `a document created by the backend only gets the missing fields`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = mapOf<String, Any?>(
                "email" to "ann@example.com",
                "displayName" to "ann",
                "photoUrl" to null,
                "fcmTokens" to listOf("tok-1"),
                "createdAt" to "ts"
            ),
            uid = "u1",
            email = "ann@example.com",
            authDisplayName = "Ann Lee",
            photoUrl = null
        )

        assertEquals(mapOf("uid" to "u1"), result)
    }

    @Test
    fun `an existing document with an empty map is treated like a new one`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = emptyMap(),
            uid = "u1",
            email = "ann@example.com",
            authDisplayName = "Ann",
            photoUrl = null
        )

        assertEquals(
            mapOf(
                "uid" to "u1",
                "email" to "ann@example.com",
                "displayName" to "Ann"
            ),
            result
        )
    }

    @Test
    fun `a stored value that is not a string counts as missing`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = mapOf<String, Any?>(
                "displayName" to 42,
                "uid" to "u1",
                "email" to "ann@example.com"
            ),
            uid = "u1",
            email = "ann@example.com",
            authDisplayName = "Ann",
            photoUrl = null
        )

        assertEquals(mapOf("displayName" to "Ann"), result)
    }

    @Test
    fun `a blank provider name falls back to the email prefix`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = null,
            uid = "u1",
            email = "bob@example.com",
            authDisplayName = "   ",
            photoUrl = null
        )

        assertEquals("bob", result["displayName"])
    }

    @Test
    fun `blank inputs are never written`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = null,
            uid = "u1",
            email = "  ",
            authDisplayName = null,
            photoUrl = ""
        )

        assertEquals(mapOf("uid" to "u1", "displayName" to "User"), result)
        assertTrue(result.values.none { it.isBlank() })
    }

    @Test
    fun `defaultDisplayName trims and falls back`() {
        assertEquals("Ann", UserProfileFields.defaultDisplayName(" Ann ", "x@y.z"))
        assertEquals("x", UserProfileFields.defaultDisplayName(null, "x@y.z"))
        assertEquals("User", UserProfileFields.defaultDisplayName(null, "@example.com"))
        assertEquals("noatsign", UserProfileFields.defaultDisplayName(null, "noatsign"))
        assertEquals("User", UserProfileFields.defaultDisplayName("", null))
    }

    @Test
    fun `a legacy photoURL field is not read as the photo`() {
        val result = UserProfileFields.fieldsToWrite(
            stored = mapOf<String, Any?>(
                "uid" to "u1",
                "email" to "a@b.c",
                "displayName" to "A",
                "photoURL" to "https://p/old.jpg"
            ),
            uid = "u1",
            email = "a@b.c",
            authDisplayName = "A",
            photoUrl = "https://p/new.jpg"
        )

        assertEquals(mapOf("photoUrl" to "https://p/new.jpg"), result)
    }
}
