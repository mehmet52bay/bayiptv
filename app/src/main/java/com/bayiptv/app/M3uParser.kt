package com.bayiptv.app

import java.io.BufferedReader
import java.util.Locale

object M3uParser {
    class Parsed(val items: List<Item>, val epg: String)

    private val episode = Regex("s\\d{1,2}\\s?e\\d{1,3}", RegexOption.IGNORE_CASE)
    private val vodExt = listOf(".mp4", ".mkv", ".avi", ".mov", ".wmv", ".flv")
    private val schemes = listOf("http://", "https://", "rtmp://", "rtsp://")

    fun parse(reader: BufferedReader): Parsed {
        val result = ArrayList<Item>()
        val seen = HashSet<String>()
        var epg = ""
        var name = ""
        var group = ""
        var logo = ""
        var tvgId = ""
        while (result.size < 400_000) {
            val line = (reader.readLine() ?: break).trim().removePrefix("\uFEFF")
            when {
                line.startsWith("#EXTM3U", true) -> epg = attr(line, "url-tvg").ifBlank { attr(line, "x-tvg-url") }.substringBefore(',')
                line.startsWith("#EXTINF", true) -> {
                    name = line.substringAfterLast("\",", line.substringAfter(',', "")).trim()
                    group = attr(line, "group-title")
                    logo = attr(line, "tvg-logo")
                    tvgId = attr(line, "tvg-id")
                }
                line.startsWith("#EXTGRP:", true) -> if (group.isBlank()) group = line.substring(8).trim()
                line.isNotEmpty() && !line.startsWith("#") && schemes.any { line.startsWith(it, true) } -> {
                    if (seen.add(line)) {
                        val safe = name.ifBlank { line.substringAfterLast('/').substringBefore('?') }
                        result += Item(safe, line, group.ifBlank { "—" }, logo, tvgId, detectType(safe, group, line))
                    }
                    name = ""; group = ""; logo = ""; tvgId = ""
                }
            }
        }
        return Parsed(result, epg)
    }

    private fun attr(line: String, key: String): String =
        Regex("${Regex.escape(key)}=\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1).orEmpty().trim()

    private fun detectType(name: String, group: String, url: String): String {
        val path = url.substringBefore('?').lowercase(Locale.ROOT)
        val g = group.lowercase(Locale.ROOT)
        val vod = vodExt.any { path.endsWith(it) }
        return when {
            path.contains("/series/") || (vod && episode.containsMatchIn(name)) -> Item.SERIES
            path.contains("/movie/") || vod -> Item.MOVIE
            path.contains("/live/") || path.endsWith(".ts") || path.endsWith(".m3u8") -> Item.LIVE
            listOf("series", "dizi", "sezon").any(g::contains) -> Item.SERIES
            listOf("movie", "film", "vod", "sinema", "cinema").any(g::contains) -> Item.MOVIE
            else -> Item.LIVE
        }
    }
}
