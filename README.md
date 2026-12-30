## Version 3.26 (2026-12-20)
- R8 is on for release (`isMinifyEnabled` + `isShrinkResources`, new `app/proguard-rules.pro`): DEX 55.7 MB -> 4.73 MB, `app-release.aab` 8.6 MB, 0% obfuscation -> renamed classes, R8 metadata present (`mapping.txt`). Keep rules: `@JavascriptInterface` methods of the Google Sign-In bridge, `RadioService`; the `DynamicsProcessing` reflection targets framework classes.
- App Links: `android:autoVerify="true"` on the `lradio.in/new/index.php` intent filter + `server/.well-known/assetlinks.json` (release key `A3:34:32:B6:…:84:DC`, debug key `99:AB:DA:…:5B:0D`) and `server/.well-known/.htaccess` (`RewriteEngine Off`, `ForceType application/json`) to be uploaded to `https://lradio.in/.well-known/assetlinks.json`; add the Play **app signing key** SHA-256 there as well if Play App Signing uses a Google-generated key.
- Play warning for version code 16 ("App Bundle содержит нативный код… загрузите файл с отладочными символами"): the only `.so` is `androidx.graphics:graphics-path:1.0.1` (`libandroidx.graphics.path.so`, Compose UI dependency) and it ships already stripped, so no debug symbols can be extracted. `ndk { debugSymbolLevel = "FULL" }` added and `ndkVersion = "29.0.14206865"` pinned (AGP's default pointed at a half-installed NDK 25.1 and warned "Unable to strip library … missing strip tool"); the message is advisory and does not block publishing.
- Version 3.26 (`versionCode 16`, `versionName 1.2.4`).

## Version 3.44 (2026-12-30)
- Mixshow page: fixed mojibake — broadcast day/time now prints `Monday · 21:00` (was `Monday Â· 21:00`), the header shows the arrow **icon** instead of `â† Back`, `Loading…` fixed.
- Chat: invalid-country flag skip compared with the proper emoji escape.
- `PageBackgroundBrush` extracted and used by every page with its own background (root, mixshow, Chat, Battle, Admin) — the mixshow page no longer starts brighter than the player bar above.
- Version bumped to 3.44 (`versionCode 34`, `versionName` 1.3.12).

## Version 3.43 (2026-12-30)
- Fixed the step between the player bar and the page: the root background gradient now starts with the player bar's bottom colour (`#7A0D0D`) and eases down to `#0B0B0B`; the ambient glow/particles fade in from the top edge (96 dp DstIn mask) so the top blob no longer starts abruptly under the bar.
- Version bumped to 3.43 (`versionCode 33`, `versionName` 1.3.11).

## Version 3.42 (2026-12-30)
- Stability/load check on a Galaxy S23 FE: no crashes or ANRs across the main screens; 203 MB PSS on Main, ~281 MB after a full tour; idle redraw was 60 fps (~1 CPU core) because of six always-on infinite transitions.
- Load fix: one shared 15 fps slow clock (`LocalSlowClock`, `State<Long>` read inside the draw lambdas) for the ambient backdrop, weather header and weather glyph; the "live" dot and the equaliser bars idle too. Idle redraw 60 fps → ~15-26 fps.
- Version bumped to 3.42 (`versionCode 32`, `versionName` 1.3.10).

## Version 3.41 (2026-12-30)
- **Resident DJ (level 2)** panel like the site (`resident_tools.php`): menu/account entry "Resident DJ" + "Listeners"; tabs My Mixshows (description `update_description` + logo `show_logo`), Upload Mix (1 MB chunked mp3 upload → `mix_apply`, mixes list with Edit/Delete), Comments (`comments_api.php?admin=1`, own episodes only), Listeners (`admin_stats.php`).
- Admin → Users → **Resident DJ mixshows**: bind Air Schedule shows to a level-2 account (`update_user {shows:[...]}`), as the site's checkbox fieldset.
- New-comments badge on the "Resident DJ" menu item (`section=notify`, 60 s polling, `mark_seen` on open).
- Version bumped to 3.41 (`versionCode 31`, `versionName` 1.3.9).

## Version 3.40 (2026-12-29)
- Night darkening by time of day now applies to **every** page: the app root background carries `Modifier.nightVeil()` (Main, Mix Shows, Playlists, About, Sign in...), Battle / Chat got the veil on their own gradients, Privacy policy's nested Scaffold is transparent, and the splash background is veiled too.
- The **player** follows the cycle: `TopPlayerBar` and the EQ / volume panel use the site's night wash (`rgba(5,8,16,.58)` at `--night`, new `Modifier.nightWash()`), so the red bar keeps its colour and only dims.
- Version bumped to 3.40 (`versionCode 30`, `versionName` 1.3.8).

## Version 3.39 (2026-12-29)
- Night veil by time of day exactly like the site (`.night-veil` gradient + warm glows, `Modifier.nightVeil()` for screens with their own background: Top 40, mixshow, Admin).
- Podcast list styled like Top 40 (rounded rows, cover thumbnail + rank badge, `MIXSHOW · likes`, `⋮`, no upload dates).
- Mix page: full 220 dp square cover, arrow back icon, mix length read from the mp3 (shown before Play), share opens the site-like share preview card (landscape/story + copy link).
- Comments restyled: `LUGA RADIO COMMUNITY` eyebrow, heading + counter, avatar circles, rounded composer with send icon.
- Version bumped to 3.39 (`versionCode 29`, `versionName` 1.3.7).

## Version 3.38 (2026-12-29)
- Podcast mix player matches the site's episode page / "Now playing" card: cover, NOW PLAYING eyebrow, DJ + show, icon actions (play/pause, ♡ like, ＋ add to MixShows, download), times, **Waves signature** seek bar with pinch-zoom and mix **comments** (`comments_api.php?t=<mix file>`, same key as the site).
- Removed the "N archived mixes hidden" note from the Podcast page and the mixshow page (archived mixes stay hidden, they just are not counted in the UI).
- Mix playback fix: `RadioService.mixShowEpisodeMediaId()` media id for mix items, `onAddMediaItems` keeps client items that have a URI, and the players no longer `stop()` + `clearMediaItems()` (which triggered media resumption → the live stream replaced the mix).
- Version bumped to 3.38 (`versionCode 28`, `versionName` 1.3.6).

## Version 3.37 (2026-12-29)
- Admin panel matches the site's "My Account" user bar: grouped pills/dropdowns **Messaging** (Chat, Comments, Mailing), **Audio Base** (Track base, Upload tracks, Update Base, Track covers, Cover proposals, Auto-find covers, Update podcast) and **Status** (Listeners, Live counter, IP, Server) plus the standalone **Upload Mix** pill.
- New admin sections: **Upload Mix** (opens the mix submission form), **Upload tracks** (`section=track_upload` + `action=track_upload_save` mp3 upload with style chips) and **Server** (`listeners_sampler.php`).
- `AdminApi` now uses the root `admin_tools.php` (`useRoot = true`) like the site - `/new/admin_tools.php` is older and answers `unknown_section` for `track_upload`.
- Version bumped to 3.37 (`versionCode 27`, `versionName` 1.3.5).

## Version 3.36 (2026-12-29)
- "Resident DJ" == "Pro" (level 2): no extra level — `UserLevels` has the site's three levels (0 User, 1 Admin, 2 Pro/Resident DJ); admin picker shows User / Admin / Resident DJ (value 2), account page role and users-list suffix follow the same map.
- Version bumped to 3.36 (`versionCode 26`, `versionName` 1.3.4).

## Version 3.35 (2026-12-29)
- "Resident DJ" access level (3) like the site: `auth/UserLevels.kt` (0 User, 1 Admin, 2 Pro, 3 Resident DJ); 4 chips in the admin user dialog, `(resident dj)` suffix in the users list, "Role: …" line on the account page, level refreshed from the site DB on every account visit (no re-login needed), unknown/missing level defaults to User. Test `UserLevelsTest`.
- Version bumped to 3.35 (`versionCode 25`, `versionName` 1.3.3).

## Version 3.34 (2026-12-29)
- Cover priority: site cover database (`track_covers.php`, 747 covers) FIRST → internet (show covers → iTunes → Deezer) → placeholder (station logo). All lookups (Main, Top 40, My Playlists, car/RadioService) now go through `CoverRepository`; Deezer added as a second online source. New instrumented test `CoverPriorityTest`.
- Version bumped to 3.34 (`versionCode 24`, `versionName` 1.3.2).

## Version 3.33 (2026-12-29)
- Mix Shows / Podcasts like the site: `main.txt` col4 `removed` mixes (file deleted, kept for likes) are hidden — `Episode.removed`, `loadVisibleCached()`, footnote "N archived mixes hidden (file removed)…", show total likes still include them; car "Mix Shows" list/search filtered too. Added the missing **Podcast** entry to the app menu (`?page=podcasts` deep link opens it).
- Admin: added the two missing site sections — **Update Base** (`scan_tracks`) and **Update podcast** (`scan_podcasts`) with confirmation, result message and "Marked inactive" list; podcast rescan drops the cached main.txt.
- Version bumped to 3.33 (`versionCode 23`, `versionName` 1.3.1).

## Version 3.32 (2026-12-29)
- Android Auto "no audio" fix: ExoPlayer now gets `USAGE_MEDIA/CONTENT_TYPE_MUSIC` attributes, `setWakeMode(WAKE_MODE_NETWORK)` and `setHandleAudioBecomingNoisy(true)`; the service requests audio focus itself (best-effort, `AudioFocusRequest` / legacy API) so a denied request never leaves the player suppressed in BUFFERING, plus `android.permission.WAKE_LOCK` in the manifest.
- Verified on the AAOS emulator: Auto legacy test green, `requestAudioFocus -> 0` (denied by the image's audio hardening) yet PLAYING, `ExoPlayer:WakeLockManager (partial)` held.
- Version bumped to 3.32 (`versionCode 22`, `versionName` 1.3.0).

## Version 3.31 (2026-12-25)
- AAOS own-screen criteria: launcher entry moved to `activity-alias` `LauncherAlias` and disabled on Android Automotive OS (`util/Automotive.kt`, PE-1); `AmbientBackdrop` static + `SplashHost` skipped + no `basicMarquee()` on automotive (SA-1/ST-1); white car icons (`ic_auto_heart_filled_white`, `ic_auto_playlist_added_white`, VD-2), orange variants removed.
- EP-4: AAOS screenshots `docs/play/aaos/landscape_{1_browse,2_now_playing}.png` (1024x768) and `portrait_{1_browse,2_now_playing}.png` (800x1280) plus `docs/play/README.md` (upload path, listing-vs-car table, adb commands).
- Version bumped to 3.31 (`versionCode 21`, `versionName` 1.2.9).

## Version 3.30 (2026-12-25)
- Streams now fall back to the HTTPS endpoint the site's own player uses: `STREAM_HQ_URLS` / `STREAM_LQ_URLS` = `[http://91.200.41.23:8000/192.mp3, https://91.200.41.23:8443/192/stream]` (and `:8002/128.mp3` -> `:8443/128/stream`); `onPlayerError` retries on the next URL, `isLiveStreamUri` accepts both forms (metadata/artwork keep working).
- Checked the R8 release APK in the AAOS media app: Live Radio -> HQ -> Now Playing shows the live track, session PLAYING (the shipped obfuscated build plays the radio).
- Version bumped to 3.30 (`versionCode 20`, `versionName` 1.2.8).

## Version 3.29 (2026-12-25)
- Car library now covers the whole (public) app, not only the live stream: root = `[Live Radio, Mix Shows, Top 40, Playlists (signed in)]`. Mix Shows (podcast episodes from main.txt, 40 newest) and Top 40 (chart order) are browsable folders with playable leaves; selecting one builds a queue starting at that item (Next/Prev + media resumption work); the car search / assistant also matches episodes and Top 40 titles; covers are resolved lazily when playback starts (keeps the browse list under the 10 s DR-3 limit).
- Verified on the AAOS emulator: tabs Live Radio | Mix Shows | Top 40, real episodes listed, HQ plays; app's own screen opens fine on the landscape display.
- Version bumped to 3.29 (`versionCode 19`, `versionName` 1.2.7).

## Version 3.28 (2026-12-25)
- Root cause of the repeated "Auto App Quality Guidelines: App doesn't perform as expected" (EP-1): the media library root had only **playable** children (the two streams), and the car media apps build their tabs from **browsable** root children - on the Android Automotive OS emulator `Lugaradio` was listed but showed "Media isn't available for this list" (no browsable child left after filtering). New browsable folder `stations_root` ("Live Radio") now holds HQ/LQ; root = [Live Radio, Playlists]. Verified on the AAOS emulator: Live Radio tab -> Luga Radio — HQ/LQ -> tap plays (state PLAYING) and Now Playing shows the live track.
- The car "Like" custom action no longer shows the bare likes count ("0") as its display name - now "Like" / "Like <n>".
- New Log.d diagnostics in `RadioService` for `onConnect`/`onGetLibraryRoot`/`onGetChildren`/`onGetItem` (controller package/uid, page). Tests updated for the new tree; `:app:connectedDebugAndroidTest` green.
- Version bumped to 3.28 (`versionCode 18`, `versionName 1.2.6`).

## Version 3.27 (2026-12-22)
- Google Play "Auto App Quality Guidelines: App doesn't perform as expected" fixes in `RadioService.kt`: voice `playFromSearch()` now resolves the query to a stream (Media3 sends an empty mediaId + searchQuery, no URI - it used to play nothing); the car search box works (`onSearch`/`onGetSearchResult` + `searchLibrary()`); media resumption implemented (`onPlaybackResumption` + persisted `last_media_id`); the current item keeps its `mediaId` and `isPlayable`/`isBrowsable` after live metadata updates; `onGetChildren` honours `page`/`pageSize`; `android:permission=""` removed from the service.
- New instrumented test `AutoLegacyBrowseTest` (the legacy `MediaBrowserCompat` / `MediaControllerCompat` protocol Android Auto actually uses: browse, `playFromMediaId`, `search`, `playFromSearch`), alongside `AutoBrowseTest`; both also verified against the R8-minified release APK.
- Version bumped to 3.27 (`versionCode 17`, `versionName 1.2.5`).

## Version 3.25 (2026-12-19)
- Google Play policy fix — **"Unsafe Implementation of WebView SSL Error Handler"** (Play Console pointed at version code 14, class `lradio.app.ui.GoogleSignInDialogKt$GoogleSignInDialog$1$1$1$1$prepare$1`): the Google Sign-In WebView client called `sslHandler.proceed()` for every certificate error, i.e. silently accepted any bad certificate. `onReceivedSslError` now only queues the `SslErrorHandler` and shows a "Security certificate problem" dialog (host shown when known) with **Continue** (`proceed()`) / **Cancel** (`cancel()`); dismissing it cancels as well. Errors that arrive while the question is on screen get the same answer, and a host the user already accepted is not asked again (so the Google Identity Services script still loads on devices whose trust store rejects the lradio.in / Google chains). New `SslErrorPromptController` in `ui/GoogleSignInDialog.kt`; `@SuppressLint("WebViewClientOnReceivedSslError")` removed.
- Verified on the phone (SM-S711B): tapping "Sign in with Google" shows the certificate prompt for `lradio.in`; **Continue** loads Google's script ("Choose your Google account to continue."), **Cancel** stops the load, no crash. In the compiled class `...$prepare$1` `onReceivedSslError` no longer calls `proceed()` at all; `compileDebugKotlin`, `assembleDebug`, `lintDebug` ("No issues found.").
- Version bumped to 3.25 (`versionCode 15`, `versionName 1.2.3`).

## Version 3.24 (2026-12-17)
- Memory pass: RadioService artwork downscaled to 512 px + JPEG(88) `artworkData` instead of 1200 px + PNG(100) (bitmap 5.7 MB -> 1 MB, payload 1.5-2.5 MB -> 50-90 KB per cover), artwork cache 25 -> 12 entries, fallback logo bytes cached, temp bitmaps recycled.
- Bounded LRU caches (`CoverRepository.memoryCache` 500, `BattleRepository.mediaCache` 512), capped SharedPreferences artwork-URL cache (300 entries), precompiled regexes in the track-name normalization helpers, cached date/time formatters, cached radial-gradient brushes in `AmbientBackdrop`.
- Measured: idle PSS 236.0 -> 225.9 MB (Java 37.3 -> 33.3 MB, Native 54.6 -> 49.5 MB); streaming: Native 38.2 MB, no errors.

## Version 3.23 (2026-12-17)
- Removed the faint custom scrollbar strip (Main + Top 40 `LazyColumnScrollbar`).
- Chat: copyright strip moved below the composer (pinned at the bottom, filling the navigation-bar area) so the input no longer overlaps the phone's navigation buttons.
- Footer always ends at the bottom of the screen: `Spacer(weight(1f))` on Column+scroll pages, new `LazyFooterGap(listState)` item on LazyColumn pages; Edit User / Episode / Register User pages became scrollable. Verified on the phone (user page copyright at the bottom, chat composer above the footer).

## Version 3.22 (2026-12-17)
- `minSdk` 21 → 24 (Google Play requires SDK 24+ for automatic protection; the App Bundle with minSdk 21 was rejected). Verified in the debug APK (`minSdkVersion:'24'`) and in the release bundle manifest; `bundleRelease` builds `app-release.aab`.
- Dead API < 23 network branches (`activeNetworkInfo`) removed from RadioService / MainScreen / MyPlaylistScreen / ChatScreen / MixShowsScreen / MixShowDetailsScreen / Top40Screen; lint: "No issues found.".

## Version 3.21 (2026-12-17)
- Scroll position is remembered across rotation: `ui/ScrollMemory.kt` (`ScrollMemory`, `rememberRememberedScrollState`, `rememberRememberedLazyListState`) stores the position as a 0..1 fraction + first visible item and restores it on every orientation change; lazy lists restore the exact item when the layout is the same and use the fraction when the layout changed (Main: portrait LazyColumn <-> landscape column). Only real user scrolls are recorded.
- Wired into Main, MixShows, About, Guest DJ, Privacy Policy, Listeners, Registration and all admin sections. Verified on the emulator in both orientations.

## Version 3.20 (2026-12-17)
- Removed the leftover `ModalNavigationDrawer` (the half-screen list that popped open after rotating to landscape — Material3 re-anchored the 55%-width sheet as "Open" when its width changed). The main menu is the ☰ overlay menu only; unused drawer colors removed from `colours.xml`. Portrait unchanged, landscape is now identical in behaviour.
- Verified on the phone in both orientations; `compileDebugKotlin` (0 warnings), `assembleDebug`, `lintDebug`: "No issues found.".

## Version 3.19 (2026-12-17)
- Landscape fixes for the main menu: the header row reserves the side navigation bar / display cutout (`systemBars.union(displayCutout)` top+horizontal), so the avatar and the ☰ button are no longer under the phone's navigation buttons; the drawer column is padded by the same insets (top status bar, right-side nav bar in landscape, bottom nav bar in portrait).
- Drawer in landscape is laid out in two columns (compact 32 dp rows) so all 11-12 entries fit the landscape height instead of being cut off at the bottom; the rows read left-to-right (Main…Tracks | Chat…Sign In). Portrait is unchanged.

## Version 3.18 (2026-12-17)
- Android 17 toolchain: `compileSdk = 37`, `targetSdk = 37` (APK reports `compileSdkVersion='37'`, `targetSdkVersion='37'`), AGP 9.5.3 + Gradle 9.6.1 (wrapper regenerated), built-in Kotlin (KGP 2.2.10 through the Compose Compiler plugin; `org.jetbrains.kotlin.android` removed, `kotlinOptions` → `kotlin.compilerOptions`).
- `gradle.properties`: dropped `android.suppressUnsupportedCompileSdk`, escaped the JDK path (`C\:/...`); Gradle 9 requires JDK 17+ (`JAVA_HOME`/`org.gradle.java.home`).
- API 37 / lint 9.5 clean-up: `Locale.Builder` instead of the deprecated `Locale(String, String)`, `IntArray(n)`/`FloatArray(n)` without init lambdas, `android:autoVerify="false"` on the deep-link filter, lint disable list updated (`AndroidGradlePluginVersion`, `UseKtx`, `AutoboxingStateCreation` removed); lint: "No issues found.".

## Version 3.17 (2026-12-17)
- Copyright footer now ends the page flush with the bottom edge: the strip artwork covers the 20 dp + navigation-bar area (text stays above the nav bar), `Scaffold.contentWindowInsets` no longer reserves the bottom inset, and all bottom paddings/`contentPadding` that came after the footer were removed on every screen, so nothing is left under it when scrolled to the end.

## Version 3.16 (2026-12-17)
- Header weather scene: the day sun shifted slightly down/right (`clear` 0.91/0.14 → 0.93/0.23, `partly` 0.90/0.12 → 0.92/0.21 of header width/height); moon, clouds and the weather chip stay as they were.
- Copyright footer unpinned from `Scaffold.bottomBar` and moved to the end of the page content on all screens (Main, MixShows, MixShowDetails, Podcast, Top 40, My Playlist, Track search/page, Battle, Chat, About, Guest DJ, Sign In/Register/Edit user, Stats, Listeners, Admin sections, Privacy Policy, Episode player) — it shows only when scrolled to the very bottom and stays above the navigation bar.

## Version 3.15 (2026-12-17)
- Top bar inset for Android 16 edge-to-edge (targetSdk 36 ignores the theme opt-out): `Modifier.statusBarsPadding()` on the header, so the gradient/weather scene go behind the status bar and the logo, weather chip, avatar and menu button sit below it (56 dp of content are kept).
- Same insets added to the drawer items column (`statusBarsPadding` + `navigationBarsPadding`), the global footer (`navigationBarsPadding`) and the nested Privacy Policy scaffold/TopAppBar (zero insets, no double status-bar padding).
- Android 15 and lower keep the previous look (`setDecorFitsSystemWindows(window, true)`); `compileDebugKotlin` succeeds.

## Version 3.14 (2026-12-16)
- Project-wide cleanup: 8 unused imports, ~30 unused functions/constants/parameters and 5 dead files removed (HomeStatusBar, PlaceholderScreen, LRadioPopupMenu, CoverProposeRepository, util/SimpleHttp); compiler 0 warnings, Lint "No issues found.".
- Version bumped to 3.14 (`versionCode 38`, `versionName 1.0.37`).

## Version 3.13 (2026-12-16)
- Kotlin 2.0.21 + Compose Compiler Gradle plugin (`org.jetbrains.kotlin.plugin.compose`): fixes the "Composable function call without Compose plugin" IDE hints; build and lint stay clean.
- Version bumped to 3.13 (`versionCode 37`, `versionName 1.0.36`).

## Version 3.12 (2026-12-16)
- Admin -> Listeners like the site: live channel cards (Current / 192 / 128 kbps, refresh every 15 s), 15-second listeners history chart with 24h/12h/6h/2h/1h ranges + legend + axes, App activity (7 stat cards, daily bars, footnotes) and Connected listeners tables (IP / Player / Online) for both streams.
- Stats now come from the root `admin_stats.php` (the `/new/` copy has no live sampler data).
- Version bumped to 3.12 (`versionCode 36`, `versionName 1.0.35`).

## Version 3.11 (2026-12-16)
- My Playlists like the site: default playlist opens automatically and is displayed as "Lradio Best" (display only); top bar with playlist dropdown + "+ New" (new playlist opens at once); playlist header with Edit/Refresh; card grid removed.
- Version bumped to 3.11 (`versionCode 35`, `versionName 1.0.34`).

## Version 3.10 (2026-12-16)
- Android Lint cleaned to zero issues (was 45 errors / 64 warnings): Media3 UnstableApi opt-in, SessionError/CommandButton constants, API-23 network access guards, ContextCompat.registerReceiver, manifest MEDIA_PLAY_FROM_SEARCH + `<queries>` + split data tags, Locale-safe formatting, modifier parameter order, unused resources/drawables cleanup, monochrome adaptive icon; lint config without upgrade-only nags.
- Version bumped to 3.10 (`versionCode 34`, `versionName = "1.0.33"`).

## Version 3.09 (2026-12-16)
- Rotation (portrait ⇄ landscape) keeps the activity alive (`configChanges` in the manifest) — forms, dialogs, expanded rows, chat input and navigation keep their data; layout just re-flows.
- Warnings cleanup: removed unused parameters/variables, redundant safe calls, `tools:replace` on RadioService and 90 unused imports (zero Kotlin compiler warnings).
- Version bumped to 3.09 (`versionCode 33`, `versionName 1.0.32`).

## Version 3.08 (2026-12-16)
- Fixed missing cover in Top 40 share card: `ShareCard.downloadBitmap` supports local cached artwork URIs (`file://`, `content://`, file paths) in addition to http(s); Top 40 prefers the remote artwork URL.
- Version bumped to 3.08 (`versionCode 32`, `versionName 1.0.31`).

## Version 3.07 (2026-12-16)
- Top 40 expanded row: Dislike button + Share button opening the same share preview dialog as the main page; share cards now draw the Top 40 rank badge on the cover area (landscape + story).
- Version bumped to 3.07 (`versionCode 31`, `versionName 1.0.30`).

## Version 3.06 (2026-12-16)
- About page rebuilt like the site: hero card (logo, eyebrow, slogan, description), "Contact the station" form (contact.php) + Privacy policy link, three value cards; wide layout shows logo and text side by side.
- Version bumped to 3.06 (`versionCode 30`, `versionName 1.0.29`).

## Version 3.05 (2026-12-16)
- Google Sign-In fixes: GSI script loaded dynamically (no more "startGoogle is not defined" / stuck on "Loading Google…"), popup account chooser supported via WebChromeClient (child WebView), SSL chain errors proceed.
- Version bumped to 3.05 (`versionCode 29`, `versionName 1.0.28`).

## Version 3.04 (2026-12-16)
- Sign In: "Sign in with Google" button — Google Identity Services in a WebView + verification through the site's `google_auth.php` (credential + nonce), then normal session + API token.
- Version bumped to 3.04 (`versionCode 28`, `versionName 1.0.27`).

## Version 3.03 (2026-12-16)
- Admin → Mailing: recipients list is a bounded scrollable block (max 240 dp) with "N of M shown" counter and "No recipients match …" hint.
- Version bumped to 3.03 (`versionCode 27`, `versionName 1.0.26`).

## Version 3.02 (2026-12-16)
- Admin → Mailing rebuilt like the site: recipients + "Send to all" + filter, subject, HTML editor with toolbar (B/I/U/Link/Image/emoji), preview, "Send test to me", batched Send loop with per-address log.
- Admin → Guest DJs: filters (status counts, genre, search), detail screen with status buttons, links, artwork, editable submission, notes, public DJ profile and publish-mix blocks.
- Admin → Track Battles: battle editor + battles list (edit/activate/cancel/delete) + nominations queue (approve/shortlist/reject/restore/add/delete, search, filters, sort).
- Admin → Track base: counters, search/filter, sortable columns with pager, activate/deactivate, Update Base / Update podcast.
- Admin → Track comments switched to comments_api.php?admin=1 with emoji/GIF rendering, inline edit and delete; proposals show cover previews + badges; auto-find covers shows stat cards and progress; live counter mode descriptions.
- Version bumped to 3.02 (`versionCode 26`, `versionName 1.0.25`).

## Version 3.01 (2026-12-16)
- Admin → Users: opaque user dialog card + interactive avatar cropper (pinch zoom, drag to centre, Center reset, 512 px JPEG upload).
- Admin → Air Schedule rebuilt like the site: days with counts, expandable show cards (logo/time/title/author, day chips, time, title, DJ, Week 1–4, description, Change logo with crop, Save/Delete) + "+ Add show on <Day>".
- Admin → Chat moderation: emoji/GIF rendering like the chat, inline Edit (Save/Cancel) and Delete.
- Admin → Geography restyled: stat cards, password form + "Run sampler now", footnotes, country rows with flags.
- Version bumped to 3.01 (`versionCode 25`, `versionName 1.0.24`).

## Version 3.00 (2026-12-16)
- Admin → Users: search field by name, avatars + last-login in rows, row click opens a user details dialog (avatar "Change photo" upload via `admin_tools.php?action=user_avatar`, e-mail, country, access level User/Admin/Pro, new password, dates, Save user, Delete user with confirmation).
- Version bumped to 3.00 (`versionCode 24`, `versionName 1.0.23`).

## Version 2.99 (2026-12-16)
- New launcher icon: adaptive icon (dark-red gradient + orange glow + new Luga Radio wordmark) and legacy PNG mipmaps; manifest uses `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`.
- Old blue logo splash removed: dark-red launch window/Android 12+ splash background (`splash_window_background.xml`, `@color/splash_background`) before the animated Compose splash; notification fallback art updated (`lugaradio_artwork.png`).
- Version bumped to 2.99 (`versionCode 23`, `versionName 1.0.22`).

## Version 2.98 (2026-12-16)
- Fixed equalizer black blobs: `AmbientBackdrop` is clipped and skips its huge radial blobs on a degenerate (very short) content area — the panel now renders cleanly in both orientations.
- Player bar "now playing" track field is thinner in portrait (27 dp) and landscape (25 dp), smaller label and chevron.
- Version bumped to 2.98 (`versionCode 22`, `versionName 1.0.21`).

## Version 2.97 (2026-12-16)
- Share: preview dialog before sharing with Landscape (1200×630) / Story (1080×1920) format switch, Share / Copy link / Close (`ui/SharePreviewDialog.kt`, `util/ShareCard.kt` story renderer).
- Landscape player bar: compact (46 dp height, 36 dp play button, smaller controls) + slim `CompactVolumeSlider` instead of the Material slider.
- Header weather chip wider in wide mode (up to 230 dp) so the city text fits.
- Version bumped to 2.97 (`versionCode 21`, `versionName 1.0.20`).

## Version 2.96 (2026-12-16)
- Splash covers the whole screen (root overlay), logo 330 dp with stronger zoom (0.86 → 1.12 → 1.0).
- Share: site-like 1200×630 share card (cover + title/artist + LRADIO.IN + link) shared as image + text (`util/ShareCard.kt`) from main hero, Track page and Tracks played rows.
- Cover search replaces `_` with `.` in the query when needed.
- On Air Today: heart likes the MixShow (episode like in main.txt) instead of navigating.
- Track Battle widget: track click opens the Track Battle page; Vote only votes.
- Version bumped to 2.96 (`versionCode 20`, `versionName 1.0.19`).

## Version 2.95 (2026-12-16)
- Covers: high-quality URLs buffered (iTunes 600/1200 px) + disk cache auto-upgrade of old 100 px URLs.
- Header: sun/moon moved to the top-right corner (smaller); top edge always `#9d0101` with night overlay/glow fading in from the top (smooth seam with the status bar).
- Track page: smart lookup chain (catalog exact/punctuation/contains/title/tokens → episodes → TrackBase fuzzy → synthetic from site track page) + audio/cover from the site track page (`BattleRepository.trackMedia`), player uses the site's real `data-url`.
- Main: clicking a played track that is in today's Track Battle opens the Track Battle page.
- Version bumped to 2.95 (`versionCode 19`, `versionName 1.0.18`).

## Version 2.94 (2026-12-16)
- Header weather scene: red site topbar gradient base (instead of dark brown) + site `.wx-phase` night overlay; status bar now `#9d0101` and the header gradient starts with the same colour (blends with system bars).
- Splash screen: transparent logo on dark-red gradient, zoom-in + left-to-right glint, auto-hide after ~2 s (`ui/SplashOverlay.kt`).
- Cover buffer: `CoverRepository.resolveCached` memory cache (incl. misses) + Tracks played negative cache on disk; hero/Track page/Tracks played reuse it.
- Track Battle: fixed `assets/…` and http URLs; `BattleRepository.trackMedia()` resolves real cover + audio from the site track page; battle page restyled to the site (big TRACK A/VS/TRACK B cards, results bar, countdown/status, mini player with the correct URL).
- Admin: site-like card rows/spacing.
- Version bumped to 2.94 (`versionCode 18`, `versionName 1.0.17`).

## Version 2.93 (2026-12-16)
- Covers: standard sources → server cover database (`track_covers.php`) → default picture (hero, Track page, Tracks played).
- Hero: removed "Streaming worldwide from Cyprus" and "Live metadata …" lines.
- On Air Today: in narrow/portrait the likes pill sits above the calendar button in the same frame; wide layout unchanged (inline likes + arrow + calendar).
- Menu: Tracks, Battle, Guest DJ, Orders removed (Admin item added for admins).
- Top 40: uses the site feed (`index.php?page=top40&format=feed`) with local base.txt fallback; `.mp3`-less keys; 4-month NEW window.
- Chat: red gradient background + dark card layout like the site.
- Admin: `screens/AdminScreen.kt` + `network/AdminApi.kt` (users, schedule, chat, comments, geo, mailer, guest DJs, battles, track base, covers, proposals, auto-find covers, live counter, IP, Stats/Listeners links); `Screen.Admin` wired in `MainActivity`, account screen and menu.
- Version bumped to 2.93 (`versionCode 17`, `versionName 1.0.16`).

## Version 2.92 (2026-12-16)
- Header weather scene: rain starts from the very top of the header and the scene is clipped to the header bounds (no streaks over the player bar); snow uses the same range.
- Covers fixed: site image URLs now use `http://lradio.in` (`SiteApi.siteAbsoluteUrl`, `BattleRepository.absoluteCover`) — lradio.in HTTPS fails on some devices.
- Compact site typography: explicit `lineHeight` on small labels (Tracks played rows 60 dp, LIVE chips, section headings, chat rows); no stretched elements.
- Wide layout: hero → Tracks played | On Air Today → Track Battle (full width) → Live Chat (full width) → geo flags (full width, all countries, horizontal scroll). Portrait adds the battle widget between On Air Today and Chat.
- New `screens/BattleWidget.kt`: site `.battle-widget-compact` (countdown + status chip, TRACK A/B cards with Vote, percent + progress bar, feedback; opens BattleScreen / Track page). Wired via `MainScreen(onOpenBattle = …)` from `MainActivity`.
- Geo: all countries from the API (no `current > 0` filter).
- Player bar restyled to `.player-panel` (orange round play button, orange-bordered select, EQ toggle, wide: volume + LIVE pill).
- Equalizer/ambient fixes: no black rings on graph points, clipped graph, no slider `graphicsLayer` scaling, no blurred text shadows, `AmbientBackdrop` moved behind content, blob gradient fades to its own colour.
- Files/Modules: `ui/WeatherHeaderBackground.kt`, `ui/AmbientOverlay.kt`, `ui/SiteControls.kt`, `ui/HomeStatus.kt`, `ui/GeoListenersBlock.kt`, `screens/MainScreen.kt`, `screens/BattleWidget.kt`, `screens/ChatScreen.kt`, `network/SiteApi.kt`, `network/BattleRepository.kt`, `MainActivity.kt`, `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`.
- Version bumped to 2.92 (`versionCode 16`, `versionName 1.0.15`).

## Version 2.91 (2026-12-15)
- "Propose cover" removed from the app UI (hero, Track page, Tracks played menu) so the 5 hero action buttons always fit into one row.
- Night mode: the night/twilight scrim now darkens only the background (drawn under the screen content in `AppScaffold`); text, images and cards stay bright.
- Wide/landscape layout like the site: hero as one block (cover left + details/actions right), then "Tracks played" and "On Air Today" cards side by side, then the Live Chat card and the geo ("Listening from N countries") card. Portrait uses the same site cards in one column.
- Tracks played rows use the site "…" actions menu (Like, Dislike, Add to playlist, Share) and site row metrics; On Air Today rows use the site show-row (84 dp cover, time, likes count, ON AIR badge, arrow, `.ics` calendar button).
- Mini chat on Main restyled as site chat card (42 dp avatars, hairlines, site sign-in notice).
- New `util/CalendarIcs.kt` (site `.ics` schedule export: VEVENT per active week, weekly / every-4-weeks RRULE, opens the calendar app).
- Hero metadata note: "Connecting to live broadcast…" → "Live metadata updated just now." / "Live metadata is temporarily unavailable.".
- Files/Modules: `ui/SiteControls.kt`, `ui/GeoListenersBlock.kt`, `screens/MainScreen.kt`, `screens/ChatScreen.kt`, `screens/TrackPageScreen.kt`, `util/CalendarIcs.kt`, `MainActivity.kt`, `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`.
- Migration: port `ui/SiteControls.kt` (`SiteCard`, transparent `SiteSectionHeading`, `NowPlayingActionButtons` without propose cover), `util/CalendarIcs.kt`; in `MainActivity.kt` call `AmbientOverlay(Modifier.matchParentSize())` inside the `AppScaffold` content `Box` before `content()` and remove the root call; in `MainScreen.kt` use `NowPlayingHeroPanel(wide = ...)`, the card layout and the new rows.
- Version bumped to 2.91 (`versionCode 15`, `versionName 1.0.14`).

## Version 2.90 (2026-12-15)
- Main Now Playing is now the site `hero-panel`: dark translucent card (15 dp radius, light border, orange glow top-right), cover (square, max 320 dp, site cover frame, category badge at 14 dp without icon), `● ON AIR · CYPRUS` eyebrow, big title (8 % of the smaller screen side, 26–44 sp, line-height 1.04), artist subtitle (`Live from Cyprus · Dance Radio Station` fallback) and the metadata note (`Connecting to live broadcast…` / refresh error).
- Main Now Playing actions match the site `track-actions`: left aligned, 10 dp gaps, wrapping, all 6 buttons — like + count, dislike, add to playlist, propose cover, share, comments (comments open the track/episode page; propose cover uses the Track page image picker + `track_cover_propose.php` flow).
- Live listeners counter moved from `HomeStatusBar` (row above Now Playing) into the hero `live-stats` row next to the `LIVE · 24/7` badge and the "Streaming worldwide from Cyprus" note; chip restyled to the site `.live-listeners` pill (pulsing 6 dp green dot, 12 sp count, 11 sp delta in `#4ade80` / `#ff9b94` / `#a5aaab`).
- Section headings use the site `section-heading` scheme (eyebrow + title + `LIVE` chip): "THE SOUND OF LUGARADIO / Tracks played", "YOUR NEXT MIXSHOW / On Air Today", "LUGA RADIO COMMUNITY / Live Chat".
- "Listening from N countries" rebuilt as the site `geo-card` (eyebrow + country count title + `LIVE` chip, flags still scroll horizontally).
- Files/Modules: `ui/SiteControls.kt`, `ui/HomeStatus.kt`, `ui/GeoListenersBlock.kt`, `screens/MainScreen.kt`, `screens/ChatScreen.kt`, `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`.
- Migration: port `ui/SiteControls.kt` (`SiteHeroPanel`, `SiteHeroEyebrow`, `SitePillBadge`, `SiteLiveChip`, `SiteLiveStatsRow`, `SiteSectionHeading`, extended `NowPlayingActionButtons`), `ui/HomeStatus.kt` (restyled `LiveListenersChip`), `ui/GeoListenersBlock.kt`; in `MainScreen.kt` replace the Now Playing block (portrait and landscape) with `NowPlayingHeroPanel(...)` and drop `HomeStatusBar()`; keep `ChatScreen.kt` mini-chat header via `SiteSectionHeading`.
- Version bumped to 2.90 (`versionCode 14`, `versionName 1.0.13`).

## Version 2.89 (2026-12-15)
- Header: weather chip is now plain like the site — no pill, border or background; only the weather icon (26×18 dp) and the temperature (12 sp); the `condition · city` line is shown in landscape orientation only.
- Header: weather clouds scaled down by ~40% (partly, cloudy, fog, rain/storm, snow) so the sky reads calmer.
- Ambient: seasonal particles moved from the root overlay into the content area — they start under the header and the player bar and never cross the menu; fine snow (24 flakes, small radius) plus per-season sizes/counts.
- Ambient: five large, faint, drifting gradient blobs (`site .ambient-orb`) added behind the screen content; both particles and blobs fade with night.
- Files/Modules: `ui/HeaderWeatherChip.kt`, `ui/WeatherHeaderBackground.kt`, `ui/AmbientOverlay.kt` (adds `AmbientBackdrop`), `MainActivity.kt` (import + `AmbientBackdrop` inside the content box), `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`.
- Migration: port `ui/HeaderWeatherChip.kt`, `ui/WeatherHeaderBackground.kt`, `ui/AmbientOverlay.kt`; in `MainActivity.kt` import `lradio.app.ui.AmbientBackdrop` and add `AmbientBackdrop(Modifier.matchParentSize())` right after the screen `when (current)` block inside the content `Box`; keep the root `AmbientOverlay(Modifier.fillMaxSize())` (now night scrim only).
- Version bumped to 2.89 (`versionCode 13`, `versionName 1.0.12`).

## Version 2.88 (2026-12-15)
- Header: neater weather scene with larger graphics — clouds are one smooth silhouette (merged puffs + vertical gradient + clipped highlight) instead of stacked translucent ovals; big sun with rotating rays, crescent moon with twinkling stars, layered drifting clouds, soft mist bands instead of hard fog rectangles, two-depth rain, glowing snowflakes and a double lightning strike with sky flash/bloom.
- Header: weather changes are animated — the scene crossfades smoothly when the condition or day/night flag changes (1.1 s), and the header chip icon crossfades the same way (0.65 s).
- Header: weather chip got a larger canvas-scaled icon (34×24 dp) and a compact two-line layout (temperature on top, `condition · city` below); pill width limit is 120 dp.
- Weather art: shared drawing helpers extracted into `ui/WeatherArt.kt` (smooth cloud silhouette + path cache, sun, crescent moon, stars, mist bands, lightning bolt, flash envelope).
- Files/Modules: `ui/WeatherArt.kt`, `ui/WeatherHeaderBackground.kt`, `ui/WeatherVisual.kt`, `ui/HeaderWeatherChip.kt`, `MainActivity.kt`, `CHANGELOG.md`, `README.md`, `app/build.gradle.kts`.
- Migration: port the four `ui/Weather*.kt` + `HeaderWeatherChip.kt` files; `WeatherHeaderBackground(weather, modifier)` and `WeatherVisual(condition, isDay, modifier)` keep their signatures, so no call-site changes are needed beyond the chip width limit.
- Version bumped to 2.88 (`versionCode 12`, `versionName 1.0.11`).

## Version 2.87 (2026-12-14)
- Header: replaced the old logo with the modern site header logo (`lugaradio_header_low.png` from the site assets).
- Header: the top bar now reacts to weather like the site — when weather data is available the default red gradient is replaced by a weather stage: animated sun/moon/clouds/fog/rain/storm-flash/snow layers, night phase overlay (dark gradient) and warm twilight horizon glow; night/time factors follow the same windows as `ambient.js`. Falls back to the red gradient when weather is unavailable.
- Header: added a small weather chip next to the logo (animated weather visual + temperature + "condition · city", season glow, site-like pill) driven by the shared weather state; page title removed from the top bar to keep the header compact like the site.
- Weather state: single shared loader (`ui/WeatherState.kt` / `LocalWeatherInfo`) refreshes every 20 min on success and every 5 min after failure; the main-page weather row was removed (weather now lives in the header).
- Files/Modules: `ui/WeatherState.kt`, `ui/HeaderWeatherChip.kt`, `ui/WeatherHeaderBackground.kt`, `ui/WeatherWidget.kt`, `ui/HomeStatusBar.kt`, `MainActivity.kt`, `app/src/main/res/drawable/lugaradio_header_low.png`, `app/build.gradle.kts`.
- Migration: copy the logo PNG, port the three new weather UI files, provide `LocalWeatherInfo` in `App()` and rebuild the Scaffold `topBar` block as a Row (logo + `HeaderWeatherChip` + spacer + avatar + menu) with `WeatherHeaderBackground` behind it.

## Version 2.86 (2026-12-14)
- Main: added a site-style weather widget (animated weather visual, temperature, "condition · city", seasonal glow) as the header row; removed the track search bar from the main page (track search stays in the menu → Tracks).
- Main: "Tracks played" rows redesigned like the site — 42dp artwork thumbnail, orange time, title/artist, MIXSHOW/TOP40 badges and inline actions (like, dislike, add to playlist, propose cover, share); tapping a row opens the Track page (MixShow rows resolve through main.txt).
- Main: Now Playing cover uses the site cover frame (rounded 16dp + soft shadow), category badge restyled, and action buttons replaced with site-style pill buttons (like + count, dislike, add to playlist, share) in portrait and landscape.
- Track page: site-style cover frame + action buttons; MixShow episodes open correctly (podcast URL/waveform, episode share link).
- Night mode: stronger time-based darkening with smooth dawn/sunset ramps (same windows as site ambient.js) and warm twilight tint; seasonal particle counts match the site.
- Chat: GIF URLs inside messages render as 46×46 animated GIF tiles (like the site); Coil GIF decoders are explicitly registered in `MainActivity.onCreate`.
- Geo: "Listening from N countries" shows all countries and scrolls horizontally (no 24-country cutoff).
- Network: site API requests now use HTTP first with HTTPS fallback (fixes widget loading on devices with TLS issues).
- Files/Modules: `ui/WeatherWidget.kt`, `ui/WeatherVisual.kt`, `ui/SiteControls.kt`, `screens/MainScreen.kt`, `screens/TrackPageScreen.kt`, `screens/ChatScreen.kt`, `ui/AmbientOverlay.kt`, `ui/HomeStatusBar.kt`, `ui/GeoListenersBlock.kt`, `network/SiteApi.kt`, `network/TrackCatalogRepository.kt`, `MainActivity.kt`, `app/build.gradle.kts`.
- Migration: port the files above; `HomeStatusBar()` no longer takes `onOpenSearch`, `MainScreen` takes `onOpenTrack`; keep Coil GIF decoder registration in `MainActivity.onCreate`.

## Version 2.85 (2026-12-14)
- Site parity (ANDROID_PORT_GUIDE.md checklist): added the missing public-site features to the Android app.
- Track Battle: new screen with daily A/B battle, vote (persistent battle cookie + CSRF token), live results bars, shared cookie jar, history with "Load more", yesterday's winner, and track nominations search/submit.
- Tracks: new catalog search screen (`base.txt`, active rows only) and a full Track page — cover (local covers manifest → iTunes), likes/dislikes (`track_dislike.php`, cooldown/429 handling), Top 40 position, play/seek mini-player with waveform, add-to-playlist, share, user cover proposal (multipart `track_cover_propose.php`), comments list/add/delete (`comments_api.php`), similar tracks.
- Main screen: header status bar with search entry (opens Tracks), weather chip (`weather_api.php`), live listeners chip (`listeners_live.php`); "Listening from N countries" flag row under chat (`geo_api.php`).
- Chat: emoji panel and GIF search panel (`gif_search.php`) in the composer (both full chat and mini chat block); GIF URL is inserted into the message text.
- Guest DJ: native submission form (`guest_dj_submit.php`) with token handshake, country/genre pickers, social links, consents, optional image (≤3 MB) and validation error mapping.
- Orders: replaced the placeholder with the legacy `/zakaz.php` track request form (WebView).
- Sharing: system share sheet for tracks, MixShows and Track Battle cards with site deep links.
- Ambient: seasonal particles + automatic night scrim recomputed every 30 s (local time), respects system animation scale.
- Deep links: `https://lradio.in/new/index.php?page=…` links now open the matching screen (track, episode, battle, top40, chat, orders, submit, account, playlists, search, dj/gmix → browser).
- Files/Modules: `network/SiteApi.kt`, `network/HomeExtrasRepositories.kt`, `network/DislikeApi.kt`, `network/CommentsRepository.kt`, `network/TrackCatalogRepository.kt`, `network/CoverRepository.kt`, `network/CoverProposeRepository.kt`, `network/BattleRepository.kt`, `network/GifRepository.kt`, `network/GuestDjRepository.kt`, `playlists/PlaylistActions.kt`, `util/ShareUtils.kt`, `screens/TrackSearchScreen.kt`, `screens/TrackPageScreen.kt`, `screens/TrackMiniPlayer.kt`, `screens/TrackCommentsSection.kt`, `screens/BattleScreen.kt`, `screens/GuestDjScreen.kt`, `screens/OrdersScreen.kt`, `screens/ChatScreen.kt`, `screens/MainScreen.kt`, `screens/MixShowDetailsScreen.kt`, `ui/HomeStatus.kt`, `ui/HomeStatusBar.kt`, `ui/GeoListenersBlock.kt`, `ui/AmbientOverlay.kt`, `ui/LRadioOverlayMenu.kt`, `ui/LRadioPopupMenu.kt`, `MainActivity.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`.
- Migration: port the new files listed above, add the new `Screen` entries/menu items/back handling/deep links in `MainActivity.kt`, add `onOpenTrackSearch` + status/geo blocks to `MainScreen.kt`, add the share button to `MixShowDetailsScreen.kt`, add the deep link intent-filter in `AndroidManifest.xml` and bump `versionCode`/`versionName`.
- Server note: uses the existing site endpoints under `https://lradio.in/new/` and the existing playlist Bearer token (`PlaylistStore`); no server-side changes required.

## Version 2.84
- My Playlists → MixShows: applied the same zoomable signature/seek logic used in MixShow details for the saved MixShows playlist player block.
- My Playlists → MixShows: one finger now seeks, two fingers zoom, and the visible block start/end time labels are shown under the signature.

## Version 2.83
- Fixed Compose compilation issue in `MixShowDetailsScreen.kt` by opting into the experimental UI API required by `pointerInteropFilter`.

## Version 2.80
- MixShow details: waveform gestures are now split cleanly into one-finger seeking and two-finger pinch zoom.
- MixShow details: fixed the gesture conflict that was breaking zoom after moving along the waveform.
- MixShow details: preserved centered-cursor zoomed seeking and the visible start/end time range under the signature.

## Version 2.79
- MixShow details: fixed waveform zoom so pinch zoom in/out keeps working after moving across the track.
- MixShow details: zoomed mode now uses a progress-centered viewport, so the waveform can still be dragged under the fixed center cursor without breaking further zoom gestures.
- MixShow details: visible block start/end labels stay synchronized with the centered viewport logic.

## Version 2.78
- MixShow details: when the waveform is not zoomed, seeking works again by tapping the needed point on the signature.
- MixShow details: when the waveform is zoomed, the cursor stays fixed in the center and playback is controlled by dragging the waveform left/right under that center cursor.
- MixShow details: zooming now keeps the audio position synchronized with the centered cursor and the visible block start/end time labels.

## Version 2.77
- MixShow details: when the zoomed signature viewport is panned left/right, playback now seeks to the position under the active cursor/finger so the waveform view stays synchronized with the playing position.
- MixShow details: this synchronization now applies during both long-press drag panning and pinch/pan movement of the zoomed signature.

## Version 2.76
- Fixed MixShowDetailsScreen build errors by replacing the unstable low-level pointer await API usage with stable Compose gesture detectors.
- Preserved zoomable signature, visible block time range, quick tap seeking, and long-press drag panning behavior.

## Version 2.74
- Fixed MixShowDetailsScreen gesture imports/build errors for the zoomable signature control.
- Kept quick-tap seek, long-hold pan, and taller waveform display.

## Version 2.73
- MixShow details: quick tap now seeks, while long hold (1 second) + drag pans the zoomed signature.
- MixShow details: waveform image now uses the taller signature area more fully.

Version 2.72
- Fixed Compose compile error in MixShowDetailsScreen related to pointer consume import.
- Zoomable taller mix signature remains enabled in MixShow dropdowns.

# LugaRadio

## Version 2.69
- Fixed MixShowDetailsScreen build issue caused by `Modifier.weight(...)` usage in updated layout blocks.
- Reworked MixShow header, episode rows, and player controls to preserve the new likes UI without relying on weight-based layout.
- Synced project versioning and release notes with CHANGELOG.

## Version 2.68
- Build: removed the invalid `androidx.compose.foundation.layout.weight` import from `MixShowDetailsScreen.kt`; the new MixShow likes UI compiles correctly.
- Files/Modules: `app/src/main/java/lradio/app/screens/MixShowDetailsScreen.kt`
- Migration: port the `MixShowDetailsScreen.kt` import cleanup for the `Modifier.weight(...)` calls.

## 1.67.19 (2026-03-10)
## Version 2.67
- MixShow details: each mix row now shows the standard heart with the likes value from `main.txt` before opening the dropdown.
- MixShow details: the header now shows the selected MixShow total likes and the total likes across all MixShows of the same author, aligned to the right of the title row.
- MixShow details: after liking a mix in the dropdown, the row counter and both header totals update immediately on screen.
- Files/Modules: `app/src/main/java/lradio/app/screens/MixShowDetailsScreen.kt`, `app/src/main/java/lradio/app/network/PodcastMainRepository.kt`
- Migration: port the MixShow-details likes badges/aggregation logic and the new `PodcastMainRepository.Episode.likes` parsing from `main.txt`.

## 1.67.18 (2026-03-06)
## Version 2.59
- Main screen: pull-to-refresh no longer triggers duplicate artwork refreshes for the same live title; forced artwork refresh is now only used when the title did not change during the gesture.
- Main screen: MixShow detection for the current live track now follows the MixShows section logic more closely by matching both schedule entries and MixShow episodes.
- Main screen: when a live MixShow is detected, the artwork overlay now shows the **MIXSHOW** badge, likes are resolved for the MixShow episode, and adding to playlist uses the MixShows playlist flow instead of failing.
- Files/Modules: `app/src/main/java/lradio/app/screens/MainScreen.kt`
- Migration: port the new Main-screen MixShow resolver (`findMatchingMixShowEntry` / `findMixShowEpisode(..., preferredShowTitle)`) and the pull-to-refresh de-duplication logic.

## 1.67.17 (2026-03-06)
## Version 2.57
- Main screen: pull-to-refresh now also checks the current live track title.
- Main screen: pull-to-refresh now re-runs artwork lookup for the current live track.
- Manual refresh keeps player metadata synced with the latest main-page track title and cover.

- Android Auto playlists: selecting an individual playlist track now builds a real queue starting from that track, so playback continues to the next track automatically after completion.
- Android Auto playlists: restoring queue context also enables standard previous / play-pause / next controls in car playback surfaces.
- Files/Modules: `app/src/main/java/lradio/app/RadioService.kt`
- Migration: port the Android Auto playlist-track queue builder (`buildPlaylistQueueStartingFromTrack`) and use it from `onAddMediaItems`/`resolveRequestedMediaItems`.

## 1.67.16 (2026-03-06)
- Main screen: live-stream title polling now continues while the user stays on the Main page, even without active playback.
- Main screen: when the live track changes on Main, the app now resolves/sends the fresh artwork and title into player metadata cache so the player is ready before playback starts.
- Files/Modules: `app/src/main/java/lradio/app/MainActivity.kt`, `app/src/main/java/lradio/app/screens/MainScreen.kt`, `app/src/main/java/lradio/app/RadioService.kt`
- Migration: port the Main-page live polling/broadcast flow and the new `EXTRA_ARTWORK_URL` handling in `RadioService`.

## 1.67.15 (2026-03-06)
- Android Auto: improved artwork quality by prioritizing higher-resolution cover lookup, and kept MixShows on show-cover artwork only.
- Android Auto: `Default` is consistently shown as **Main** in playlist browsing.
- Android Auto: live-stream like feedback is now visible in the now-playing area (heart turns orange after liking) and the likes count still remains visible.
- Android Auto: **Add to playlist** now checks whether the current track already exists in any user playlist; if yes, the button is shown in orange immediately.
- Android Auto: playlist playback now exposes **Shuffle** and **Repeat playlist** buttons; MixShows playlist playback additionally exposes **Next mix**.
- Files/Modules: `app/src/main/java/lradio/app/RadioService.kt`, `app/src/main/res/drawable/ic_auto_heart_filled_orange.xml`, `app/src/main/res/drawable/ic_auto_shuffle_white.xml`, `app/src/main/res/drawable/ic_auto_shuffle_orange.xml`, `app/src/main/res/drawable/ic_auto_repeat_white.xml`, `app/src/main/res/drawable/ic_auto_repeat_orange.xml`, `app/src/main/res/drawable/ic_auto_skip_next_white.xml`
- Migration: port the updated Android Auto custom-command layout/state handling in `RadioService`, plus the new drawable resources for like/add/shuffle/repeat/next-mix button states.

## 1.67.14 (2026-03-06)
- Stats: made the **Top installs/users (by time)** section collapsible/expandable to reduce vertical clutter on the page.
- Files/Modules: `app/src/main/java/lradio/app/screens/StatsScreen.kt`
- Migration: port the `topUsersExpanded` state and the clickable header wrapper around the top-users list in `StatsScreen`.

## 1.67.13 (2026-03-06)
- User screen: added vertical scrolling on the signed-in user page so all profile data/actions remain reachable when content does not fit.
- User screen: in landscape mode the profile action buttons are now kept in a single row instead of two rows, reducing oversized stretched buttons.
- Files/Modules: `app/src/main/java/lradio/app/screens/RegistrationScreen.kt`
- Migration: port the scroll-enabled root column and the new landscape-specific action-row layout from `RegistrationScreen`.

## 1.67.12 (2026-03-06)
- Android Auto: added **Like** and **Add to playlist** actions to the now-playing area via Media3 custom command buttons.
- Android Auto: the playback actions operate on the current track (live or on-demand); **Add to playlist** saves into the default/main playlist.
- Files/Modules: `app/src/main/java/lradio/app/RadioService.kt`
- Migration: port the new Media3 custom commands/layout in `RadioService` (`ACTION_LIKE_CURRENT`, `ACTION_ADD_CURRENT_TO_DEFAULT_PLAYLIST`, `buildNowPlayingCommandButtons`, current-track action resolver).

## 1.67.11 (2026-03-06)
- Android Auto: playlist/track items now carry artwork lookup logic so covers can be shown in the car browser and during playlist playback.
- Android Auto: added an **Add current track to <playlist>** action inside each playlist, allowing the currently playing track to be saved from the car UI.
- Files/Modules: `app/src/main/java/lradio/app/RadioService.kt`
- Migration: port the new Android Auto media IDs/action item handling from `RadioService` (`playlist_add_current::...`) together with the playlist artwork resolver and current-track-to-playlist helper.

## 1.67.10 (2026-03-06)
- Android Auto: added a browsable **Playlists** section alongside HQ/LQ live streams.
- Android Auto: user playlists are now listed dynamically from the Playlist API, and each playlist exposes its tracks for playback in the car UI.
- Android Auto: added a **Play <playlist>** action inside each playlist to start the whole playlist queue directly from Android Auto.
- Files/Modules: `app/src/main/java/lradio/app/RadioService.kt`
- Migration: port the Android Auto browse tree changes from `RadioService` (new playlist root, playlist children, queue resolution in `onAddMediaItems`) and keep the playlist track URL/artwork builders in sync with `MyPlaylistScreen`.

## 1.67.9 (2026-03-06)
- Live streams: the player now keeps the previous stream cover visible while resolving the next track artwork instead of instantly falling back to the radio background.
- Live streams: Main screen artwork lookup now uses the shared `ArtworkRepository` (same lookup path as playlists), improving cover detection for stream tracks.

## 1.67.7 (2026-03-06)
- Background playback: live track change handling is now performed directly inside `RadioService`, so notification metadata/artwork updates no longer depend on the Main screen being open.
- Background playback: added ICY metadata listener in the service and kept polling as a fallback, so track changes while the app is in background trigger artwork refresh requests.
- Performance: prevent duplicate simultaneous artwork refresh requests for the same live track in the service.

## 1.67.6 (2026-03-06)
- User: added a divider after the profile action buttons on the logged-in user page.
- User: added a “Keep screen on during playback” toggle on the logged-in user page.
- Playback: when the toggle is enabled, the app keeps the screen awake only while audio is playing.

## 1.66.6 (2026-03-05)

## 1.67.5 (2026-03-05)
- Fix: remove duplicate playJob declaration in PlaylistDetailsView (compile fix).

## 1.67.4 (2026-03-05)
- Fix: PlaylistDetailsView now owns playScope/playJob for queue rebuild (compile fix).
- Fix: remove duplicate scope declaration in MyPlaylistScreen (compile fix).

## 1.67.3 (2026-03-05)
- Fix: restore scope/playJob state inside PlaylistDetailsView for playlist queue rebuild (compile fix).

## 1.67.0 (2026-03-05)
- Fix: PlaylistDetailsView now owns coroutine scope/job for queue rebuild (compile fix).
- Performance: cancel previous queue rebuild job when switching playlists.

## 1.66.9 (2026-03-05)
- UI: enable OnBackInvokedCallback in manifest (removes system warning on Android 13+).
- Performance: cancel previous playlist play job when switching playlists; avoid heavy work on main thread during queue rebuild.

## 1.66.8 (2026-03-05)
- Fix: MixShowDetailsScreen duration uses safe-call with nullable MediaController (compile fix).

## 1.66.7 (2026-03-05)
- Maintenance: clean remaining Kotlin warnings (UNUSED_PARAMETER, unnecessary safe call, unused var).

## 1.66.5 (2026-03-05)
- Fix: playlist switch now resumes correct track/position immediately (no stale track from previous playlist).
- Fix: top Play/Pause now toggles pause correctly during playlist playback.
- UI: stream/playlist dropdown uses HorizontalDivider (no deprecated Divider).
- Maintenance: update deprecated icons to AutoMirrored variants; suppress system bar color deprecation; clean unused params/vars.

- Player dropdown: removed “(default)” suffix from Main Playlist label.
- Player dropdown: selecting an Lradio stream (HQ/LQ) now starts playback immediately; if user is not on Main screen, app navigates to Main while keeping playback.
- Player dropdown: selecting a playlist now navigates directly into that playlist screen (not the root list) **and autostarts playback** from the last saved position.
- Fix: opening a playlist from the player dropdown now goes **directly** into the selected playlist details without briefly showing the root playlists grid.
- Fix: prevented occasional crash when switching playlists during autoplay (ConcurrentModificationException) by snapshotting the track list before building Media3 queue.


## 1.66.4 (2026-03-03)

- Fix: pass openState into PlaylistDetailsView (resolved openState unresolved reference / Variable expected errors).

## 1.66.1 (2026-03-03)
## 1.66.3 (2026-03-03)

- Fix MyPlaylistScreen compile errors (playlist open state variables scope).


- Hotfix: fixed compilation errors in MyPlaylistScreen (pending autoplay state + playlist position helpers).

## 1.66 (2026-03-03)

- Player bar: added user playlists to playback source dropdown (live streams + playlists).
- Play from dropdown: when a playlist is selected and user presses Play, the app opens that playlist page and resumes playback from the last saved position (per track).

## 1.65 (2026-03-03)

- Android Auto: embed artwork into MediaSession metadata for on-demand tracks (playlist/podcast) so cover is reliably shown (artworkData fallback for clients that ignore artworkUri).
- Android Auto: ensure playlist items are marked playable + expose seek/play controls when content is seekable.

## 1.64 (2026-03-03)
- Fix: MixShowsScreen compilation error (DaySection now receives showLikes map).

## 1.63 (2026-03-03)
- MixShows: show aggregated likes counter for each MixShow in the schedule list (sum of likes of all its episodes from `http://lradio.in/data/main.txt`).

## 1.62 (2026-03-03)
- Fix: MainScreen.kt compilation errors (duplicate parameter + invalid requestKey reference).

## 1.61 (2026-03-03)
- Main: enable Like + Add to playlist for on-air MixShows **only when** the current episode exists in `http://lradio.in/data/main.txt` (match by name without `.mp3`).
- Main → Tracks played: fix Like and Add to playlist for MixShow episodes (use MixShows playlist instead of default when applicable).
- Menu: hide the Podcast пункт.

## 1.60 (2026-02-20)
- MixShows: reworked schedule list UI to match the main screen “On Air Today” styling (dark cards, author + orange On Air label, time aligned to the right).
- MixShows: day headers restyled to match the main screen section header while preserving the same grouping-by-day logic.

## 1.57 (2026-02-20)
- Top40: prefer high-res cover URL for the expanded card (don’t let cached low-res thumbnail override it).
- Top40: relax online detection (don’t require VALIDATED capability) so cover/wave downloads work on more networks.
- Top40: waveform download is attempted when expanding even if connectivity state is reported imperfectly (still safely fails when offline).

## 1.56 (2026-02-20)
- Top40: remove style text overlay from mini (thumbnail) covers.
- Top40: cache and display a dedicated large cover image for the expanded dropdown (better quality offline).
- Top40: fix track signature (waveform) lookup to use `/base/<style>/Waves/<track name without .mp3>.png` (HTTPS, proper URL encoding) and cache it for offline.

## 1.55 (2026-02-20)
- Top40: fix `Unresolved reference: context` by using `LocalContext.current` in composables.
- Top40: resolve Coil `ImageRequest.Builder` overload ambiguity by restoring proper Context variable (compilation fix).

## 1.54 (2026-02-20)
- Top40: fix Compose compilation error (capture LocalContext outside LaunchedEffect).

## 1.53 (2026-02-20)
- Top40: hide `.mp3` extension in displayed track titles (do not show file suffix).
- Top40: persist artwork covers to disk cache (reused when offline).
- Top40: store TOP40 list history locally and show it when the app starts offline.
- Top40: seekbar dropdown now uses the track waveform “signature” as a background (cached to disk for offline use).

## 1.52 (2026-02-20)
- Top40: track list rows are now formatted like **My Playlists** (thumbnail + single-line title + style/likes row), while keeping the expandable action menu under each track.

## 1.51 (2026-02-20)
- Live streams: apply station-prefix sanitization to MediaSession metadata **title** so the status bar notification and lock screen never show `LUGARADIO\\ ...` / `LUGA RADIO\\ ...`.

## 1.40 (2026-02-20)
- Main Player (radio streams): strip the "LUGA RADIO\\ " prefix from incoming track titles so it is not shown in Now Playing.

## 1.39 (2026-02-20)
- My Playlists: if track artwork is available (cached or remote), do not render the default cover behind it; keep crossfade effect. Default cover is shown only when artwork is missing or fails to load.

## 1.38 (2026-02-20)
- My Playlists: fix now-playing cover flicker by rendering the default cover as a centered (non-stretched) background and drawing the real artwork on top only when available (no Coil placeholder/error swaps).

## 1.36 (2026-02-20)
- My Playlists: stabilize the now-playing cover in the playlist to avoid "logo → bigger logo → cover" flicker on track switches.
- My Playlists: artwork loading is now strictly offline-friendly — use cached cover if present, fetch only when missing and online, otherwise fall back to the default player cover.

## 1.35 (2026-02-20)
- Fix: unify slider styling to Compose Material3 by adding missing SliderDefaults import (build/compile fix).

## 1.34 (2026-02-20)
- My Playlists: when waveform/signature background is available, hide the default gray slider track so the waveform is the visible background under the thumb.

## 1.33 (2026-02-20)
- My Playlists: use waveform/signature image as a background under the seek bar (slider) when available; if missing, keep the default seek bar UI.

## 1.32 (2026-02-20)
- My Playlists: show track waveform/signature image under the seek bar when available on the server (Waves/*.png next to the mp3).
- My Playlists: waveform images are cached on disk for offline playback; when offline, cached waveform (if present) is shown and no network requests are made.

## 1.31 (2026-02-20)
- My Playlists: in track dropdown actions, the "Offline" (download) icon is highlighted green only for downloaded tracks (independent of online/offline state).
- Scope: icon tinting is applied only inside the track action dropdown menu (list rows are unchanged).

## 1.30 (2026-02-20)
- My Playlists: "Offline" (download) icon in track dropdown actions is green for downloaded tracks both online and offline.

## 1.29 (2026-02-20)
- My Playlists: added offline-first behavior (no server sync when device has no internet) and local history cache for playlists/tracks.
- My Playlists: track artwork is kept in disk cache and fetched only when missing; no remote artwork lookup while offline.
- My Playlists: offline UI improvements — non-downloaded tracks are dimmed, "Offline" icon is green for downloaded tracks.
- My Playlists: added toggle to show only downloaded tracks.
- My Playlists: offline playback now skips online-only tracks (Prev/Next and auto-advance play only downloaded items).

## v618 (2026-02-13)
- Playlists: renamed "default" playlist label to "Main" and protected it from rename/delete.
- Playlists: fixed rename flow to respect API result; now updates list only when server confirms.
- Playlists: new seek bar for playlist-track playback.
- Playlists: when adding tracks to Main playlist, new tracks are placed at the top.
- Playlists: reduced top padding for header row.

## v603 (2026-02-13)
- EQ: added Viz on/off switch next to "EQ" in the equalizer dropdown menu.
- Privacy/Permissions: audio visualization data is used only when Viz is enabled; app requests RECORD_AUDIO permission on demand and remembers the granted status.
- UX: when Viz is off (or permission not granted), spectrum visualization is hidden.

## v599 (2026-02-13)
- Docs: added LogCat troubleshooting notes for WindowManager destroySurfaces and ashmem deprecation messages

## v598 (2026-02-13)
- Build: enabled new APK creator for Android 16KB alignment (android.experimental.enableNewApkCreator=true)
- Build: disabled JNI debugging in debug/release to avoid legacy packaging paths

## v597 (2026-02-13)
- Build: enable modern JNI libs packaging to satisfy Android 16 KB alignment requirement (packaging.jniLibs.useLegacyPackaging=false)

## v596 (2026-02-12)
- Cleanup: fix baseRepo name shadowing and remove unused MyPlaylistScreen(username) parameter

## v595 (2026-02-12)
- Fix: restore Now Playing 'style' variable (used for style overlay on artwork)

## v594 (2026-02-12)
- Fix: restore missing Now Playing 'style' variable and played-menu 'accent' variable after cleanup

## v593 (2026-02-12)
- Cleanup: removed unused variables (accent/style), fixed shadowed baseRepo, removed unused username parameter

## v592 (2026-02-12)
- UI: removed style label under Now Playing artwork (style remains overlaid on artwork)

## v591 (2026-02-12)
- Fix: MixShows covers restored by using correct HTTP image base: http://lradio.in/img/shows/
- air_base.txt source set to HTTP: http://lradio.in/data/air_base.txt (no HTTPS)

## v590 (2026-02-12)
- Fix: pass mixShowEntries to PlayedTrackRow in all call sites

## v589 (2026-02-12)
- Played tracks: MixShow detection via air_base.txt schedule
- Played track menu shows MIXSHOW badge and hides 'Add to Playlist' for MixShows

## v588 (2026-02-12)
- Fix: MixShow detection loop used placeholder call; now matches Now Playing against air_base.txt entries

## v587 (2026-02-12)
- MixShow detection switched to air_base.txt (schedule) over HTTP: http://lradio/data/air_base.txt
- Now Playing shows MIXSHOW tag + navigation icon; hides 'Add to Playlist' for MixShows

## v586 (2026-02-12)
- MixShows: use HTTP main.txt (http://lradio/data/main.txt) for MixShow detection
- Improve main.txt parser (section-aware + multi-column + fuzzy key match)
- Now Playing: MixShow detection runs independently of TrackBase metadata fetch

## v585 (2026-02-12)
- Fix: MixshowMainRepository constants (BASE_URL_HTTP/BASE_URL_HTTPS) compilation error

## v584 (2026-02-12)
- Fix: MixShow DB URL updated to http://lradio/data/main.txt (with https fallback)
- Now Playing: show MIXSHOW styled indicator + navigation icon when current track is in MixShows DB
- Hide 'Add to Playlist' for MixShow tracks; Like icon remains but inactive

## v583 (2026-02-12)
- Fix build: declare isNowMixShow state used by MixShow detection on MainScreen

## v582 (2026-02-12)
- Now Playing: detect MixShow episodes via main.txt
- Show MIXSHOW icon + label and styled navigation icon to MixShow details
- Hide 'Add to Playlist' for MixShow tracks; Like icon remains but inactive

## v575 (2026-02-12)
- Main screen: added style visualization under Now Playing track (genre label + icon)
- Matches the style visualization used in played tracks dropdown menu

## v574 (2026-02-12)
- Fixed syntax error in MyPlaylistScreen (missing newline after Text)

## v573 (2026-02-12)
- Fixed missing ImageVector import
- Fixed syntax error in MyPlaylistScreen
- Project builds successfully

## v572 (2026-02-12)
- History (Played tracks): like icon now matches Now Playing (same heart styling)
- Playlists: added hint for long-press drag reorder (reorder already supported)

## v571 (2026-02-12)
- Fixed normalizeSpaces regex string in PlaylistIds.kt (build fix)

## v570 (2026-02-12)
- Fixed Kotlin illegal escape "\s" in PlaylistIds.kt
- Project builds successfully

## v569 (2026-02-12)
- Fix: Dobavlenie trekov v pleylist teper rabotaet korrektno (svereno s api.php): otpravlyaem external_id + name iz kataloga, chtoby trek realno popadal v items.txt na servere.
- Fix: Vernul knopku Add to Playlist v vypadayushchem menyu spiska proigrannykh trekov.
- Fix: TOP40: Add to playlist teper obrashchaetsya k serveru i pokazyvaet realnyy rezultat (ok/oshibka).

## v568 (2026-02-12)
- Fix: Playlists teper obnovlyaet pleylisty/treki pri vozvrate na ekran (ON_RESUME) i korrektno ispolzuet default playlist, dazhe esli selectedId = null. Eto reshaet situatsiyu, kogda trek dobavilsya, no ne otobrazhalsya v spiske.


## v567 (2026-02-12)
- Fix: ustranen vylet pri pervom otkrytii Playlists (Compose runtime ArrayIndexOutOfBounds iz-za uslovnogo remember/return vnutri Column); sostoyanie menyu vyneseno vyshe, ranniy return ubran.


## v566 (2026-02-12)
- Fix: ispravlena oshibka kompilyatsii TOP40 (nekorrektno zakrytyy Text() i dubliruyushchiysya/bityy IconButton dlya pleylistov).


## v565 (2026-02-12)
- Playlists: dobavlen klient PHP TXT API (token login + CRUD pleylistov + poluchenie trekov + reorder).
- Auth: pri uspeshnom Sign In dopolnitelno zaprashivaetsya token Playlist API; pri Sign Out token ochishchaetsya.
- My Playlist: realizovan ekran pleylistov dlya zaloginennykh (spisok/sozdanie/pereimenovanie/udalenie, udalenie trekov, reorder trekov cherez long-press drag).
- Add to playlist: dobavlena knopka “Add to playlist” dlya TOP40 i dlya Now Playing (dobavlyaet trek v default playlist na servere).
- Server: PHP realizatsiya TXT API dobavlena v proekt dlya deploya: `server/playlists_txtapi/`.


## v564 (2026-02-12)
- Main: ubrano skachivanie trekov (Now Playing + Tracks played).
- TOP40: ubrano skachivanie trekov iz spiska.
- Note: skachivanie miksov/podkastov ostavleno bez izmeneniy.
- Files/Modules: `app/src/main/java/lradio/app/screens/MainScreen.kt`, `app/src/main/java/lradio/app/screens/Top40Screen.kt`.
- Migration: zamenit tselikom `MainScreen.kt` i `Top40Screen.kt` (udaleny knopki/eksheny Download i helper-logika trekovogo download).


## v325 (2026-02-02)
- EQ: peredelan UI ekvalayzera v interaktivnyy grafik s tochkami (po polosam) soedinyonnymi liniyami.
- EQ: upravlenie stalo bolee intuitivnym — tyanut tochku vverkh/vniz (ili nachat drag v nuzhnoy polose) dlya mgnovennogo primeneniya.
- Files/Modules: `app/src/main/java/lradio/app/MainActivity.kt` (novyy `EqualizerGraph()` + zamena vertikalnykh Slider'ov).
- Migration: zamenit blok EQ UI v `MainActivity.kt` (panel gromkosti/ekvalayzera) i dobavit composable `EqualizerGraph()` + importy dlya Canvas/drag.

## v297 (2026-02-01)
- Main: korrektnaya logika obnovleniya tekushchego treka i spiska otygrannykh (obnovlyaem UI i ishchem novye arty tolko pri izmeneniyakh v potoke/istorii).
- Main: dobavlen pull-to-refresh (zhest vniz na ekrane Main) s indikatorom obnovleniya.
- Main: dobavlen lokalnyy kesh (trek seychas + istoriya + naydennye kartinki) chtoby pri starte bez interneta pokazyvalis poslednie dannye.
- Files/Modules: MainScreen.kt.
- Migration: zamenit tselikom fayl `app/src/main/java/lradio/app/screens/MainScreen.kt` (dobavleny SharedPreferences-kesh, ruchnoy refresh po vkhodu na Main i pull-to-refresh, obnovleniya tolko pri izmenenii istorii).

# LRadioKotlinStarter (v47)

Fix:
- Ispravlena oshibka kompilyatsii `Unresolved reference: volume`.
  Teper `TopPlayerBar` prinimaet `volume: Float` i peredayot ego v `PlayingIndicator`.

- Dobavlen filtr nazvaniy trekov: `perebived`, `short`, `chas` ne pokazyvaem.
- Dobavlena ikonka prilozheniya iz `lugaradio_logo.png` (AndroidManifest -> android:icon).
- Ispravleno slovo filtra: `perebived` → `perebivka`.

- Filtry nazvaniy vyneseny v `Set<String> BLOCKED_TRACK_KEYWORDS` (udobno dlya nastroek / DataStore).

- Udalena neispolzuemaya peremennaya `volFactor` (warning cleanup).

- Status bar / notification: zagolovok uvedomleniya 'Lugaradio', tekst beryotsya iz Shoutcast currentsong (8002) i otpravlyaetsya v RadioService dlya obnovleniya uvedomleniya.
- Application label (AndroidManifest): 'Lugaradio'.

- Ubrano preduprezhdenie: neispolzuemyy parametr `volume` v PlayingIndicator.
- Obnovlyon stopForeground: ispolzuetsya STOP_FOREGROUND_DETACH (bez deprecated API).

## Screen structure
- `MainActivity.kt`: verkhniy pleer + menyu + navigatsiya.
- `lradio/app/screens/`: ekrany vyneseny v otdelnye fayly.

- Kazhdyy ekran vynesen v otdelnyy fayl v `lradio/app/screens/`.

## Main Screen
- Ekran Main ochishchen.
- Po tsentru otobrazhaetsya kartinka iz interneta po nazvaniyu tekushchego treka (Unsplash dynamic URL).


## ChatGPT branch

This project uses a separate branch for working with ChatGPT:

**Branch:** `chat-gpt`

Purpose:
- eksperimenty s UI
- dorabotka menyu i navigatsii
- tsvetovye skhemy
- animatsii i UX

### Base version
Work in the `chat-gpt` branch starts from version:

**v92**

This version is considered stable and is used as a rollback point
in case of errors or unsuccessful experiments.

### Instructions
Detailed working rules are described in the file:

`CHATGPT_BRANCH_INSTRUCTIONS.md`
---

## 🧩 Rule for the next archives (important for migration to a new branch)

Starting with the next version, in **every new archive** you must update this `Readme.Md` file:

1) Add a new version block at the very top using this template:

```md
## vXXX (YYYY-MM-DD)
- Korotko: chto izmenili
- Files/Modules: perechislit klyuchevye fayly (esli vazhno)
- Migration: chto nuzhno perenesti/zamenit pri perenose v druguyu vetku
```

2) In **"Migration"**, always write **specific, actionable instructions** so changes can be ported to another branch without diffing the whole project:
- kakie fayly zamenit tselikom
- kakie stroki/funktsii dobavleny
- kakie URL/parametry izmeneny
- chto vazhno dlya sovmestimosti (naprimer, izmeneniya v `AuthStore` / `UserSession`)

3) Numbering must be **strictly sequential**:
- imya zip: `..._vXXX_chatgpt.zip`
- imya kornevoy papki vnutri zip: `..._vXXX_chatgpt`
- zapis v `CHANGELOG.md` + zapis v `Readme.Md` dolzhny imet tot zhe nomer versii

> This rule exists so migrations to a new branch can be done quickly and work can continue.


---

### v533
- Chat: strogo tolko poslednie 15 soobshcheniy (server + kesh). Starye soobshcheniya ne otobrazhayutsya.


---

### v534
- Chat: pod avatarkoy pokazyvaetsya flag strany polzovatelya (esli strana opredelena v baze/profile).


---

### v535
- Chat: under avatar shows a small country flag (emoji) if user country is defined in user DB; otherwise hidden.


---

### v536
- About: oformlena minimalistichnaya stranitsa s opisaniem i klikabelnym kontaktom.


---

### v537
- Analytics: dobavleno logirovanie ispolzovaniya prilozheniya na `lradio.in` (file-based API): `app_open`, `session_start`, `session_end` (+duration).
- Analytics: pri nalichii logina (username) vypolnyaetsya best-effort privyazka `install_id -> user_id` cherez `/api/link.php`.
- Files/Modules: dobavlen `app/src/main/java/lradio/app/analytics/AnalyticsLogger.kt`, podklyucheno v `MainActivity.kt` cherez lifecycle `ON_START/ON_STOP`.
- Migration: perenesti novyy fayl `AnalyticsLogger.kt` i vstavki v `MainActivity.kt` (initsializatsiya `analytics` + `DisposableEffect` lifecycle + `analytics.linkUserIfNeeded` v `LaunchedEffect`).


## v538
- Analytics now reuses existing API key "QaZwSxEdC1209" (no duplicate secrets)


## v539
- Analytics: switched endpoints to HTTP to avoid TLS issues on old server.
- Analytics: added Logcat diagnostics for request success/failure.


## v540
- Fix: analytics requests include api_key query parameter to avoid header stripping (401).
- Fix: improved analytics Logcat diagnostics (apiKey length, error body).


## v544
- Added Admin-only Stats button on user page (accountType==3).
- Added StatsScreen with charts and top installs list, fetching daily stats from /api/stats.php.
- Built from stable v540 to avoid Compose runtime issues.


## v545
- Fix: MainActivity Stats navigation syntax (proper braces/when branches) to compile on Kotlin.


## v546
- Fix: MainActivity BackHandler 'when' block was corrupted by Stats insertion (else not last, missing braces).
- Fix: Removed StatsScreen composable call from BackHandler.


## v547
- Fix: crash when opening Admin Stats (Compose runtime group mismatch). StatsScreen now renders via a single `when {}` block without early returns inside the Column scope.
- Files/Modules: `app/src/main/java/lradio/app/screens/StatsScreen.kt`.
- Migration: zamenit fayl `StatsScreen.kt` tselikom.


## v552
- Users (Admin): knopka `Stats` perenesena **pid** `Edit` ta `Sign Out`.
- Users (Admin): dodano knopku `Listeners` poruch zi `Stats` (pleyskholder-ekran dlya maybutnoyi analitiki).
- Access: prava administratora zmineno z `accountType == 3` na `accountType == 1` (u Users ta dlya dostupu do Stats/Listeners).
- Files/Modules: `app/src/main/java/lradio/app/screens/RegistrationScreen.kt`, `app/src/main/java/lradio/app/MainActivity.kt`, `app/src/main/java/lradio/app/screens/ListenersScreen.kt`.


## v551
- Fixed: ispravleny oshibki kompilyatsii v `StatsScreen.kt` (v550 ne sobiralsya).
- UI: grafiki/kartochki/spisok Top installs idut strogo **odin pod drugim** + skroll.
- Charts: dobavleny podpisi osey **X (daty)** i **Y (znacheniya)** dlya luchshey chitaemosti.
- Files/Modules: `app/src/main/java/lradio/app/screens/StatsScreen.kt`.


## v550
- UI: grafiki v Admin Stats teper razmeshcheny korrektno **odin pod drugim**.
- UI: dobavlena **prokrutka vniz** (edinyy `LazyColumn` vmesto vlozhennykh spiskov/weight), chtoby kontent ne "lomal" verstku.
- Charts: dobavleny osi i podpisi shkal **X i Y** (minimalnye metki dat po X, znacheniya po Y).
- Files/Modules: `app/src/main/java/lradio/app/screens/StatsScreen.kt`.
- Migration: zamenit `StatsScreen.kt` tselikom.

## v549
- Fix: ispravlena oshibka kompilyatsii v Admin Stats (lishnie tokeny v vyzove `Text(...)`).
- Files/Modules: `app/src/main/java/lradio/app/screens/StatsScreen.kt`.
- Migration: zamenit `StatsScreen.kt` tselikom.

## v548
- Admin Stats: dobavleny grafiki Opens i Sessions.
- Admin Stats: dobavlen grafik Avg session po dnyam (sekundy = total_time_sec / total_sessions).
- Admin Stats: dobavlen grafik “New installs per day”.
  - Esli na servere dostupen `installs.json` (ili `api/installs.json`) — schitaem tochnye instally po date sozdaniya.
  - Esli net — fallback: “within selected window” (pervye poyavleniya install_id v predelakh vybrannogo perioda).
- Files/Modules: `app/src/main/java/lradio/app/screens/StatsScreen.kt`.
- Migration: zamenit `StatsScreen.kt` tselikom.





## Versions

### 1.62 (2026-03-03)

- Fix: MainScreen.kt compilation errors (duplicate parameter + invalid requestKey reference).
- No functional changes vs 1.61; this is a build-fix patch release.

### 1.51
- Fixed artwork/title synchronization in notification and lock screen for live radio streams (no more delayed previous-cover display).

- **v649** (2026-02-15) — List rows alpha set to 0.45f in Tracks Played/Top40; removed edit overlay on default playlist Main.
- **v648** (2026-02-15) — Top40: transparent header bar under “TOP 40:”.
- v646 (2026-02-15) — UI: Top40 section header typography matches Playlists title size (titleSmall / SemiBold).
- v645 (2026-02-15) — UI: Top40 rows now use the same alternating light/dark shading with transparency as Tracks played.
- v644 (2026-02-15) — Maintenance: packaging/version bump (no functional changes).
- v643 (2026-02-15) — Maintenance: packaging/version bump (no functional changes).
- v642 (2026-02-15) — Maintenance: packaging/version bump (no functional changes).
- v641 (2026-02-15) — Maintenance: packaging/version bump (no functional changes).
- v640 (2026-02-15) — UI: "Tracks played" rows now alternate light/dark again while still transparent (alpha = 0.25).
- v639 (2026-02-15) — UI: make "Tracks played" rows **95% transparent** (alpha = 0.05).
- v638 (2026-02-15) — UI: initial attempt at transparency used 95% opacity (alpha = 0.95) — barely visible.
- v637 (2026-02-14) — Cleanup: remove unused MyPlaylistScreen parameters/vars (onPlayPause/onRestart/currentUri/enqOk); update caller accordingly.
- v636 (2026-02-14) — Cleanup: remove unused vars/params; replace deprecated icons with AutoMirrored variants.
- v635 (2026-02-14) — Playlists: rename endpoint supports POST JSON; add X-HTTP-Method-Override: PATCH for compatibility.
- v631 (2026-02-14): Playlists — fix rename (server expects POST with query params: `playlists/rename&id=...&name=...`); log non-2xx Playlist API responses (tag `PlaylistApi`).
- v629 (2026-02-14): Fix build — MyPlaylistScreen queue builder now launches in a valid Main coroutine scope (resolves missing scope / withContext errors).
- v628 (2026-02-14): Fix compile (MyPlaylistScreen): coroutine-safe metadata/artwork fetch, fix syntax/brace issues, add missing import.
- v627 (2026-02-14): Playlists — background notification/lockscreen controls (Prev/Play-Pause/Next) + artwork when playing playlists; large cover placeholder (logo on white background) when missing/no track selected.
- v626 (2026-02-14): Playlists — auto-advance to next track on finish; swapped active/inactive row highlights; deleting playlist removes offline files; row actions menu opens under full row with one-line icon actions.
- v625 (2026-02-14): Playlists — improved large cover quality (use high-res artwork lookup + dedicated cover cache key).
- v624 (2026-02-13): Fix playlist playback cover/auto-play sync (seek → Next) and race conditions.
- v621 (2026-02-13): Playlists — remove global screen padding (restores expected side paddings + tighter top spacing); fix playlist cover mismatch by hashing artwork cache keys and recomputing cover on externalId changes.
- v623 (2026-02-13): Playlists list padding/rounded items restored; cover sync after seek+next; delete offline file on removal.
- v620 (2026-02-13): Playlists — restore normal side paddings + tighter top spacing; playlist track playback now pushes title/artwork to global player; Next/Prev after seeking correctly switches audio (uses mediaId + playWhenReady).
- v619 (2026-02-13): Fix build — playlists seek bar state vars were missing in MyPlaylistScreen.kt.
- v618 (2026-02-13): Playlists — rename default→Main (protected), fix rename behavior, insert new tracks to top, add seek bar, reduce top padding.
- v617 (2026-02-13): Fix build in My Playlists — removed extra closing braces in MyPlaylistScreen.kt.
- v616 (2026-02-13): My Playlists UI polish (cover size like Main, track rows like Tracks played, header typography, iconized menu).
- v615 (2026-02-13): Fix: My Playlists build — removed invalid/duplicate imports in MyPlaylistScreen.kt.
- v614 (2026-02-13): My Playlists improvements — playlist player cover now matches Main size; track artwork cached on disk for offline start; playlist tracks shown without ".mp3"; likes displayed as ♥ N next to style; tap track opens actions menu (Play / Move / Remove / Listen offline); long-press + drag reorders tracks and persists order.
- v613 (2026-02-13): Playlist player: play tracks from My Playlists via base.txt mp3 mapping; update artwork/title in main player + notifications/lock-screen.
- **v611** (2026-02-13) — Fix: added missing Material icon imports for My Playlists style icons.
- v610 (2026-02-13): My Playlists opens to playlists grid (catalog) by default; playlist details shows per-playlist "current" track from history (or first), with style icon + read-only likes and prev/play-pause/next/repeat/shuffle controls.
- v609 (2026-02-13): Fix crash in My Playlists on Android 13+ (receiver export flag).

- v608 (2026-02-13): Fix My Playlists build errors (play controls callbacks + pointerInput import).
- v607 (2026-02-13): My Playlists cover-grid UI + per-playlist edit (rename/delete) + playlist details screen with Now Playing header and scrollable tracks.
- **v606 (2026-02-13)**: UI: global vertical gradient background on all screens (top = current red background, bottom = near-black dark gray).
- **v605 (2026-02-13)**: UI: EQ dropdown/graph block keeps the same height with Viz ON or OFF (sliders remain udobny); spectrum only shows when Viz enabled + permission granted.
- **v604 (2026-02-13)**: Fix: EQ Viz toggle implementation — resolved Kotlin compile errors and correctly wired Viz switch through VolumePanel params; Viz prefs helpers restored.
- **v603 (2026-02-13)**: EQ: added explicit Viz toggle in EQ dropdown; RECORD_AUDIO requested only when Viz enabled; spectrum/Visualizer runs only when Viz ON + permission granted.
- **v602 (2026-02-13)**: MixShow detection tightened — hide "Add to playlist" only when BOTH MixShow author and title match (Tracks Played + Now Playing).
- **v601 (2026-02-13)**: Tracks Played: Like button implemented (server update + 3-minute throttle); like errors normalized to English.
- **v600 (2026-02-13)**: Top40 likes fixed (send correct catalog title); Top40 notifications/toasts are English-only.
- **v599 (2026-02-13)**: Docs: added LogCat troubleshooting notes for WindowManager destroySurfaces and ashmem deprecation messages.
- **v598 (2026-02-13)**: Build: enable new APK creator for Android 16KB alignment; disable JNI debugging to avoid legacy packaging.
- **v597 (2026-02-13)**: Build: modern JNI libs packaging to satisfy Android 16 KB alignment requirement.

- **v568 (2026-02-12)**: Playlists refresh on resume; newly added tracks show up; fallback to defaultId if selectedId null.
- **v563 (2026-02-12)**: Fix AnalyticsLogger compile issue after cleanup.
- **v562 (2026-02-12)**: Cleaned build warnings.
- **v561 (2026-02-12)**: After user delete — force Sign Out and return to Main.
- **v560 (2026-02-12)**: Edit User — auto Sign Out after delete.
- **v558 (2026-02-12)**: Edit User UI: Save Changes + Cancel in one row; Delete user on next row (half-width, left, dark).
- **v556 (2026-02-12)**: Edit User: restore large centered "Save Changes"; make "Delete user" half-width, left-aligned, and darker.
- **v555 (2026-02-12)**: Edit User: add Delete user button with confirmation; implement delete request via edit_userdata.php?action=delete.
- **v554 (2026-02-11)**: Fix navigation levels: Back from Admin Stats/Listeners returns to Users/Registration instead of Main.
- **v553 (2026-02-11)**: Fix compile: add Screen.Listeners branch in MainActivity background 'when'.


### v633
- Fix: playlist rename — match server OkHttp example: POST JSON body {"name":...} to playlists/rename with Authorization Bearer.

### v632
- Fix: playlist rename (HTTP 404 not_found) — send POST as x-www-form-urlencoded + id in query; add compatibility fields.

## 1.08 - 2026-02-19
### Added
- Implemented Listeners analytics screen
- Fetching listener data from http://lradio.in/data/peak.txt
- Time filters: 1h, 2h, 6h, 12h, 24h
- Line chart visualization by time, listeners count and channel



## 1.09 - 2026-02-19
### Changed
- Listeners screen: correct 5-minute step bucketing (like server-side PHP peak logic)
- Multi-series chart: Total + per-channel lines (192/128/256/64) with legend
- Added X-axis labels and grid/axes styling
- Redesigned UI: red top panel with time-range buttons (1/2/6/12/24h)
- Added in-memory caching for fetched peak.txt
- Added auto-refresh with configurable interval



## 1.10 - 2026-02-19
### Fixed
- Listeners chart: fixed build error by importing nativeCanvas for text drawing.



## 1.11 - 2026-02-19
### Changed
- Listeners chart parsing now matches PHP block structure (head + channels) and forward-fills missing data to prevent false drops to 0 after file cut.
- X-axis labels switched to time format HH:mm (every 10 minutes).
- Title matches server wording: "График за последние N ... , шаг 5 мин".
- Removed series 256 and 64 from the chart/legend (Total still counts all channels).



## 1.12 - 2026-02-19
### Fixed
- Listeners chart: reverted to timestamp-based parsing and added seeding+forward-fill to eliminate false drops to 0 without breaking the graph.
### Changed
- X-axis time labels now shown only at start and end (HH:mm) for clarity.
- Legend now shows labels for Total, 192, 128 (256/64 remain hidden).



## 1.15 - 2026-02-19
### Changed
- Listeners: styled like Stats (TopAppBar with back arrow), compact time buttons in one row.
- Added "Текущие значения" block (Total/192/128) synced with chart refresh.
- Added live clients list (IP + Player from Icecast admin XML) synced with chart refresh.
### Kept
- Stable chart parsing (seed + forward-fill) to prevent false 0 drops.



## 1.16 - 2026-02-19
### Changed
- Listeners: removed title, kept only Back arrow + text on transparent background.
- Removed "Текущие значения" block.
- Chart container background switched to grey (closer to Stats look).
- Added page scrolling when content doesn't fit.
- Landscape: responsive split layout (chart left, clients right) with scrolling.



## 1.17 - 2026-02-19
### Changed
- Screen background is transparent (to show parent red→dark gradient).
- Chart plot area background switched to dark grey (Stats-like).
- Landscape: chart keeps fixed size; whole page scrolls (no nested scroll blocks).
- Clients list fully expands on the page (page scroll), and includes both streams:
  - 192: :8000 admin.xml
  - 128: :8002 admin.xml



## 1.18 - 2026-02-19
### Fixed
- Compose crash on Listeners screen (removed early return inside composable; stabilized composition tree in clients block).



## 1.19 - 2026-02-19
### Changed
- Clients section now matches website layout:
  - Summary counts (192/128/Total) at top.
  - Per-channel rows with two columns: IP+Player and Listening time.
- Clients parsed per <listener> block from both endpoints (:8000 and :8002), including duration seconds.



## 1.20 - 2026-02-19
### Fixed
- Kotlin compile error in ListenersScreen (removed stray duplicate fetchAllClients block inserted in 1.19 build).



## 1.21 - 2026-02-19
### Changed
- Summary (192/128/Total) now sits on the same dark-grey background as chart area.
- Total row highlight switched to dark red with 97% opacity (instead of yellow).
- Client rows now use alternating backgrounds like Top40 (light/dark stripes).



## 1.22 - 2026-02-19
### Changed
- Back button: text moved closer to arrow (single compact TextButton with icon+label).
- Chart legend moved to top area above plot, and plot now uses full container width (no reserved right margin).



## 1.24 - 2026-02-19
### Fixed
- Chart legend moved above plot area without breaking Kotlin file structure; restored compilation.
### Changed
- Legend is now placed above Canvas inside the same dark-grey chart container (no overlap).



## 1.25 - 2026-02-19
### Fixed
- Kotlin compile error in ListenersScreen (removed stray duplicated LegendItem fragment that caused 'Expecting a top level declaration').



## 1.26 - 2026-02-19
### Fixed
- Kotlin compile error in ListenersScreen (removed extra closing brace after LegendItem).



## 1.27 - 2026-02-20
### Added
- GeoIP lookup for listener IPs (country + city) using HTTPS ipapi.co endpoint.
- Country flag + location displayed inline with IP in clients table.
### Changed
- In-memory caching for geo results (24h TTL) with per-refresh lookup limit to reduce API usage.



## 1.28 - 2026-02-20
### Fixed
- Kotlin compile error: geoByIp scope (passed geo map into ClientsBlockFull and row rendering).

## Version 1.43
- Hotfix: fixed Kotlin imports order in MainScreen (build fix).
- Keeps: trims "LUGA RADIO\ " prefix from radio stream titles.


### 1.45
- Radio streams: if Now Playing title starts with `LUGA RADIO\\` (or variants), it is removed before displaying.

### 1.46
- Radio streams: also remove prefix when it comes as `LUGARADIO\\ ...` (without space).

### 1.48
- Radio streams: sanitize titles at the source (ICY + /7.html) before passing into the top player bar and before broadcasting to RadioService, so the prefix is removed consistently in the header UI.

### 1.49
- Radio streams: apply the same title sanitization to MediaSession metadata so notifications and lock-screen media cards do not show station prefixes (`LUGA RADIO\\` / `LUGARADIO\\`).

### 1.58
- Top40: signatures (waveform) now load via HTTP (per server layout).
- Top40: fixed blurry enlarged covers by prioritizing hi-res sources and avoiding caching low-res art into the large-cover cache.

### 1.59
- Top40: rank-based visual gradation (1..5 brighter, 6..20 slightly lighter, 21..40 unchanged).
- Top40 scoring: date weight penalty per month set to 1 (bonus for new tracks preserved).



## v1.64 (2026-02-20)
- MixShows: highlight current day header (On Air Today) with dark orange background
- MixShows: landscape layout in 2 columns (Mon–Thu left, Fri–Sun right)


## v1.82 (2026-02-20)
- MixShowDetails: fixed Kotlin compile errors (braces/helpers)
- MixShowDetails: Spotify-like blurred backdrop under show cover
- MixShowDetails: Available mixes list styled like Playlist, date column removed

## v1.82 (2026-02-20)
- MixShowDetails: restored global red→dark gradient background like other screens


## [1.83] - 2026-02-21

### Added / Updated
- MixShows: Dropdown redesigned to match Top40 style.
- Added cover artwork display.
- Added play/pause slider with signature waveform background (if available).
- Added MIXSHOW styled label.
- Added Like and Add-to-Playlist icons.



## [1.84] - 2026-02-21

### Fixed
- MixShows: Fixed missing Compose imports (IconButton/Icon/Slider/Icons and layout width).



## [1.85] - 2026-02-21

### Fixed / Updated
- MixShowDetails: Episode dropdown menu now matches Top40 dropdown style (cover + title + play button + seekbar with optional signature).
- MixShowDetails: Signature lookup for mixes uses http://lradio.in/mp3_lradio/main/podcast/Waves/<mix name>.png and falls back to standard slider.
- MixShowDetails: Added MIXSHOW label, Like icon, and Add-to-Playlist icon in dropdown.



## [1.86] - 2026-02-21

### Fixed
- MixShowDetails: Like action now uses shared sendTrackLike() API (LikeApi.kt).


## [1.87] - 2026-02-21

### Fixed
- MixShowDetailsScreen: fixed compilation errors (signature URL builder, removed missing urlExists helper, added missing imports).

## [1.88] - 2026-02-21

### Updated
- MixShows dropdown (MixShowDetailsScreen): slider row now matches Top40 layout (play button + slider + time on one line).
- Signature image is rendered as a background under the slider (no blocking existence-check; if file exists it displays).
- Bottom action icons are centered.

### Fixed
- Mix playback: Play/Pause in dropdown now starts playback in the main player via MediaController (updates notification/lockscreen) instead of navigating to EpisodePlayer screen.

## [1.89] - 2026-02-21

### Fixed
- MixShowDetailsScreen: added MediaController parameter and wired it through EpisodeDropdownMenu (fix unresolved 'controller' compilation).
- Removed navigation to EpisodePlayer from MixShow dropdown play action (play uses controller).

## [1.90] - 2026-02-21

### Updated
- MixShow dropdown: bottom action row icons are visually centered (fixed sizes + spacing).
- Add-to-playlist now uses PlaylistIds.externalIdFromName(...) and sends external_id + name to server (like Top40), improving success rate.

## [1.91] - 2026-02-21

### Fixed
- MixShow dropdown: bottom action icons are now truly centered by wrapping the group (no fill-width stretching).
- Add-to-playlist: switched to PlaylistApi.addTrackToDefault (same logic as Top40) using external_id from PlaylistIds to avoid server reject.

## [1.92] - 2026-02-21

### Fixed
- MixShowDetailsScreen: removed leftover duplicated bottom-row block that caused Kotlin syntax errors; build restored.

## [1.93] - 2026-02-21

### Fixed
- MixShowDetailsScreen: fixed missing closing braces that caused helpers to become local functions and broke compilation.
- Renamed local time formatter to formatMsLocal() and updated calls to avoid resolution issues.

## [1.94] - 2026-02-21

### Fixed
- MixShowDetailsScreen: added missing closing braces for EpisodeDropdownMenu (restored valid Kotlin structure).

## [1.95] - 2026-02-21

### Fixed
- MixShowDetailsScreen: removed extra closing braces introduced in 1.94 (restored correct brace balance).

## [1.96] - 2026-02-21

### Fixed
- MixShowDetailsScreen: added missing closing brace to properly close EpisodeDropdownMenu before helper functions.

## [1.97] - 2026-02-21

### Updated
- MixShow dropdown: "Add to playlist" now targets playlist **MixShows** (find/create) instead of default playlist.
- Uses external_id + name when adding; also reorders playlist to place the added mix at the top (best-effort).

## [1.98] - 2026-02-22

### Updated
- Playlists: Playlist **MixShows** now uses its own track DB `http://lradio.in/data/main.txt` (instead of base.txt).
- MixShows playback URLs now point to `https://lradio.in/mp3_lradio/main/podcast/`.
- MixShows signature images now load from `https://lradio.in/mp3_lradio/main/podcast/Waves/`.
- MixShows playlist styling no longer falls back to trance (style forced to `mixshow`).

## [1.99] - 2026-02-22

### Fixed
- Playlists: isMixShows flag is now declared inside PlaylistDetailsView (fix unresolved playlistName reference).

## [2.00] - 2026-02-22

### Fixed
- Playlists: removed duplicate isMixShows declaration in PlaylistDetailsView (fix conflicting declarations compile error).

## [2.01] - 2026-02-22

### Fixed
- MixShows playlist playback: switched MixShows track and signature URLs from HTTPS to HTTP to avoid SSLHandshakeException (untrusted certificate) on some Android devices.
  - Tracks: http://lradio.in/mp3_lradio/main/podcast/<name>.mp3
  - Signatures: http://lradio.in/mp3_lradio/main/podcast/Waves/<name>.png

## [2.02] - 2026-02-22

### Updated
- Playlist: in the now-playing info row (style/likes), added playback time **current / total**.
- Playlist: likes icon is now clickable and sends a like using the same API as Main (with 3-minute throttle).
- Playlist: for playlist **MixShows** only, removed the "Move" action from the dropdown menu.

## [2.03] - 2026-02-22

### Fixed
- Playlists: track list mini covers no longer appear zoomed/center-cropped — artwork now fits inside the thumbnail bounds (shows full cover).

## [2.04] - 2026-02-22

### Fixed
- Playlists: adjusted track list mini covers to fill the allocated thumbnail area (no zoom/crop, no undersized artwork).

## [2.05] - 2026-02-22

### Fixed
- Artwork search: added Logcat diagnostics for cover lookup failures (needed to debug Android 5 issues).
- Artwork search: iTunes request uses a browser-like User-Agent + follows redirects to improve Android 5.x compatibility.


## [2.06] - 2026-02-22

### Added
- Playlists: added bundled default cover artwork for MixShows playlists (`mixshows_cover.png`).

## [2.07] - 2026-02-22

### Fixed
- Playlists: MixShows playlist tile now always displays the dedicated MixShows cover in the Playlists grid.

## [2.08] - Main Playlist Logo Cover Scale Fix
- Adjusted Main playlist cover scaling to avoid logo distortion (uses ContentScale.Fit with padding).

## [2.09] - Main Playlist Cover Rendering Fix
- Fixed Main/default playlist cover: now always uses logo and renders without distortion (Fit + padding).

## [2.10] - Default Playlist Cover Distortion Fix
- Fixed distorted logo on selected default playlist cover (uses ContentScale.Fit instead of FillBounds).

## [2.11] - Default Playlist Cover Update
- Set new cover artwork for the default playlist (Playlists list + playlist details) using lugaradio_white.

## [2.12] - MixShow Description Expand
- MixShow description now collapses to 4 lines and expands on tap of "..more" when longer.

## [2.13] - 2026-03-03

### Added
- Main: when an on-air item matches a MixShow from `main.txt`, Like + Add-to-playlist actions are enabled.

### Updated
- Main menu: hidden **Podcast** item.

### Fixed
- Tracks played: Like and Add-to-playlist now work for MixShows (adds to **MixShows** playlist).

## [2.14] - 2026-03-03

### Fixed
- Build: fixed MainScreen Kotlin compilation errors (duplicate args + requestKey reference).

## [2.15] - 2026-03-03

### Added
- MixShows schedule: show aggregated likes for each MixShow (sum of likes across all episodes from `main.txt`).

## [2.16] - 2026-03-03

### Fixed
- Build: fixed MixShowsScreen scope issue for `showLikes` (passed into DaySection).

## [2.17] - 2026-03-03

### Updated
- MixShows cards: increased cover size to fit 4 text rows; moved likes icon + count to the 4th row under "On Air" label.

## [2.18] - 2026-03-03

### Added
- Android Auto: improved on-demand (playlist/podcast) metadata (cover/title) and enabled proper playback controls (play/pause/seek/next/prev).

## [2.19] - 2026-03-03

### Added
- Top player bar: user playlists are now available in the playback source dropdown.

### Updated
- If a playlist is selected in the dropdown, pressing Play navigates to that playlist and resumes from the last saved position.

## [2.20] - 2026-03-03

### Fixed
- Build: fixed MyPlaylistScreen Kotlin compilation issues (unbalanced braces / misplaced helper functions).


## [2.21] - 2026-03-03

### Fixed
- Build: fixed MyPlaylistScreen state initialization order (playlist open/autoplay pending flags).


## [2.22] - 2026-03-03

### Fixed
- Build: moved `openedPlaylistId/openedPlaylistName` and pending autoplay state declarations above first use in MyPlaylistScreen (resolves unresolved reference errors).


## 1.66.2 (2026-03-03)
- Fix compilation issues in MyPlaylistScreen (playlist open state + pending autoplay flags).

## [2.26] - 2026-03-05

### Updated
- Top player dropdown layout is now fixed as: **Lradio HQ stream**, **Lradio LQ Stream**, divider, then **Main Playlist (default)** and **MixShows Playlist**.
- The dropdown playlist section shows only these two playlists (default + MixShows). If MixShows does not exist, it will be created.

## 1.67 (2026-03-05)
- Player dropdown: streams first + divider + fixed playlist entries (Main default + MixShows).

## [2.30] - 2026-03-05

### Updated
- Player dropdown: playlists section now shows **all user playlists** (keeps **Main Playlist** and **MixShows Playlist** at the top).
- Playlist selection from dropdown: **autoplay on open** (starts from the last saved position).
- Player title: removed trailing **.mp3** from track/mix names.

## 1.67.1 (2026-03-05)
- Autoplay on playlist selection + show all playlists in dropdown + hide .mp3 extension in player title.

## [2.31] - 2026-03-05

### Fixed
- Playlist switching: autoplay no longer reuses stale track URL/title from the previous playlist; playback now starts from the correct playlist's last track/position.
- Play/Pause (top player bar): now pauses/resumes playlist playback correctly.

## 1.67.2 (2026-03-05)
- Fix playlist switching resume + make top Play/Pause work for playlist playback.
## [2.52] - 2026-03-06

### Updated
- Android Auto: stream `Now Playing` actions now use a white heart icon for likes and show the current like count from the track DB.
- Android Auto: the `Add to playlist` action now checks the user's default playlist; if the current stream track is already there, the action icon is highlighted orange.
- Android Auto: after adding the current stream track to the default playlist, the playlist action immediately switches to the orange state.
- Android Auto: when playback source is a playlist track, custom `Like` / `Add to playlist` actions are hidden and standard track navigation remains available.

### Added
- Android Auto: tapping `Like` or `Add to playlist` now shows a short confirmation action (`Toast`) from the service.

## 2.53
- Android Auto now prefers higher-resolution artwork when searching remote covers.
- Android Auto shows the default playlist as `Main` instead of `Default`.
- MixShows playlist artwork now uses mixshow cover images instead of waveform/signature images.
- Waveform/signature images remain reserved for the progress slider area during MixShows playback when available.

## [2.58] - 2026-03-06

### Fixed
- Android Auto: `Add to playlist` now checks the current track against all user playlists more reliably (by external id and normalized track name), so the action highlights orange when the track is already saved.
- Android Auto: playlist track items now expose downloaded/offline status to the car UI and prefer downloaded files automatically when the device has no internet connection.

### Updated
- Android Auto: repeat and shuffle action buttons continue to refresh with their active orange state after playback/state changes.
- Android Auto: playlist queues built while offline now include only tracks downloaded on the device, matching the offline behavior from `My Playlists`.
## [2.60] - 2026-03-06

### Fixed
- Android Auto: playlist playback controls now use Media3 media button preferences, so the transport row is limited to `Shuffle`, `Previous`, `Play/Pause`, `Next`, `Repeat` without extra duplicate buttons.
- Android Auto: `Shuffle` and `Repeat` now keep their orange active-state icons while the corresponding modes are enabled.
- Android Auto: live MixShow notifications/Now Playing controls now use the same stream action logic as regular live tracks, exposing `Like`, `Play/Pause`, and `Add to playlist`.
- Android Auto: playlist membership matching for the current live track is now more tolerant of punctuation/dash differences, improving the orange `Add to playlist` state when the track is already saved.
## [2.61] - 2026-03-06

### Fixed
- Android Auto: removed unsupported `setSlots(...)` / slot constants and `setMediaButtonPreferences(...)` calls so the project compiles against the current Media3 version used by the app.
- Android Auto: kept the intended control-state logic (orange repeat/shuffle/add-to-playlist icons) by reverting the runtime update path back to `setCustomLayout(...)` for compatibility.
## [2.62] - 2026-03-06

### Added
- Android Auto now caches available playlists and per-playlist track lists while online.
- When the device goes offline, Android Auto can still browse cached playlists and build queues from downloaded tracks.

### Updated
- Offline playlist playback in Android Auto now mirrors the `My Playlists` behavior by preferring local downloaded files and falling back to cached playlist metadata.


## [2.63] - 2026-03-06

### Fixed
- Build: restored missing playlist token helper in `PlaylistStore`, corrected cached playlist type references, and completed cached track -> API track conversion fields so the project compiles past the `2.62` Kotlin errors.
- Main screen: the add-to-playlist action now checks whether the current live track or MixShow episode is already present in the user playlists and highlights the button green instead of re-sending the add request.
- Main screen: MixShow likes now keep the latest known value locally and reuse it after refresh, preventing the currently playing MixShow like counter from dropping back to zero between updates.

## [2.64] - 2026-03-06

### Fixed
- Build: restored the missing playlist-membership state inside `PlayedTrackRow`, removing the unresolved `isInAnyPlaylist` references in `MainScreen.kt` and keeping the green add-to-playlist state for tracks and MixShows already saved by the user.
- Main screen: storing a MixShow like now also persists the latest known likes counter locally at the moment of the like, so refreshes keep the non-zero count instead of falling back to `0`.
- Android Auto: removed the `Add current track to MixShows` item from the MixShows playlist browser while keeping the regular add-current-track action for other playlists.



## 2.65
- fixed Main screen live-artwork refresh flow to avoid duplicate startup/main refreshes
- Main refresh now revalidates live title on app open, on return to Main, and on pull-to-refresh
- manual pull-to-refresh now forces artwork refresh only when the live title did not change


## [2.72] - 2026-03-19

### Updated
- MixShow details: increased the episode signature/waveform seek area height roughly 2x inside expanded mix rows for easier scrubbing.
- MixShow details: added pinch-to-zoom and horizontal pan on the signature image so listeners can inspect the waveform more closely and seek with higher precision.
- MixShow details: tapping or dragging on the zoomed signature now seeks within the visible zoomed segment for finer control.


## [2.75] - 2026-03-19

### Updated
- MixShow details: added a visible time range below the zoomable signature block, showing the start of the currently visible segment on the left and the end on the right.
- MixShow details: the segment time labels now update with zoom and horizontal movement so users can see the exact available seek window before scrubbing.


## [2.81] - 2026-03-20

### Fixed
- MixShow details: replaced unsupported low-level pointer gesture calls in the zoomable signature bar with MotionEvent-based touch handling to restore Kotlin compilation on older Compose versions.
- MixShow details: kept the intended interaction model where one finger scrubs/seeks and two fingers control zoom, with the center cursor behavior preserved while zoomed.
