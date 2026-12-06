package com.bayiptv.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PlaylistStore(context: Context) {
    private val prefs = context.getSharedPreferences("bayiptv_library", Context.MODE_PRIVATE)

    fun channels(): List<Channel> {
        val array = runCatching { JSONArray(prefs.getString(KEY_CHANNELS, "[]")) }.getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull { i ->
            runCatching {
                val item = array.getJSONObject(i)
                Channel(item.getString("name"), item.getString("url"), item.optString("group", "Diğer"), item.optString("logo"), item.optString("tvgId"), item.optString("type", "live"))
            }.getOrNull()
        }
    }

    fun saveChannels(items: List<Channel>, source: String) {
        val array = JSONArray()
        items.forEach { channel ->
            array.put(JSONObject().put("name", channel.name).put("url", channel.url).put("group", channel.group)
                .put("logo", channel.logo).put("tvgId", channel.tvgId).put("type", channel.type))
        }
        prefs.edit().putString(KEY_CHANNELS, array.toString()).putString(KEY_SOURCE, source).apply()
    }

    fun source(): String = prefs.getString(KEY_SOURCE, "").orEmpty()
    fun favorites(): Set<String> = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
    fun toggleFavorite(url: String) {
        val updated = favorites().toMutableSet()
        if (!updated.add(url)) updated.remove(url)
        prefs.edit().putStringSet(KEY_FAVORITES, updated).apply()
    }
    fun addHistory(channel: Channel) {
        val old = history().filterNot { it.url == channel.url }.toMutableList()
        old.add(0, channel)
        saveJson(KEY_HISTORY, old.take(100))
    }
    fun history(): List<Channel> = readJson(KEY_HISTORY)
    private fun saveJson(key: String, items: List<Channel>) {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("name", it.name).put("url", it.url).put("group", it.group).put("logo", it.logo).put("tvgId", it.tvgId).put("type", it.type)) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
    private fun readJson(key: String): List<Channel> {
        val arr = runCatching { JSONArray(prefs.getString(key, "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { i -> runCatching { val o = arr.getJSONObject(i); Channel(o.getString("name"), o.getString("url"), o.optString("group", "Diğer"), o.optString("logo"), o.optString("tvgId"), o.optString("type", "live")) }.getOrNull() }
    }
    companion object { private const val KEY_CHANNELS = "channels"; private const val KEY_SOURCE = "source"; private const val KEY_FAVORITES = "favorites"; private const val KEY_HISTORY = "history" }
}
