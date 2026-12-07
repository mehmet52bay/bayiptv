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
Panel iki parçadır:
- `frontend/` – panel sayfası. GitHub Pages'te yayınlanır: `https://KULLANICI.github.io/DEPO-ADI/`
- `backend/` – panelin sunucusu (kodları saklar, girişi denetler, uygulamaya yanıt verir). GitHub'da çalışamaz; kendi barındırma hesabınıza kurulur.

Panelde her kod için müşteri notu, Xtream bilgisi veya M3U bağlantısı, bitiş tarihi ve cihaz sınırı belirlenir; kod durdurulabilir, cihazları sıfırlanabilir, silinebilir, kullanım geçmişi görülür.

### 1. Sunucuyu kurun (`backend/`)
Gerekenler: Docker çalıştırabilen bir barındırma (HTTPS adresiyle), bir MongoDB veritabanı (ör. MongoDB Atlas) ve kendi Clerk hesabınız (clerk.com – giriş için; Google girişini açın).

`backend/.env.example` dosyasındaki değerleri barındırma hesabınızda ortam değişkeni olarak tanımlayın:

| Değişken | Değer |
|---|---|
| `MONGO_URL`, `DB_NAME` | veritabanı adresi ve adı |
| `CORS_ORIGINS` | `https://KULLANICI.github.io` |
| `ADMIN_EMAIL` | panele yönetici olarak girecek Google adresi |
| `CLERK_PUBLISHABLE_KEY`, `CLERK_SECRET_KEY` | kendi Clerk uygulamanızın anahtarları |

Sonra `backend/Dockerfile` ile derleyip çalıştırın (`PORT` değişkenindeki portu dinler). Docker'sız: `pip install -r requirements-selfhost.txt && uvicorn server:app --host 0.0.0.0 --port 8001`.

Clerk notu: geliştirme anahtarları (`pk_test_…`) her adreste çalışır. Canlı anahtar (`pk_live_…`) kullanırsanız Clerk kendi alan adınızı ister; giriş istekleri sunucunuzdaki `/api/__clerk` üzerinden geçer (Clerk panelinde proxy adresi olarak tanımlayın) ya da `CLERK_PROXY=off` ile kapatılır.

### 2. GitHub ayarları
- **Settings → Secrets and variables → Actions → Variables → `BAYIPTV_PANEL_API`** = sunucunuzun adresi (ör. `https://panel-sunucunuz.com`)
- **Settings → Pages → Source → GitHub Actions**
- Adreste `bayiptv` görünmesi için deponun adı `bayiptv` olmalıdır (**Settings → Repository name**); panel `https://KULLANICI.github.io/bayiptv/` adresinde açılır.

`main` dalına gönderimde `Publish BAYIPTV Panel` iş akışı sayfayı yayınlar; `Build BAYIPTV APK` iş akışı da aynı değişkenden uygulamanın aktivasyon adresini (`…/api/activate`) alır. Farklı bir adres için `BAYIPTV_ACTIVATION_URL` değişkeni tanımlanabilir.

Uygulamanın isteği: `GET {sunucu}/api/activate?code=KOD&device=CIHAZ&model=MODEL` → 200 (liste bilgisi), 404 geçersiz, 410 süresi dolmuş, 423 durdurulmuş, 409 cihaz sınırı, 429 çok fazla deneme.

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
