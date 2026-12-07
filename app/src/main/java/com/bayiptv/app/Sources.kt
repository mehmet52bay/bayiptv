package com.bayiptv.app

import android.net.Uri
import android.text.InputType
import org.json.JSONObject

object Sources {
    fun choose(act: MainActivity) {
        val options = listOf(R.string.src_xtream, R.string.src_m3u, R.string.src_code, R.string.src_file).map { act.getString(it) }
        act.pickList(act.getString(R.string.add_source), options) { which ->
            when (which) {
                0 -> xtream(act)
                1 -> m3u(act)
                2 -> code(act)
                else -> act.filePicker.launch(arrayOf("*/*"))
            }
        }
    }

    fun xtream(act: MainActivity) {
        val name = act.field(act.getString(R.string.profile_name_hint))
        val host = act.field(act.getString(R.string.xtream_host_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val user = act.field(act.getString(R.string.username))
        val pass = act.field(act.getString(R.string.password), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        act.form(act.getString(R.string.src_xtream), listOf(name, host, user, pass), act.getString(R.string.connect), act.getString(R.string.rights_note)) {
            val h = normalize(host.text.toString())
            val u = user.text.toString().trim()
            val p = pass.text.toString().trim()
            if (h.isEmpty() || u.isEmpty() || p.isEmpty()) {
                host.error = act.getString(R.string.err_fields)
                return@form false
            }
            val title = name.text.toString().trim().ifBlank { Uri.parse(h).host ?: "Xtream" }
            Importer.run(act, Profile(Store.newId(), title, Profile.XTREAM, host = h, user = u, pass = p))
            true
        }
    }

    fun m3u(act: MainActivity) {
        val name = act.field(act.getString(R.string.profile_name_hint))
        val url = act.field(act.getString(R.string.m3u_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val epg = act.field(act.getString(R.string.epg_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        act.form(act.getString(R.string.src_m3u), listOf(name, url, epg), act.getString(R.string.load), act.getString(R.string.rights_note)) {
            val link = normalize(url.text.toString())
            if (link.isEmpty()) {
                url.error = act.getString(R.string.err_fields)
                return@form false
            }
            val e = epg.text.toString().trim()
            val title = name.text.toString().trim().ifBlank { Uri.parse(link).host ?: "M3U" }
            Importer.run(act, Profile(Store.newId(), title, Profile.M3U, url = link, epg = if (e.isEmpty()) "" else normalize(e)))
            true
        }
    }

    fun code(act: MainActivity) {
        if (BuildConfig.ACTIVATION_URL.isBlank()) {
            act.alert(act.getString(R.string.src_code), act.getString(R.string.code_not_configured))
            return
        }
        val input = act.field(act.getString(R.string.code_hint))
        act.form(act.getString(R.string.src_code), listOf(input), act.getString(R.string.activate), act.getString(R.string.code_note)) {
            val value = input.text.toString().trim()
            if (value.isEmpty()) {
                input.error = act.getString(R.string.err_fields)
                return@form false
            }
            val wait = act.progress(act.getString(R.string.checking_code))
            val device = act.store.deviceId()
            Bg.run({ resolve(value, device) }) { result ->
                wait.dismiss()
                result.onSuccess { Importer.run(act, it) }
                    .onFailure { act.alert(act.getString(R.string.src_code), act.describe(it)) }
            }
            true
        }
    }

    private fun resolve(code: String, device: String): Profile {
        val base = BuildConfig.ACTIVATION_URL
        if (!base.startsWith("https://")) throw UserError(R.string.code_not_configured)
        val link = base + (if ('?' in base) "&" else "?") + "code=" + Net.enc(code) + "&device=" + Net.enc(device) +
            "&model=" + Net.enc("${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim())
        val o = runCatching { JSONObject(Net.text(link, 64 * 1024)) }.getOrElse { e ->
            throw UserError(
                when (e.message) {
                    "HTTP 410" -> R.string.err_code_expired
                    "HTTP 423" -> R.string.err_code_disabled
                    "HTTP 409" -> R.string.err_code_devices
                    "HTTP 404" -> R.string.err_code
                    "HTTP 429" -> R.string.err_code_throttled
                    else -> R.string.err_code_server
                }
            )
        }
        val name = o.optString("name").ifBlank { code }
        return when {
            o.optString("type") == Profile.XTREAM && o.optString("host").isNotBlank() ->
                Profile(Store.newId(), name, Profile.XTREAM, host = normalize(o.optString("host")), user = o.optString("username"), pass = o.optString("password"))
            o.optString("url").isNotBlank() -> Profile(Store.newId(), name, Profile.M3U, url = normalize(o.optString("url")), epg = o.optString("epg"))
            else -> throw UserError(R.string.err_code)
        }
    }

    private fun normalize(raw: String): String {
        val v = raw.trim().trimEnd('/')
        return when {
            v.isEmpty() -> ""
            v.startsWith("http://", true) || v.startsWith("https://", true) -> v
            else -> "http://$v"
        }
    }
}

object Importer {
    fun run(act: MainActivity, draft: Profile, file: Uri? = null) {
        val wait = act.progress(act.getString(R.string.loading_list))
        Bg.run({
            var p = draft
            val items: List<Item> = if (p.kind == Profile.XTREAM) {
                val api = XtreamApi(p.host, p.user, p.pass)
                p = p.copy(expires = api.login(), epg = api.epgUrl)
                api.library()
            } else {
                val stream = if (file != null) act.contentResolver.openInputStream(file) ?: throw UserError(R.string.err_empty_list) else Net.open(p.url)
                val parsed = stream.bufferedReader().use { M3uParser.parse(it) }
                if (p.epg.isBlank()) p = p.copy(epg = parsed.epg)
                parsed.items
            }
            if (items.isEmpty()) throw UserError(R.string.err_empty_list)
            act.store.saveProfile(p)
            act.store.saveLibrary(p.id, items)
            p to items
        }) { result ->
            wait.dismiss()
            if (act.isDestroyed) return@run
            result.onSuccess { (p, items) -> act.onLibraryLoaded(p, items, true) }
                .onFailure { act.alert(act.getString(R.string.err_load_title), act.describe(it)) }
        }
    }
}
