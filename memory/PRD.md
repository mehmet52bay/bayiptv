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

## Added (2026-12, iteration 2)
- Admin panel (web): /app/backend (FastAPI + MongoDB `codes`, `users`), /app/frontend (React + Vite on port 3000, plain CSS). Clerk (Google only), roles admin/member, ADMIN_EMAIL=mehmet52bay@gmail.com. Users page at /users.
- Codes: note, Xtream or M3U, expiry date, device limit (+reset), stop/reopen, soft delete. Public `GET /api/activate?code=&device=` -> 200 / 404 invalid / 410 expired / 423 disabled / 409 device limit / 429 throttled (20/min per IP).
- Android: full TV guide grid (GuideScreen, 24h timeline, sticky channel column, now-line, category filter), device id sent with activation, specific activation error messages.
- Verified: backend/tests/panel_check.py 27/27; panel UI flow by screenshot (create, search, toggle, users); Android build + 32 Robolectric tests.
- Not verified: real Google sign-in as mehmet52bay@gmail.com; Android app against the panel on a real device; guide grid with real XMLTV / on a TV remote.
- Env notes: Android SDK now in /root/android, aapt2 wrapper /root/aapt/aapt2 (`-Pandroid.aapt2FromMavenOverride=/root/aapt/aapt2`). /tmp is not reliable between tool calls.

## Backlog
P1: publish panel, set GitHub variable BAYIPTV_ACTIVATION_URL=<live url>/api/activate; catch-up/timeshift; channel preview
P2: bulk code creation/export, per-code usage history, Chromecast, themes

## Added (2026-12, iteration 3) – code usage history
- Backend: each /api/activate call is logged in `code_events` (ok / device_limit / expired / disabled, device id, model, IP; TTL 180 days). Codes carry last_used_at, blocked_count, last_blocked_at; devices carry model, ip, count. `GET /api/codes/{id}/usage` (admin) returns last 100 events. Reset devices also clears blocked counter.
- Panel: "Son kullanım" column with warning badge for rejected attempts; usage modal (devices + recent events).
- Android: sends `&model=` (manufacturer + model) with activation.
- Verified: backend/tests/panel_check.py (34 checks, cleans up after itself, leaves test users as member); UI by screenshot; Android build + 32 tests. Real user mehmet52bay@gmail.com signed in on preview and is admin.
- Note: panel_check.py makes >20 activate calls per two runs -> wait 60s between runs (throttle).

## Added (2026-12, iteration 4) – panel page on GitHub Pages, server self-hosted (user choice)
- frontend: Vite `base` from PANEL_BASE, router basename + Clerk paths use BASE, absolute Clerk proxy URL. `.github/workflows/panel.yml` builds and deploys to GitHub Pages (needs repo variable BAYIPTV_PANEL_API = https server URL, Pages source = GitHub Actions; copies index.html to 404.html for deep links).
- build.yml: activation URL falls back to `${BAYIPTV_PANEL_API}/api/activate`.
- backend: Dockerfile, requirements-selfhost.txt, .env.example; clerk_auth.py honours CLERK_PROXY=off.
- Verified: subpath build served like Pages (/bayiptv/, 404 fallback) on another origin against preview backend: redirect to sign-in, ticket sign-in, codes, users, deep-link reload. Backend boots from requirements-selfhost.txt in a clean venv. Preview (base "/") unchanged.
- NOT verified: real GitHub Pages deploy, Docker image build, user's own Clerk account/keys, own hosting. Emergent-managed login does not carry over to self-hosting.
- User wants "bayiptv" in URL -> repo must be renamed to `bayiptv` (currently bayiptv-compose).

## Fixed (2026-12, iteration 5) – code review findings
- Panel freeze: Clerk e-mail lookup now runs in threadpool; failure -> 503 with retry button in panel.
- EPG: loads run serially on a dedicated single thread (Bg.slow) -> no shared date-parser/cache race, and no longer blocks playlist/episode loading.
- Search: libraries >= 5000 items filter in background with 250 ms debounce.
- App shows "too many attempts" on HTTP 429.
- Verified: Android build + 33 Robolectric tests (new large-library search test), panel_check.py all pass. Not verified: real device; forced Clerk outage (503 path not exercised).
- Still open (low): in-memory throttle per process; panel list capped at 5000 codes / 100 events.
