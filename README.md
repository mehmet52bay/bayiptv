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
