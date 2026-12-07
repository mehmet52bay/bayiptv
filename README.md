# BAYIPTV

BAYIPTV is an Android IPTV client for playlists and streams that the user is authorized to access. It does not provide channels or copyrighted media.

## Current implementation
- Dark, TV-friendly responsive layout with focusable navigation and a clear visual hierarchy.
- Import M3U playlists from an HTTP(S) URL, a local document, or Xtream Codes login details (M3U endpoint).
- M3U metadata parsing for channel name, group, logo URL and EPG id; live/movie/series grouping heuristics.
- Search, group filters, favorites, recently played history and locally persisted library.
- Media3/ExoPlayer playback with standard playback controls.
- Playlist download size limit and network timeouts.

## Build
Open the project in Android Studio with JDK 17 and run the `app` configuration. Internet access is used only to fetch the playlist and the stream selected by the user.

## Known next steps
The first playable client milestone does not yet include XMLTV/EPG schedule rendering, Xtream VOD/category API synchronization, Chromecast/DLNA discovery, subtitle/audio track settings, or automated UI/device testing. These require follow-up implementation and supported devices/services. IPTV providers and playlist formats vary; only use sources for which you have permission.

Proje genelini incele: bayiptv-compose uygulamasının amacı, özellikleri, mimarisi ve teknolojileri özetlenecek.
Kurulum talimatlarını yaz: Gereksinimler, JDK sürümü, Android SDK, Gradle ve bağımlılıklar belirlenecek.
Çalıştırma adımlarını ekle: Android Studio veya terminal üzerinden derleme ve çalıştırma komutları yazılacak.
Özellikleri listele: IPTV desteği, oynatma, kanal yönetimi ve kullanıcı arayüzü özellikleri madde madde eklenebilir.
Proje yapısını anlat: Ana paketler, klasörler ve önemli dosyaların görevleri açıklanacak.
Yapılandırma bölümünü oluştur: API, kanal listesi, yapılandırma dosyaları veya ortam değişkenleri gibi ayarlar belirlenecek.
Teknoloji listesini ekle: Java, Kotlin, Jetpack Compose, Gradle ve kullanılan önemli kütüphaneler yazılacak.
Ekran görüntülerini ekle: Uygulamanın ana ekranları ve özellikleri gösterilecek görseller hazırlanacak.
Test talimatlarını yaz: Birim ve arayüz testlerinin çalıştırma komutları eklenebilir.
Katkıda bulunma bölümünü ekle: Fork, dal oluşturma, commit ve pull request adımları yazılacak.
Lisans ve iletişim bilgilerini ekle: Lisans türü ve proje sahibi/iletişim bağlantıları belirtilecek.
README’yi gözden geçir: Yazım hataları, bozuk bağlantılar, güncel komutlar ve biçimlendirme kontrol edilecek.
