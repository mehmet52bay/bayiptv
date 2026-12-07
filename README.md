# BAYIPTV

BAYIPTV, telefon, tablet ve Android TV için bir IPTV **oynatıcısıdır**. Kanal veya içerik sağlamaz; kullanıcı yalnızca kullanma hakkı olan kendi listesini ekler.

## Özellikler
- **Kaynak ekleme:** Xtream Codes girişi, M3U bağlantısı, cihazdaki M3U dosyası, aktivasyon kodu
- **Canlı TV / Filmler / Diziler:** kategoriler, arama, afiş ve logo görselleri, Xtream dizilerinde sezon/bölüm listesi
- **Yayın akışı (EPG):** XMLTV; listede "şimdi" bilgisi ve ilerleme çubuğu, oynatıcıda şimdi/sonraki, kanal için akış listesi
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

## Aktivasyon kodu
Uygulama, kodu sizin yönettiğiniz bir HTTPS adresine sorar. Adres, depo ayarlarında **Variables → `BAYIPTV_ACTIVATION_URL`** olarak tanımlanır (tanımlı değilse uygulama bu seçenekte bilgi mesajı gösterir). Bu depoda sunucu yoktur.

İstek: `GET {BAYIPTV_ACTIVATION_URL}?code=KOD`

Yanıt (JSON), ikisinden biri:
```json
{"name": "Profil adı", "type": "xtream", "host": "http://sunucu:port", "username": "...", "password": "..."}
```
```json
{"name": "Profil adı", "type": "m3u", "url": "http://.../liste.m3u", "epg": "http://.../epg.xml"}
```
Geçersiz kodda 2xx dışı bir durum kodu döndürün.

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
