package com.nikhil.desktop.github

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class GitHubVersionTest {

    @Test
    fun parseValidVersion() {
        val v = GitHubVersion.parse("2.0.0")
        assertNotNull(v)
        assertEquals(2, v!!.major)
        assertEquals(0, v!!.minor)
        assertEquals(0, v!!.patch)
        assertNull(v!!.preRelease)
    }

    @Test
    fun parseVersionWithVPrefix() {
        val v = GitHubVersion.parse("v2.0.0")
        assertNotNull(v)
        assertEquals(2, v!!.major)
        assertEquals(0, v!!.minor)
        assertEquals(0, v!!.patch)
    }

    @Test
    fun parseVersionWithPrerelease() {
        val v = GitHubVersion.parse("2.0.0-rc1")
        assertNotNull(v)
        assertEquals(2, v!!.major)
        assertEquals("rc1", v!!.preRelease)
    }

    @Test
    fun parseInvalidVersionReturnsNull() {
        assertNull(GitHubVersion.parse(""))
        assertNull(GitHubVersion.parse("not-a-version"))
        assertNull(GitHubVersion.parse("1.0"))
        assertNull(GitHubVersion.parse("abc.def.ghi"))
    }

    @Test
    fun compareVersions() {
        assertTrue(GitHubVersion.isGreaterThan(
            GitHubVersion.parse("2.0.0")!!,
            GitHubVersion.parse("1.0.0")!!
        ))
        assertTrue(GitHubVersion.isLessThan(
            GitHubVersion.parse("1.0.0")!!,
            GitHubVersion.parse("2.0.0")!!
        ))
        assertEquals(0, GitHubVersion.compare(
            GitHubVersion.parse("2.0.0")!!,
            GitHubVersion.parse("2.0.0")!!
        ))
    }

    @Test
    fun prereleaseIsLessThanRelease() {
        assertTrue(GitHubVersion.isLessThan(
            GitHubVersion.parse("1.0.0-rc1")!!,
            GitHubVersion.parse("1.0.0")!!
        ))
    }

    @Test
    fun compareStrings() {
        assertEquals(1, GitHubVersion.compareStrings("2.0.0", "1.0.0")!!)
        assertEquals(-1, GitHubVersion.compareStrings("1.0.0", "2.0.0")!!)
        assertEquals(0, GitHubVersion.compareStrings("1.0.0", "1.0.0")!!)
        assertNull(GitHubVersion.compareStrings("invalid", "1.0.0"))
        assertNull(GitHubVersion.compareStrings("1.0.0", "invalid"))
    }

    @Test
    fun isNewerThan() {
        assertTrue(GitHubVersion.isNewerThan("2.0.0", "1.0.0"))
        assertTrue(GitHubVersion.isNewerThan("v2.0.0", "v1.0.0"))
        assertFalse(GitHubVersion.isNewerThan("1.0.0", "2.0.0"))
        assertFalse(GitHubVersion.isNewerThan("1.0.0", "1.0.0"))
    }

    @Test
    fun toVersionString() {
        val v = GitHubVersion.parse("v2.5.1-rc3")!!
        assertEquals(2, v.major)
        assertEquals(5, v.minor)
        assertEquals(1, v.patch)
        assertEquals("rc3", v.preRelease)
        assertTrue(v.toVersionString().contains("rc3"))
        val v2 = GitHubVersion.parse("1.0.0")!!
        assertEquals("1.0.0", v2.toVersionString())
    }
}
