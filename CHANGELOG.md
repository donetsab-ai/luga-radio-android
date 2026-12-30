## [3.44] - 2026-12-30

### Fixed (mixshow page: broken characters and the Back button)
- `MixShowDetailsScreen.kt` had mojibake literals (UTF-8 read as Latin-1):
  - the broadcast day/time printed `Monday Â· 21:00` (the "A with a line" was `Â` from the broken
    middle dot `·`) - now it uses the `\u00B7` escape;
  - the header drew `â†` + " Back" instead of the arrow - the header is now an **arrow icon**
    (`IconButton` + `Icons.AutoMirrored.Filled.ArrowBack`), the same as the mix player and the track
    page;
  - `Loadingâ€¦` -> `Loading\u2026`.
- `ChatScreen.kt`: the "no flag" fallback was compared against the mojibake `ðŸ³ï¸` -> now
  `\uD83C\uDFF3\uFE0F` (the invalid-country flag is skipped correctly again).
- `ui/Theme.kt`: extracted `PageBackgroundBrush` (starts at the player bar's bottom colour `#7A0D0D`
  and eases to `#0B0B0B`) and applied it to every page that paints its own background - the root
  column, the mixshow page, Chat, Battle and Admin. The mixshow page no longer starts with a brighter
  red right under the player bar (measured: `#911613` bar -> `#7A100E` page instead of `#911613` ->
  `#A21919`).
- Verified on the device (day mode): mixshow page shows the arrow icon, `Monday · 21:00`, and the
  background ramps `#7A0D0D -> #5E0F0F -> #1C0B0B` without a step; Chat looks consistent too.
- Version bumped to 3.44 (`versionCode 34`, `versionName` 1.3.12).

## [3.43] - 2026-12-30

### Fixed (visible step between the player bar and the page background)
- The page background of the app root (`MainActivity` column) started from the bright page red
  `#A51A1A` right under the darker player bar (`#8E1414 → #7A0D0D`), so a lighter band appeared
  between the player, the background and the content.
- The background now **continues the player bar**: the vertical gradient starts with the bar's bottom
  colour `#7A0D0D` and eases through `#7C0E0E → #601010 → #3B0B0B → #1E0C0C → #0B0B0B` (the night
  veil is still applied on top, so the day/night cycle is unchanged).
- `AmbientBackdrop`: the glow/particles now **fade in from the top edge** (96 dp, `BlendMode.DstIn`
  mask in the draw phase) - the top blob no longer starts abruptly under the bar.
- Measured on the device: the seam colours at the bar/content boundary went from
  `#441011 → #4F281A` (a jump of +11/+23 in R/G) to `#441011 → #3E1F1A → #3F201B` (a smooth ramp).
- Version bumped to 3.43 (`versionCode 33`, `versionName` 1.3.11).

## [3.42] - 2026-12-30

### Checked (stability + load on a Galaxy S23 FE, Android 14)
- **No crashes / ANRs**: toured Main, Mix Shows + a show page, Podcast + a mix page, Top 40, Chat,
  About, Admin (Users / Air Schedule / Upload Mix / Listeners), My Playlists, account; empty crash
  buffer and no "ANR in" lines after the tour.
- **Memory**: 203 MB PSS on Main (debug build, 4.46 MB release APK / 8.7 MB AAB); ~281-293 MB after a
  full tour (covers + images), drops back to ~281 MB when leaving Admin - no growth loop seen.
- **Idle load was the problem**: the app rendered **60 frames/s while doing nothing** (~100 % of one
  CPU core) because six always-on `rememberInfiniteTransition`s (ambient backdrop, weather header,
  weather glyph, live dot, equaliser bars, splash) invalidated the window every frame.

### Fixed (load)
- One shared **slow clock** (`LocalSlowClock` / `rememberSlowClockState`, 15 fps) driven from the app
  root; the ambient backdrop, the weather header scene and the weather glyph read it **inside their
  draw lambdas** (`State<Long>`), so a tick invalidates drawing only - no recomposition, no layout
  (reading the value in the composition phase cost ~5x more CPU per frame).
- `AmbientBackdrop`, `WeatherHeaderBackground` (6 animations), `WeatherVisual` (5 animations) and the
  "live" dot in `HomeStatus` now derive their phase from that clock instead of per-frame transitions.
- `PlayingIndicator` (equaliser in the player bar) no longer creates an infinite transition while
  paused - static bars, no frame scheduling.
- Measured on the device: redraw rate 60 fps -> ~15-26 fps, CPU on Main 88-111 % -> **74 %** (debug),
  and 21 % when the clock is slowed to 1 fps, which is the floor for a static scene.

## [3.41] - 2026-12-30

### Added (Resident DJ access level 2 - the site's `resident_tools.php` panel)
- **Resident DJ panel** (`ResidentDjScreen`): the account menu and the account page now show
  **Resident DJ** (and **Listeners**) for level 2, like the site's "Resident DJ" / "Upload Mix" /
  "Listeners" pills. Tabs: *My Mixshows*, *Upload Mix*, *Comments*, *Listeners*.
- **Edit the pinned mixshow** (site `resident_tools.php`): description editor (`update_description`,
  written to `data/air_base.txt`) and **logo upload** (`show_logo`, cropped square with the app's
  crop dialog), with the show's episode / comment counters and the "N new" comments badge.
- **Upload a mix** exactly like the site admin: mp3 picked from the device, streamed to
  `resident_tools.php?action=mix_upload_chunk` in **1 MB chunks** with a progress %, then
  *Episode number*, *Extra title* and *Available from* (prefilled from the show's next Air Schedule
  slot) and **Publish mix** (`mix_apply`; the mix is scheduled when the slot is in the future).
  Below it the show's mixes (max 5 per show) with **Edit** (`mix_edit`) and **Delete** (`mix_delete`),
  and *Delete uploaded file* (`mix_cancel_upload`) for the temporary upload.
- **Comments** tab: the site's `comments_api.php?admin=1`, which for a Resident DJ returns only the
  comments on their episodes (moderation works with the level-2 token).
- **Listeners**: the admin listener statistics (`admin_stats.php`, allowed for level 2 - verified),
  plus the same screen from the account page.
- **Admin -> Users -> Resident DJ mixshows**: the admin binds Air Schedule shows to a level-2 account
  (`admin_tools.php update_user {shows:[{author,title}]}`), shown as the site's checkbox fieldset.
- New comments badge: `resident_tools.php?section=notify` is polled every 60 s for level 2 and the
  counter is shown on the "Resident DJ" menu item; opening the panel sends `mark_seen`.
- `ResidentApi` (network/ResidentApi.kt) with the whole `resident_tools.php` contract.

### Verified on a real level-2 account
- Created a temporary level-2 user on the site, logged in on the phone: menu shows **Resident DJ**,
  the account page "Role: Resident DJ" + Resident DJ / Listeners buttons.
- Panel: the bound show ("Evolution of Emotions", 4 episodes) with its description and logo;
  "Save description" returned "Description saved." and the server kept the text intact.
- Upload Mix: bound show chip with the next air slot, the availability prefilled (`2027-01-02T20:00`),
  the mixes list; the chunk endpoint (`mix_upload_chunk`) answered `{ok:true,received:1,chunks:6}`.
- Listeners tab rendered the live admin statistics (current 9, 192 kbps 7, 128 kbps 2, 24h chart).
- Admin -> Users: `djcheck1 (resident dj)`, the "Resident DJ mixshows" checkbox list with the bound
  show ticked; untick + Save cleared the binding on the server, tick + Save restored it.
- Test user deleted afterwards. Version bumped to 3.41 (`versionCode 31`, `versionName` 1.3.9).

## [3.40] - 2026-12-29

### Fixed (night darkening now really covers every page and the player)
- The global night veil was drawn *behind* the app content column, which paints its own gradient, so
  on Main / Mix Shows / Playlists / About / Sign in / Lists nothing was darkened. The app root column
  (`MainActivity`) now carries `Modifier.nightVeil()` - one veil for every screen that does not paint
  its own background.
- Screens with their own opaque background got the same veil: `BattleScreen`, `ChatScreen` (red
  gradient) - `AdminScreen`, `PodcastScreen`, `Top40Screen`, `MixShowDetailsScreen` already had it.
- `PrivacyPolicyScreen`: its nested `Scaffold` / `TopAppBar` are transparent now, otherwise they
  painted an opaque colour over the page background and the veil.
- `SplashOverlay`: the splash background gets the veil too.
- **Player**: `TopPlayerBar` and the EQ / volume panel are dimmed by the night factor with the site's
  surface wash (`.player-panel::after` / `.eq-panel::after`: `rgba(5, 8, 16, .58)` at `opacity:
  var(--night)`), via the new `Modifier.nightWash()`. The red bar keeps its colour and only darkens.
- Verified on the phone (night, 22:52): Main, Mix Shows, Chat, EQ panel and the player bar are all
  darkened with the site's night palette.
- Version bumped to 3.40 (`versionCode 30`, `versionName` 1.3.8).

## [3.39] - 2026-12-29

### Added (site-like details)
- **Night veil by time of day** (site `.night-veil` + `ambient.js`): `AmbientOverlay` now draws the
  site's real veil instead of a flat scrim - `linear-gradient(145deg, #241016 0%, #170d1a 42%,
  #0b0a14 100%)` plus the two warm glows (16% 12% rgba(249,145,60,.16) and 84% 20%
  rgba(120,30,40,.30)) at `opacity: var(--night)`. New `Modifier.nightVeil()` applies the same veil
  above screens that paint their own opaque background (Top 40, mixshow page, Admin), so the
  day -> sunset -> night -> dawn cycle darkens the background on every page.
- **Podcast list styled like Top 40**: rounded rows (`#B03232/#A22A2A` at 45%), 56 dp show-cover
  thumbnail with the rank badge, title, `MIXSHOW · ♥ likes` meta row and the `⋮` hint; the upload
  date column is gone (the date is on the mix page). Page background is the same `#5A1200` as Top 40.
- **Mix page** (`EpisodePlayerScreen`): the cover is a full 220 dp square (site
  `.mixshow-detail-cover`, the covers are 204x204 so nothing is cropped any more); the back button
  is an arrow icon; the mix length is read from the mp3 (`MediaMetadataRetriever`), so
  `0:00 / 59:07` is shown before pressing Play; share (header icon and action row) opens the
  site-like **share preview** card (`SharePreviewDialog`: landscape / story image + "Copy link").
- **Comments restyled** (`TrackCommentsSection`, also used on the track page): `LUGA RADIO
  COMMUNITY` eyebrow, `Track comments` heading with the counter, comment rows with an avatar circle
  and a delete icon for own comments, rounded composer with a circular send button.

### Verified on the phone
- night veil visible on Main / Podcast / Top 40; Podcast list without dates; mix page shows the
  square cover, the arrow back, `0:00 / 59:07` before Play; Play -> `NOW PLAYING 0:09 / 59:07`;
  share preview renders the card and offers Share / Copy link; a comment was posted and deleted.
- Version bumped to 3.39 (`versionCode 29`, `versionName` 1.3.7).

## [3.38] - 2026-12-29

### Changed (mixtape player like the site)
- `EpisodePlayerScreen` (a mix selected for listening) is now the site's episode page + "Now playing"
  card (`renderPodcastPlayerMarkup` / `.episode-detail`): cover, `LUGA RADIO MIX` / `NOW PLAYING`
  eyebrow, title, DJ (title part before " - "), date, action icons (play/pause, ♡ like + count,
  ＋ add to MixShows playlist, download), current time / duration and the mix **signature**
  (waveform PNG `mp3_lradio/main/podcast/Waves/<mix>.png`) with pinch-zoom and seeking.
- Mix **comments** on the player: the same `comments_api.php?t=<mix file name>` the site's episode
  page uses (`TrackCommentsSection`, sign-in required, own comments can be deleted).
- `MixSignatureSeekBar` + `buildMixShowSignatureUrl` / `formatMixMs` extracted from
  `MixShowDetailsScreen` into a shared file; `PlaylistActions.addToNamedPlaylist(...)` extracted
  from the MixShows row menu ("Add to MixShows").

### Removed
- "N archived mixes hidden (file removed)" note on the Podcast page and inside a mixshow: mixes
  without a file are still hidden (they keep counting towards the show likes), but the counter is
  no longer shown.

### Fixed (mix playback silently switched back to the live stream)
- The session resolved a client-set `MediaItem` without a media id through
  `resolveFallbackMediaItems()` (the voice-search fallback) and replaced the mix with the live
  stream. Mix items now carry `RadioService.mixShowEpisodeMediaId(fileName)` (`mixshow_ep::...`), and
  `onAddMediaItems` keeps a client item that already has a URI instead of treating it as an unknown
  request.
- `EpisodePlayerScreen` / `MixShowDetailsScreen` no longer call `stop()` + `clearMediaItems()`
  before setting the mix: emptying the queue made Media3 ask for media resumption and restore the
  live stream; `setMediaItem()` alone swaps the item.
- Player metadata now splits the mix title into artist (DJ) and title (show name), so the top bar
  shows "Fedde Le Grand - Darklight Sessions 748" instead of doubling the DJ name.
- Version bumped to 3.38 (`versionCode 28`, `versionName` 1.3.6).

## [3.37] - 2026-12-29

### Added (admin panel like the site)
- Admin user bar is now grouped like the site's "My Account" page (`app.js`: `user-pill` +
  `<details class="user-pill-group">`): standalone pills **Users / Air Schedule / Upload Mix / Geography /
  Guest DJs / Track Battles** plus dropdown groups **Messaging** (Chat, Comments, Mailing),
  **Audio Base** (Track base, Upload tracks, Update Base, Track covers, Cover proposals,
  Auto-find covers, Update podcast) and **Status** (Listeners, Live counter, IP, Server).
  A group pill is highlighted when one of its items is the open section.
- New section **Upload Mix** - the site pill opens the mix upload form; in the app it opens the Guest DJ
  submission screen (`guest_dj_submit.php`), the same form the site uses.
- New section **Upload tracks** (Audio Base): loads `admin_tools.php?section=track_upload`
  (`genres`, `default_genre`, `uploads`), style chips (RE / chill / house / trance) and an mp3 picker
  (`OpenDocument`) that posts the file with `action=track_upload_save` (`AdminApi.postTrackUpload`;
  the file field is retried as `file` -> `audio` -> `track` while the server answers `invalid_request`).
- New section **Server** (Status): opens `https://lradio.in/listeners_sampler.php`, the page the site's
  "Server" link opens.

### Fixed (admin API base path)
- `AdminApi` now calls the **root** `admin_tools.php` (`useRoot = true`), like the site
  (`rootUrl('admin_tools.php')`). The `/new/admin_tools.php` copy is older and answers
  `unknown_section` for the newest sections (e.g. `track_upload`), while the root one returns
  `{ok:true, genres:[...], default_genre:"trance", uploads:[]}`.
- Version bumped to 3.37 (`versionCode 27`, `versionName` 1.3.5).

## [3.36] - 2026-12-29

### Fixed ("Resident DJ" is the same role as "Pro" - no extra access level)
- `auth/UserLevels.kt`: back to the site's three levels - 0 = User, 1 = Admin, 2 = Pro (`log_base.txt` has only
  0/1/2, the site's account page and admin select know only User/Admin/Pro). `RESIDENT_DJ` is now just an alias
  of `PRO` (same value 2) and the label shown in the app - there is no level 3.
- `AdminUserDialog` "Access level": three chips again (User / Admin / Resident DJ = level 2);
  `RegistrationScreen` "Role:" line and the `AdminScreen` users suffix `(resident dj)` use the same map.
- `UserLevelsTest` updated: PRO == RESIDENT_DJ == 2, no level 3.
- Version bumped to 3.36 (`versionCode 26`, `versionName` 1.3.4).

## [3.35] - 2026-12-29

### Added ("Resident DJ" user level, same numeric values as the site)
- **New access level 3 = Resident DJ** (`auth/UserLevels.kt`): one place for the level numbers and their
  names - 0 = User, 1 = Admin, 2 = Pro, 3 = Resident DJ (the live site still exposes 0..2 in log_base.txt /
  profile.php / the admin "Access level" select; the app is ready for the new level).
  - `AdminUserDialog`: the "Access level" picker now has four chips in two rows (User / Admin / Pro /
    Resident DJ) and the dialog header uses the same labels (`adminLevelLabel` -> `UserLevels.label`);
  - `AdminScreen` users list: `name  (admin)` / `(pro)` / `(resident dj)` suffix from `UserLevels.adminSuffix`;
  - `RegistrationScreen` (account page): shows **"Role: <User / Admin / Pro / Resident DJ>"** like the site's
    account page;
  - the level is now **refreshed from the site DB every time the account page opens**
    (`AuthRepository.UserMeta.accountType` -> `onSessionChanged` -> `AuthStore.save`), so a level changed in
    the site admin (e.g. User -> Resident DJ) is applied without signing out and back in;
  - missing/unknown level values default to `User` (was a hard-coded `3`).
- new instrumented test `UserLevelsTest` pins the level numbers and labels.
- Version bumped to 3.35 (`versionCode 25`, `versionName` 1.3.3).

## [3.34] - 2026-12-29

### Changed (track covers: site database first, then internet, then placeholder)
- **Cover priority reordered** (`CoverRepository.resolve()`): the site's cover database
  (`track_covers.php` manifest - 747 admin-uploaded/approved covers served from `/img/covers/<hash>.jpg`) is now
  checked **first**; only when it has no entry the online lookup runs (AirBase show covers → iTunes → Deezer);
  if nothing is found the caller keeps its placeholder (station logo in the UI and in the car notification).
  Before, iTunes was queried first and the site database was only a fallback.
- **Every cover lookup goes through `CoverRepository`** (site DB → internet → null): `MyPlaylistScreen`
  (currently playing cover, queue item artwork, playlist rows), `Top40Screen` (row + expanded cover) and
  `RadioService` (car episode/playlist artwork + the live now-playing artwork) called ArtworkRepository/iTunes
  directly before.
- **Second online source** (`ArtworkRepository`): Deezer Search API (`album.cover_xl`, 1000 px) as a fallback
  after iTunes - the same set the site's admin cover finder uses (iTunes / Deezer / Cover Art Archive).
- new instrumented test `CoverPriorityTest`: a track from the site database must resolve to that exact site
  cover URL (not to an iTunes one).
- Verified: `:app:connectedDebugAndroidTest` OK (3 tests: AutoBrowse, AutoLegacyBrowse, CoverPriority).
- Version bumped to 3.34 (`versionCode 24`, `versionName` 1.3.2).

## [3.33] - 2026-12-29

