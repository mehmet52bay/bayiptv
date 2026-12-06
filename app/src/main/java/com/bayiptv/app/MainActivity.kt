package com.bayiptv.app

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * BAYIPTV's original, responsive home screen. The catalog shown here is sample UI content;
 * playback requires a user-provided, legally authorized playlist and player integration.
 */
class MainActivity : AppCompatActivity() {
    private val backgroundColor = Color.rgb(10, 13, 22)
    private val surfaceColor = Color.rgb(20, 25, 38)
    private val mutedColor = Color.rgb(155, 164, 182)
    private val accentColor = Color.rgb(119, 92, 255)
    private lateinit var contentColumn: LinearLayout
    private lateinit var channelRow: LinearLayout
    private lateinit var searchField: EditText
    private var selectedCategory = "Tümü"
    private var query = ""

    private data class Channel(val name: String, val category: String, val detail: String, val icon: String)

    private val channels = listOf(
        Channel("Günün özeti", "Öne çıkan", "Haberler · 12 dk", "✦"),
        Channel("Doğa: Yaşam", "Belgesel", "Belgesel · 48 dk", "🌿"),
        Channel("Akşam sineması", "Film", "Film · 1 sa 52 dk", "▶"),
        Channel("Hafta sonu", "Spor", "Spor · Canlı yayın rehberi", "⚽"),
        Channel("Yeni bölüm", "Dizi", "Dizi · 44 dk", "▤")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        window.decorView.systemUiVisibility = 0
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        contentColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(24))
        }
        scroll.addView(contentColumn)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        buildHeader()
        buildHero()
        addSectionTitle("Kategoriler", "Kendi listeni keşfet")
        buildCategories()
        addSectionTitle("Senin için", "Örnek katalog · oynatma listeni ekle")
        channelRow = horizontalRow().also { contentColumn.addView(it) }
        renderChannels()
        buildQuickLinks()
        buildFooterNote()
        root.addView(buildBottomBar(), LinearLayout.LayoutParams(-1, dp(68)))
        setContentView(root)
    }

    private fun buildHeader() {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("BAYIPTV", 21, Color.WHITE, true))
        brand.addView(label("EĞLENCE MERKEZİN", 9, mutedColor, true).apply { letterSpacing = .16f })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val profile = textPill("MB", Color.WHITE, surfaceColor).apply {
            gravity = Gravity.CENTER
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { toast("Profil ve uygulama tercihleri") }
        }
        header.addView(profile, LinearLayout.LayoutParams(dp(42), dp(42)))
        contentColumn.addView(header)

        searchField = EditText(this).apply {
            hint = "Film, dizi veya kategori ara"
            setHintTextColor(mutedColor)
            setTextColor(Color.WHITE)
            textSize = 14f
            singleLine = true
            setPadding(dp(16), 0, dp(16), 0)
            background = rounded(surfaceColor, 14)
            compoundDrawablePadding = dp(10)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    query = s?.toString()?.trim().orEmpty()
                    renderChannels()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        contentColumn.addView(searchField, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(20) })
    }

    private fun buildHero() {
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            setPadding(dp(20), dp(22), dp(20), dp(20))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(59, 51, 125), Color.rgb(26, 34, 65), Color.rgb(22, 27, 42))
            ).apply { cornerRadius = dp(22).toFloat() }
        }
        val badge = textPill("BAYIPTV  ·  KEŞFET", Color.rgb(222, 216, 255), Color.rgb(74, 62, 145))
        hero.addView(badge, LinearLayout.LayoutParams(-2, dp(30)))
        hero.addView(label("Ekranında\nher zaman yeni bir şey.", 27, Color.WHITE, true).apply {
            setLineSpacing(dp(2).toFloat(), 1f)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        hero.addView(label("Canlı yayın rehberi, film ve dizi listelerin tek yerde.", 13, Color.rgb(210, 213, 230), false),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        val action = textPill("  Listeni keşfet   →  ", Color.WHITE, accentColor).apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setOnClickListener { scrollToCatalog() }
        }
        hero.addView(action, LinearLayout.LayoutParams(-2, dp(46)).apply { topMargin = dp(20) })
        contentColumn.addView(hero, LinearLayout.LayoutParams(-1, dp(268)).apply { topMargin = dp(24) })
    }

    private fun buildCategories() {
        val row = horizontalRow()
        listOf("Tümü", "Canlı TV", "Filmler", "Diziler", "Belgesel", "Spor").forEach { category ->
            val chip = textPill(category, if (category == selectedCategory) Color.WHITE else mutedColor,
                if (category == selectedCategory) accentColor else surfaceColor).apply {
                textSize = 13f
                gravity = Gravity.CENTER
                setOnClickListener {
                    selectedCategory = category
                    buildScreen()
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(-2, dp(40)).apply { rightMargin = dp(9) })
        }
        contentColumn.addView(row)
    }

    private fun buildQuickLinks() {
        addSectionTitle("Hızlı erişim", "İzleme deneyimini düzenle")
        val row = horizontalRow()
        listOf("♡" to "Favoriler", "◷" to "Son izlenenler", "＋" to "Liste ekle").forEach { (icon, title) ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = rounded(surfaceColor, 16)
                setPadding(dp(8), dp(14), dp(8), dp(14))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    toast(if (title == "Liste ekle") "M3U / Xtream Codes bağlantısı için entegrasyon gerekli" else "$title listen henüz boş")
                }
            }
            item.addView(label(icon, 23, Color.rgb(190, 179, 255), true))
            item.addView(label(title, 12, Color.WHITE, true).apply { gravity = Gravity.CENTER },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            row.addView(item, LinearLayout.LayoutParams(0, dp(96), 1f).apply { rightMargin = dp(10) })
        }
        contentColumn.addView(row)
    }

    private fun buildFooterNote() {
        contentColumn.addView(label(
            "Bu ekran örnek katalog içeriği gösterir. Yayınlar dahil değildir; yalnızca erişim iznine sahip olduğun kaynakları ekle.",
            11, mutedColor, false
        ).apply { setLineSpacing(dp(3).toFloat(), 1f) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })
    }

    private fun buildBottomBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(16, 20, 31))
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        listOf("⌂" to "Ana sayfa", "▣" to "Canlı", "▤" to "Katalog", "⚙" to "Ayarlar").forEachIndexed { index, pair ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setOnClickListener {
                    when (index) {
                        0 -> toast("Ana sayfadasın")
                        1 -> { selectedCategory = "Canlı TV"; buildScreen() }
                        2 -> scrollToCatalog()
                        else -> toast("Ayarlar: tema, dil ve oynatıcı tercihleri")
                    }
                }
            }
            item.addView(label(pair.first, 20, if (index == 0) Color.rgb(174, 157, 255) else mutedColor, true))
            item.addView(label(pair.second, 10, if (index == 0) Color.WHITE else mutedColor, index == 0))
            bar.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
        }
        return bar
    }

    private fun addSectionTitle(title: String, subtitle: String) {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(22), 0, dp(12))
        }
        block.addView(label(title, 18, Color.WHITE, true))
        block.addView(label(subtitle, 12, mutedColor, false).apply { setPadding(0, dp(3), 0, 0) })
        contentColumn.addView(block)
    }

    private fun renderChannels() {
        if (!::channelRow.isInitialized) return
        channelRow.removeAllViews()
        val visible = channels.filter { channel ->
            val matchesCategory = selectedCategory == "Tümü" || selectedCategory == "Canlı TV" ||
                channel.category.equals(selectedCategory.removeSuffix("ler").removeSuffix("ler"), true) ||
                (selectedCategory == "Filmler" && channel.category == "Film") ||
                (selectedCategory == "Diziler" && channel.category == "Dizi") ||
                (selectedCategory == "Belgesel" && channel.category == "Belgesel") ||
                (selectedCategory == "Spor" && channel.category == "Spor")
            val matchesQuery = query.isBlank() || "${channel.name} ${channel.category} ${channel.detail}".contains(query, true)
            matchesCategory && matchesQuery
        }
        if (visible.isEmpty()) {
            channelRow.addView(label("Sonuç bulunamadı. Aramanı veya kategoriyi değiştir.", 13, mutedColor, false))
            return
        }
        visible.forEachIndexed { index, channel ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = rounded(surfaceColor, 18)
                isClickable = true
                isFocusable = true
                setOnClickListener { toast("${channel.name}: örnek kart. İçeriği oynatmak için kendi kaynak listen gerekir.") }
            }
            val art = TextView(this).apply {
                text = channel.icon
                textSize = 28f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(if (index % 2 == 0) Color.rgb(92, 74, 174) else Color.rgb(38, 104, 119), surfaceColor)
                ).apply { cornerRadius = dp(13).toFloat() }
            }
            tile.addView(art, LinearLayout.LayoutParams(-1, dp(94)))
            tile.addView(label(channel.category.uppercase(), 9, Color.rgb(180, 166, 255), true),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
            tile.addView(label(channel.name, 15, Color.WHITE, true),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
            tile.addView(label(channel.detail, 11, mutedColor, false),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
            channelRow.addView(tile, LinearLayout.LayoutParams(dp(194), dp(204)).apply { rightMargin = dp(12) })
        }
    }

    private fun horizontalRow() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    private fun scrollToCatalog() {
        contentColumn.smoothScrollTo(0, channelRow.top)
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun textPill(text: String, textColor: Int, color: Int) = TextView(this).apply {
        this.text = text
        setTextColor(textColor)
        textSize = 11f
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(13), 0, dp(13), 0)
        background = rounded(color, 50)
        isClickable = true
        isFocusable = true
    }

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
