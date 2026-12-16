package it.italiatv.app

data class Channel(
    val name: String,
    val group: String,
    val logo: String?,
    val url: String,
    val tvgId: String? = null
)

/** Parser di playlist M3U/M3U8 (formato #EXTINF), lo stesso usato da Hypnotix. */
object M3uParser {
    private val attrRegex = Regex("""([\w-]+)="([^"]*)"""")

    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var name: String? = null
        var group = ""
        var logo: String? = null
        var tvgId: String? = null

        for (raw in text.lineSequence()) {
            val line = raw.trim().removePrefix("\uFEFF")
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val attrs = attrRegex.findAll(line)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    val lastQuote = line.lastIndexOf('"')
                    val comma = line.indexOf(',', if (lastQuote > 0) lastQuote else 0)
                    val title = if (comma >= 0) line.substring(comma + 1).trim() else ""
                    name = title.ifEmpty { attrs["tvg-name"].orEmpty() }.ifEmpty { "Canale" }
                    group = attrs["group-title"].orEmpty().ifBlank { group }
                    logo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() }
                    tvgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() }
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    group = line.substringAfter(':').trim()
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    if (name != null) {
                        out.add(Channel(name, group.ifBlank { "Altri" }, logo, line.trim(), tvgId))
                    }
                    name = null
                    group = ""
                    logo = null
                }
            }
        }
        return out
    }
}
