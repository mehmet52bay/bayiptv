package com.bayiptv.app

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : AppCompatActivity() {
    private lateinit var store: PlaylistStore
    private lateinit var root: LinearLayout
    private var section = "Ana Sayfa"
    private var query = ""
    private var activeGroup = "Tümü"
    private var busy = false

    private val bg = Color.rgb(8, 11, 20)
    private val panel = Color.rgb(19, 24, 39)
    private val white = Color.rgb(245, 247, 255)
    private val muted = Color.rgb(151, 162, 185)
    private val accent = Color.rgb(126, 92, 255)
    private val cyan = Color.rgb(66, 219, 231)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = PlaylistStore(this)
        render()
    }

    private fun render() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); fitsSystemWindows = true }
        setContentView(root)
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(14), dp(16), dp(10)) }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(text("BAYIPTV", 23, white, true))
        brand.addView(text("ENTERTAINMENT, REIMAGINED", 9, cyan, true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(actionButton("＋  Kaynak ekle") { addSourceChooser() })
        root.addView(header)

        val navScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), dp(5), dp(12), dp(8)) }
        listOf("Ana Sayfa", "Canlı TV", "Filmler", "Diziler", "Favoriler", "Geçmiş", "Ayarlar").forEach { item ->
            val button = TextView(this).apply {
                text = item; textSize = 13f; setPadding(dp(14), dp(10), dp(14), dp(10)); gravity = Gravity.CENTER
                setTextColor(if (section == item) white else muted); background = rounded(if (section == item) accent else panel, 22)
                isFocusable = true; isClickable = true; setOnClickListener { section = item; activeGroup = "Tümü"; render() }
            }
            val lp = LinearLayout.LayoutParams(-2, -2); lp.marginEnd = dp(8); nav.addView(button, lp)
        }
        navScroll.addView(nav); root.addView(navScroll)

        val scroll = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(24)) }
        scroll.addView(body); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        if (section == "Ana Sayfa") addHero(body)
        if (section != "Ayarlar") {
            val search = EditText(this).apply {
                hint = "Kanal, film veya kategori ara"; setHintTextColor(muted); setTextColor(white); textSize = 14f
                setSingleLine(true); imeOptions = EditorInfo.IME_ACTION_SEARCH; setPadding(dp(14), 0, dp(14), 0)
                background = rounded(panel, 14); setText(query)
                addTextChangedListener { query = it?.toString().orEmpty(); if (this@MainActivity::root.isInitialized) renderContentOnly() }
            }
            val searchLp = LinearLayout.LayoutParams(-1, dp(50)); searchLp.bottomMargin = dp(15); body.addView(search, searchLp)
        }
        if (section == "Ayarlar") addSettings(body) else addLibrary(body)
    }

    private fun addHero(body: LinearLayout) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM; setPadding(dp(22), dp(22), dp(22), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(42, 34, 96), Color.rgb(18, 30, 59), Color.rgb(14, 20, 35))).apply { cornerRadius = dp(22).toFloat() }
            isFocusable = true
        }
        val tag = text("BAYIPTV  •  PREMIUM PLAYER", 10, cyan, true); card.addView(tag)
        val title = text("Eğlence\nsenin kontrolünde.", 27, white, true); title.setPadding(0, dp(10), 0, dp(7)); card.addView(title)
        card.addView(text(if (store.channels().isEmpty()) "Kendi yayın listenizi ekleyerek başlayın." else "${store.channels().size} içerik • ${store.source().ifBlank { "Kişisel kütüphane" }}", 13, muted, false))
        val cta = actionButton(if (store.channels().isEmpty()) "İlk listeni ekle  →" else "Kütüphaneyi keşfet  →") { if (store.channels().isEmpty()) addSourceChooser() else { section = "Canlı TV"; render() } }
        val lp = LinearLayout.LayoutParams(-2, dp(44)); lp.topMargin = dp(17); card.addView(cta, lp)
        val cardLp = LinearLayout.LayoutParams(-1, dp(225)); cardLp.bottomMargin = dp(20); body.addView(card, cardLp)
        body.addView(text("Kütüphanen", 19, white, true)); body.addView(text("Canlı yayınlar, filmler ve diziler tek yerde.", 12, muted, false).apply { setPadding(0, dp(4), 0, dp(14)) })
    }

    private fun addLibrary(body: LinearLayout) {
        val all = when (section) {
            "Canlı TV" -> store.channels().filter { it.type == "live" }
            "Filmler" -> store.channels().filter { it.type == "movie" }
            "Diziler" -> store.channels().filter { it.type == "series" }
            "Favoriler" -> store.channels().filter { it.url in store.favorites() }
            "Geçmiş" -> store.history()
            else -> store.channels()
        }
        val filtered = all.filter { (query.isBlank() || it.name.contains(query, true) || it.group.contains(query, true)) && (activeGroup == "Tümü" || it.group == activeGroup) }
        if (section == "Ana Sayfa" || section == "Canlı TV" || section == "Filmler" || section == "Diziler") {
            val groups = listOf("Tümü") + all.map { it.group }.distinct().take(12)
            val chips = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            groups.forEach { group ->
                val chip = TextView(this).apply { text = group; textSize = 12f; setTextColor(if (activeGroup == group) white else muted); setPadding(dp(13), dp(8), dp(13), dp(8)); background = rounded(if (activeGroup == group) Color.rgb(53, 61, 87) else panel, 18); isFocusable = true; setOnClickListener { activeGroup = group; render() } }
                val lp = LinearLayout.LayoutParams(-2, -2); lp.marginEnd = dp(7); row.addView(chip, lp)
            }
            chips.addView(row); val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(14); body.addView(chips, lp)
        }
        val heading = when (section) { "Ana Sayfa" -> "Öne çıkanlar"; "Canlı TV" -> "Canlı yayınlar"; "Filmler" -> "Film kataloğu"; "Diziler" -> "Diziler"; "Favoriler" -> "Favorilerin"; "Geçmiş" -> "Son izlediklerin"; else -> "Kütüphanen" }
        body.addView(text(heading, 18, white, true).apply { setPadding(0, dp(2), 0, dp(10)) })
        if (filtered.isEmpty()) {
            val message = if (store.channels().isEmpty()) "Henüz içerik yok. Sağ üstten M3U listeni ekle veya dosya seç." else "Bu bölümde eşleşen içerik bulunamadı."
            body.addView(text(message, 14, muted, false).apply { setPadding(dp(14), dp(18), dp(14), dp(18)); background = rounded(panel, 14) })
            return
        }
        filtered.take(250).forEach { channel ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(13), dp(10), dp(10), dp(10)); background = rounded(panel, 14); isFocusable = true; isClickable = true; setOnClickListener { play(channel) } }
            val logo = TextView(this).apply { text = channel.name.take(1).uppercase(); textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(white); gravity = Gravity.CENTER; background = rounded(accent, 12) }
            row.addView(logo, LinearLayout.LayoutParams(dp(42), dp(42)))
            val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(8), 0) }
            details.addView(text(channel.name, 14, white, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            details.addView(text("${channel.group}  •  ${if (channel.type == "live") "CANLI" else if (channel.type == "movie") "FİLM" else "DİZİ"}", 10, muted, false).apply { setPadding(0, dp(4), 0, 0) })
            row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            val fav = TextView(this).apply { text = if (channel.url in store.favorites()) "♥" else "♡"; textSize = 23f; setTextColor(if (channel.url in store.favorites()) Color.rgb(255, 91, 131) else muted); gravity = Gravity.CENTER; isFocusable = true; setOnClickListener { store.toggleFavorite(channel.url); render() } }
            row.addView(fav, LinearLayout.LayoutParams(dp(42), dp(46)))
            val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(8); body.addView(row, lp)
        }
    }

    private fun renderContentOnly() { render() }

    private fun addSettings(body: LinearLayout) {
        body.addView(text("Ayarlar", 24, white, true).apply { setPadding(0, dp(12), 0, dp(8)) })
        body.addView(text("Kişisel yayın kaynakların cihazında saklanır. BAYIPTV herhangi bir yayın içeriği sağlamaz.", 13, muted, false).apply { setPadding(0, 0, 0, dp(16)) })
        settingRow(body, "İçerik kaynağı", store.source().ifBlank { "Henüz eklenmedi" }) { addSourceChooser() }
        settingRow(body, "Kanal sayısı", "${store.channels().size} içerik") {}
        settingRow(body, "Favoriler", "${store.favorites().size} kayıtlı") { section = "Favoriler"; render() }
        settingRow(body, "EPG / program rehberi", "XMLTV desteği sonraki geliştirme adımı") { info("EPG rehberi", "Bu sürüm M3U listelerini içe aktarır. EPG/XMLTV eşleştirme ve program rehberi sonraki geliştirme aşamasındadır.") }
        settingRow(body, "Ekran yansıtma", "Harici alıcı desteği sonraki geliştirme adımı") { info("Yayın aktarımı", "Chromecast/DLNA alıcı entegrasyonu henüz bu sürümde etkin değil.") }
        settingRow(body, "Kütüphaneyi temizle", "Kaydedilmiş liste ve geçmişi kaldır") { AlertDialog.Builder(this).setTitle("Kütüphane temizlensin mi?").setMessage("Kaydedilen kanal listesi, favoriler ve geçmiş silinir.").setNegativeButton("Vazgeç", null).setPositiveButton("Temizle") { _, _ -> store.saveChannels(emptyList(), ""); getSharedPreferences("bayiptv_library", MODE_PRIVATE).edit().clear().apply(); render() }.show() }
    }

    private fun settingRow(body: LinearLayout, title: String, subtitle: String, action: () -> Unit) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(15), dp(14), dp(15), dp(14)); background = rounded(panel, 14); isClickable = true; isFocusable = true; setOnClickListener { action() } }
        box.addView(text(title, 14, white, true)); box.addView(text(subtitle, 11, muted, false).apply { setPadding(0, dp(4), 0, 0) })
        val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(8); body.addView(box, lp)
    }

    private fun addSourceChooser() {
        val options = arrayOf("M3U bağlantısı ekle", "Xtream hesabı ekle", "M3U dosyası seç")
        AlertDialog.Builder(this).setTitle("İçerik kaynağı").setItems(options) { _, which -> when (which) { 0 -> urlDialog(); 1 -> xtreamDialog(); 2 -> chooseFile() } }.show()
    }

    private fun urlDialog() {
        val input = EditText(this).apply { hint = "https://.../playlist.m3u"; setTextColor(white); setHintTextColor(muted); inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI; setPadding(dp(12), dp(10), dp(12), dp(10)) }
        AlertDialog.Builder(this).setTitle("M3U bağlantısı").setMessage("Yalnızca kullanma hakkınız olan yayın listelerini ekleyin.").setView(input).setNegativeButton("İptal", null).setPositiveButton("Yükle", null).create().also { dialog ->
            dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { val value = input.text.toString().trim(); if (value.startsWith("https://") || value.startsWith("http://")) { dialog.dismiss(); download(value) } else input.error = "Geçerli bir http(s) adresi girin" } }
            dialog.show()
        }
    }

    private fun xtreamDialog() {
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(5), dp(20), 0) }
        fun field(hintText: String, type: Int): EditText = EditText(this).apply { hint = hintText; setTextColor(white); setHintTextColor(muted); inputType = type; singleLine = true }
        val host = field("Sunucu adresi (https://...) ", android.text.InputType.TYPE_TEXT_VARIATION_URI)
        val user = field("Kullanıcı adı", android.text.InputType.TYPE_CLASS_TEXT)
        val pass = field("Şifre", android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD)
        form.addView(host); form.addView(user); form.addView(pass)
        AlertDialog.Builder(this).setTitle("Xtream Codes hesabı").setMessage("Servis sağlayıcınızın verdiği bilgileri kullanın.").setView(form).setNegativeButton("İptal", null).setPositiveButton("Bağlan", null).create().also { dialog ->
            dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val base = host.text.toString().trim().trimEnd('/'); val u = user.text.toString().trim(); val p = pass.text.toString()
                if (!(base.startsWith("https://") || base.startsWith("http://")) || u.isBlank() || p.isBlank()) { host.error = "Sunucu, kullanıcı adı ve şifre gerekli"; return@setOnClickListener }
                val link = "$base/get.php?username=${URLEncoder.encode(u, "UTF-8")}&password=${URLEncoder.encode(p, "UTF-8")}&type=m3u_plus&output=ts"
                dialog.dismiss(); download(link)
            } }
            dialog.show()
        }
    }

    private fun chooseFile() { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, REQUEST_FILE) }

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_FILE && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            Thread {
                val result = runCatching { contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Dosya okunamadı") }
                runOnUiThread { result.onSuccess { importText(it, "Yerel M3U") }.onFailure { info("Dosya açılamadı", it.message ?: "Dosya okunamadı") } }
            }.start()
        }
    }

    private fun download(link: String) {
        if (busy) return
        busy = true
        Toast.makeText(this, "Liste yükleniyor…", Toast.LENGTH_SHORT).show()
        Thread {
            val result = runCatching {
                val connection = (URL(link).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 20000; instanceFollowRedirects = true; setRequestProperty("User-Agent", "BAYIPTV/1.1 Android") }
                try {
                    require(connection.responseCode in 200..299) { "Sunucu ${connection.responseCode} yanıtı verdi" }
                    connection.inputStream.bufferedReader().use { reader -> val out = StringBuilder(); val buffer = CharArray(8192); var count = 0; while (true) { val read = reader.read(buffer); if (read < 0) break; count += read; require(count <= MAX_PLAYLIST_CHARS) { "Liste dosyası çok büyük (en fazla 20 MB)" }; out.append(buffer, 0, read) }; out.toString() }
                } finally { connection.disconnect() }
            }
            runOnUiThread { busy = false; result.onSuccess { importText(it, link.substringBefore('?').substringAfterLast('/').ifBlank { "M3U Kaynağı" }) }.onFailure { info("Liste yüklenemedi", it.message ?: "Bağlantıyı kontrol edin") } }
        }.start()
    }

    private fun importText(text: String, source: String) {
        val parsed = M3uParser.parse(text)
        if (parsed.isEmpty()) { info("Liste tanınmadı", "Geçerli #EXTINF kayıtları ve http(s) yayın adresleri içeren bir M3U dosyası seçin."); return }
        store.saveChannels(parsed, source)
        section = "Ana Sayfa"; query = ""; activeGroup = "Tümü"
        render()
        Toast.makeText(this, "${parsed.size} içerik eklendi", Toast.LENGTH_LONG).show()
    }

    private fun play(channel: Channel) {
        store.addHistory(channel)
        startActivity(Intent(this, PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_URL, channel.url).putExtra(PlayerActivity.EXTRA_TITLE, channel.name))
    }

    private fun actionButton(label: String, action: () -> Unit): TextView = TextView(this).apply {
        text = label; textSize = 12f; setTextColor(white); gravity = Gravity.CENTER; setPadding(dp(14), dp(11), dp(14), dp(11)); background = rounded(accent, 18); isFocusable = true; isClickable = true; setOnClickListener { action() }
    }
    private fun text(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply { text = value; textSize = size.toFloat(); setTextColor(color); if (bold) setTypeface(null, Typeface.BOLD) }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun info(title: String, message: String) { AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("Tamam", null).show() }

    companion object { private const val REQUEST_FILE = 301; private const val MAX_PLAYLIST_CHARS = 20 * 1024 * 1024 }
}
