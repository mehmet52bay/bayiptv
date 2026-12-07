# BAYIPTV

BAYIPTV, telefon, tablet ve Android TV için bir IPTV **oynatıcısıdır**. Kanal veya içerik sağlamaz; kullanıcı yalnızca kullanma hakkı olan kendi listesini ekler.

## Özellikler
- **Kaynak ekleme:** Xtream Codes girişi, M3U bağlantısı, cihazdaki M3U dosyası, aktivasyon kodu
- **Canlı TV / Filmler / Diziler:** kategoriler, arama, afiş ve logo görselleri, Xtream dizilerinde sezon/bölüm listesi
- **Yayın akışı (EPG):** XMLTV; listede "şimdi" bilgisi ve ilerleme çubuğu, oynatıcıda şimdi/sonraki, tüm kanallar için 24 saatlik saat çizelgeli **Yayın Rehberi**
- **Favoriler ve izlemeye devam et:** film/dizilerde kaldığın yerden devam
- **Çoklu profil:** birden fazla liste, profil değiştirme, yenileme, silme
- **Ebeveyn kilidi:** PIN ile seçilen kategorileri gizleme
- **Çoklu ekran:** aynı anda 2 veya 4 kanal
- **Oynatıcı:** Media3/ExoPlayer (HLS dahil), ses/altyazı seçimi, görüntü oranı, kumandayla kanal değiştirme
- **Android TV:** ana ekran (leanback) simgesi ve kumanda ile gezinme
- **Dil:** Türkçe ve İngilizce (cihaz diline göre)

Giriş bilgileri cihazda şifreli olarak saklanır.

## APK alma (GitHub)
`main` dalına her gönderimde GitHub Actions APK'yı derler:
- **Actions → son çalışma → Artifacts → BAYIPTV-APK**, veya
- **Releases** sayfasındaki `BAYIPTV.apk`

İmza anahtarı tanımlanmadığında APK her derlemede farklı bir geçici anahtarla imzalanır; bu durumda yeni sürümü kurmadan önce eskisini kaldırmak gerekir. Güncellemelerin üzerine kurulabilmesi için depo ayarlarına şu **Secrets** eklenir:
`BAYIPTV_KEYSTORE_BASE64`, `BAYIPTV_KEYSTORE_PASSWORD`, `BAYIPTV_KEY_ALIAS`, `BAYIPTV_KEY_PASSWORD`

## Aktivasyon kodu ve yönetim paneli
`backend/` ve `frontend/` klasörleri web tabanlı yönetim panelidir (Google ile giriş; yalnızca yönetici hesabı erişir). Panelde her kod için müşteri notu, Xtream bilgisi veya M3U bağlantısı, bitiş tarihi ve cihaz sınırı belirlenir; kod durdurulabilir, cihazları sıfırlanabilir, silinebilir.

Uygulamanın kodu sorabilmesi için panelin yayındaki adresi GitHub depo ayarlarında **Variables → `BAYIPTV_ACTIVATION_URL`** olarak tanımlanır (panelin üstünde gösterilen `…/api/activate` adresi). Tanımlı değilse uygulama bu seçenekte bilgi mesajı gösterir.

Uygulamanın isteği: `GET {BAYIPTV_ACTIVATION_URL}?code=KOD&device=CIHAZ` → 200 (liste bilgisi), 404 geçersiz, 410 süresi dolmuş, 423 durdurulmuş, 409 cihaz sınırı.

## Yerelde derleme
JDK 17 ve Android SDK (platform 34) gerekir.
```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # testler
```

## Yapı
`app/src/main/java/com/bayiptv/app/`
- `MainActivity`, `HomeScreen`, `LibraryScreen`, `SettingsScreen` – ekranlar
- `PlayerActivity`, `MultiViewActivity` – oynatma
- `Sources` – kaynak ekleme ve içe aktarma · `M3uParser`, `XtreamApi`, `Epg`, `Net` – veri
- `Store` – profiller, kütüphane, favoriler, geçmiş, PIN · `Ui`, `ItemAdapter` – arayüz yardımcıları
