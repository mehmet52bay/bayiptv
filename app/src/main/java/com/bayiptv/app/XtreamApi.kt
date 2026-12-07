package com.bayiptv.app

import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStreamReader

class XtreamApi(private val host: String, private val user: String, private val pass: String) {
    private val auth = "username=${Net.enc(user)}&password=${Net.enc(pass)}"
    val epgUrl: String get() = "$host/xmltv.php?$auth"

    private fun api(action: String) = "$host/player_api.php?$auth&action=$action"

    fun login(): Long {
        val info = runCatching { JSONObject(Net.text("$host/player_api.php?$auth")).optJSONObject("user_info") }.getOrNull()
            ?: throw UserError(R.string.err_xtream_server)
        if (info.optString("auth") != "1" || !info.optString("status", "Active").equals("Active", true)) throw UserError(R.string.err_xtream_auth)
        return info.optString("exp_date").toLongOrNull() ?: 0
    }

    fun library(): List<Item> {
        val out = ArrayList<Item>()
        val u = Net.enc(user)
        val p = Net.enc(pass)
        var cats = categories("get_live_categories")
        each(api("get_live_streams")) { o ->
            val id = o["stream_id"] ?: return@each
            out += Item(o["name"].orEmpty(), "$host/live/$u/$p/$id.ts", cats[o["category_id"]] ?: "—", o["stream_icon"].orEmpty(), o["epg_channel_id"].orEmpty(), Item.LIVE)
        }
        cats = categories("get_vod_categories")
        each(api("get_vod_streams")) { o ->
            val id = o["stream_id"] ?: return@each
            val ext = o["container_extension"] ?: "mp4"
            out += Item(o["name"].orEmpty(), "$host/movie/$u/$p/$id.$ext", cats[o["category_id"]] ?: "—", o["stream_icon"].orEmpty(), "", Item.MOVIE)
        }
        cats = categories("get_series_categories")
        each(api("get_series")) { o ->
            val id = o["series_id"] ?: return@each
            out += Item(o["name"].orEmpty(), "", cats[o["category_id"]] ?: "—", o["cover"].orEmpty(), "", Item.SERIES, id)
        }
        return out
    }

    fun episodes(series: Item): List<Item> {
        val root = JSONObject(Net.text(api("get_series_info") + "&series_id=${series.seriesId}"))
        val seasons = ArrayList<JSONArray>()
        when (val e = root.opt("episodes")) {
            is JSONObject -> e.keys().asSequence().sortedBy { it.toIntOrNull() ?: 0 }.forEach { k -> e.optJSONArray(k)?.let(seasons::add) }
            is JSONArray -> (0 until e.length()).forEach { i -> e.optJSONArray(i)?.let(seasons::add) }
        }
        val out = ArrayList<Item>()
        seasons.forEach { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val label = "S${o.optString("season", "1")} E${o.optString("episode_num", "${i + 1}")} · ${o.optString("title")}"
                val url = "$host/series/${Net.enc(user)}/${Net.enc(pass)}/${o.optString("id")}.${o.optString("container_extension", "mp4")}"
                out += Item(label, url, series.name, series.logo, "", Item.SERIES)
            }
        }
        return out
    }

    private fun categories(action: String): Map<String, String> {
        val map = HashMap<String, String>()
        runCatching { each(api(action)) { o -> map[o["category_id"].orEmpty()] = o["category_name"].orEmpty() } }
        return map
    }

    private fun each(link: String, block: (Map<String, String>) -> Unit) {
        Net.open(link).use { stream ->
            JsonReader(InputStreamReader(stream, Charsets.UTF_8)).use { r ->
                r.isLenient = true
                if (r.peek() != JsonToken.BEGIN_ARRAY) return
                r.beginArray()
                while (r.hasNext()) {
                    if (r.peek() != JsonToken.BEGIN_OBJECT) {
                        r.skipValue()
                        continue
                    }
                    val m = HashMap<String, String>()
                    r.beginObject()
                    while (r.hasNext()) {
                        val n = r.nextName()
                        when (r.peek()) {
                            JsonToken.STRING, JsonToken.NUMBER -> m[n] = r.nextString()
                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                    block(m)
                }
            }
        }
    }
}
