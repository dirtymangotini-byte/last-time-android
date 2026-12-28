package com.mangotini.lasttime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogTest {
    @Test
    fun parsesVersionSectionsNewestFirstWithBullets() {
        val markdown = """
            # Changelog

            LastTime changes, newest first.

            ## 1.1.0

            - First change in 1.1.0.
            - Second change in 1.1.0.

            ## 1.0.0

            - First release.
            * Star bullets also work.
        """.trimIndent()
        val entries = Changelog.parse(markdown)
        assertEquals(listOf("1.1.0", "1.0.0"), entries.map { it.version })
        assertEquals(listOf("First change in 1.1.0.", "Second change in 1.1.0."), entries[0].bullets)
        assertEquals(listOf("First release.", "Star bullets also work."), entries[1].bullets)
    }

    @Test
    fun ignoresTextBeforeTheFirstVersion() {
        val entries = Changelog.parse("# Changelog\n\nIntro only.\n")
        assertTrue(entries.isEmpty())
    }
}
