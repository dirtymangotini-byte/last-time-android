package com.mangotini.lasttime.domain

data class ChangelogEntry(
    val version: String,
    val bullets: List<String>
)

/** Parses the bundled CHANGELOG.md (newest first) into simple version sections. */
object Changelog {
    private val heading = Regex("""^##\s+([0-9]+(?:\.[0-9]+)*)\s*$""")
    private val bullet = Regex("""^[-*]\s+(.+)$""")

    fun parse(markdown: String): List<ChangelogEntry> {
        val entries = ArrayList<ChangelogEntry>()
        var version: String? = null
        val bullets = ArrayList<String>()
        fun finish() {
            val current = version ?: return
            entries += ChangelogEntry(current, bullets.toList())
            bullets.clear()
        }
        for (raw in markdown.lineSequence()) {
            val line = raw.trim()
            val match = heading.matchEntire(line)
            if (match != null) {
                finish()
                version = match.groupValues[1]
                continue
            }
            if (version == null) continue
            val item = bullet.matchEntire(line)
            if (item != null) bullets += item.groupValues[1].trim()
        }
        finish()
        return entries
    }
}
