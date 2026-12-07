package com.bayiptv.app

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

class Store private constructor(context: Context) {
    private val app = context.applicationContext
    private val prefs: SharedPreferences = runCatching {
        val key = MasterKey.Builder(app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            app, "bayiptv_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrElse { app.getSharedPreferences("bayiptv", Context.MODE_PRIVATE) }

    private var historyCache: List<Progress>? = null

    fun profiles(): List<Profile> {
        val arr = runCatching { JSONArray(prefs.getString("profiles", "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Profile(
                o.getString("id"), o.optString("name"), o.optString("kind"), o.optString("url"), o.optString("host"),
                o.optString("user"), o.optString("pass"), o.optString("epg"), o.optLong("expires")
            )
        }
    }

    fun active(): Profile? {
        val all = profiles()
        val id = prefs.getString("active", "")
        return all.firstOrNull { it.id == id } ?: all.firstOrNull()
    }

    fun saveProfile(p: Profile) {
        writeProfiles(profiles().filterNot { it.id == p.id } + p)
        setActive(p.id)
    }

    fun setActive(id: String) {
        historyCache = null
        prefs.edit().putString("active", id).apply()
    }

    fun deleteProfile(id: String) {
        writeProfiles(profiles().filterNot { it.id == id })
        prefs.edit().remove("fav_$id").remove("hist_$id").remove("lock_$id").apply()
        libraryFile(id).delete()
        File(app.cacheDir, "epg_$id.tsv").delete()
        historyCache = null
    }

    private fun writeProfiles(list: List<Profile>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("name", it.name).put("kind", it.kind).put("url", it.url).put("host", it.host)
                    .put("user", it.user).put("pass", it.pass).put("epg", it.epg).put("expires", it.expires)
            )
        }
        prefs.edit().putString("profiles", arr.toString()).apply()
    }

    private fun libraryFile(id: String) = File(app.filesDir, "lib_$id.tsv")

    fun saveLibrary(id: String, items: List<Item>) {
        libraryFile(id).bufferedWriter().use { w ->
            items.forEach {
                w.write(listOf(it.type, it.name, it.url, it.group, it.logo, it.tvgId, it.seriesId).joinToString("\t") { f -> clean(f) })
                w.newLine()
            }
        }
    }

    fun loadLibrary(id: String): List<Item> {
        val file = libraryFile(id)
        if (!file.exists()) return emptyList()
        val out = ArrayList<Item>()
        file.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                val f = line.split('\t')
                if (f.size >= 7) out += Item(f[1], f[2], f[3], f[4], f[5], f[0], f[6])
            }
        }
        return out
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    private fun activeId() = active()?.id.orEmpty()

    fun favorites(): Set<String> = readSet("fav_${activeId()}")

    fun toggleFavorite(key: String): Boolean {
        val set = favorites().toMutableSet()
        val added = set.add(key)
        if (!added) set.remove(key)
        writeSet("fav_${activeId()}", set)
        return added
    }

    fun lockedGroups(): Set<String> = readSet("lock_${activeId()}")
    fun setLockedGroups(groups: Set<String>) = writeSet("lock_${activeId()}", groups)

    private fun readSet(key: String): Set<String> {
        val arr = runCatching { JSONArray(prefs.getString(key, "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapTo(HashSet()) { arr.getString(it) }
    }

    private fun writeSet(key: String, set: Set<String>) {
        prefs.edit().putString(key, JSONArray(set).toString()).apply()
    }

    fun history(): List<Progress> {
        historyCache?.let { return it }
        val arr = runCatching { JSONArray(prefs.getString("hist_${activeId()}", "[]")) }.getOrElse { JSONArray() }
        val list = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Progress(
                Item(o.optString("n"), o.optString("u"), o.optString("g"), o.optString("l"), o.optString("e"), o.optString("t", Item.LIVE)),
                o.optLong("p"), o.optLong("d")
            )
        }
        historyCache = list
        return list
    }

    fun progressOf(key: String): Progress? = history().firstOrNull { it.item.key == key }

    fun record(item: Item, position: Long, duration: Long) {
        val list = (listOf(Progress(item, position, duration)) + history().filterNot { it.item.key == item.key }).take(60)
        historyCache = list
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("n", it.item.name).put("u", it.item.url).put("g", it.item.group).put("l", it.item.logo)
                    .put("e", it.item.tvgId).put("t", it.item.type).put("p", it.position).put("d", it.duration)
            )
        }
        prefs.edit().putString("hist_${activeId()}", arr.toString()).apply()
    }

    fun deviceId(): String = prefs.getString("device_id", null)
        ?: UUID.randomUUID().toString().replace("-", "").also { prefs.edit().putString("device_id", it).apply() }

    fun hasPin(): Boolean = !prefs.getString("pin_hash", "").isNullOrEmpty()

    fun setPin(pin: String?) {
        if (pin == null) {
            prefs.edit().remove("pin_hash").remove("pin_salt").apply()
            return
        }
        val salt = UUID.randomUUID().toString()
        prefs.edit().putString("pin_salt", salt).putString("pin_hash", hash(pin, salt)).apply()
    }

    fun checkPin(pin: String): Boolean = hash(pin, prefs.getString("pin_salt", "").orEmpty()) == prefs.getString("pin_hash", "")

    private fun hash(pin: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        @Volatile
        private var instance: Store? = null

        fun get(context: Context): Store = instance ?: synchronized(this) { instance ?: Store(context).also { instance = it } }

        fun newId(): String = UUID.randomUUID().toString().take(8)
    }
}