### Fixed (Mix Shows / Podcasts parity with the site: only mixes whose file still exists are listed)
- **Archived mixes were still listed** (`PodcastMainRepository`, `PodcastScreen`, `MixShowDetailsScreen`,
  `RadioService`): `data/main.txt` has a 5th column `removed` - the server keeps only the latest ~5 mp3 files per
  show, older rows stay in the file so their likes still count. The app ignored that column and offered mixes
  whose file was deleted.
  - `Episode.removed` is parsed from col4 (`removed`); new `PodcastMainRepository.loadVisibleCached()` and
    `invalidateCache()`;
  - `PodcastScreen` lists only available mixes and shows the site's footnote
    "N archived mixes hidden (file removed) — their likes still count towards the mixshow total.";
  - `MixShowDetailsScreen` lists only the available mixes of the show, while the show's total likes still
    include the archived ones (site parity) + the footnote "N archived mixes hidden (file removed); their likes
    are still included in the total.";
  - the car library ("Mix Shows" in Android Auto / AAOS) and the car search only offer mixes with a file.
- **"Podcast" was missing in the app menu** (`LRadioOverlayMenu`): the site navigation is Main / MixShows /
  Podcast / Top 40 / Chat / About - the app had `PodcastScreen` but no entry point. Added the item between
  MixShows and Top 40; the `?page=podcasts` deep link now opens `Screen.Podcast` (it used to open MixShows).

