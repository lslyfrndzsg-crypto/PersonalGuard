package com.personalguard.dns.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionParserTest {

    @Test
    fun parsesSemanticVersionsDeterministically() {
        val v100 = VersionParser.parse("v1.0.0")!!
        assertEquals(10_000, v100.toVersionCode())

        val v101 = VersionParser.parse("1.0.1")!!
        assertEquals(10_001, v101.toVersionCode())

        val v123 = VersionParser.parse("v1.2.3")!!
        assertEquals(10_203, v123.toVersionCode())
    }

    @Test
    fun comparesIncrementalUpdatesCorrectly() {
        assertTrue(VersionParser.isUpdateAvailable("v1.0.1", 10_000))
        assertTrue(VersionParser.isUpdateAvailable("v1.1.0", 10_099))
        assertFalse(VersionParser.isUpdateAvailable("v1.0.0", 10_000))
        assertFalse(VersionParser.isUpdateAvailable("v0.9.9", 10_000))
    }

    @Test
    fun rejectsMalformedTags() {
        assertNull(VersionParser.parse("release-latest"))
        assertNull(VersionParser.parse("v1.2"))
        assertNull(VersionParser.parse("v1.100.0"))
    }
}
