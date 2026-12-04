package com.moalfarras.moplayer.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceUrlPolicyTest {
    @Test
    fun explicitHttpsPlaylistNeverHasACleartextCredentialRetry() {
        val source = "https://panel.example/get.php?username=viewer&password=private"
        assertEquals(listOf(source), httpUrlCandidates(source))
        assertEquals(listOf("HTTPS://panel.example/"), httpUrlCandidates(" HTTPS://panel.example/ "))
    }

    @Test
    fun explicitHttpSourceRemainsUsableAndMayUpgrade() {
        val source = "http://panel.example:8080/get.php?username=viewer&password=private"
        assertEquals(listOf(source, source.replaceFirst("http://", "https://")), httpUrlCandidates(source))
        assertEquals(listOf("http://panel.example:80/"), httpUrlCandidates("http://panel.example:80/"))
    }

    @Test
    fun legacySchemalessSourceAndTrailingSlashRemainSupported() {
        assertEquals(listOf("http://panel.example", "https://panel.example"), httpUrlCandidates("panel.example"))
        assertEquals(listOf("https://panel.example/"), httpUrlCandidates("https://panel.example", trailingSlash = true))
        assertTrue(httpUrlCandidates("  ").isEmpty())
    }
}