### Admin parity with the web admin panel (all 17 site sections now present)
- new **Update Base** (`track-scan`) and **Update podcast** (`podcast-scan`) sections in `AdminScreen` - the only
  two of the site's 17 admin sections that were missing: confirmation dialog -> `POST admin_tools.php
  {action: scan_tracks | scan_podcasts}` -> the site's result message (Added N / Flagged inactive N /
  Hidden (file removed) N / Reactivated|Restored N) and the "Marked inactive" track list; "Update podcast"
  drops the cached `main.txt` so Podcast / MixShows refresh immediately (the site clears `podcastCache` too).
- Verified on the emulator: Podcast = 59 available + "39 archived mixes hidden…" (`main.txt` has 39 `removed`
  rows), "Resonation Radio" shows 5 available mixes (317/316/315/311/312) while 308/309/310 (removed, 2 likes)
  are hidden, show total 5 = all rows including the archived ones.
- Version bumped to 3.33 (`versionCode 23`, `versionName` 1.3.1).

## [3.32] - 2026-12-29

### Fixed (Play, rejected again on 29 Dec: "your application is unable to produce audio in the Android Auto environment")
- **No audio focus and no wake lock - "audio works on the phone but not in the car"** (`RadioService.kt`):
  `ExoPlayer.Builder(this).build()` used every default: Media3's `handleAudioFocus` defaults to **false**
  (the player never requested audio focus) and the wake mode defaulted to `WAKE_MODE_NONE`. Android Auto
  routes / keeps an app's media audio by audio focus, and with the phone screen off a player without a partial
  wake lock stalls - exactly the "no audio in the car" symptom.
  - `setAudioAttributes(USAGE_MEDIA + CONTENT_TYPE_MUSIC, handleAudioFocus = false)`,
    `setWakeMode(C.WAKE_MODE_NETWORK)`, `setHandleAudioBecomingNoisy(true)`;
  - the focus is now requested by the service itself (`requestAudioFocusBestEffort()` when playWhenReady turns
    true, abandoned on pause / destroy; `AudioFocusRequest` on API 26+, the legacy API on 24-25) and playback
    is paused/resumed on focus loss/gain.
  - best-effort on purpose: the AAOS emulator's audio "hardening" answers the request with
    `AUDIOFOCUS_REQUEST_FAILED` for an app without a visible activity, and ExoPlayer's own focus manager then
    left the stream suppressed in BUFFERING (reproduced: `AS.HardeningEnforcer: Focus request DENIED ...
    Audio focus request blocked by hardening` + state BUFFERING). With the manual request the stream starts
    either way and the focus is held wherever the system grants it.
- `AndroidManifest.xml`: added `android.permission.WAKE_LOCK` - `setWakeMode` needs it, without it the player
  crashed with a SecurityException in `PowerManagerService.acquireWakeLock`.
- Verified on the AAOS emulator (audio enabled): `:app:connectedDebugAndroidTest` green, `RadioService:
  requestAudioFocus -> 0` (denied by hardening) yet the stream plays, and `dumpsys power` shows
  `ExoPlayer:WakeLockManager (partial)` while playing.
- Version bumped to 3.32 (`versionCode 22`, `versionName` 1.3.0).

## [3.31] - 2026-12-25

### Changed (AAOS: own-screen criteria PE-1 / SA-1 / ST-1 / VD-2) + Play EP-4 assets
- **The phone UI is no longer exposed in the car (PE-1)** (`util/Automotive.kt`, `AndroidManifest.xml`,
  `RadioService.onCreate`, `MainActivity.onCreate`): the launcher entry is an `activity-alias`
  (`lradio.app.LauncherAlias`, target `MainActivity`) and `hideLauncherOnAutomotive()` disables it on Android
  Automotive OS (`PackageManager.FEATURE_AUTOMOTIVE`), so the app is used only through the car media UI. On
  phones nothing changes. Verified on the AAOS emulator: `cmd package resolve-activity -c LAUNCHER lradio.app`
  -> `lradio.app/.LauncherAlias` before, `No activity found` after the service started, and the car media app
  still lists Lugaradio.
- **No animated elements / scrolling text in the car (SA-1, ST-1)**: `AmbientBackdrop` draws static blobs (no
  drifting blobs, no seasonal particles) on automotive; `SplashHost` is skipped there; the player title uses
  `basicMarquee()` only when not automotive (`StreamDropdown`).
- **White icon set for the car actions (VD-2)**: new `ic_auto_heart_filled_white.xml` (liked) and
  `ic_auto_playlist_added_white.xml` (already in a playlist); `buildNowPlayingCommandButtons()` now uses the
  white heart (outline / filled) and the white playlist add / added icons so the car UI can colorize them.
  The now unused `ic_auto_heart_filled_orange.xml` and `ic_auto_playlist_add_orange.xml` were removed.
- **EP-4 assets**: Android Automotive OS screenshots for the Play listing in `docs/play/aaos/` -
  `landscape_1_browse.png`, `landscape_2_now_playing.png` (1024x768) and `portrait_1_browse.png`,
  `portrait_2_now_playing.png` (800x1280), captured from the generic AAOS emulator system image;
  `docs/play/README.md` lists the upload path, the required resolutions and a "listing vs car" feature table
  (the Play description promises live stream, mix shows, Top 40, podcasts, chat and playlists: the first four
  are in the car now, playlists after sign-in, chat is phone-only - a one-line listing addition is suggested).
- **Play release kit** (`docs/play/`): `README.md` with the publish checklist (upload the AAB to every track,
  old build -> "Not included", AAOS screenshots, description), `listing_description_ru.txt` (current Play
  description + the "В Android Auto и Android Automotive" block) and `whats_new_v21_ru.txt` for the release notes.
- **Optional release signing from `keystore.properties`** (`app/build.gradle.kts`, git-ignored): when the file
  exists (`storeFile/storePassword/keyAlias/keyPassword`, e.g. the `DJ_Grom_CY` upload key) `bundleRelease`
  signs the bundle; without it the bundle stays unsigned (sign it in Android Studio). Verified with a temporary
  keystore: the AAB then contains `META-INF/*.RSA|SF`; without the file the build still succeeds.
- Version bumped to 3.31 (`versionCode 21`, `versionName` 1.2.9).

## [3.30] - 2026-12-25

### Fixed (Play Console detail for the Auto rejection: "your app is unable to play the audio content in the Android Auto environment… make sure your app is able to play the radio")
- **Live stream URL fallback** (`RadioService.kt`): the streams were only reachable on the Shoutcast ports
  (`http://91.200.41.23:8000/192.mp3`, `:8002/128.mp3`); if that port is blocked by the network, or TLS/host
  validation fails, the car sat in silence. `STREAM_HQ_URLS` / `STREAM_LQ_URLS` now hold
  `[Shoutcast 8000/8002, https://91.200.41.23:8443/192|128/stream]` - the HTTPS endpoint the site's own player
  uses (Let's Encrypt certificate with `IP Address=91.200.41.23` in the SAN, verified) - and
  `onPlayerError -> tryFallbackStreamUrl()` retries the live stream on the next URL keeping the play state.
  `isLiveStreamUri()` (RadioService + MainActivity) recognises the 8443 URLs as live streams too, so the
  now-playing metadata/artwork polling keeps working on the fallback.
- Verified that the **R8-minified release APK** (what Play actually ships) plays in the car UI: installed the
  release build on the Android Automotive OS emulator, opened the system media app: tabs
  **Live Radio | Mix Shows | Top 40**, Live Radio -> **Luga Radio — HQ** -> Now Playing shows the live track
  (`Ottagon feat Lake silver - What the future holds`), session `package=lradio.app` in `PLAYING`.
- Note: the previous fixes are part of the same story - v3.28 made the root browsable (the car media app showed
  "Media isn't available for this list"), v3.29 added Mix Shows / Top 40, v3.27 added play-without-item
  resumption (`play()` on an empty queue -> HQ stream, which Media3 routes through `onPlaybackResumption`).
- Version bumped to 3.30 (`versionCode 20`, `versionName` 1.2.8).

## [3.29] - 2026-12-25

### Changed (Android Auto / AAOS: the car library now matches the whole app, not just 2 streams)
The rejection text "Auto App Quality Guidelines: App doesn't perform as expected" is criterion **EP-1**
("The app must work as expected or described in the app's Google Play Store listing"), so the car experience is
compared with the app itself. In the car only the two live streams were reachable - Mix Shows / podcasts and the
Top 40 chart (both public on the phone, no sign-in) were missing.

- **New browsable car sections** (`RadioService.kt`): the library root is now
  `[Live Radio, Mix Shows, Top 40, Playlists (when signed in)]`:
  - `mixshows_root` - Mix Shows / podcast episodes from `PodcastMainRepository` (main.txt), newest first, 40 rows;
  - `top40_root` - the Top 40 chart from `Top40Repository` (feed / base.txt), in chart order;
  - both are playable leaves (`mixshow_ep::<file>`, `top40_track::<title>`) built with the same URL rules as the
    phone screens (`mp3_lradio/main/podcast/...`, `mp3_lradio/main/base/<style>/...`);
  - `onAddMediaItems` / `onPlaybackResumption` build a **queue starting at the selected item** (wrap-around), so
    Next/Prev and media resumption work in the car for episodes and Top 40 tracks;
  - `searchLibrary()` (car search box / assistant) also matches episodes and Top 40 titles (cached lists, max 30
    results) and `playFromSearch` still resolves to the live streams.
- **Artwork for the new items is resolved lazily** (`ensureArtworkDataForMediaItem()`): the browse rows carry no
  artwork URI (40+ network look-ups would break the 10 s content-load limit, criterion DR-3); the cover is looked
  up and embedded as `artworkData` when the item starts playing.
- Verified on the Android Automotive OS emulator: media app tabs **Live Radio | Mix Shows | Top 40**, the Mix Shows
  tab lists the real episodes (Paul Oakenfold - Planet Perfecto 842, Fonarev - Digital Emotions 948, ...), Live
  Radio -> HQ starts playback; the app's own screen also opens fine on the AAOS landscape display (no crash).
- `AutoBrowseTest` asserts the three public folders; `:app:connectedDebugAndroidTest` green on the AAOS emulator.
- Version bumped to 3.29 (`versionCode 19`, `versionName` 1.2.7).

## [3.28] - 2026-12-25

### Fixed (Google Play, still rejected 25 Dec: "Auto App Quality Guidelines: App doesn't perform as expected" = criterion EP-1)
- **The library root had only playable leaves, so the car media apps had "nothing to play"** (`RadioService.kt`): the root's children were the two live streams (`isPlayable = true`, `isBrowsable = false`). Both the Android Automotive OS media app and Android Auto build the tabs/sources of a media app from the **browsable** children of the root; reproduced on the Android Automotive OS emulator: `Lugaradio` was listed under *Switch apps*, but selecting it showed **"Media isn't available for this list"** (`BrowseViewController` filters the root children with `isBrowsable` and shows `R.string.nothing_to_play` when none is left - `MediaSource.isMediaTemplate()` had accepted the app because of `androidx.car.app.launchable=true`).
  - new browsable folder `stations_root` (**"Live Radio"**, artist "Luga Radio") that holds the two live streams; `buildRootChildren()` now returns `[Live Radio, Playlists (when signed in)]`, `onGetChildren("stations_root")` returns the streams, `resolveLibraryItem("stations_root")` returns the folder. Android Auto browses the same tree (one tap deeper: Live Radio -> HQ/LQ).
  - verified on the AAOS emulator: the media app now shows the **Live Radio** tab with **Luga Radio — HQ / LQ**, tapping HQ starts playback (`PlaybackState.state=PLAYING`, position advancing) and the **Now Playing** screen shows the live ICY title.
- **The car "Like" button had the display name "0"** (`buildNowPlayingCommandButtons()`): the custom action label in the car UI was the bare likes count; it is now `Like` / `Like <n>`.
- Diagnostics: `onConnect`, `onGetLibraryRoot`, `onGetChildren` and `onGetItem` now log the calling controller package/uid and the requested page (Log.d tag `RadioService`) - that is how the empty-tab behaviour above was found.

### Tests
- `AutoBrowseTest` and `AutoLegacyBrowseTest` follow the new tree: root children must all be browsable folders (`stations_root`), the streams (`stream_hq`, `stream_lq`) must be playable leaves inside `stations_root`, `playFromMediaId`, `search` and `playFromSearch` unchanged. `:app:connectedDebugAndroidTest` green on the AAOS emulator.
- Version bumped to 3.28 (`versionCode 18`, `versionName 1.2.6`).

## [3.27] - 2026-12-22

### Fixed (Google Play: "Auto App Quality Guidelines: App doesn't perform as expected")
- **Android Auto: the voice command "play <query> on Luga Radio" played nothing** (`RadioService.kt`): Media3 delivers `TransportControls.playFromSearch()` as a `MediaItem` with an **empty mediaId, no URI and only `requestMetadata.searchQuery`**; `onAddMediaItems` returned that item unchanged, so the player received an item without a URI. New `resolveFallbackMediaItems()` / `pickStreamForQuery()` map the query to a stream ("lq"/"low"/"128" -> LQ, everything else -> HQ); an unknown media id now also falls back to the HQ stream instead of a silent dead item.
- **The car search box returned no results**: `MediaLibrarySession.Callback.onSearch` / `onGetSearchResult` were not implemented (Media3 answered "not supported"). Added `searchLibrary()` (both live streams + playlists by name when signed in); `onSearch` notifies the result count, `onGetSearchResult` pages through the same list.
- **Media resumption was not implemented** (`onPlaybackResumption`): Android's media resumption card and Android Auto after a reconnect / reboot got an empty queue. The last played media id is now persisted (`main_screen_cache` -> `last_media_id`, saved in `onMediaItemTransition`) and restored by `resolveResumptionQueue()` (a playlist track restores its queue), falling back to the HQ stream.
- **The playing item lost its media id and playable flag after the first live metadata update** (`updateNowPlayingMetadata()`): the rebuilt `MediaItem` had no `setMediaId()` and its `MediaMetadata` had no `isPlayable`/`isBrowsable`, so as soon as a track title arrived the car saw a different, non-playable item (also broke resumption). Both are preserved now.
- **`onGetChildren` ignored `page`/`pageSize`** - paged browse requests from the car could return the same items again; added `pageOf()`.
- `AndroidManifest.xml`: removed the non-standard `android:permission=""` from the media browser service (it has to be bindable by the system / Android Auto without a permission).

### Tests
- new `androidTest/java/lradio/app/AutoLegacyBrowseTest.kt`: exercises the protocol Android Auto really uses (`androidx.media` `MediaBrowserCompat` + `MediaControllerCompat`, not the Media3 browser protocol of `AutoBrowseTest`): connect, root, subscribe, `playFromMediaId("stream_hq")` starts playback, `search("luga radio")` returns the streams, `playFromSearch("luga lq")` selects and plays `stream_lq`. Green on the Android Automotive OS emulator (`:app:connectedDebugAndroidTest`).
- The same tests were also run against the **R8-minified release APK** (temporarily debug-signed, x86_64) to prove the obfuscated build keeps the Auto flow working.
- Version bumped to 3.27 (`versionCode 17`, `versionName 1.2.5`).

## [3.26] - 2026-12-20

### Fixed (the two open Google Play findings)
- **DEX optimisation was "Low" - 0% obfuscation, no R8 metadata, 55.7 MB uncompressed DEX** (`app/build.gradle.kts`, new `app/proguard-rules.pro`): the release build type never enabled code shrinking, so `bundleRelease` shipped the whole debug-quality DEX with every unused `material-icons-extended` icon, media3 and guava class. Now the release build type has:
  - `isMinifyEnabled = true` + `isShrinkResources = true` with `proguard-android-optimize.txt` and the project's own `app/proguard-rules.pro`;
  - `proguard-rules.pro` keeps what is reached by name only: `@JavascriptInterface` methods (the `AndroidGoogle.onCredential()` / `onError()` bridge of `GoogleSignInDialog`), `lradio.app.RadioService` (manifest-referenced media library service) and silences the missing optional annotations (`javax.annotation.**`, `org.checkerframework.**`). The `Class.forName("android.media.audiofx.DynamicsProcessing…")` reflection in `RadioService` targets framework classes, so nothing had to be kept for it.
  - Result: `app-release.aab` is **8.6 MB** (was ~30 MB) and its DEX is `classes.dex` 4,694,968 + `classes2.dex` 258,820 = **4.73 MB** instead of the 55.7 MB Play reported for version code 15; `app/build/outputs/mapping/release/mapping.txt` exists (R8 metadata present), classes/methods are renamed (obfuscation > 0%), `seeds.txt` still lists `onCredential`/`onError`, `MainActivity` keeps its name from the manifest rule.
- **Domain ownership for `lradio.in` was not verified** (Play Console: "Право собственности на домен не подтверждено" + "Проверка файла JSON протокола связи цифровых объектов не пройдена" + "Проверка настроек подтверждения типа контента JSON не пройдена"):
  - new `server/.well-known/assetlinks.json` - Digital Asset Links file for `lradio.app` with the release key SHA-256 (`A3:34:32:B6:…:84:DC`, the `DJ_Grom_CY` keystore the bundle is signed with) and the debug key SHA-256 (`99:AB:DA:…:5B:0D`, for testing on the device with a debug build); upload it to `https://lradio.in/.well-known/assetlinks.json`;
  - new `server/.well-known/.htaccess`: `RewriteEngine Off` (so the site's root rewrite cannot swallow the file) and `ForceType application/json` + `AddType application/json .json` (fixes the Content-Type check);
  - `AndroidManifest.xml`: the `lradio.in/new/index.php` VIEW intent filter now has `android:autoVerify="true"` (was `false`, which is why Play showed the domain as unverified).
  - To confirm: Play Console -> **Setup / Test and release -> App signing** shows the SHA-256 of the *app signing key certificate*; if it differs from the release-key fingerprint above (Play App Signing with a Google-generated key), add that fingerprint to the same `sha256_cert_fingerprints` array and upload the file again, then press "Повторить проверку" in Play Console.

### Note
- **Play Console warning for version code 16 - "Этот объект (App Bundle) содержит нативный код. Рекомендуем загрузить файл с отладочными символами…"** (`app/build.gradle.kts`):
  - the bundle's only native library is `base/lib/{arm64-v8a,armeabi-v7a}/libandroidx.graphics.path.so`, i.e. `androidx.graphics:graphics-path:1.0.1` (pulled in by Compose UI 1.7 / `ui-graphics`, used by `PathParser`/`PathMeasure`); the app itself has no C/C++ code;
  - Google ships that `.so` **already stripped** (`llvm-readelf`: no `.symtab`, no debug sections, the only exported symbol is `JNI_OnLoad`), so `ndk { debugSymbolLevel = "FULL" }` cannot extract anything - AGP logs "Unable to extract native debug metadata … because the native debug metadata has already been stripped" and no `BUNDLE-METADATA/com.android.tools.build.debugsymbols/` entry appears in the AAB (checked with `SYMBOL_TABLE` too - same result). This is the normal state for current AndroidX prebuilt libs; the message is a recommendation ("Внимание!"), not an error, and does not block publishing version code 16;
  - `debugSymbolLevel = "FULL"` is left on (it will package symbols automatically if own C/C++ code is ever added) and `ndkVersion = "29.0.14206865"` is pinned: the AGP default pointed at a half-installed NDK 25.1.8937393 and the build warned "Unable to strip library … due to missing strip tool for ABI" (`G:/AndroidSDK/ndk/25.1.8937393` contains only `.installer`; r29 is the complete install). The pinned NDK removes those build warnings; the produced bundle is unchanged, so `versionCode` stays 16 (`versionName` 1.2.4).
- The "Unsafe Implementation of WebView SSL Error Handler" finding from 3.25 is already answered by version code 15 (currently under review).
- Verified: `:app:bundleRelease` - BUILD SUCCESSFUL (R8 ran, `minifyReleaseWithR8`, no warnings), `:app:lintDebug` - "No issues found.", `:app:assembleRelease` builds; release manifest has `android:autoVerify="true"`, `versionCode 16`. No device/emulator was attached during this build, so the R8-shrunk release has not been smoke-tested on a phone yet - a manual check of the release build (live stream, artwork, Google sign-in, track request WebView) is recommended before uploading.

## [3.25] - 2026-12-19

### Fixed (Google Play policy: "Unsafe Implementation of WebView SSL Error Handler")
- **Google Sign-In WebView accepted every certificate error silently** (`ui/GoogleSignInDialog.kt`; Play Console pointed at version code 14, class `lradio.app.ui.GoogleSignInDialogKt$GoogleSignInDialog$1$1$1$1$prepare$1`): `onReceivedSslError` called `sslHandler.proceed()` unconditionally, so the user never learned that the certificate was not trusted. Now:
  - new `SslErrorPromptController` (same file): `onReceivedSslError` only queues the `SslErrorHandler` and shows a "Security certificate problem" alert (host shown when known) with **Continue** (`proceed()`) and **Cancel** (`cancel()`); dismissing the alert cancels the load as well;
  - certificate errors that arrive while the question is already on screen are answered with the same decision, and a host the user once accepted ("Continue") is not asked about again - the Google Identity Services script still loads on devices with a reduced trust store (lradio.in / Google chains);
  - the `@SuppressLint("WebViewClientOnReceivedSslError")` suppression is gone (the handler is no longer "unsafe"), `SslErrorHandler`/`SslError` are imported instead of fully qualified names.
- `versionCode` 14 -> 15, `versionName` 1.2.2 -> 1.2.3 for the new Play Console upload.

## [3.24] - 2026-12-17

### Changed (memory / allocation optimisation)
- **Artwork is no longer kept at full resolution** (`RadioService.kt`):
  - `downloadBitmap()` now scales the decoded cover to `ARTWORK_MAX_PX = 512` (`scaleArtwork()`, the source bitmap is recycled) instead of holding the 1200x1200 iTunes cover (5.7 MB as a Bitmap);
  - `MediaMetadata.artworkData` is encoded as **JPEG quality 88** for photos (`bitmapToArtworkBytes()`), PNG is kept only when the bitmap has alpha (station logo) - the previous PNG-at-100 payload was 1.5-2.5 MB per cover, now ~50-90 KB;
  - the station-logo fallback payload is encoded once (`fallbackArtworkBytes` lazy) instead of on every "no cover" metadata update;
  - `onDemandArtworkCache` (playlist/episode artwork for Android Auto) is capped at 12 entries instead of 25 (with the new size that is < 1 MB instead of up to ~50 MB), and the temporary bitmap is recycled after encoding.
- **`SharedPreferences` artwork URL cache is capped** (`MainScreen.kt`): `saveArtworkCache()` keeps the newest 300 entries (it grew with every track ever played; SharedPreferences keeps the whole JSON in memory), the size-upgrade regex is precompiled.
- **Unbounded in-memory maps became bounded LRUs**: `CoverRepository.memoryCache` (500 entries) and `BattleRepository.mediaCache` (512 entries) - both used to grow for every track seen/opened.
- **Precompiled regexes** in the hot normalization helpers (called for every track row on each recomposition): `TrackCatalogRepository`, `TrackBaseRepository`, `Top40Repository`, `CoverRepository`, `BattleRepository`, `ArtworkRepository`, `RadioService` (poll/metadata), `MainActivity` (title cleanup).
- **Cached date/time formatters** instead of creating `SimpleDateFormat`/`DateTimeFormatter` per call: `ChatScreen.currentTimeString`, `PodcastScreen`, `AdminListenersSection` (HM/HMS), `AdminGeoSection`, `AdminUserDialog`, `TrackCommentsSection`, `MainScreen` schedule helpers.
- **`AmbientBackdrop`** caches its radial-gradient brushes (`HashMap<Long, Brush>` per composition) and translates the drawing origin to the animated blob centre - 5 new shaders per animation frame are gone.

### Measured on the phone (SM-S711B, `dumpsys meminfo lradio.app`)
- Idle on the Main screen 14 s after a cold start: **PSS 236.0 MB -> 225.9 MB** (Java heap 37.3 -> 33.3 MB, Native heap 54.6 -> 49.5 MB, Graphics 34.0 -> 33.7 MB).
- While streaming live radio (artwork for the current track loaded): Native heap 38.2 MB, PSS 231.4 MB, no errors in logcat.
- `compileDebugKotlin` (0 warnings), `assembleDebug`, `lintDebug` ("No issues found.").

## [3.23] - 2026-12-17

### Fixed
- **Removed the faint scrollbar on the right** (`MainScreen.kt`, `Top40Screen.kt`): the custom `LazyColumnScrollbar` painted a full-height 4 dp track (`onSurface` 10% alpha) plus a thumb over every list, which showed as a barely visible vertical strip on the Main page and Top 40. The composable (and its `Canvas`/`Offset`/`Size`/`CornerRadius`/`SuppressLint`/`fillMaxHeight`/`LazyListState` imports) is gone; the pages now scroll without any overlay bar.
- **Chat screen: the copyright strip no longer sits above the composer and the input no longer runs under the phone navigation buttons** (`ChatScreen.kt`): the page is now a `Column(fillMaxSize)` holding the card (`weight(1f)`) + `AppFooterBar()` at the bottom; the footer item was removed from the `LazyColumn`. `AppFooterBar` paints its own background over the system navigation bar, so the composer sits right above the footer and clear of the nav buttons. Verified on the phone (1080x2340): composer row y 2023-2070, copyright text y 2149-2205 (above the nav bar).
- **Footer no longer hangs in the middle of short pages** (`AppFooterBar` usage on all screens):
  - `Column` + `verticalScroll` pages: the content column is `fillMaxSize()`, and a `Spacer(Modifier.weight(1f))` right before `AppFooterBar()` pushes the footer to the bottom when the page is shorter than the screen (About, Guest DJ, Privacy Policy, Listeners, Registration, Admin sections/tabs - 22 places). `EditUserScreen`, `EpisodePlayerScreen` and `RegisterUserScreen` got `fillMaxSize()` + `verticalScroll(rememberRememberedScrollState(...))` (they did not scroll at all before).
  - `LazyColumn` pages: new `LazyFooterGap(state)` in `ui/AppFooter.kt` - an item placed just before the footer (`item { LazyFooterGap(listState) }`) that takes the remaining height when the whole list fits the screen and is 0 dp on long lists (Main, Top 40, My Playlist, MixShows x2, Podcast, TrackSearch, TrackPage, Battle, MixShowDetails, Stats). The lists that had no explicit state got a `rememberLazyListState()` for it.
  - Verified on the phone: the user page (Registration, logged in) now shows "Copyright (c) 2005-2026" at y 2149 instead of right under the content (~y 1350).
- `compileDebugKotlin` (0 warnings), `assembleDebug`, `lintDebug` ("No issues found.").

## [3.22] - 2026-12-17

### Changed
- **`minSdk` 21 -> 24** (`app/build.gradle.kts`): Google Play requires SDK 24+ for its automatic protection and rejects the App Bundle otherwise ("Для автоматической защиты в Google Play требуется SDK 24 или более поздней версии. Минимальная версия SDK в загруженном наборе App Bundle: 21"). Verified: `aapt2 dump badging` on the debug APK reports `minSdkVersion:'24'`, the release bundle manifest (`bundle_manifest/release/.../AndroidManifest.xml`) has `minSdkVersion="24"`, `:app:bundleRelease` builds `app-release.aab`.
- Removed the now dead API < 23 branches (`ConnectivityManager.activeNetworkInfo` + `@Suppress("DEPRECATION")`): the network checks now always use `activeNetwork` / `NetworkCapabilities` - `RadioService.isOnlineForAuto`, `MainScreen.mainHasInternet`, `MyPlaylistScreen.isDeviceOnline`, `ChatScreen.isOnline`, `MixShowsScreen.isOnline`, `MixShowDetailsScreen.isOnlineDetails`, `Top40Screen.isOnline`; the unused `android.os.Build` imports are gone from those files.
- Still valid guards kept: `Build.VERSION.SDK_INT >= P` (ImageDecoder, `MainActivity`) and `>= 31` (Visualizer measurement mode).
- `compileDebugKotlin` (0 warnings), `assembleDebug`, `lintDebug` ("No issues found."), `bundleRelease` - `BUILD SUCCESSFUL`.

## [3.21] - 2026-12-17

### Added
- **Pages keep their scroll position across rotation** (`ui/ScrollMemory.kt` + screens):
  - new `ScrollMemory` (process-wide, keyed per page) storing the reading position as a 0..1 fraction of the scrollable content plus the first visible item of lazy lists;
  - `rememberRememberedScrollState(memory)` for `Column` + `verticalScroll` pages and `rememberRememberedLazyListState(memory)` for `LazyColumn` pages: both restore the position on every orientation change (the effect is keyed on the layout orientation) and record it only when the user really scrolls - a restored/settled value is not written back, so content that loads a bit later cannot shrink the stored fraction;
  - lazy lists restore the exact item (index + offset) when the stored position came from a lazy list of the same layout, and fall back to the fraction when it came from another layout (e.g. the Main screen landscape column); a pixel offset is never used between layouts, because the portrait page is much taller than the landscape one (the old value clamped to the very bottom);
  - `active` flag lets a page disable one scroll state while another layout owns the memory (MainScreen: the portrait `LazyColumn` is inactive in landscape).
- Wired up: `MainScreen` (portrait `LazyColumn` <-> landscape scrolling `Column`), `MixShowsScreen` (portrait grouped list <-> landscape two-column list), `AboutScreen`, `GuestDjScreen`, `PrivacyPolicyScreen`, `ListenersScreen`, `RegistrationScreen` and all admin sections (`AdminScreen` users / live / IP / covers / proposals / cover finder, battles, chat, comments, geo, guest DJ, guest detail, listeners, mail, schedule, tracks).
- Verified on the emulator (portrait 768x1024 <-> landscape 1024x768): Main scrolled to "Track Battle" stays there after rotating back; MixShows scrolled to "Sunday" returns to "Sunday"; the About page stays on the same block in both orientations.
- `compileDebugKotlin` (0 warnings), `assembleDebug`, `lintDebug` ("No issues found.").

## [3.20] - 2026-12-17

### Fixed
- **Removed the leftover drawer menu (`ModalNavigationDrawer`) from `AppScaffold`** (`MainActivity.kt`): it was the menu that "dropped out" on its own after rotating to landscape (a half-screen list with Main ... About) while the real main menu is the overlay menu opened by the ☰ button.
  - Cause: the drawer sheet is `fillMaxWidth(0.55f)`, so rotating changed its width; Material3's `AnchoredDraggableState` keeps the raw offset, which after the width change resolves to the nearest anchor = `Open`, so the closed drawer snapped open.
  - The drawer was opened by no button at all (the ☰ has always opened `LRadioOverlayMenu`), so `ModalNavigationDrawer`, `drawerState`, the `BackHandler` for back-closing, the RTL/LTR `CompositionLocalProvider` wrappers, the `DrawerRowModel`/`DrawerRow` helpers and the unused `drawer_*` / `menu_overlay_base` colors (`res/values/colours.xml`) are gone; `AppScaffold` is now a plain `Scaffold` + `LRadioOverlayMenu`.
  - Portrait is unchanged (the drawer never showed there); landscape now matches it - no extra menu, only the ☰ overlay menu.
- Supersedes the 3.19 two-column landscape drawer layout.
- Verified on the phone (SM-S711B) in landscape and portrait: no drawer on rotation, ☰ opens the overlay menu under the button and clear of the side navigation bar (header insets from 3.19); `compileDebugKotlin` (0 warnings), `assembleDebug`, `lintDebug` ("No issues found.").

## [3.19] - 2026-12-17

### Fixed
- **Landscape: the main menu (drawer) and the menu button no longer collide with the phone's navigation buttons** (`MainActivity.kt`, `AppScaffold`):
  - Header row: `statusBarsPadding()` replaced by `windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))` - in landscape the 48 dp side navigation bar (and a side display cutout) is now reserved, so the avatar and the ☰ menu button stay clear of it; the gradient/weather scene still extends behind the bars, portrait is unchanged (horizontal insets are 0 there).
  - Drawer (`ModalNavigationDrawer` -> `drawerContent`): the items column is padded by `WindowInsets.systemBars.union(WindowInsets.displayCutout)` (status bar on top, right-side navigation bar + cutout in landscape, navigation bar at the bottom in portrait) instead of `statusBarsPadding() + navigationBarsPadding()`.
  - **Landscape menu is now two-column**: a single column of 11-12 rows (10 sections + Sign In / My Playlists) does not fit the landscape height and was cut off at the bottom - the rows are split into two equal columns (32 dp rows, 4 dp vertical padding instead of 36 dp / 7 dp in landscape), so every entry is visible without scrolling. The columns are ordered so the menu still reads left-to-right (`Main ... Tracks` in the left column, `Chat ... Sign In` in the right). Portrait keeps the single column + divider exactly as before.
  - Drawer rows are now rendered by one `DrawerRow` composable driven by a `DrawerRowModel` (screen + label/avatar) instead of three duplicated `NavigationDrawerItem` blocks.
- Verification on the landscape emulator: drawer shows all 11 entries in two columns, the ☰ overlay menu stays under the button and inside the screen; `compileDebugKotlin`, `assembleDebug`, `compileReleaseKotlin` and `lintDebug` ("No issues found.") succeed.

## [3.18] - 2026-12-17

### Changed
- **Android 17 (API 37) toolchain**: `compileSdk = 37`, `targetSdk = 37` (`app/build.gradle.kts`); the debug APK now reports `platformBuildVersionCode='37'`, `compileSdkVersion='37'`, `targetSdkVersion='37'` (`aapt2 dump badging`).
- **AGP 9.5.3** (`com.android.application`) + **Gradle 9.6.1**: AGP 9.5 is the release line that supports compileSdk 37 (maximum API level 37, minimum Gradle 9.6.0, minimum JDK 17, default SDK Build Tools 36.0.0 - already installed). Wrapper files regenerated for 9.6.1 (`gradlew`, `gradlew.bat`, `gradle-wrapper.jar`, `gradle-wrapper.properties`).
- **Built-in Kotlin (AGP 9)**: the `org.jetbrains.kotlin.android` plugin is removed from the root and app build files - AGP 9 compiles Kotlin itself (KGP 2.2.10, also pinned through the `org.jetbrains.kotlin.plugin.compose` 2.2.10 plugin declaration). `android.kotlinOptions { jvmTarget = "17" }` is replaced by `kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }`.
- `gradle.properties`: removed `android.suppressUnsupportedCompileSdk=35` (AGP 9.5 supports API 37 natively); `org.gradle.java.home` colon escaped (`C\:/Users/AlexD/.jdks/ms-17.0.17`) and the comment updated (Gradle 9 needs JDK 17+ to run).

### Fixed
- `EditUserScreen.kt` (`buildCountryList`): the `Locale(String, String)` constructor is deprecated in API 37 - replaced with `Locale.Builder().setRegion(code).build()` (API 21+).
- `MainActivity.kt`, `RadioService.kt`: `IntArray(n) { 0 }` / `FloatArray(n) { 0f }` -> `IntArray(n)` / `FloatArray(n)` (lint hint `UnnecessaryArrayInit`).
- `AndroidManifest.xml`: the deep-link (`lradio.in/new/index.php`) intent filter now states `android:autoVerify="false"` explicitly (unchanged behaviour, silences lint `AppLinkWarning`).
- `app/build.gradle.kts` lint config: `AutoboxingStateCreation` removed (no longer a known issue id in lint 9.5, it was reported as `UnknownIssueId`); the upgrade/style-only checks `AndroidGradlePluginVersion` and `UseKtx` added to the disabled list.
- `compileDebugKotlin` (0 warnings), `assembleDebug`, `lintDebug`: `BUILD SUCCESSFUL`, lint report: "No issues found.".

## [3.17] - 2026-12-17

### Fixed
- **Copyright footer now finishes the page flush with the bottom edge** (nothing is left under it when the page is scrolled to the very end):
  - `ui/AppFooter.kt`: the strip artwork now covers the whole `20 dp + system navigation bar` area (`matchParentSize`), while the copyright text stays in the 20 dp above the navigation bar;
  - `MainActivity.kt` (`AppScaffold`): after `bottomBar` was removed the `Scaffold` began reserving the bottom system inset itself, leaving a band of background under the footer — `contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)` stops that;
  - removed the bottom `contentPadding` / bottom padding that stayed **after** the footer: `MainScreen` (portrait `LazyColumn` + landscape column), `MixShowsScreen`, `MixShowDetailsScreen`, `PodcastScreen`, `StatsScreen`, `BattleScreen`, `TrackPageScreen`, `TrackSearchScreen`, `ChatScreen`, `MyPlaylistScreen`, `AboutScreen`, `GuestDjScreen`, `RegistrationScreen`, `RegisterUserScreen`, `EditUserScreen`, `PrivacyPolicyScreen`, `EpisodePlayerScreen` (unused `PaddingValues` imports removed as well).
- `compileDebugKotlin`: BUILD SUCCESSFUL.

## [3.16] - 2026-12-17

### Changed
- **Header weather scene: the sun moved slightly down and to the right** (`ui/WeatherHeaderBackground.kt`): `clear` `(0.91 w, 0.14 h)` → `(0.93 w, 0.23 h)`, `partly` `(0.90 w, 0.12 h)` → `(0.92 w, 0.21 h)`. Moon, clouds and the small weather-chip icon are unchanged.
- **Copyright footer is no longer pinned to the screen bottom**: removed `bottomBar = { AppFooterBar() }` from the `AppScaffold` `Scaffold`, and `AppFooterBar()` is now the last element of the page content (`Main` portrait LazyColumn + landscape column, `MixShows` both layouts, `MixShowDetails`, `Podcast`, `Top 40`, `My Playlist`, `Track search`, `Track page`, `Battle`, `Chat`, `About`, `Guest DJ`, `Sign in`, `Register user`, `Edit user`, `Stats`, `Listeners`, `Privacy policy`, `Episode player`, and every admin section list). It is visible only when the page is scrolled to the very bottom; `navigationBarsPadding()` keeps the strip above the gesture/navigation bar.
- `compileDebugKotlin`: BUILD SUCCESSFUL.

## [3.15] - 2026-12-17

### Fixed
- **Header no longer goes under the status bar on Android 16 (edge-to-edge)** (`MainActivity.kt`, `AppScaffold` topBar): with `targetSdk 36` the theme opt-out (`windowOptOutEdgeToEdgeEnforcement`) is ignored and the app draws behind the transparent status bar. The custom top bar now applies `Modifier.statusBarsPadding()`: the red gradient and the weather scene extend behind the status bar, while the 56 dp of header content (logo, weather chip, avatar, menu button) start below it.
- Drawer menu (`ModalNavigationDrawer`): `statusBarsPadding()` + `navigationBarsPadding()` on the items column, so the first/last entries stay clear of the system bars.
- Global footer (`AppFooterBar`): `navigationBarsPadding()`, so the copyright strip is not covered by the gesture/navigation bar.
- `PrivacyPolicyScreen`: the nested `Scaffold` / `TopAppBar` use zero insets (`WindowInsets(0, 0, 0, 0)`) — the outer scaffold already pads the top, so the status bar height is not applied twice.
- Android 15 and below are unchanged: `WindowCompat.setDecorFitsSystemWindows(window, true)` keeps the content inside the system bars (Compose insets are 0 there).
- `compileDebugKotlin`: BUILD SUCCESSFUL.

## [3.14] - 2026-12-16

### Cleanup (IDE / compiler warnings)
- Removed **8 unused imports** in `MainActivity.kt`, `AdminListenersSection.kt`, `EditUserScreen.kt`, `MainScreen.kt`, `MixShowDetailsScreen.kt`, `MyPlaylistScreen.kt`, `Top40Screen.kt`, `BattleScreen.kt`.
- Removed **dead code** (unused `private`/public declarations) flagged by IDE inspections: `adminJsonSummary`, `BattleCard`, `battleStatusLabel`, `addToPlaylist`, `BookmarkStripes` (Main + Top 40), `fetchArtworkFromITunes`, `HistoryIconButton`, `mainBuildOnAirLabel`, `MiniActionButton`, `MiniIconActionButton`, `styleToIcon`, `enqueueDownloadMixDetails`, `requestJsonForm`, `applyLiveNowPlayingToPlayer`, `NOTIFICATION_CHANNEL_ID`, `NOTIFICATION_ID`, `buildWaveUrlFromMp3Url`, `KEY_PLAYLIST_SET` (both files), `TrackStyleBadgeCompact`, `WeatherChip`, `MixShowDropdownStyled`, `smileyUrlByName`, `CoverRepository.resolveFromServer`, `normalizeSpectrumValue`, `PlaylistApi.catalogVersion`, `PlaylistStore.setToken` / `getTokenExpiresAt`, `ShareCard.shareTrack`, `ShareUtils.battleUrl`, `SMILEY_BASE_URL`.
- Deleted **fully unused files**: `ui/HomeStatusBar.kt`, `screens/PlaceholderScreen.kt`, `ui/LRadioPopupMenu.kt`, `network/CoverProposeRepository.kt`, `util/SimpleHttp.kt` (duplicate of `chat/SimpleHttp.kt`).
- Removed the unused `isEven` parameter of `PlayedTrackRow` (+ `@Suppress("UNUSED_PARAMETER")`) and the unused `onClose` parameter of `EpisodeDropdownMenu`.
- `compileDebugKotlin` (with `--warning-mode all`): 0 warnings; `lintDebug`: "No issues found.".
- Version bumped to 3.14 (`versionCode 38`, `versionName 1.0.37`).

## [3.13] - 2026-12-16

### Changed
- **Kotlin 2.0.21 + Compose Compiler Gradle plugin** (`org.jetbrains.kotlin.plugin.compose` 2.0.21) instead of Kotlin 1.9.22 with `composeOptions.kotlinCompilerExtensionVersion = "1.5.8"`.
  This removes the Android Studio inspections **"Composable function call without Compose plugin"** that were shown on every `@Composable` call (the IDE only recognises the Compose compiler through the Gradle plugin since Kotlin 2.0).
- `compileDebugKotlin`, `assembleDebug` and `lintDebug` stay clean (0 warnings, "No issues found.").
- Version bumped to 3.13 (`versionCode 37`, `versionName 1.0.36`).

## [3.12] - 2026-12-16

### Added
- **Admin -> Listeners section like the website** (`screens/AdminListenersSection.kt`, site `loadListenersPage` / `renderAdminStats` over `admin_stats.php`):
  - **Broadcast channels** block with live cards *Current listeners / 192 kbps / 128 kbps* (values refreshed every 15 s via `admin_stats.php?days=7&live=1`);
  - **LISTENERS** history card: caption `Last Nh - avg X - peak Y`, range chips **24h / 12h / 6h / 2h / 1h**, legend and a three-series chart (Total `#f97316`, 192 kbps `#38bdf8`, 128 kbps `#a3e635`) with grid, y/x axis labels and gap detection (>15 min breaks the line), "sampled every 15 s" footnote; chips move under the title on narrow screens so the caption never wraps;
  - **App activity - last 14 days**: 7 stat cards (unique installs, avg daily installs, install-days, sessions, app opens, listening time, avg session), per-day active-install bars and both footnotes;
  - **Connected listeners**: per-stream tables (`192 kbps - N`, `128 kbps - N`) with IP / Player / Online columns (site `formatOnlineTime` `H:MM:SS`), plus shortcuts to the full Stats / Listeners screens.
- `AdminApi.getStats(..., live)` and `AdminStatCardText` helper; the section replaces the old "Stats / Listeners" chip in the admin section list.

### Fixed
- Statistics are requested from the domain-root endpoint (`lradio.in/admin_stats.php`): the `/new/` copy returns `current_listeners: null` and an empty history because the 15-second sampler file (`data/listeners_15s.txt`) is only read from the root.
- Version bumped to 3.12 (`versionCode 36`, `versionName 1.0.35`).

## [3.11] - 2026-12-16

### Changed
- **My Playlists page rebuilt like the website** (`screens/MyPlaylistScreen.kt`, site `index.php?page=playlists`):
  - the default playlist (`default`) is **opened automatically** when the section is entered (falls back to the first playlist), and is shown as **"Lradio Best"** (display only — the server still stores `default`);
  - top heading row "My Playlists" with a **playlist dropdown** (site `#playlist-select`: dark rounded box + menu; current playlist highlighted in orange) that switches between the user's playlists, and a **"+ New"** button that opens the create-playlist dialog (the newly created playlist opens right away, like on the site);
  - the selected playlist's header now shows its name + Edit (for user playlists) + Refresh instead of the back arrow; the card grid of playlists was removed (the dropdown replaces it);
  - `displayPlaylistName` is used everywhere (list, selector, details header) so the default playlist never appears as "default"/"Main".

### Other
- Removed the now-unused `summer.jpg` and `mixshows_cover.png` drawables; `lintDebug` stays at 0 issues.
- Version bumped to 3.11 (`versionCode 35`, `versionName 1.0.34`).

## [3.10] - 2026-12-16

### Fixed
- **Android Lint: 45 errors / 64 warnings → 0 issues** (`lintDebug` reports "No issues found"):
  - Media3 `@UnstableApi` opt-in: `@file:androidx.annotation.OptIn(UnstableApi::class)` in `MainActivity.kt` / `RadioService.kt`;
  - `SessionError.ERROR_BAD_VALUE` / `ERROR_NOT_SUPPORTED` instead of non-existent `SessionResult.RESULT_ERROR_*`, `CommandButton.ICON_UNDEFINED` instead of `0`, `LibraryResult.ofError(SessionError…)`;
  - `ConnectivityManager.getActiveNetwork` (API 23) guarded with a `Build.VERSION.SDK_INT` check (API 21-22 use `activeNetworkInfo.isConnected`) in `MainScreen`, `MyPlaylistScreen`, `RadioService`;
  - `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)` in `RadioService` (Android 13+ flag);
  - Manifest: `MEDIA_PLAY_FROM_SEARCH` intent-filter (voice search), `<queries>` for the crop intent, split `<data>` tags, `tools:ignore` for API-gated attributes / exported service, `tools:replace` cleanup;
  - `String.format(Locale.US, …)` in Top 40 / mini player, `scheduleWithFixedDelay` instead of `scheduleAtFixedRate`, Compose `modifier` parameter order, redundant SSL-error / static-field / frequently-changed-state suppressions, tab/space indentation cleanup, removed 10 unused resources, added `<monochrome>` to the adaptive launcher icons and moved the bitmap drawables to `drawable-nodpi`;
  - build.gradle: lint check list trimmed of upgrade-only nags (`GradleDependency`, `OldTargetApi`, `ChromeOsAbiSupport`, `AutoboxingStateCreation`).

### Other
- Version bumped to 3.10 (`versionCode 34`, `versionName 1.0.33`).

## [3.09] - 2026-12-16

### Fixed
- Rotating the device (portrait ⇄ landscape) no longer recreates the activity: `MainActivity` now handles `orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|uiMode` in `android:configChanges`, so the UI is re-laid out in place — entered data (forms, dialogs, expanded rows, chat input, About contact form, admin fields, share previews), navigation state and playback UI survive the rotation instead of looking like an app restart.
- Compiler/manifest warnings cleaned up: removed unused `metaNote`/`errorText` plumbing in the hero panel, unused `playlistName` in `RadioService`, unused `context` parameter of `BattleRepository.trackMedia`, `PlaylistStore.saveToken` now stores the token expiry (`getTokenExpiresAt`), redundant safe calls in the Guest DJ detail, `tools:replace="android:permission"` on `RadioService`, and 90 unused imports across 17 files. `gradlew compileDebugKotlin` now builds with zero warnings.

### Other
- Version bumped to 3.09 (`versionCode 33`, `versionName 1.0.32`).

## [3.08] - 2026-12-16

### Fixed
- Share card from Top 40 had no cover: the row passes the disk-cached artwork URI (`file://…`), and `ShareCard.downloadBitmap` opened every URL as `HttpURLConnection` (ClassCastException → cover = null). `downloadBitmap` now accepts remote URLs, `file://`, `content://` and plain file paths; Top 40 also prefers the remote (high-res) artwork URL and falls back to the cached file.

### Other
- Version bumped to 3.08 (`versionCode 32`, `versionName 1.0.31`).

## [3.07] - 2026-12-16

### Added
- Top 40 → expanded track row: **Dislike** button (`track_dislike.php` with the signed-in API token, same behaviour/toasts as the main page) and **Share** button that opens the same share preview dialog as the main page (Landscape / Story cards, Preview, Share, Copy link).
- Share cards: Top 40 chart position badge on the cover area — replicates the site's `drawTop40RankBadge` (dark plate with orange border, orange medal with a star, "TOP 40" caption and the "#N" rank), placed in the text column for the landscape card (artist/title/genre shifted down by 78 px like on the site) and above the cover for the Story card. `ShareRequest` got a `rank: Int?` field.

### Other
- Version bumped to 3.07 (`versionCode 31`, `versionName 1.0.30`).

## [3.06] - 2026-12-16

### Changed
- **About page rebuilt like the website** (`screens/AboutScreen.kt`, site `renderAboutPage`): hero card with the station logo (`lugaradio_header_low`), eyebrow "DANCE RADIO STATION · CYPRUS", slogan "Feel the rhythm. Wherever you are.", the station description, links **Contact the station** / **Privacy policy**, and (in wide/landscape mode) the logo and text side by side like the site grid.
- "Contact the station" opens the contact form (name / email / subject / message, name and email prefilled from the signed-in account) that sends through the site's **contact.php** with the same success/error wording; below it the contact e-mail link.
- Three value cards from the site: 01 Always on, 02 Made for music, 03 One community.
- New `network/ContactRepository.kt` (POST `contact.php` JSON `{name, email, subject, message, website}`, maps `email_not_configured`, `oauth_*`, `gmail_*` codes to the site's messages).

### Other
- Version bumped to 3.06 (`versionCode 30`, `versionName 1.0.29`).

## [3.05] - 2026-12-16

### Fixed
- Google Sign-In dialog stayed on "Loading Google…": the external GSI `<script onload="startGoogle()">` fired before the inline `startGoogle()` function was parsed (`Uncaught ReferenceError: startGoogle is not defined`). The script is now injected from JS with `onload`/`onerror` plus a polling fallback, and a timeout reports an error instead of hanging.
- Google Sign-In account chooser was a blank dark window: the GIS button opens a popup (`window.open`), which a WebView ignores without `WebChromeClient`. Added `setSupportMultipleWindows(true)` + `onCreateWindow`/`onCloseWindow`: the popup gets its own WebView layered over the main one in a `FrameLayout` and is removed when Google closes it.
- Custom `WebViewClient.onReceivedSslError` proceeds on certificate-chain errors (this device's trust store rejects some chains), so Google's script always loads.

### Other
- Version bumped to 3.05 (`versionCode 29`, `versionName 1.0.28`).

## [3.04] - 2026-12-16

### Added
- Sign In screen: **Sign in with Google** (same backend flow as the web login page). New `auth/GoogleAuthRepository.kt` (reads the site's `googleClientId` from `index.php`, verifies the Google credential via `POST google_auth.php` with credential + nonce, maps the site's error codes to the same messages) and `ui/GoogleSignInDialog.kt` (Google Identity Services inside a WebView on the site origin with the official "Continue with Google" button and a JS bridge returning the ID token). On success the app stores the session (`AuthStore`) and the API token (`PlaylistStore`), like a password login.

### Other
- Version bumped to 3.04 (`versionCode 28`, `versionName 1.0.27`).

## [3.03] - 2026-12-16

### Changed
- Admin → Mailing: the recipients list is now a **separate scrollable block** (max 240 dp ≈ 5 rows, thin border, own scroll) instead of stretching the whole screen; added a "N of M shown" counter and a "No recipients match …" hint for the filter.

### Other
- Version bumped to 3.03 (`versionCode 27`, `versionName 1.0.26`).

## [3.02] - 2026-12-16

### Added
- Admin → **Mailing** rebuilt like the web admin (`screens/AdminMailSection.kt`): recipient list with "Send to all (N)" + filter, counter "N selected", subject, formatting toolbar (B / I / U / Link / Image / emoji), HTML message editor, preview, **Send test to me** (`action=test`) and batched **Send** (8 addresses per request, loop until `done`) with per-address log (✓ / ✗). Image upload goes through `admin_mail.php?action=image` (base64 data URI) and is inserted as an absolute link, like the site.
- Admin → **Guest DJs** (`screens/AdminGuestSection.kt`): list with status chips + counts, genre filter and search; detail screen with status buttons (Pending / Under Review / Approve / Reject → `gdj_status`), "Open mix link", "Email template" (mailto), submitted artwork preview, editable submission form (name, email, country, title, genre, duration, mix URL, description, tracklist, socials → `gdj_update`), internal notes + "Add note" (`gdj_note`), **Public DJ profile** block (name, country, bio, genres, use image, public → `gdj_profile_save`) and **Publish mix** block (title, description, tracklist, audio URL + confirmations, external link, cover → `gdj_publish` / `gdj_unpublish`).
- Admin → **Track Battles** (`screens/AdminBattlesSection.kt`): note + "Generate random battle", battle editor (title, Track A/B with catalogue quick-pick search, start/end Nicosia time, Draft / Schedule) → `battle_save`, battles list with votes/percentages/leader and Edit / Activate / Cancel / Delete actions, plus the **Track Nominations** queue with search, status and sort chips and Approve / Shortlist / Reject / Restore / Add-to-battle / Delete actions (`nomination_*`).
- Admin → **Track base** (`screens/AdminTracksSection.kt`): active/inactive counters, search + status filter, sortable columns (Track / Genre / Likes / Added / Status) with paging (Prev / "x–y of total" / Next), Activate/Deactivate per track, "Update Base" and "Update podcast" with the list of added files in the status line.
- Admin → **Track comments** (`screens/AdminCommentsSection.kt`): switched to the site endpoint `comments_api.php?admin=1`, chat-like rows with avatars and the chat's emoji/GIF renderer, inline edit (`admin_edit`) and delete with confirmation (`admin_delete`).
- Admin → **Cover proposals**: status badges, timestamps, proposed cover previews and Approve/Reject only for pending items.
- Admin → **Auto-find covers**: 4 stat cards (total / covers found / missing / coverage %), Start search loop (`action=find&limit=3&after=…`) with live progress and "Refresh stats".
- Admin → **Live counter**: site descriptions for each mode.

### Other
- Version bumped to 3.02 (`versionCode 26`, `versionName 1.0.25`).

## [3.01] - 2026-12-16

### Added
- Admin → Users: **avatar cropper** (`screens/AvatarCropDialog.kt`) — after picking a photo you can pinch-zoom, drag to centre, reset ("Center") and apply; "Use photo" uploads a 512 px square JPEG.
- Admin → Air Schedule rebuilt like the web admin (`screens/AdminScheduleSection.kt`): shows grouped by day (heading + count), expandable show cards with logo, time, title and author, full editor inside (day chips, time, title, DJ/author, "Broadcast weeks" Week 1–4, description, Change logo with crop, Save show / Delete show with confirmation) and a "+ Add show on <Day>" card per day (`add_schedule` / `update_schedule` / `delete_schedule`, `weeks` passed as an array like the site).
- Admin → Chat moderation (`screens/AdminChatSection.kt`): messages render exactly like in the chat (emoji gifs, inline GIF tiles, `<b>` prefix via the shared `MessageBasicText`), inline **Edit** (pencil → textarea → Save/Cancel, `action=update_chat`) and Delete (`action=delete_chat`).
- Admin → Geography restyled after the site (`screens/AdminGeoSection.kt`): 5 stat cards (listeners now, countries 24 h, samples 24 h, cached addresses, lookup queue), password block with "Run sampler now" link, password-source / last-run / collection footnotes and country rows with flags + "N now · M / 24 h".
- `AdminApi.postShowLogo(...)` for the show logo upload (`admin_tools.php?action=show_logo&author=…`), shared admin widgets (`screens/AdminWidgets.kt`: icon button, multiline field, stat card, footnote, flag, show logo).

### Changed
- User details dialog now has a solid (opaque) card background instead of the translucent `SiteCard` — no more see-through look over the admin list.
- Chat rendering helpers (`MsgSeg`, `MessageBasicText`, `parseToSegmentsWithBoldPrefix`) are now `internal` so the admin chat uses the same emoji/GIF renderer.

### Other
- Version bumped to 3.01 (`versionCode 25`, `versionName 1.0.24`).

## [3.00] - 2026-12-16

### Added
- Admin → Users (site parity): the user list now has a **search field by name** (also matches e-mail) and rows show the avatar + last-login date; tapping a row opens a **user details dialog** (`screens/AdminUserDialog.kt`).
- User dialog: avatar with **Change photo** (pick image → centre-cropped 512 px JPEG → `admin_tools.php?action=user_avatar&username=…`, multipart field `avatar`, Bearer token), **Email**, **Country code (2 letters)**, **Access level** chips (User / Admin / Pro = 0/1/2), **New password** (blank = keep), Registered / Last login dates, **Save user** (`action=update_user`) and **Delete user** with confirmation (`action=delete_user`, hidden for the signed-in admin) — the Delete button was moved from the list row into this dialog.
- `AdminApi.postUserAvatar(...)` for the site admin avatar upload endpoint.

### Changed
- `AdminRow` supports an optional leading slot (avatar) and `onClick` (row click), trailing slot kept last for existing call sites.
- `AdminScreen(currentUsername = …)` receives the signed-in username (passed from `MainActivity`) so the admin cannot delete himself from the dialog.

### Other
- Version bumped to 3.00 (`versionCode 24`, `versionName 1.0.23`).

## [2.99] - 2026-12-16

### Changed
- New app launcher icon: adaptive icon (`mipmap-anydpi-v26/ic_launcher*.xml`) with a dark-red gradient + warm orange glow background and the new Luga Radio wordmark as foreground; legacy PNG icons (`ic_launcher.png` / `ic_launcher_round.png`) generated for mdpi…xxxhdpi. `AndroidManifest` now uses `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`.
- Launch screen: the old blue "lugaradio_logo" artwork is gone (deleted) — the window/Android 12+ system splash now uses the dark-red launch background (`drawable/splash_window_background.xml`, `@color/splash_background`) so the animated Compose splash follows without a blue-logo flash or white frame (`values/themes.xml`, new `values-v31/themes.xml`, `values-v35/themes.xml`).
- Notification artwork fallback now uses the new branding (`drawable-nodpi/lugaradio_artwork.png`) instead of the old blue logo (`RadioService.kt`).

### Other
- Version bumped to 2.99 (`versionCode 23`, `versionName 1.0.22`).

## [2.98] - 2026-12-16

### Fixed
- Equalizer panel: huge black blobs covering the whole screen when the volume/EQ panel was open (reproduced in landscape: the content area collapses, so `AmbientBackdrop` drew its 5 radial blobs with a radius of `0.34 * max(w, h)` — ~800 px on a ~45 px tall canvas — and, unclipped, they spilled over the player bar/panel and rendered black). `AmbientBackdrop` is now clipped (`clipToBounds`) and skips the blobs when the canvas height is below 160 px; `blob()` also guards against degenerate radius/NaN.
- Player bar track field was as tall as the whole bar (the inner row used `fillMaxSize()`); it now wraps its content with a min height.

### Changed
- "Now playing" field in the top player bar made thinner in both orientations: 54 → 27 dp (portrait) / 46 → 25 dp (landscape), label 13.5 sp / 12.5 sp, smaller chevron (18–20 dp) and 10 dp horizontal padding.

### Other
- Version bumped to 2.98 (`versionCode 22`, `versionName 1.0.21`).

## [2.97] - 2026-12-16

### Changed
- Share: tapping Share now opens a **preview dialog** (`ui/SharePreviewDialog.kt`) instead of sharing immediately — it renders the card, shows a preview, lets you switch between **Landscape (1200×630)** and **Story / portrait (1080×1920, site `createInstagramTrackStory`)** formats, then Share (system sheet with the image + link text), Copy link or Close.
- `util/ShareCard.kt`: added the portrait Story renderer (dimmed cover backdrop, shade gradient, 880 px cover, artist/title, "TUNE IN · LRADIO.IN" pill, genre line and link) and `renderFile` / `shareFile` / `ShareRequest` APIs; landscape card unchanged.
- Wide (landscape) player bar made more compact: height 58 → 46 dp, play button 44 → 36 dp, smaller paddings/gaps, EQ button 36 → 30 dp, status pill and equalizer indicator slightly smaller.
- Wide player volume: replaced the bulky Material `Slider` with a slim custom `CompactVolumeSlider` (3 dp track, 10 dp orange thumb, tap or drag) and a smaller volume icon.
- Header weather chip: width limit raised in wide mode (120 → 230 dp) so the condition · city line fits without being cut off.

### Other
- Version bumped to 2.97 (`versionCode 21`, `versionName 1.0.20`).

## [2.96] - 2026-12-16

### Changed
- Launch splash: moved to the root container, so it covers the whole screen (the header, player bar and footer are hidden while the logo is shown); logo enlarged (280 → 330 dp) and the zoom-in is stronger (0.86 → 1.12 → 1.0).
- Share (site `createSocialTrackPreview` port): the Share button on the main page, Track page and Tracks played rows now builds a 1200×630 card image — red gradient, rounded cover, "LUGA RADIO · CYPRUS", "ON AIR · 24/7", artist, title, genre line, "LRADIO.IN", the share link and "Listen live from Cyprus" — and opens the system share sheet with the image + link text (`util/ShareCard.kt`); plain text share remains as a fallback.
- Cover lookup: when the track name contains underscores they are replaced with dots for the online search (e.g. `I_m Leaving` → `I.m Leaving`), then the original spelling is tried (`ArtworkRepository.queryVariants`).
- On Air Today: tapping the heart/likes counter likes the MixShow (sends a like to the show's top episode in main.txt and updates the counter on screen) instead of opening the show page; the row/arrow still opens the MixShow.
- Track Battle widget on Main: tapping a track card opens the Track Battle page (no navigation to the Track page); the vote is only sent when pressing Vote.

### Other
- Version bumped to 2.96 (`versionCode 20`, `versionName 1.0.19`).

## [2.95] - 2026-12-16

### Changed
- Cover quality: iTunes artwork URLs are upgraded before being buffered (`findArtworkUrl` → 600 px, `CoverRepository.resolve` → `findArtworkUrlHighRes` 1200 px) and old low-res URLs in the disk artwork cache are upgraded on load (`100x100bb` / `60x60bb` → `1200x1200bb`) — the main cover is sharp again.
- Header (sun mode): sun moved to the top-right corner and made smaller (clear: 0.91 w / 0.14 h, r 0.27 h; partly cloudy: 0.90 w / 0.12 h, r 0.24 h); moon at night moved the same way — no longer overlaps the avatar/menu buttons.
- Header top edge: the very top row is always exactly `#9d0101` (status-bar colour); the warm glow moved to the bottom and the night `.wx-phase` overlay now fades in from alpha 0 at the top — smooth transition into the phone's status bar with no colour seam at any time of day.
- Track page: smarter track lookup — catalog (exact → punctuation-insensitive → containment → title → token similarity), then episodes (main.txt), then track DB meta (`TrackBaseRepository`, fuzzy), then a synthetic track built from the site track page audio URL; never blocks with "Track not found" for playable tracks.
- Track page: audio URL and cover now come from the site track page (`BattleRepository.trackMedia`, real `data-url` / `data-cover`), with the catalog-built URL as fallback — the mini player plays the same file as the web version.
- Main: clicking a "Tracks played" row whose track is one of today's Track Battle contestants opens the Track Battle page (other rows still open the Track page).

### Other
- Version bumped to 2.95 (`versionCode 19`, `versionName 1.0.18`).

## [2.94] - 2026-12-16

### Changed
- Header: the weather scene base is now the site's red topbar gradient (`#9d0101 → #8a0000 → #5e0202`, with the horizontal `#bc0000 → #5e0202` accent) instead of the dark brown scene; night phase uses the site `.wx-phase` purple overlay with `night` opacity, twilight glow unchanged.
- Status bar colour matches the top of the header (`#9d0101`, site theme-color) and the header fallback gradient starts with the same colour, so the system bars blend with the top bar on launch.
- Launch splash screen: new transparent Luga Radio logo (`lugaradio_header_low`) on a dark-red top-to-bottom gradient with a slight zoom-in and a left-to-right glint (masked to the logo) while loading; fades out after ~2 s (`ui/SplashOverlay.kt`, `SplashHost` in `MainActivity`).
- Covers: added a session in-memory cover buffer (`CoverRepository.resolveCached`, incl. negative "no cover" results) and the Tracks played list now remembers checked/missing covers on disk too — no repeated internet requests for the same track on the main page; hero and Track page use the same buffered lookup.
- Track Battle: fixed cover/audio URLs — `BattleRepository.absoluteCover` now maps `assets/...` to `/new/assets/...` and forces `http://` for lradio.in; added `BattleRepository.trackMedia()` which reads the real `data-cover` and `data-url` from the site's track page (`index.php?page=track&t=…`, cached in memory). Battle widget on Main and the Track Battle page use it, so covers show real artwork and the mini player gets the correct audio URL.
- Track Battle page restyled to the site: red gradient background, site battle card (eyebrow/title + countdown + LIVE chip), large side-by-side TRACK A / VS / TRACK B cards (square cover, label, title, artist, genre, Leading/Winner, mini player, Vote button), percent row + progress bar and feedback text.
- Admin screen: rows now use site `.admin-row` cards (rounded 10, thin border, translucent background) with spacing like the site admin panel.

### Other
- Version bumped to 2.94 (`versionCode 18`, `versionName 1.0.17`).

## [2.93] - 2026-12-16

### Changed
- Covers: standard lookup first (show artwork + iTunes), then our server cover database (`track_covers.php` manifest, including "Artist - Title" variants), then the default picture — applied to the hero, Track page and Tracks played rows. Also added `CoverRepository.resolveFromServer()`.
- Hero: removed the "Streaming worldwide from Cyprus" note and the "Live metadata …" status line (only `LIVE · 24/7` badge + listeners counter remain).
- On Air Today (narrow/portrait): the likes pill is now placed ABOVE the calendar button in the same rounded frame as the calendar button (wide layout keeps the inline likes + arrow + calendar row).
- Main menu: removed Tracks, Battle, Guest DJ and Orders items (Main, MixShows, Top 40, Chat, About, + Admin for admins).
- Top 40: chart now loads the site's server feed (`index.php?page=top40&format=feed`, rows likes|name|date|style) — same ranking as the web version; local base.txt scoring kept as an offline fallback. Membership keys drop `.mp3`. "NEW" window is 4 months (like the site).
- Chat page: site look — red gradient page background + dark `content-card` with "LUGA RADIO COMMUNITY / Live Chat" heading, site sign-in notice ("Please log in or register to send a message." + "Log in or register →") and composer inside the card.
- Admin: new `AdminScreen` with the web admin panel sections (Users, Air Schedule, Chat moderation, Comments, Geography, Mailing, Guest DJs, Track Battles, Track base, Covers, Cover proposals, Auto-find covers, Live counter, IP, Stats/Listeners shortcuts) over `admin_tools.php` / `admin_mail.php`; opened from the "Admin" button in the account screen and the "Admin" menu item (admins only).

### Other
- New `network/AdminApi.kt`.
- Version bumped to 2.93 (`versionCode 17`, `versionName 1.0.16`).

## [2.92] - 2026-12-16

### Changed
- Header weather: rain now starts at the very top of the header block (previously from 40 % of its height) and the whole weather scene is clipped to the header bounds — drops no longer run down over the player bar; snow uses the same top-to-bottom range.
- Tracks played / On Air Today covers fixed: site image URLs (covers manifest, battle artwork) are now built with `http://lradio.in` (HTTPS for lradio.in fails on some devices with a trust-anchor error), so covers load again instead of the fallback logo.
- Compact site typography: explicit `lineHeight` for all small labels (Material `Text` was inheriting 24 sp line height) — Tracks played rows are now compact like the site (60 dp, 2 dp gaps), `LIVE` chips and section headings are no longer stretched.
- Wide layout order like the site: hero (cover left + details right) → "Tracks played" | "On Air Today" → **Track Battle of the Day** (full width) → Live Chat (full width) → "Listening from N countries" (full width, all flags, horizontal scroll). Portrait gets the same cards in one column (battle added between On Air Today and Live Chat).
- Track Battle of the Day widget added (site `.battle-widget-compact`): eyebrow/title, countdown ("Ends in Xh Ym") + LIVE/COMPLETED/UPCOMING chip, TRACK A / VS / TRACK B cards (cover, label, title, artist, Leading/Winner label, Vote button), percent row + progress bar, feedback line; voting uses the site vote API with CSRF, tapping the card opens the Track Battle screen and tapping a track opens its Track page.
- Geo block: shows ALL countries returned by `geo_api.php` (no `current > 0` filtering), horizontally scrollable.
- Player bar restyled like the site `.player-panel`: round orange play/pause button with glow, orange-bordered stream/playlist dropdown, animated equalizer bars, `EQ` toggle that opens/highlights the EQ panel, and on wide screens a volume icon + slider and the LIVE/PAUSED status pill.
- Equalizer fixes (dark circles when opening the panel): removed black rings around graph points (orange glow for the active band instead), clipped the graph, removed `graphicsLayer` squashing of the sliders and the blurred text shadows; ambient blobs/particles (`AmbientBackdrop`) are now drawn BEHIND the screen content (no more dots/circles over cards) and the blob gradient fades to its own colour instead of transparent black.

### Other
- Version bumped to 2.92 (`versionCode 16`, `versionName 1.0.15`).

## [2.91] - 2026-12-15

### Changed
- "Propose cover" removed from the app UI: gone from the Now Playing hero, the Track page action row and the Tracks played actions menu, so the 5 remaining hero buttons (like + count, dislike, add to playlist, share, comments) always fit into one row.
- Night mode: the night/twilight scrim (`AmbientOverlay`) now darkens only the screen background — it is drawn under the screen content inside `AppScaffold` instead of above the whole UI, so text, pictures and cards stay bright at night.
- Landscape (wide layout) rebuilt like the site: the hero is a single block with the cover on the left and eyebrow/title/artist/actions/live-stats on the right; below it are the "Tracks played" and "On Air Today" cards side by side; below them the Live Chat card and the "Listening from N countries" card.
- Portrait: sections are now site `content-card`s too — hero, "Tracks played", "On Air Today", "Live Chat" and the geo card (14 dp gaps, orange dividers removed).
- Tracks played rows: site row layout (66 dp, 42 dp thumb, orange time, 13 sp title, 11 sp artist, hairline, no zebra stripes) with a "…" button that opens the site-like actions menu (Like, Dislike, Add to playlist, Share) instead of 5 inline icons; empty-state text added.
- On Air Today rows: site show-row — 84 dp cover, local time column, title/author, aggregated likes (heart + count from main.txt episodes), ON AIR badge on the current slot, ↗ arrow, and a calendar button that exports the show to `.ics` (same VEVENT/RRULE/UID scheme as the site, opens a calendar app or share chooser).
- Live Chat (mini chat on Main): transparent container inside the card, site `chat-message` rows (42 dp avatar, 12 sp author, 11 sp time, hairline) and the site sign-in notice "Please log in or register to send a message.".
- Hero metadata note now behaves like the site: "Connecting to live broadcast…" → "Live metadata updated just now." / "Live metadata is temporarily unavailable.".

### Other
- New `util/CalendarIcs.kt` (site `buildCalendar()`/`downloadShowEvent()` port).
- `ui/SiteControls.kt`: added `SiteCard`, `SiteSectionHeading` is transparent with a 1 dp hairline (site `.section-heading` inside `.content-card`).
- Version bumped to 2.91 (`versionCode 15`, `versionName 1.0.14`).

## [2.90] - 2026-12-15

### Changed
- Main Now Playing: rebuilt as the site `hero-panel` — dark translucent card (15 dp radius, thin light border, warm orange glow in the top-right corner, 18 dp padding) with the cover (square, max 320 dp, site cover frame, category badge at 14 dp in the top-right corner without the extra icon).
- Main Now Playing: added the site pieces that were missing — eyebrow `● ON AIR · CYPRUS` (pulsing orange dot, 10 sp, letter-spacing 1.6 sp), big track title (site h1 size: 8 % of the smaller screen side, clamped 26–44 sp, line-height 1.04), artist subtitle (`#d0c4c1`, 15 sp; falls back to "Live from Cyprus · Dance Radio Station") and the metadata note (`Connecting to live broadcast…` / refresh error, `#858b8e`, 11 sp).
- Main Now Playing: action row now matches the site's `track-actions` (left aligned, 10 dp gaps, wraps on narrow screens) and has all 6 buttons — like + count, dislike, add to playlist, **propose cover**, share, **comments** (comments open the track/episode page like the site; propose cover uses the same image picker + `track_cover_propose.php` flow as the Track page).
- Live listeners counter moved: it no longer sits in a separate row above Now Playing (`HomeStatusBar`); it now lives inside the hero `live-stats` row next to the `LIVE · 24/7` badge and the "Streaming worldwide from Cyprus" note, exactly like the site.
- Live listeners chip restyled to the site `.live-listeners` pill: translucent white background + border, 6 dp pulsing green dot with glow, 12 sp bold count and an 11 sp delta (`#4ade80` up / `#ff9b94` down / `#a5aaab` flat); hidden when the counter is off or the user is not allowed.
- Section headings switched to the site `section-heading` scheme (eyebrow + title + `LIVE` chip): "THE SOUND OF LUGARADIO / Tracks played" + LIVE, "YOUR NEXT MIXSHOW / On Air Today", "LUGA RADIO COMMUNITY / Live Chat" (mini chat on Main) — portrait and landscape.
- "Listening from N countries": rebuilt as the site `geo-card` — dark translucent card with the "LISTENERS WORLDWIDE" eyebrow, the country count title and the `LIVE` chip; flags keep scrolling horizontally.

### Other
- Action buttons: metrics aligned with the site (min 44×40 dp, 12 dp horizontal padding, 2 dp icon/count gap, 13 sp count in `#f97519`).
- Version bumped to 2.90 (`versionCode 14`, `versionName 1.0.13`).

## [2.89] - 2026-12-15

### Changed
- Header weather chip: no pill/background/border anymore — just the weather icon and the temperature (site weather-chip); icon reduced to 26×18 dp, temperature to 12 sp; condition and city are shown in landscape orientation only.
- Header weather scene: clouds scaled down (~40% smaller) so the sky looks calm instead of chaotic; night storm/snow clouds follow the same scale.
- Seasonal particles: moved out of the root overlay into the content area (`AmbientBackdrop`), so snow/petals/leaves/fireflies start under the header and the player bar and never cross the menu; smaller fine snow (24 flakes, 1.6 px radius) and per-season sizes/counts like the site.
- Background: added five large soft gradient blobs (site `.ambient-orb`) behind the screen content — faint, drifting, fading out with night.

### Other
- `AmbientOverlay` now renders only the night/twilight scrim; particles and blobs live in the new `AmbientBackdrop`.
- Version bumped to 2.89 (`versionCode 13`, `versionName 1.0.12`).

## [2.88] - 2026-12-15

### Changed
- Header weather scene redesigned: clouds are drawn as one smooth silhouette (merged puffs + vertical gradient + clipped highlight) instead of stacked translucent ovals; graphics are larger and scaled to the header height (big sun with rotating rays, crescent moon with twinkling stars, layered drifting clouds, soft mist bands instead of hard fog rectangles, two-depth rain, glowing snowflakes, double lightning strike with sky flash and bloom).
- Weather changes are animated: the header scene crossfades smoothly between weather states (condition or day/night flag) instead of snapping; the header chip weather icon crossfades the same way.
- Header weather chip: larger canvas-scaled icon (34×24 dp), compact two-line layout (temperature + condition · city), pill width limit 120 dp.
- Weather art helpers moved to shared `ui/WeatherArt.kt` (smooth cloud path + cache, sun, crescent moon, stars, mist bands, lightning).

### Other
- Version bumped to 2.88 (`versionCode 12`, `versionName 1.0.11`).

## [2.87] - 2026-12-14

### Changed
- Header: modern site logo (`lugaradio_header_low.png`) replaces the old header logo.
- Header: weather-reactive top bar like the site (animated weather layers, night overlay, twilight glow, weather visuals fade at night); falls back to the red gradient without weather data.
- Header: small weather chip next to the logo (weather visual + temperature + condition · city, seasonal glow); page title removed from the top bar.
- Weather: shared state (`LocalWeatherInfo`) for header + widgets; Main-page weather row removed.

### Other
- Version bumped to 2.87 (`versionCode 11`, `versionName 1.0.10`).

## [2.86] - 2026-12-14

### Changed
- Main screen: site-style weather widget (animated visual, temperature, condition · city, seasonal glow) replaces the search chip; track search removed from Main (still available in menu → Tracks).
- Main screen "Tracks played": site-style rows (thumb, time, title, artist, MIXSHOW/TOP40 badges) with inline like / dislike / add-to-playlist / propose-cover / share actions; row tap opens the Track page.
- Main screen Now Playing: cover shadow/frame and badge restyled; pill action buttons (like + count, dislike, add to playlist, share) on both portrait and landscape.
- Track page: site-style cover frame and action buttons; MixShow episodes resolve via main.txt (podcast URL, waveform, episode share link).
- Night mode: stronger dark navy scrim with smooth dawn/sunset ramps + twilight tint; particle counts match the site.
- Chat: inline GIF URLs render as 46×46 animated tiles; Coil GIF decoders registered explicitly.
- Geo "Listening from" block: all countries shown in a horizontally scrollable row (no 24-country limit).
- Network: site API calls use HTTP first, HTTPS fallback.

### Other
- Version bumped to 2.86 (`versionCode 10`, `versionName 1.0.9`).

## [2.85] - 2026-12-14

### Added
- Track Battle screen: daily A/B battle, voting with CSRF + persistent battle cookie, results bars, yesterday's winner, paginated history, and track nominations (search + submit).
- Tracks: catalog search screen and full Track page (cover, likes/dislikes, Top 40 badge, mini-player with waveform, add-to-playlist, share, cover proposal upload, comments add/delete, similar tracks).
- Main screen header: search entry, weather chip, live listeners chip; "Listening from N countries" flags block under chat.
- Chat composer: emoji panel and GIF search panel (`gif_search.php`).
- Guest DJ submission form (`guest_dj_submit.php`) with token handshake and optional image upload.
- Orders screen now embeds the legacy `/zakaz.php` request form in a WebView.
- Share actions for tracks, MixShows and Track Battle; seasonal particles and night scrim; deep link support for `index.php?page=…` links.

### Changed
- Version bumped to 2.85 (`versionCode 9`, `versionName 1.0.8`).

## [2.84] - 2026-03-20

### Changed
- My Playlists: applied the zoomable MixShow signature control to the saved `MixShows` playlist player block.
- My Playlists: added one-finger seek, two-finger pinch zoom, centered-cursor zoomed navigation, and visible start/end labels under the signature for MixShow playlist playback.

## [2.83] - 2026-03-20
- Added `@OptIn(ExperimentalComposeUiApi::class)` for `pointerInteropFilter` usage in `MixShowDetailsScreen.kt` to fix Kotlin compile failure on the current Compose version.

## [2.80] - 2026-03-20

### Fixed
- MixShow details: rewired waveform gesture handling so one-finger interaction is used only for seeking, while two-finger interaction is reserved for pinch zoom.
- MixShow details: removed the previous seek/zoom detector conflict that could block zooming after moving away from the start of the waveform.
- MixShow details: kept the centered-cursor behavior for zoomed mode and the visible block start/end labels under the waveform.

## [2.79] - 2026-03-20

### Fixed
- MixShow details: repaired pinch zoom so zoom in/out keeps working after seeking or dragging through a zoomed waveform.
- MixShow details: simplified the zoomed waveform math to keep the centered cursor, drag-to-seek behavior, and visible range labels synchronized.

## [2.78] - 2026-03-20

### Changed
- MixShow details: restored simple tap-to-seek behavior when the waveform is not zoomed.
- MixShow details: when the waveform is zoomed, the play cursor is now fixed at the center and seeking is performed by dragging the waveform left/right underneath that center cursor.
- MixShow details: zooming now keeps playback aligned to the centered cursor, and the visible start/end time labels continue to reflect the current zoomed window.

## [2.77] - 2026-03-19

### Updated
- MixShow details: when the zoomed signature is moved horizontally, playback is now re-seeked to the position under the active cursor/finger so the waveform and audio stay synchronized.
- MixShow details: synchronized seeking now applies to both long-press drag panning and pinch/pan movement on the zoomed signature block.

## [2.76] - 2026-03-19

### Fixed
- Build: replaced low-level pointer await calls in `MixShowDetailsScreen.kt` with stable Compose gesture detectors to remove the `awaitPointerEvent` compile error.
- MixShow details: preserved zoom, time-range labels, tap-to-seek, and long-press drag panning after the gesture refactor.

## [2.74] - 2026-03-19

### Fixed
- Build: corrected the gesture helper imports used by the zoomable MixShow signature control and removed the incompatible `consume()` call.
- MixShow details: kept the quick-tap seek + long-hold pan behavior and the taller waveform rendering.

## [2.73] - 2026-03-19

### Updated
- MixShow details: waveform interactions are now split into quick-tap seek and long-hold (1 second) + drag pan for zoomed signature navigation.
- MixShow details: waveform image now stretches vertically to better use the taller signature container.

## 2.72
- Fixed Compose compile error in MixShowDetailsScreen by removing invalid pointer consume import.
- Preserved zoomable higher waveform signature behavior for MixShow mix dropdowns.

## [2.70] - 2026-03-19
### Changed
- MixShow details: removed the author-wide likes badge from the right side of the MixShow title.
- MixShow details: kept the dedicated `MixShow likes` row with heart + total count, and preserved per-mix like badges in the mixes list.

## [2.69] - 2026-03-19
### Fixed
- Fixed `MixShowDetailsScreen.kt` compile issue related to `Modifier.weight(...)` in updated MixShow UI.
- Updated MixShow title row, episode list rows, and expanded player controls to use build-safe layouts while keeping likes counters visible.

## [2.68] - 2026-03-19

### Fixed
- Build: removed the invalid `androidx.compose.foundation.layout.weight` import from `MixShowDetailsScreen.kt`; the MixShow likes UI now compiles normally in the Android project.

## [2.67] - 2026-03-10

### Updated
- MixShow details: each found mix in the selected show now shows the standard right-aligned heart with its likes count from `main.txt` before the row is expanded.
- MixShow details: the selected MixShow header now shows total likes for the current MixShow and the total likes across all MixShows of the same author.
- MixShow details: liking a mix inside the dropdown now immediately refreshes the visible mix / MixShow / author like counters on the page.

## [2.59] - 2026-03-06

### Updated
- Main screen: pull-to-refresh no longer forces a duplicate artwork refresh when the stream title already changed during the gesture.
- Main screen: current live MixShow detection now aligns with the MixShows section by resolving the active show from the schedule first and then matching the newest MixShow episode.
- Main screen: live MixShows now show the **MIXSHOW** badge on the artwork, load the MixShow like count, and use the MixShows playlist-add flow without the previous add error.

## [2.56] - 2026-03-06
## 2.57
- Main screen pull-to-refresh now checks live stream now-playing title.
- Main screen pull-to-refresh now refreshes artwork lookup for the current track.
- Player metadata is resynced from Main after manual refresh.


### Updated
- Android Auto playlists: choosing a track inside a playlist now starts a real queue from that track, and playback automatically continues to the next playlist track after the current one ends.
- Android Auto playlists: standard previous / play-pause / next controls now work correctly in playback surfaces because the playlist queue is preserved.

## [2.55] - 2026-03-06

### Updated
- Main screen: live-stream metadata polling now continues while the Main page is open, even when nothing is currently playing.
- Main screen: when the live track changes on Main, the app now resolves the latest artwork and sends both title and cover into the player metadata/cache flow in advance.

## [2.54] - 2026-03-06

### Updated
- Android Auto: improved cover quality by preferring high-resolution artwork URLs and keeping MixShows on show-cover artwork only.
- Android Auto: the `Default` playlist label is now displayed as **Main**.
- Android Auto: the live-stream like button now shows visible feedback after pressing it, and the playlist-add button turns orange when the current track is already present in any user playlist.
- Android Auto: playlist playback now includes **Shuffle** and **Repeat playlist** actions; MixShows playlists additionally include **Next mix**.
- Android Auto: signature/waveform artwork is no longer used in car playback UI; Android Auto always uses the regular cover artwork.

## [2.51] - 2026-03-06

### Updated
- Stats: **Top installs/users (by time)** is now a collapsible section.

## [2.50] - 2026-03-06

### Updated
- User page: added scrolling when the signed-in profile content does not fit on screen.
- User page: in landscape mode the action buttons are now shown in a single row instead of two rows.

## [2.49] - 2026-03-06

### Added
- Android Auto: added **Like** and **Add to playlist** buttons to the now-playing area.
- Android Auto: the new playback-area actions work with the current track and can like it or save it to the default playlist.

## [2.48] - 2026-03-06

### Added
- Android Auto: playlist and track items now resolve artwork for display in the car media browser / playback UI.
- Android Auto: each playlist now includes an **Add current track to <playlist>** action for saving the currently playing track to that playlist.

## [2.47] - 2026-03-06

### Added
- Android Auto: added a browsable **Playlists** node next to the two live streams.
- Android Auto: playlists are loaded from the user account and shown with their tracks in the car media browser.
- Android Auto: each playlist now contains a **Play playlist** item that starts queue playback directly from Android Auto.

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

## [1.66.6] - 2026-03-05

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

## 1.66.6 (2026-03-05)
- Fix: playlist/stream dropdown label no longer depends on out-of-scope playbackKind (compile fix).
- Fix: MixShowDetailsScreen play/seek UI uses safe calls for nullable MediaController (compile fix).
- Maintenance: restore proper release packaging with root folder.

## 1.66.5 (2026-03-05)
- Fix: playlist switch now resumes correct track/position immediately (no stale track from previous playlist).
- Fix: top Play/Pause now toggles pause correctly during playlist playback.
- UI: stream/playlist dropdown uses HorizontalDivider (no deprecated Divider).
- Maintenance: update deprecated icons to AutoMirrored variants; suppress system bar color deprecation; clean unused params/vars.

- Player dropdown: removed “(default)” suffix from Main Playlist label.
- Player dropdown: selecting an Lradio stream (HQ/LQ) now starts playback immediately; if user is not on Main screen, app navigates to Main while keeping playback.
- Player dropdown: selecting a playlist now navigates directly into that playlist screen (not the root list) and **autostarts playback** from the last saved position.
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
- No functional changes vs 1.61; this is a build-fix patch release.

## 1.61 (2026-03-03)
- Main: enable Like + Add to playlist for on-air MixShows **only when** the current episode exists in `http://lradio.in/data/main.txt` (match by name without `.mp3`).
- Main → Tracks played: fix Like and Add to playlist for MixShow episodes (use MixShows playlist instead of default when applicable).
- Menu: hide the Podcast пункт.

## 1.60 (2026-02-20)
- MixShows: schedule list UI now matches the main screen “On Air Today” styling (dark cards, author + orange On Air label, time aligned right).
- MixShows: day headers restyled to match the main screen section header while preserving grouping-by-day logic.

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

## 1.54
- Top40: fix Compose compilation error by capturing LocalContext outside LaunchedEffect.

## 1.53
- Top40: hide `.mp3` extension in displayed track titles.
- Top40: cache artwork covers on disk for offline usage.
- Top40: store TOP40 list history locally and load it when offline.
- Top40: dropdown seekbar uses cached waveform “signature” as a background.

## 1.52
- Top40: reworked track rows to match the My Playlists list layout; kept the expandable dropdown/actions under each track.

## 1.51

- Fix: sanitized live stream title is now written into MediaSession metadata TITLE (notification/lockscreen). Removes station prefix like `LUGARADIO\\` from status bar and lock screen.

## 1.51
- Radio streams: fix artwork/title sync in notification & lockscreen. When track title changes, metadata is updated immediately with fallback artwork to avoid showing previous track cover. Async artwork downloads are now guarded to prevent stale covers from being applied.

## 1.45
- Main player (radio streams): strips leading `LUGA RADIO\\` prefix (and variants) from incoming title before displaying.
- Also sanitizes MediaMetadata artist field to keep notifications/Auto consistent.

## 1.46
- Main player (radio streams): fix title sanitization for `LUGARADIO\\ ...` (without space). Prefix is removed both in UI and in service metadata.

## 1.43
- Hotfix: fixed Kotlin imports position in MainScreen.kt (compilation error).
- No functional changes beyond build fix.

## v650 (2026-02-15)
- Legal: added Privacy Policy screen and links from Sign In and About.
- About: added website link https://lradio.in.

## v646 (2026-02-15)
- UI: Top40 section header typography adjusted to match Playlists section title size (titleSmall / SemiBold).

## v649 (2026-02-15)
- Tracks Played + Top40: increased list row background alpha to 0.45f.
- Playlists: removed edit button overlay for default playlist “Main” (kept for other playlists).

## v648 (2026-02-15)
- Top40: header bar under “TOP 40:” is now transparent (alpha 0.25f).

## v645 (2026-02-15)
- UI: Top40 rows — apply the same alternating (even/odd) red shading **with transparency** (match Tracks played row alpha).

## v644 (2026-02-15)
- Maintenance: packaging/version bump (no functional changes).

## v643 (2026-02-15)
- Maintenance: packaging/version bump (no functional changes).

## v642 (2026-02-15)
- Maintenance: packaging/version bump (no functional changes).

## v641 (2026-02-15)
- Maintenance: packaging/version bump (no functional changes).

## v640 (2026-02-15)
- UI: "Tracks played" rows — restore alternating (even/odd) shading while keeping transparency; increase row alpha to **0.25** so the two red shades remain distinguishable.

## v639 (2026-02-15)
- UI: "Tracks played" rows — set **95% transparency** (alpha = 0.05). Fixes previous v638 which used 95% opacity (alpha = 0.95) and was barely noticeable.

## v638 (2026-02-15)
- UI: add 95% opacity (5% transparency) to rows in "Tracks played" history.

## v637 (2026-02-14)
- Cleanup: remove unused MyPlaylistScreen parameters (onPlayPause/onRestart) and unused locals (currentUri, enqOk).
- MainActivity: update MyPlaylistScreen call-site after signature cleanup.

## v636 (2026-02-14)
- Cleanup: remove unused variables/parameters and warning-only code in MainActivity / MainScreen / MyPlaylistScreen.
- UI: replace deprecated Material icons with AutoMirrored variants (ArrowBack, DriveFileMove).

## v635 (2026-02-14)
- Playlists: rename now matches updated server behavior — POST to `playlists/rename&id=...` with JSON body `{"name":"..."}`.
- Added compatibility header `X-HTTP-Method-Override: PATCH` on rename (server will treat POST as PATCH if needed).

## v631 (2026-02-14)
- Playlists: fix rename — server expects POST with PHP-style query params (`r=playlists/rename&id=...&name=...`).
  - Previously we sent JSON body (`{"name":...}`) which on this endpoint could return `404 {"error":"not_found"}`.
- Diagnostics: PlaylistApi logs non-2xx HTTP responses (code + body) to Logcat under tag `PlaylistApi`.

## v629 (2026-02-14)
- Fix: MyPlaylistScreen compile — queue builder now launches in a valid Main coroutine scope (no unresolved scope / withContext errors).

## v628 (2026-02-14)
- Fix compile errors in MyPlaylistScreen (syntax typo in togglePlayPauseCurrent, brace placement).
- Make playlist queue building coroutine-safe (call suspend metadata/artwork lookups from coroutine / IO context).
- Add missing Compose import for fillMaxHeight.

## v627 (2026-02-14)
- Playlists: Media3 notification/lockscreen — enabled full background controls (Prev/Play-Pause/Next) by feeding the player a real playlist queue (multiple MediaItems). Artwork/title now show for playlist playback too.
- Playlists: Large cover placeholder — when track artwork is missing or no track is selected, show the radio logo on a white background (no stretching).

## v626 (2026-02-14)
- Playlists: Auto-advance — when a playlist track finishes, automatically move to the next track and start playing.
- Playlists: Track list highlight swapped — active track is RED (transparent), inactive tracks are DARK (transparent).
- Playlists: Delete playlist now also deletes all offline-downloaded tracks that belonged to that playlist.
- Playlists: Single-tap row actions menu now opens under the full row (like Main → "Tracks played") and shows actions in one horizontal icon row.

## v625 (2026-02-14)
- Playlists: improved large "Now Playing" cover quality for playlist playback.
  - Use ArtworkRepository.findArtworkUrlHighRes() (600px iTunes rewrite) with fallback to normal lookup.
  - Cache large-cover artwork under a dedicated key ("|cover600") so existing low-res cache won't be reused.

## v624 (2026-02-13)
- Playlist playback: fix race where autoplay/Next could start before artwork is resolved, causing mismatched covers.
  - Reset derived track state on selection change.
  - Resolve/cached artwork before exposing mp3 URL to autoplay.
  - Next/Prev now always auto-start selected track (reliable after seeking).

## v623 (2026-02-13)
- Playlists (details): restored list item margins/rounded panels and header padding so the track list matches the Main → Tracks played look (no more "stuck to edges" rows).
- Fix: playlist cover now stays in sync with the actually playing track after seek + Next/Prev by using controller metadata artwork and syncing UI selection to controller mediaId.
- Remove track: if the removed track was downloaded for offline listening, delete the local file and clear offline mapping.
- Offline downloads: use safe hashed filenames (avoids invalid file paths).

## v621 (2026-02-13)
- Playlists UI: removed global container padding so playlists align like Main (restores expected side paddings) and header sits closer to the top player.
- Playlist details: artwork cache now uses a safe hashed key (externalId can contain unsafe characters) to prevent wrong/mismatched covers.
- Fix: playlist current-track UI recomputes on externalId change (prevents stale cover when filenames repeat).

## v620 (2026-02-13)
- My Playlists (details): restored normal side paddings (match Main/Played Tracks) and reduced top spacing so header sits closer to the global player.
- Playlist playback: ensure track title + artwork are propagated to the global player marquee/notification/lockscreen:
  - Use MediaItem.mediaId = externalId (works for offline file:// playback too).
  - Prefer cached local artwork uri when available.
  - Broadcast ACTION_UPDATE_TRACK immediately on playlist track start.
- Fix: after seeking then pressing Next/Prev, the next track now actually starts playing (auto-play decision uses playWhenReady and checks by mediaId, not isPlaying/uri).

## v619 (2026-02-13)
- Fix: playlists seek bar compilation — added missing state vars (durationMs/positionMs/sliderPos/isUserSeeking) and update loop.

## v618 (2026-02-13)
- Default playlist renamed in UI: "default" → "Main" (cannot rename/delete).
- Fixed playlist rename so it only reports success when API returns ok=true and refreshes list.
- Main playlist insert behavior: tracks added to Main now appear at the top.
- Playlist details: added seek bar for current track.
- Reduced top padding on playlists screens.

## v617 (2026-02-13)
- Fix: My Playlists compilation — removed two extra closing braces in MyPlaylistScreen.kt.

## v616 (2026-02-13)
- My Playlists UI polish:
  - Playlist header "Playlists" and playlist title use the same typography scale as Main -> "Now Playing", with smaller action icons.
  - Playlist "current track" cover now matches Main screen (square 264dp, centered).
  - Playlist tracks list now matches Main -> "Tracks played" styling: left thumbnail artwork, same text sizing, style + ♥ likes inline.
  - Track actions menu now opens like in "Tracks played" and uses styled icons (Play / Move / Remove / Offline).

## v615 (2026-02-13)
- Fix: MyPlaylistScreen.kt compilation — removed invalid/duplicate imports (PointerInputChange.consume import and duplicate java.* imports).

## v614 (2026-02-13)
- My Playlists (playlist details): cover uses the same size as Main now-playing; artwork lookup uses ArtworkRepository and is cached on disk (filesDir/artwork_cache) to display on offline app start.
- Playlist tracks list: track name displayed without the ".mp3" suffix.
- UI: style row shows likes inline as a heart icon + count (read-only), matching app style.
- Track actions: tapping a track opens a menu (Play / Move to playlist / Remove from playlist / Listen offline).
- Reordering: long-press + drag reorders tracks (swap-style) and persists order via playlists/reorder.
- Offline listening: "Listen offline" starts DownloadManager download to app-scoped external Music dir and reuses the local file when playing.

## v613 (2026-02-13)
- My Playlists: implement actual playback of playlist tracks (mp3) using base.txt mapping (same approach as Top40/Tracks Played).
- Player: resolves track style/title via TrackBaseRepository, builds mp3 URL, loads artwork, and plays via the shared MediaSession so Main/notification/lock-screen show the correct track info.
- Playlist Details: Play/Pause/Prev/Next now control playlist playback; clicking a track starts playback; likes are displayed (read-only) and style icon is shown.

## v611 (2026-02-13)
- Fix: My Playlists build error by adding missing Material icon imports used for style icons (GraphicEq/Home/AcUnit/MusicNote).

## v610 (2026-02-13)
- My Playlists: entering from the main menu now always opens the playlists catalog (grid), not the last selected playlist.
- Playlist details: header now shows the current playlist track (restored from per-playlist history; falls back to first track), with cover size aligned to Main's now-playing area.
- Playlist details: added read-only style icon + likes count, and icon controls row (prev / play-pause / next / repeat / shuffle).

## v609 (2026-02-13)
- Fix: crash when opening My Playlists on Android 13+ — BroadcastReceiver registration now specifies RECEIVER_NOT_EXPORTED (API 33 requirement).

## v608 (2026-02-13)
- Fix: My Playlists screen build errors — wired play/pause + restart controls via callbacks from MainActivity and added missing Compose pointerInput import.

## v607 (2026-02-13)
- My Playlists: redesigned main view to a cover grid (2 columns portrait / 4 columns landscape).
- My Playlists: added per-playlist edit icon on cover with dialog to rename or delete.
- My Playlists: tapping a cover opens playlist details screen with a Now Playing header card + play/restart controls and a scrollable track list.

## v606 (2026-02-13)
- UI: added global vertical gradient background across all screens (top uses existing red app background; bottom fades to near-black dark gray).

## v605 (2026-02-13)
- UI: EQ panel height is now constant whether visualization is ON or OFF; sliders no longer get cramped when Viz is disabled.
- EQ/Viz: spectrum view is only attached when Viz is enabled + permission granted, but the EQ graph area keeps the same size.

## v604 (2026-02-13)
- Fix: EQ visualization toggle implementation — resolved Kotlin compile errors (misplaced braces / local private functions) and properly wired Viz switch through VolumePanel parameters.
- EQ/Viz: state persistence helpers for Viz enabled + permission are now valid top-level functions again.

## v603 (2026-02-13)
- EQ: added explicit Viz toggle in the EQ dropdown header (next to "EQ").
- Permission: RECORD_AUDIO is requested only when visualization is enabled; permission grant is remembered (still checked against system permission).
- Visualization: spectrum/Visualizer runs only when Viz is ON and permission is granted; otherwise it's fully disabled.

## v602 (2026-02-13)
- Fix (MixShow detection): "Add to playlist" button is now hidden ONLY when BOTH MixShow author AND title match (prevents false positives where only the artist matches).
- Applies to: Tracks Played dropdown menu and Now Playing.

## v601 (2026-02-13)
- Fix (Tracks Played): implemented Like action (Favorite button) with server update and 3-minute throttle.
- UI: like-related toast/error messages normalized to English (maps common Russian server errors).

## v600 (2026-02-13)
- Fix (Top40): likes now send correct catalog title to like API (prevents "track not found").
- UI (Top40): all toast/notification messages are English-only.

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
- Fix: Playlist add_track is now synchronized with api.php: we send external_id (sha1 of normalize_spaces+lowercase) and name from the catalog (base.txt/main.txt), not "Artist - Title"; this eliminates "Failed to add" and the situation where the server has no tracks in playlists.
- Fix: In the played-tracks list, the Add to Playlist button has been restored (adds to the default playlist via the server).
- Fix: TOP40: the Add to playlist button now calls the server API (not local prefs) and correctly shows success/error based on the API response.


## v568 (2026-02-12)
- Fix: Playlists screen now refreshes playlists/tracks on resume and uses defaultId when selectedId is null; this ensures newly added tracks (from Home/TOP40) appear immediately when you open Playlists.


## v567 (2026-02-12)
- Fix: Playlists screen crash on first open (Compose runtime ArrayIndexOutOfBounds due to conditional remember/early return inside Column); moved menu state out of conditional and removed early return.


## v566 (2026-02-12)
- Fix: TOP40 screen build error caused by malformed Compose block around likes counter and playlist action (restored proper Text() call and removed duplicate/invalid IconButton block).


## v565 (2026-02-12)
- Playlists: added server-based Playlist API client (token login + CRUD + tracks + reorder).
- Auth: on successful Sign In, also requests Playlist API token and stores it; clears token on Sign Out.
- UI: implemented My Playlist screen (list/create/rename/delete + reorder tracks via long-press drag + remove track).
- UI: added “Add to playlist” action for TOP40 items and Now Playing (adds to default playlist on server).
- Server: included PHP TXT playlist API implementation under server/playlists_txtapi (for deployment reference).


## v564 (2026-02-12)
- Main: removed all track download actions (Now Playing + Tracks played).
- TOP40: removed track download action (mixes/podcasts downloads unchanged).


## v563 (2026-02-12)
- Fix: AnalyticsLogger build error after warning cleanup (restore errBody read in failure branch)


## v562 (2026-02-12)
- Build: fix warnings (LocalLifecycleOwner deprecation; remove unused errBody)


## v561 (2026-02-12)
- Edit User: after successful delete, force Sign Out and return to Main screen (prevents stale logged-in state)


## v560 (2026-02-12)
- Edit User: after successful user delete, app performs automatic Sign Out (clears session and returns to Registration)

## v536
### Changed
- About screen: redesigned with a minimalist LUGA RADIO description and a clickable contact email.

## v535
### Added
- Chat: small country flag under avatar (based on user DB country; hidden if undefined).

### Fixed
- Chat flags now sync countries from server user DB so known users (e.g. Grom) display correctly.

## v534
### Added
- Chat: a small country flag under the user avatar (based on countryCode from the DB/profile; if undefined — don’t show it).

## v533
### Changed
- Chat now hard-limits to the last 15 messages fetched from server; cache is also trimmed to 15 so older messages are never shown.

## v523 (2026-02-11)
- Menu: removed Orders section.
- Menu: added "My Playlists" item under the user section (visible only when logged in).
- Added new screen: My Playlist (placeholder; will later show the user's saved tracks).

## v520
- Debounced volume slider updates to avoid excessive Media3 notification refreshes on OEM ROMs (fixes 'Media noti enqueue rate ... Shedding').

## v519 (2026-02-10)
- MediaSessionService: throttle Media3 notification updates to avoid "Media noti enqueue rate" shedding spam in Logcat (wrap DefaultMediaNotificationProvider).

## v492 (2026-02-10)
- TOP40: implement new scoring (votes with age penalty of -2 per month, +3 boost for tracks added within last 2 months).
- TOP40: deduplicate base.txt entries (keep best-scoring item) and always output clean 40 tracks.
- TOP40: screen rows now match "Tracks played" layout and include the same dropdown actions (like / add to playlist / download).
- Refactor: moved TOP40 scoring into separate file `Top40Scoring.kt`.

## v489 (2026-02-09)
- Overlay menu: moved hardcoded selected/unselected item colors into ui/Theme.kt (OverlayMenuSelected/OverlayMenuUnselected) and reference them from the menu.
- Overlay menu: selected item back to orange, unselected items dark red; container background now 85% opacity.
- Overlay menu: restored original anchor offset (removed -6dp lift) and reduced spacing between items by 1dp.

## v456 (2026-02-06)
- Register User: show server-provided registration error messages (e.g. email/username already exists) instead of "bad response".
- Server: add_user_secure.php now always returns clean JSON (HTTP 200 with logical http_code) to avoid hosting-injected HTML error pages.

## v438 (2026-02-05)
- Register User: added Country selector (same as Edit User) and send country to backend.
- Register User: registration request now matches backend expectations (type=1, country param placed last).

## v424 (2026-02-05)
- Main: in "Tracks played:", only one track action panel can be open at a time (clicking another track closes the previous panel).
- Main: history filter updated to hide tracks whose title contains "anons".

## v423 (2026-02-05)
- Main (landscape): removed remaining orange divider line(s) in the "Tracks played:" container (including the top divider) for consistent styling.
- Main (portrait): unchanged.

## v422 (2026-02-05)
- Main (landscape): removed the orange divider line above the "Tracks played:" header for a cleaner, consistent layout.
- Main (portrait): kept existing dividers unchanged.

## v418 (2026-02-05)
- Main: "Now Playing:" header now matches "Tracks played:" styling (same typography + dark red header band).
- Main: Increased Now Playing artwork size by +20% for better screen fill.

## v417
- Fix: landscape Main 2x2 grid - bottom-right block is now empty (removed unintended duplicated content).

## v416
- Fix: EqualHeightTwoColumnRow SubcomposeLayout implementation now compiles on older Kotlin/stdlib by avoiding maxOfOrNull() over non-comparable types; uses measured placeables' heights.
- Fix: layout places all placeables per side (safe even if subcompose returns multiple).

## v415
- Fix: landscape crash `measure() may not be called multiple times` by re-implementing EqualHeightTwoColumnRow using SubcomposeLayout (two-pass via subcompose, no double-measure on same Measurable).

## v412
- Fixed landscape crash caused by IntrinsicSize with SubcomposeLayout (lazy lists) by replacing intrinsic sizing with a custom equal-height 2-column layout.

## v411

- Fix: remove invalid `import androidx.compose.foundation.lazy.item` that breaks compilation on some Compose setups.
- No functional UI changes.

## v410

- Fix: removed stray `item/items` usage from non-lazy Column in Main landscape (2x2 grid).
- Fix: landscape Main compilation errors (removed LazyColumn-only `item/items` calls from non-lazy layouts; removed duplicate `headerBg`).

## v408
- Landscape Main: 2x2 blocks now auto-expand to tallest in row; removed internal scroll inside blocks; page scrolls as a whole.

## v404
- Landscape: enable 2x2 grid layout on typical phone/tablet sizes; fallback to portrait scroll when too small.

## v384
- Fix: compile errors in NEW list click UI helpers

## v383
- Played tracks list: removed '+' button; whole row toggles action panel; added bookmark stripes indicator.

## v382
- Added a NEW label under the mini-cover in the played-tracks lists (based on added date from base.txt, <= 2 months).

# Changelog

## v553 (2026-02-11)
- Fix: MainActivity background color 'when' exhaustive branch for Screen.Listeners (compile fix).

## v344
- EQ: moved the "EQ" label below the equalizer block; bottom row now includes On/Off switch (right) and a new "Reset" button that returns all EQ bands to 0.
- EQ: frequency labels are now clearly visible in white.

## v325
- EQ: replaced vertical band sliders with an interactive graph (points + connecting line) with direct drag control.


## v285
- User (Registration screen): show registration date (log_base.txt column 5, Unix time) and country flag (column 7).
- Auth: store registeredAtSec + countryCode in session persistence.

## v284
- Edit User: parse server JSON response from edit_userdata.php (ok/result/error_code/error_desc) and show error_desc on failure.

## v281
- Edit User: fix "Network / Edit failed" when saving country by forcing HTTP-only requests and handling redirects for edit_userdata.php (avoid SSLHandshakeException).

## v282
- Edit User: fix potential ConnectException by adding HTTP host fallbacks (lradio.in, www, IP+Host header) while keeping HTTP-only redirect handling.

## v280
- Fix: Edit User save call arguments now match EditUserDataRepository.editUser(username, newPassword, newEmail, newCountryCode).
- Fix: Register submission now passes countryCode and includes &country=.. in add_user.php request.

## v279
- Edit User: update profile submission now uses http://lradio.in/edit_userdata.php with query params (e.g. ?user=Grom&country=NL).
- Register: added Country picker (flag + country name) and send ISO alpha-2 country code to server on sign up.

## v278
- Fix: Edit User Country picker text rendering (flag + country name now displayed correctly; removed escaped string interpolation).


## v277
- Fix: EditUserScreen compilation (added missing ExperimentalMaterial3Api import for Material3 dropdown).

## v276
- Edit User: added Country picker with flag + country name; saves and sends ISO country code (e.g., Cyprus -> CY).

## v275
- Fix: MixShowDetailsScreen compilation errors (brace balance, renamed local connectivity helper).

## v274
- MixShow Details: added internet connectivity banner (shows "No Internet connection." when offline).

## v273
- MixShows: refresh schedule only when opening MixShows from the main menu (no periodic/auto refresh while screen stays open).
## v272
- MixShows: added internet connectivity check like Chat (shows "No Internet Connection" banner when offline).
- MixShows: added persistent cache for the schedule (shows cached MixShows while offline; refreshes after reconnection).

## v271
- MixShows: added "On Air Today" label in the active weekday header (orange).


## v243
- Chat: fixed pull-to-refresh (gesture now works with LazyColumn via Material pullRefresh; refresh indicator can appear and messages update).
- Build: added `androidx.compose.material:material` dependency for pullRefresh API.

## v244
- Chat: refresh chat DB on each Chat screen open (from main menu).
- Chat: auto-refresh every minute while Chat screen is open.

v288
- Fix: show registration date reliably by robust parsing of log_base.txt registration unix time.
- Fix: ensure project root folder matches version.

## v289
- Fix: show registration date by correctly parsing unix timestamp (seconds or milliseconds) from log_base.txt.

## v290
- Fix: show registration date on User screen by fetching user meta from log_base.txt when cached session lacks registeredAtSec.

## v291
- Docs: add rule to update Readme.Md with per-archive migration notes.

## v292
- Docs: update README.md with per-archive migration notes rule.
## v297
- Main: cache last known Now Playing + Tracks played + naydennye arty v SharedPreferences (UI ne pustoy pri starte bez interneta).
- Main: obnovlenie istorii tolko po vkhodu na ekran Main ili pull-to-refresh; UI menyaetsya tolko esli istoriya na servere izmenilas.
- Main: poisk novykh kartinok tolko dlya novykh trekov (kesh naydennykh ssylok).


## v345
- Removed "Equalizer" title and removed EQ submenu: EQ panel now opens immediately in the volume dropdown.

## v346
- Fix build: removed stray bracket introduced in v345.

## v347
- Fixed crash in landscape when opening Volume+EQ dropdown by constraining panel height and adding vertical scroll.
- EQ panel adapts height in landscape.

## v348
- Landscape: further reduce EQ visualization height to prevent overflow/crash.

## v349
- Landscape: EQ visualization fully disabled and heights minimized to prevent crashes.

## v350
- Spectrum visualization normalized: reduced bass dominance, lifted highs, logarithmic frequency weighting.

## v351
- Landscape: re-enabled EQ spectrum visualization, constrained to the same height as the EQ slider area.
- Added guards against tiny canvas sizes and bad FFT frames.

## v357
- Fix: spectrum visualization now aligns with the EQ slider area (frequency labels moved outside the overlay box).
- EqualizerGraph gained showLabels flag; overlay uses showLabels=false and renders labels separately.
- Kept spectrum normalization (tilt + gamma) for better balance.

## v358
- Fix: EQ overlay spectrum/curve container height now matches slider area in portrait (no extra empty space below), preventing spectrum from spilling under labels.

## v359
- Fix crash in landscape: LazyColumnScrollbar now clamps thumb height with a safe min when viewport height is smaller than 24px.
## v360
- Add state persistence across rotation: selected stream, volume, playback UI state, volume/EQ overlay, track title.
- Uses rememberSaveable + saved selectedUrl key.

## v361
- Main (Now Playing): show track style (from base.txt col4) under the current track.
- Main (Now Playing): added actions under the track: Like (heart + likes count from base.txt col2), Add to playlist, and Download to Music/Lradio/Tracks.

## v380
- Now Playing: mark tracks added in the last 2 months (base.txt col3 unix) with a bottom "NEW" ribbon on the cover art.

## v413 (2026-02-04)
- Fix: dobavlen EqualHeightTwoColumnRow (kastomnyy Layout bez IntrinsicSize) dlya landscape 2×2.
- Fix: ubrany intrinsic-measurements krashi pri povorote.
## v414
- Fix EqualHeightTwoColumnRow measure policy: return MeasureResult in fallback path (no intrinsic sizing).

## v457 (2026-02-09)
- Footer: vynesen v otdelnyy composable `AppFooterBar` i podklyuchyon globalno cherez `Scaffold.bottomBar`.
- Footer: udaleny lokalnye vstavki footer'a iz otdelnykh ekranov, chtoby na vsekh stranitsakh otobrazhalsya odinakovo.

## v458 (2026-02-09)
- Zmensheno visotu nizhnogo Copyright-bara z 60dp do 40dp

## v459 (2026-02-09)
- Zmensheno visotu nizhnogo bara do 35dp
- Vidaleno tekst `Developed: Donets O (DJ Grom)`
- Zmensheno rozmir tekstu v nizhnomu bari

## v460 (2026-02-09)
- Vipravleno pomilku kompilyatsiyi u `AppFooterBar` (zayviy `Text()` bez parametra `text`)
- Zberezheno numeratsiyu: onovleno nazvu korenevoyi papki proyektu ta zip-arkhivu do v460

## v461 (2026-02-09)
- Menyu (drawer) teper vidkrivayetsya chastkovo (≈55% shirini), a ne na ves ekran
- Dodano napivprozoriy scrim pozadu menyu dlya akuratnishogo viglyadu ta zrozumilogo zakrittya tapom poza menyu

## v462 (2026-02-09)
- U drawer-menyu pribrano zagolovok `MENU`
- Pribrano fonove zatemnennya (scrim) pri vidkritti menyu
- Foni punktiv menyu zrobleno neprozorimi
- Punkti menyu zrobleno bilsh kvadratnimi z nevelikim zaokruglennyam kutiv

## v463 (2026-02-09)
- Vipravleno pomilku kompilyatsiyi: dodano korektniy import RoundedCornerShape

## v464 (2026-02-09)
- Ostatochno vipravleno pomilku kompilyatsiyi: dodano korektni imports `RoundedCornerShape` ta `clip`

## v465 (2026-02-09)
- Vipravleno zbirku: dodano vidsutniy import `androidx.compose.foundation.shape.RoundedCornerShape`

## v466 (2026-02-09)
- Drawer-menyu: pribrano zatemnennya (scrim) povnistyu
- Punkti menyu zrobleno kvadratnimi (bez zaokruglennya)
- Zmensheno visotu punktiv menyu ta rozmir tekstu (~na tretinu), zbilsheno vertikalni vidstupi mizh punktami

## v467 (2026-02-09)
- Vipravleno zbirku: dodano import `androidx.compose.ui.unit.sp`
- Vipravleno sintaksis u `NavigationDrawerItem` (zayvi duzhki pislya `height(...)`)

## v468 (2026-02-09)
- Vipravleno zbirku: zamineno `RectangleShape` na `RoundedCornerShape(0.dp)` (kvadratni kuti bez zalezhnosti vid RectangleShape)

## v469 (2026-02-09)
- Menyu perevedeno na kompaktne vipadayuche pid knopkoyu (DropdownMenu), bez zatemnennya fonu
- Dodano akuratniy "drop"-viglyad: vidstup vniz vid knopki, shirina ~55% ekranu
- Punkti menyu: vidstan mizh punktami 3dp, rozmir elementiv menshiy (32dp), tekst ~na tretinu menshiy (10sp), skruglennya 1dp

## v470 (2026-02-09)
- Vipravleno zbirku: `menuItem` poznacheno yak `@Composable` u DropdownMenu
- Pribrano punkt `Sign Out` (neisnuyuchiy `Screen.SignOut`)
- Vimkneno zhesti vidkrittya drawer (`gesturesEnabled = false`) ta primusovo zalisheno `scrimColor = Color.Transparent`

## v471 (2026-02-09)
- Dropdown menyu: shirina vstanovlena 200dp (zamist ~55% ekranu)
- Pribrano temniy fon konteynera menyu: `containerColor = Color.Transparent`, bez elevation/shadow
- Nizhniy punkt menyu poverneno yak ikonka koristuvacha + im'ya/Sign In (bez pomilki `${userSession...}`)

## v475 (2026-02-09)
- Vidkot do stabilnoyi bazi ta vineseno menyu v okremiy Composable `LRadioPopupMenu`
- Menyu: Popup pid knopkoyu (vidstup 6dp), shirina 200dp, promizhok 3dp, skruglennya 1dp, bez konteynernogo temnogo fonu
- Drawer zalisheno, ale vimkneno zhesti ta scrim; vidkrittya lishe cherez popup-menyu

## v476 (2026-02-09)
- Vipravleno zbirku: pribrano dubl `menuExpanded` ta dubl parametra `gesturesEnabled`

## v478 (2026-02-09)
- Menyu perepisano yak overlay (v composable-derevi), konteyner povnistyu prozoriy
- Menyu zavzhdi nizhche knopki (+6dp), shirina 200dp, promizhki 3dp, radius 1dp
- Nizhniy punkt: ikonka koristuvacha + username/Sign In

## v479 (2026-02-09)
- Vipravleno zbirku pislya v478: pribrano zalishki starogo menyu-kodu (mainItems/menuItem) z MainActivity
- Pribrano dubl parametra `gesturesEnabled` u ModalNavigationDrawer
- Vipravleno zayvu '}' pislya bloku knopki menyu

## v480 (2026-02-09)
- Vipadayuche menyu: shirina zhorstko 170dp (zamist 200dp / ~55% ekranu)
- Konteyner menyu: skruglennya 1dp ta fon povnistyu prozoriy (100% prozorist)

## v481 (2026-02-09)
- Vipravleno zbirku pislya v480: vipravleni duzhki/bloki v `AppScaffold` (topBar/Scaffold)

## v482 (2026-02-09)
- Vipadayuche menyu (ikonka ☰): vipravleno pozitsiyuvannya po X — menyu bilshe ne "vilazit" za praviy kray; prava mezha virivnyuyetsya po pravomu krayu ikonki pri shirini 170dp


## v483 (2026-02-09)
- Fix compile: remove ExposedDropdownMenu/menuAnchor usage; keep dropdown width 170dp and right-edge alignment.

## v484 (2026-02-09)
- Vipadayuche menyu: skruglennya konteynera 3dp.
- Vipadayuche menyu: obmezhennya po visoti ta vertikalna prokrutka (aktualno dlya landscape, koli ne vlazit na ekran).

## v485 (2026-02-09)
- Fix compile after v484: pribrano zayvi '}' u `StreamDropdown` (MainActivity.kt), vidnovleno korektnu vkladenist blokiv.

## v487 (2026-02-09)
- Overlay vipadayuche menyu (☰): vsi punkti — oranzhevi z prozoristyu 98%; aktivniy punkt — gorchichniy z prozoristyu 98%.
- Overlay menyu: zmensheno vertikalniy vidstup vid knopki na ~6dp.
- Overlay menyu: skruglennya same punktiv menyu 2dp.

## v489 (2026-02-09)
- Overlay menyu: kolori punktiv vineseni u `ui/Theme.kt` (OverlayMenuSelected/OverlayMenuUnselected).

## v490 (2026-02-09)
- Overlay menyu (konteyner): dodano ramku 1dp (fon vistupaye na 1dp), prozorist fonu konteynera 90%.
- Overlay menyu: dodano m'yaku animatsiyu poyavi (fade + slide + scale).
- Overlay menyu: dodano blur-pidkladku pid menyu (best-effort `Modifier.blur`).
- Nizhniy punkt menyu: zamist ikonki koristuvacha pokazuyetsya avatar zaloginenogo koristuvacha (fallback na ikonku, yakshcho nemaye URL).
- Vidstan mizh punktami menyu zmensheno na 1dp.

## v519 (2026-02-10)
- Sproba zmenshiti spam `Media noti enqueue rate ... Shedding` cherez throttle media-uvedomlennya Media3.

## v520 (2026-02-10)
- Debounce onovlen guchnosti (volume slider) shchob ne trigeriti chasti onovlennya Media3 notification na deyakikh ROM (OneUI).

## v521 (2026-02-10)
- Fix compile pislya v520: debouncer (Handler/Runnable) pereneseno v Compose-scope (`App()`), shchob `applyVolume()` bachiv zminni.

## v522 (2026-02-11)
- Fix "Media noti enqueue rate ... Shedding" pislya TOP40 -> live: pribrano feedback-loop mizh onovlennyam MediaMetadata (replaceMediaItem) ta onMediaItemTransition.
  - V RadioService: ignoruyemo metadata-only transition (same URI + REASON_PLAYLIST_CHANGED) ta ne robimo replace, yakshcho metadata ne zminilas.
  - V MainActivity: ne vidpravlyayemo ACTION_UPDATE_TRACK dlya live-stream onMediaItemTransition ta ignoruyemo metadata-only transition.

## v537 (2026-02-11)
- Analytics: dodano kliyentske loguvannya vikoristannya (events: `app_open`, `session_start`, `session_end` + duration) u file-based API na `lradio.in`.
- Analytics: pri nayavnosti logina (username) vikonuyetsya best-effort priv'yazka `install_id -> user_id` cherez `/api/link.php`.
- Files: `app/src/main/java/lradio/app/analytics/AnalyticsLogger.kt`, zmini v `app/src/main/java/lradio/app/MainActivity.kt` (lifecycle `ON_START/ON_STOP`).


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

## v547 (2026-02-11)
- Fix: crash when opening Admin Stats (Compose runtime group mismatch). StatsScreen now renders via a single `when {}` block without early returns inside the Column scope.

## v552 (2026-02-11)
- Users (Admin): knopka `Stats` perenesena **pid** `Edit` ta `Sign Out`.
- Users (Admin): dodano knopku `Listeners` poruch zi `Stats` (pleyskholder-ekran dlya maybutnoyi analitiki).
- Access: prava administratora zmineno z `accountType == 3` na `accountType == 1` (u Users ta dlya dostupu do Stats/Listeners).
- Files: `app/src/main/java/lradio/app/screens/RegistrationScreen.kt`, `app/src/main/java/lradio/app/MainActivity.kt`, `app/src/main/java/lradio/app/screens/ListenersScreen.kt`.

## v551 (2026-02-11)
- Fixed: Admin Stats — vipravlena pomilka kompilyatsiyi (StatsScreen.kt).
- UI: grafiki bilshe ne nakladayutsya; usi bloki ydut odin pid odnim u `LazyColumn` zi skrolom.
- Charts: dodani pidpisi osey X/Y (dati ta znachennya) dlya chitabelnosti.

## v550 (2026-02-11)
- UI: grafiki v Admin Stats vidobrazhayutsya **odin pid odnim** bez nakladan.
- UI: dodano **skrol** (yediniy `LazyColumn`), shchob usi grafiki/spisok vmishchalis na ekrani.
- Charts: dodano osi ta pidpisi shkal **X/Y** (dati po X, znachennya po Y).
- Files: `app/src/main/java/lradio/app/screens/StatsScreen.kt`.

## v549 (2026-02-11)
- Fix: vipravleno pomilku kompilyatsiyi Kotlin u Admin Stats (zayvi tokeni v `Text(...)`).
- Files: `app/src/main/java/lradio/app/screens/StatsScreen.kt`.

## v548 (2026-02-11)
- Admin Stats: dodano grafiki Opens ta Sessions.
- Admin Stats: dodano grafik Avg session po dnyam (seconds = total_time_sec / total_sessions).
- Admin Stats: dodano grafik "New installs per day".
  - Yakshcho na serveri dostupniy `installs.json` (abo `api/installs.json`) — rakhuyemo tochni instali po dati stvorennya.
  - Yakshcho nedostupniy — fallback: pokazuyemo "new within selected window" (pershiy raz pobacheni v mezhakh vibranogo periodu).
- Files: `app/src/main/java/lradio/app/screens/StatsScreen.kt`.


## v554 (2026-02-11)
- Fix: navigation levels for Admin Stats/Listeners — Back now returns to Users/Registration screen instead of Main.
## v555 (2026-02-12)
- Edit User: added "Delete user" button with confirmation dialog ("User will be deleted" / "Are you shure?").
- Edit User: implemented delete request via `edit_userdata.php?user=LOGIN&action=delete` and handled JSON responses (`ok:true` / `user_not_found`).

## v557 (2026-02-12)
- Fix: EditUserScreen.kt compilation error (removed extra closing brace at end of file).

## v558 (2026-02-12)
- Edit User: UI — razmestil knopki `Save Changes` i `Cancel` v odnu liniyu srazu pod dannymi polzovatelya.
- Edit User: UI — knopku `Delete user` perenes na sleduyushchuyu stroku (pol-shiriny, sleva, temnaya/destructive).

## v556 (2026-02-12)
- Edit User: restored large centered "Save Changes" action.
- Edit User: made "Delete user" smaller (half-width), left-aligned, and darker (destructive style).


## v633
- Fix: playlist rename — match server OkHttp example: POST JSON body {"name":...} to playlists/rename with Authorization Bearer.

## v632
- Fix: playlist rename request now uses POST x-www-form-urlencoded body (plus id in query) with multiple field aliases to match server expectations.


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



## 1.29 - 2026-02-20
### Added
- Playlists (My Playlists): offline-first behavior with local history cache for playlists/tracks.
- Playlists (My Playlists): toggle to show only downloaded tracks.
### Changed
- Playlists (My Playlists): track artwork is cached on disk and fetched only when missing; no remote artwork lookup when offline.
- Playlists (My Playlists): when offline, non-downloaded tracks are visually dimmed (gray background).
- Playlists (My Playlists): "Offline" action icon turns green for downloaded tracks; download action is blocked without internet.
### Fixed
- Playlists (My Playlists): offline playback now skips online-only tracks (Prev/Next and auto-advance play only downloaded items).

## 1.30 - 2026-02-20
### Changed
- Playlists (My Playlists): "Offline" action icon is green for downloaded tracks both online and offline.


## 1.31 - 2026-02-20
### Changed
- Playlists (My Playlists): apply the green tint only in the track actions dropdown menu for downloaded tracks (list rows unchanged).


## 1.32 - 2026-02-20
### Added
- Playlists (My Playlists): optional waveform/signature image displayed under the seek bar when available on the server (Waves/*.png рядом с треком).
- Playlists (My Playlists): waveform images are cached on disk for offline use; fetched only when missing and only while online.


## 1.33 - 2026-02-20
### Changed
- Playlists (My Playlists): waveform/signature image is now used as a background under the seek bar (slider) when available; if missing, the seek bar UI remains as before.


## 1.34 - 2026-02-20
### Changed
- Playlists (My Playlists): when waveform/signature background is available, the default gray slider track is hidden so only the waveform + thumb remain.


## 1.35 - 2026-02-20
### Fixed
- Playlists (My Playlists): Compose Material3 SliderDefaults import added to resolve compilation error; slider styling now consistently uses Material3 APIs.


## 1.36 - 2026-02-20
### Changed
- Playlists (My Playlists): now-playing cover rendering is stabilized to avoid multi-step placeholder/logo flicker when switching tracks.
### Fixed
- Playlists (My Playlists): cover selection prioritizes cached artwork (offline-friendly), fetches from remote only when missing and online, and falls back to the default player cover if artwork is unavailable.


## 1.40 - 2026-02-20
- Main Player (radio streams): strip the "LUGA RADIO\\ " prefix from incoming track titles so it is not shown in Now Playing.

## 1.48 - 2026-02-20
- Main Player (radio streams): sanitize live stream titles before rendering in the top player bar and before broadcasting to RadioService; removes station prefixes like "LUGA RADIO\\" / "LUGARADIO\\" from ICY and /7.html sources.

## 1.39 - 2026-02-20
### Changed
- Playlists (My Playlists): if artwork is expected for the current track (cached or remote URL), do not draw the default cover behind it; keep crossfade enabled. Default cover is shown only when artwork is missing or fails to load.

## 1.38 - 2026-02-20
### Fixed
- Playlists (My Playlists): remove the brief stretched logo flash by drawing the default cover as a centered background and avoiding Coil placeholder/error swaps; real artwork is drawn on top only when available.

## 1.49 - 2026-02-20
- Main Player (radio streams): sanitize live stream titles when updating MediaSession metadata from background polling so notifications and lock-screen media cards also hide the `LUGA RADIO\\` / `LUGARADIO\\` prefix.

## 1.58 - 2026-02-20
### Fixed
- Top40: waveform signatures now use HTTP base URL (per server path).
- Top40: enlarged artwork in the dropdown now loads in higher resolution (avoid poisoning the large-cover cache with low-res images).

## 1.59 - 2026-02-20
### Changed
- Top40: added rank-based visual gradation (1..5 brighter, 6..20 slightly lighter, 21..40 unchanged).
### Fixed
- Top40 scoring: align date weight calculation with site logic (penalty per month = 1, new bonus preserved).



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
- Artwork search: add detailed Logcat diagnostics for cover lookup failures (helps identify Android 5 TLS/certificate issues).
- Artwork search: iTunes request now sends a browser-like User-Agent + follows redirects to improve compatibility on Android 5.x.


## [2.06] - 2026-02-22

### Added
- Playlists: added bundled default cover artwork for MixShows playlists (`mixshows_cover.png`).

## [2.07] - 2026-02-22

### Fixed
- Playlists: MixShows playlist tile now always displays the dedicated MixShows cover in the Playlists grid.

## [2.08] - 2026-02-22
- Fixed Main playlist cover logo rendering (no zoom/crop that looked stretched).

## [2.09] - 2026-02-22
- Fixed distorted cover on Main/default playlist in Playlists screen.

## [2.10] - 2026-02-22
- Fixed distortion of default playlist cover image on playlist details screen.

## [2.11] - 2026-02-22
- Updated default playlist cover image in Playlists selection and details screen.

## [2.12] - 2026-02-22
- Added expandable MixShow description (4 lines + "..more").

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
- Play/Pause (top player bar): now pauses/resumes playlist playback correctly (previously it only re-opened the playlist screen).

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
