# BAYIPTV – PRD
## Problem statement
"Cimextv, iptvzo, promaxtv örnek alınarak daha gelişmiş bir IPTV APK uygulaması; GitHub'a yüklenecek şekilde; adı BAYIPTV."
User choices: Xtream + M3U + activation code; phone/tablet/Android TV; Live/Movies/Series, favorites + resume, EPG, multi-profile + parental lock, multi-screen; TR + EN. APK delivery question skipped -> GitHub Actions build.

## Architecture
Native Android (Kotlin, programmatic Views, no backend). AGP 8.1.1, Kotlin 1.9.0, Gradle 8.2, minSdk 21, target 34.
Media3 1.2.1 (exoplayer, hls, ui), RecyclerView, Coil 2.5, security-crypto. Package com.bayiptv.app.
Data: Store (encrypted prefs + lib_<id>.tsv), Session (in-memory), Epg (XMLTV, cache 6h), XtreamApi (streaming JSON), M3uParser.
CI: .github/workflows/build.yml builds APK, uploads artifact + release. Optional signing via BAYIPTV_KEYSTORE_* secrets; activation endpoint via repo variable BAYIPTV_ACTIVATION_URL.

## Implemented (2026-12)
- Rewrote app v2.0.0: onboarding, home, live/movies/series, favorites, settings, player, multi-screen, EPG, profiles, PIN lock, TR/EN, TV launcher.
- Fixed CI workflow that overwrote sources with a stub and auto-committed on every push.
- Robolectric smoke tests (5) pass; debug APK builds.

## Not verified / limits
- Not run on a real device/emulator; real stream playback, real Xtream server and real XMLTV untested.
- Activation code: client only; no server in repo.
- Local build env notes: host is aarch64 -> aapt2 via qemu wrapper (-Pandroid.aapt2FromMavenOverride=/opt/aapt/aapt2), SDK in /opt/android (not persistent).

## Backlog
P1: activation code server/admin panel; full EPG grid; catch-up/timeshift
P2: Chromecast, external player, downloadable subtitles, recordings, themes
