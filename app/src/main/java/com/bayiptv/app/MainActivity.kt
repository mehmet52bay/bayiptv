package com.bayiptv.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import android.widget.Toast
import com.bayiptv.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Uygulama açılış mesajı
        Toast.makeText(this, "BAYIPTV Premium'a Hoş Geldiniz!", Toast.LENGTH_LONG).show()

        // --- ANA MENÜ TIKLAMALARI ---
        binding.bannerCard.setOnClickListener {
            showToast("Premium IPTV İçeriğine Yönlendiriliyorsunuz...")
        }
        binding.menuCanliTV.setOnClickListener { showToast("Canlı TV Menüsü Açılıyor...") }
        binding.menuFilmler.setOnClickListener { showToast("Filmler Menüsü Açılıyor...") }
        binding.menuDiziler.setOnClickListener { showToast("Diziler Menüsü Açılıyor...") }
        binding.menuFavoriler.setOnClickListener { showToast("Favoriler Menüsü Açılıyor...") }
        binding.menuGecmis.setOnClickListener { showToast("İzleme Geçmişi Açılıyor...") }
        binding.menuKatalog.setOnClickListener { showToast("Katalog Menüsü Açılıyor...") }
        binding.btnFilmKatalogu.setOnClickListener { showToast("Film Kataloğu ve EPG Yükleniyor...") }

        // --- ALT MENÜ TIKLAMALARI ---
        binding.navAnaSayfa.setOnClickListener { showToast("Zaten Ana Sayfadasınız.") }
        binding.navCanliTV.setOnClickListener { showToast("Alt Menü: Canlı TV'ye geçiliyor...") }
        binding.navKatalog.setOnClickListener { showToast("Alt Menü: Katalog'a geçiliyor...") }
        binding.navAyarlar.setOnClickListener { showToast("Alt Menü: Ayarlar Açılıyor...") }
    }

    // Kısa mesaj gösterme yardımcı fonksiyonu
    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
