package com.bayiptv.app

import android.content.Context
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object Epg {
    @Volatile
    private var data: Map<String, List<Program>> = emptyMap()
    private var token = ""
    var onUpdate: (() -> Unit)? = null

    val available: Boolean get() = data.isNotEmpty()

    fun now(tvgId: String): Program? {
        if (tvgId.isEmpty()) return null
        val t = System.currentTimeMillis()
        return data[tvgId.lowercase(Locale.ROOT)]?.firstOrNull { it.start <= t && t < it.stop }
    }

    fun has(tvgId: String): Boolean = tvgId.isNotEmpty() && data.containsKey(tvgId.lowercase(Locale.ROOT))

    fun between(tvgId: String, from: Long, to: Long): List<Program> =
        data[tvgId.lowercase(Locale.ROOT)].orEmpty().filter { it.stop > from && it.start < to }

    internal fun put(map: Map<String, List<Program>>) {
        data = map
    }

    fun upcoming(tvgId: String, count: Int = 12): List<Program> {
        val t = System.currentTimeMillis()
        return data[tvgId.lowercase(Locale.ROOT)].orEmpty().filter { it.stop > t }.take(count)
    }

    fun load(context: Context, profile: Profile, items: List<Item>, force: Boolean = false) {
        data = emptyMap()
        token = profile.id
        if (profile.epg.isBlank()) return
        val file = File(context.applicationContext.cacheDir, "epg_${profile.id}.tsv")
        Bg.slow({
            val ids = items.asSequence().filter { it.type == Item.LIVE && it.tvgId.isNotEmpty() }.mapTo(HashSet()) { it.tvgId.lowercase(Locale.ROOT) }
            val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < 6 * 3600_000L
            when {
                ids.isEmpty() -> emptyMap()
                fresh && !force -> readCache(file)
                else -> runCatching { download(profile.epg, ids).also { writeCache(file, it) } }
                    .getOrElse { if (file.exists()) readCache(file) else throw it }
            }
        }) { result ->
            if (token == profile.id) result.onSuccess {
                data = it
                onUpdate?.invoke()
            }
        }
    }

    private fun download(link: String, ids: Set<String>): Map<String, List<Program>> {
        val map = HashMap<String, MutableList<Program>>()
        val from = System.currentTimeMillis() - 3600_000L
        val to = System.currentTimeMillis() + 36 * 3600_000L
        var total = 0
        Net.open(link).use { stream ->
            val p = Xml.newPullParser()
            p.setInput(stream, null)
            var channel = ""
            var start = 0L
            var stop = 0L
            var event = p.eventType
            while (event != XmlPullParser.END_DOCUMENT && total < 250_000) {
                if (event == XmlPullParser.START_TAG) {
                    if (p.name == "programme") {
                        channel = p.getAttributeValue(null, "channel").orEmpty().lowercase(Locale.ROOT)
                        start = time(p.getAttributeValue(null, "start"))
                        stop = time(p.getAttributeValue(null, "stop"))
                    } else if (p.name == "title" && channel in ids && stop > from && start < to) {
                        val text = runCatching { p.nextText().trim() }.getOrDefault("")
                        if (text.isNotEmpty()) map.getOrPut(channel) { ArrayList() } += Program(start, stop, text)
                        total++
                        channel = ""
                    }
                }
                event = p.next()
            }
        }
        map.values.forEach { list -> list.sortBy { it.start } }
        return map
    }

    private val zoned = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
    private val plain = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    private fun time(raw: String?): Long {
        val s = raw?.trim().orEmpty()
        if (s.length < 14) return 0
        return runCatching { (if (s.length > 14) zoned.parse(s) else plain.parse(s))?.time ?: 0L }.getOrDefault(0L)
    }

    private fun writeCache(file: File, map: Map<String, List<Program>>) {
        file.bufferedWriter().use { w ->
            map.forEach { (id, list) ->
                list.forEach { w.write("$id\t${it.start}\t${it.stop}\t${it.title.replace('\t', ' ').replace('\n', ' ')}\n") }
            }
        }
    }

    private fun readCache(file: File): Map<String, List<Program>> {
        val map = HashMap<String, MutableList<Program>>()
        file.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                val f = line.split('\t')
                if (f.size >= 4) map.getOrPut(f[0]) { ArrayList() } += Program(f[1].toLongOrNull() ?: 0, f[2].toLongOrNull() ?: 0, f[3])
            }
        }
        return map
    }
}
