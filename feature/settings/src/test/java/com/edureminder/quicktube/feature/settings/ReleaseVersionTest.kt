package com.edureminder.quicktube.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseVersionTest {
    @Test fun comparesNumericComponentsNotLexically() {
        assertEquals(-1, compareVersions("1.9.9", "v1.10.0"))
        assertEquals(-1, compareVersions("v2.1", "2.1.1"))
        assertEquals(0, compareVersions("1.2.0", "v1.2"))
    }

    @Test fun acceptsBuildSuffixAndRejectsNonNumericTags() {
        assertEquals(0, compareVersions("1.2.3+build7", "v1.2.3"))
        assertNull(compareVersions("unknown", "v1.2.3"))
        assertNull(compareVersions("1.2.3", "release-latest"))
    }

    @Test fun parsesSha256SumFilesAndRejectsInvalidText() {
        val hash = "a".repeat(64)
        assertEquals(hash, parseSha256Asset("$hash  DUO-v1.0.0.apk\n"))
        assertEquals(hash, parseSha256Asset("  ${hash.uppercase()} *DUO-v1.0.0.apk"))
        assertNull(parseSha256Asset("not-a-hash  DUO.apk"))
        assertNull(parseSha256Asset(""))
        assertNull(parseSha256Asset(null))
    }
}
