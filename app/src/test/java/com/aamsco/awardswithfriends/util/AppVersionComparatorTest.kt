package com.aamsco.awardswithfriends.util

import com.aamsco.awardswithfriends.util.AppVersionComparator.isOlder
import com.aamsco.awardswithfriends.util.AppVersionComparator.stripSuffix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionComparatorTest {

    // ---- equality / padding ----

    @Test
    fun `equal versions with different lengths are not older`() {
        assertFalse(isOlder("1.4", "1.4.0"))
        assertFalse(isOlder("1.4.0", "1.4"))
        assertFalse(isOlder("1", "1.0.0"))
        assertFalse(isOlder("2.0.0.0", "2"))
    }

    @Test
    fun `identical versions are not older`() {
        assertFalse(isOlder("1.4.0", "1.4.0"))
    }

    // ---- ordering ----

    @Test
    fun `higher minor in minimum means current is older`() {
        assertTrue(isOlder("1.4.0", "1.5.0"))
        assertTrue(isOlder("1.4", "1.5"))
        assertFalse(isOlder("1.5.0", "1.4.0"))
    }

    @Test
    fun `higher patch in minimum means current is older`() {
        assertTrue(isOlder("1.4.0", "1.4.1"))
        assertTrue(isOlder("1.4", "1.4.1"))
        assertFalse(isOlder("1.4.1", "1.4.0"))
    }

    @Test
    fun `higher major in minimum means current is older`() {
        assertTrue(isOlder("1.9.9", "2.0.0"))
        assertFalse(isOlder("2.0.0", "1.9.9"))
    }

    @Test
    fun `two-digit parts compare numerically not lexically`() {
        assertTrue(isOlder("1.9.3", "1.10.0"))
        assertFalse(isOlder("1.10.0", "1.9.3"))
        assertTrue(isOlder("1.4.9", "1.4.10"))
    }

    // ---- bad data never locks users out ----

    @Test
    fun `unparsable current version returns false`() {
        assertFalse(isOlder("1.4.0-dev", "9.9.9"))
        assertFalse(isOlder("abc", "9.9.9"))
        assertFalse(isOlder("", "9.9.9"))
        assertFalse(isOlder("1..0", "9.9.9"))
        assertFalse(isOlder("1.4.", "9.9.9"))
    }

    @Test
    fun `unparsable minimum version returns false`() {
        assertFalse(isOlder("1.0.0", "1.5.0-beta"))
        assertFalse(isOlder("1.0.0", "latest"))
        assertFalse(isOlder("1.0.0", ""))
        assertFalse(isOlder("1.0.0", "   "))
        assertFalse(isOlder("1.0.0", "1.5.x"))
    }

    @Test
    fun `surrounding whitespace is tolerated`() {
        assertTrue(isOlder(" 1.4.0 ", "1.5.0"))
        assertTrue(isOlder("1.4.0", " 1.5.0\n"))
    }

    // ---- suffix stripping for flavoured version names ----

    @Test
    fun `stripSuffix removes pre-release and build metadata`() {
        assertEquals("1.4.0", stripSuffix("1.4.0-dev"))
        assertEquals("1.4.0", stripSuffix("1.4.0+7"))
        assertEquals("1.4.0", stripSuffix("1.4.0-rc.1+build.5"))
        assertEquals("1.4.0", stripSuffix("1.4.0"))
        assertEquals("1.4.0", stripSuffix("  1.4.0-dev  "))
    }

    @Test
    fun `stripped dev version compares like the release version`() {
        val current = stripSuffix("1.4.0-dev")
        assertTrue(isOlder(current, "1.5.0"))
        assertFalse(isOlder(current, "1.4.0"))
    }
}
