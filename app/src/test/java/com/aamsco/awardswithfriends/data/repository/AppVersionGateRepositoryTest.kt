package com.aamsco.awardswithfriends.data.repository

import com.aamsco.awardswithfriends.data.repository.AppVersionGateRepository.Companion.resolve
import org.junit.Assert.assertEquals
import org.junit.Test

/** Covers the pure mapping from the Firestore `android` map to an [UpdateState]. */
class AppVersionGateRepositoryTest {

    private val fallback = "https://play.google.com/store/apps/details?id=test"

    @Test
    fun `missing platform map means up to date`() {
        assertEquals(UpdateState.UpToDate, resolve("1.0.0", null, fallback))
        assertEquals(UpdateState.UpToDate, resolve("1.0.0", emptyMap<String, Any?>(), fallback))
    }

    @Test
    fun `blank minimum means up to date`() {
        assertEquals(UpdateState.UpToDate, resolve("1.0.0", mapOf("minimumVersion" to ""), fallback))
        assertEquals(UpdateState.UpToDate, resolve("1.0.0", mapOf("minimumVersion" to "   "), fallback))
        assertEquals(UpdateState.UpToDate, resolve("1.0.0", mapOf("minimumVersion" to null), fallback))
    }

    @Test
    fun `non-string minimum means up to date`() {
        assertEquals(UpdateState.UpToDate, resolve("1.0.0", mapOf("minimumVersion" to 2), fallback))
    }

    @Test
    fun `current at or above minimum means up to date even when forced`() {
        val config = mapOf("minimumVersion" to "1.4.0", "forceUpdate" to true)
        assertEquals(UpdateState.UpToDate, resolve("1.4.0", config, fallback))
        assertEquals(UpdateState.UpToDate, resolve("1.4", config, fallback))
        assertEquals(UpdateState.UpToDate, resolve("1.5.0", config, fallback))
    }

    @Test
    fun `older and forceUpdate true yields Forced with store url`() {
        val config = mapOf(
            "minimumVersion" to "1.5.0",
            "forceUpdate" to true,
            "storeUrl" to "https://example.com/store"
        )
        assertEquals(
            UpdateState.Forced("1.5.0", "https://example.com/store"),
            resolve("1.4.0", config, fallback)
        )
    }

    @Test
    fun `older and forceUpdate false yields Optional`() {
        val config = mapOf("minimumVersion" to "1.5.0", "forceUpdate" to false)
        assertEquals(UpdateState.Optional("1.5.0", fallback), resolve("1.4.0", config, fallback))
    }

    @Test
    fun `missing or non-boolean forceUpdate is treated as false`() {
        assertEquals(
            UpdateState.Optional("1.5.0", fallback),
            resolve("1.4.0", mapOf("minimumVersion" to "1.5.0"), fallback)
        )
        assertEquals(
            UpdateState.Optional("1.5.0", fallback),
            resolve("1.4.0", mapOf("minimumVersion" to "1.5.0", "forceUpdate" to "true"), fallback)
        )
    }

    @Test
    fun `blank storeUrl falls back to the Play Store listing`() {
        val config = mapOf("minimumVersion" to "1.5.0", "forceUpdate" to true, "storeUrl" to "")
        assertEquals(UpdateState.Forced("1.5.0", fallback), resolve("1.4.0", config, fallback))

        val whitespace = mapOf("minimumVersion" to "1.5.0", "forceUpdate" to true, "storeUrl" to "  ")
        assertEquals(UpdateState.Forced("1.5.0", fallback), resolve("1.4.0", whitespace, fallback))
    }

    @Test
    fun `minimum is trimmed before being reported`() {
        val config = mapOf("minimumVersion" to " 1.5.0 ", "forceUpdate" to false)
        assertEquals(UpdateState.Optional("1.5.0", fallback), resolve("1.4.0", config, fallback))
    }

    @Test
    fun `unparsable minimum never prompts`() {
        val config = mapOf("minimumVersion" to "latest", "forceUpdate" to true)
        assertEquals(UpdateState.UpToDate, resolve("1.4.0", config, fallback))
    }

    @Test
    fun `default fallback is the production Play Store listing`() {
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.aamsco.awardswithfriends",
            AppVersionGateRepository.FALLBACK_STORE_URL
        )
    }
}
