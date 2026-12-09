package com.aamsco.awardswithfriends.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Tests for the in-app account deletion order (CODE_REVIEW.md H6). */
class AccountDeletionTest {

    @Test
    fun `signs out after the server deletes the account`() = runBlocking {
        val events = mutableListOf<String>()

        AccountDeletion.run(
            deleteOnServer = { events.add("delete") },
            accountIsGone = {
                events.add("check")
                false
            },
            signOutLocally = { events.add("signOut") }
        )

        assertEquals(listOf("delete", "signOut"), events)
    }

    @Test
    fun `a failed deletion keeps the user signed in`() = runBlocking {
        val events = mutableListOf<String>()
        val error = IllegalStateException("boom")
        var caught: Exception? = null

        try {
            AccountDeletion.run(
                deleteOnServer = {
                    events.add("delete")
                    throw error
                },
                accountIsGone = {
                    events.add("check")
                    false
                },
                signOutLocally = { events.add("signOut") }
            )
            fail("Expected the deletion error")
        } catch (e: Exception) {
            caught = e
        }

        assertSame(error, caught)
        assertEquals(listOf("delete", "check"), events)
    }

    @Test
    fun `a deletion the server finished after a client error still signs out`() = runBlocking {
        val events = mutableListOf<String>()

        AccountDeletion.run(
            deleteOnServer = {
                events.add("delete")
                throw IllegalStateException("timeout")
            },
            accountIsGone = {
                events.add("check")
                true
            },
            signOutLocally = { events.add("signOut") }
        )

        assertEquals(listOf("delete", "check", "signOut"), events)
    }

    @Test
    fun `an error while checking keeps the original error`() = runBlocking {
        val events = mutableListOf<String>()
        val error = IllegalStateException("boom")
        var caught: Exception? = null

        try {
            AccountDeletion.run(
                deleteOnServer = {
                    events.add("delete")
                    throw error
                },
                accountIsGone = {
                    events.add("check")
                    throw RuntimeException("offline")
                },
                signOutLocally = { events.add("signOut") }
            )
            fail("Expected the deletion error")
        } catch (e: Exception) {
            caught = e
        }

        assertSame(error, caught)
        assertEquals(listOf("delete", "check"), events)
    }

    @Test
    fun `cancellation during the deletion is rethrown without checking or signing out`() = runBlocking {
        val events = mutableListOf<String>()
        var caught: CancellationException? = null

        try {
            AccountDeletion.run(
                deleteOnServer = {
                    events.add("delete")
                    throw CancellationException("cancelled")
                },
                accountIsGone = {
                    events.add("check")
                    false
                },
                signOutLocally = { events.add("signOut") }
            )
            fail("Expected cancellation")
        } catch (e: CancellationException) {
            caught = e
        }

        assertEquals("cancelled", caught?.message)
        assertEquals(listOf("delete"), events)
    }

    @Test
    fun `cancellation during the check is rethrown without signing out`() = runBlocking {
        val events = mutableListOf<String>()
        var caught: CancellationException? = null

        try {
            AccountDeletion.run(
                deleteOnServer = {
                    events.add("delete")
                    throw IllegalStateException("boom")
                },
                accountIsGone = {
                    events.add("check")
                    throw CancellationException("cancelled")
                },
                signOutLocally = { events.add("signOut") }
            )
            fail("Expected cancellation")
        } catch (e: CancellationException) {
            caught = e
        }

        assertEquals("cancelled", caught?.message)
        assertEquals(listOf("delete", "check"), events)
    }

    @Test
    fun `user not found counts as gone`() {
        assertTrue(AccountDeletion.isAccountGoneErrorCode("ERROR_USER_NOT_FOUND"))
        assertTrue(AccountDeletion.isAccountGoneErrorCode(AccountDeletion.USER_NOT_FOUND_ERROR_CODE))
    }

    @Test
    fun `a disabled account does not count as gone`() {
        assertFalse(AccountDeletion.isAccountGoneErrorCode("ERROR_USER_DISABLED"))
    }

    @Test
    fun `an expired or revoked session does not count as gone`() {
        assertFalse(AccountDeletion.isAccountGoneErrorCode("ERROR_USER_TOKEN_EXPIRED"))
        assertFalse(AccountDeletion.isAccountGoneErrorCode("ERROR_INVALID_USER_TOKEN"))
    }

    @Test
    fun `a missing error code does not count as gone`() {
        assertFalse(AccountDeletion.isAccountGoneErrorCode(null))
        assertFalse(AccountDeletion.isAccountGoneErrorCode(""))
    }

    @Test
    fun `the check is exact`() {
        assertFalse(AccountDeletion.isAccountGoneErrorCode("error_user_not_found"))
        assertFalse(AccountDeletion.isAccountGoneErrorCode(" ERROR_USER_NOT_FOUND"))
    }
}
