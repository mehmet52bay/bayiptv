package com.bayiptv.app

import java.util.Locale

object M3uParser {
    fun parse(text: String): List<Channel> {
        val result = mutableListOf<Channel>()
        var name = ""
        var group = "Diğer"
        var logo = ""
        var tvgId = ""
        text.lineSequence().forEach { raw ->
            val line = raw.trim().removePrefix("\uFEFF")
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val comma = line.indexOf(',')
                    name = if (comma >= 0 && comma < line.lastIndex) line.substring(comma + 1).trim() else "Yayın"
                    group = attr(line, "group-title").ifBlank { "Diğer" }
                    logo = attr(line, "tvg-logo")
                    tvgId = attr(line, "tvg-id")
                }
                line.isNotEmpty() && !line.startsWith("#") && (line.startsWith("http://", true) || line.startsWith("https://", true) || line.startsWith("rtmp://", true)) -> {
                    val safeName = name.ifBlank { line.substringAfterLast('/').substringBefore('?').ifBlank { "Yayın" } }
                    result += Channel(safeName, line, group, logo, tvgId, detectType(group, line))
                    name = ""; group = "Diğer"; logo = ""; tvgId = ""
                }
            }
        }
        return result.distinctBy { it.url }
    }

    private fun attr(line: String, key: String): String {
        val regex = Regex("(?:^|\\s)${Regex.escape(key)}=\\\"([^\\\"]*)\\\"", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun detectType(group: String, url: String): String {
        val text = "$group $url".lowercase(Locale.ROOT)
        return when {
            listOf("movie", "film", "vod", "cinema", "filmler").any(text::contains) -> "movie"
            listOf("series", "serie", "dizi", "season", "episode").any(text::contains) -> "series"
            else -> "live"
        }
    }
}
