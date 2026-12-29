# Google Play — release checklist (v1.3.11 / versionCode 33) and Android Automotive OS assets (EP-4)

## 0. Publish versionCode 33 (what to click)

1. **Build the signed bundle.** `gradlew :app:bundleRelease` -> `app/build/outputs/bundle/release/app-release.aab`
   (signed automatically when `keystore.properties` exists; without it the bundle is unsigned).
   The bundle must be **versionCode 33 / versionName 1.3.11**.
2. **Play Console -> Release -> Production -> Create new release**: upload the AAB, paste
   `docs/play/whats_new_v33_ru.txt` into **What's new**, move the old build to **"Not included"**,
   then *Review release -> Start rollout*.
3. **Repeat on every track** (Internal / Closed / Open testing) - Play asks for the compliant bundle
   on all tracks; the old version must be "Not included".
4. **Store listing**: Description — `docs/play/listing_description_ru.txt`; Graphics -> Android
   Automotive OS — the four screenshots from `docs/play/aaos/`.

## 0a. Previous checklist (versionCode 22 / v1.3.0)

1. **Build the signed bundle.**
   - Either in Android Studio: *Build -> Generate Signed App Bundle / APK -> Android App Bundle ->
     release*, keystore `DJ_Grom_CY` (the upload key already registered in Play).
   - Or with Gradle: create `keystore.properties` in the project root (git-ignored):
     ```properties
     storeFile=C:/path/to/DJ_Grom_CY.jks
     storePassword=...
     keyAlias=...
     keyPassword=...
     ```
     then `gradlew :app:bundleRelease` -> `app/build/outputs/bundle/release/app-release.aab`
     (signed automatically when the file exists; without it the bundle is unsigned).
   - Check the version: the bundle must be **versionCode 22 / versionName 1.3.0**.
2. **Play Console -> Release -> Production -> Create new release**:
   - upload the AAB;
   - **What's new** — paste `docs/play/whats_new_v22_ru.txt`;
   - if the old build is still listed, move it to **"Not included"**;
   - *Review release -> Start rollout to Production*.
3. **Repeat the same for every track you use** (Closed testing, Open testing, Internal testing) —
   Play asks for the compliant bundle on all tracks; the non-compliant version must be "Not included".
4. **Store listing** (Play Console -> Grow users -> Store presence -> Main store listing):
   - **Description** — paste `docs/play/listing_description_ru.txt` (the current text plus the
     "В Android Auto и Android Automotive" block, so the listing matches what the car offers - EP-1);
   - **Graphics -> Android Automotive OS** — upload the four screenshots from `docs/play/aaos/`
     (`landscape_1_browse.png`, `landscape_2_now_playing.png`, `portrait_1_browse.png`,
     `portrait_2_now_playing.png`) - EP-4;
   - Save, then "Send for review" if Play asks.

If the update is rejected again, open the "Подробнее" page of the Auto App Quality issue and send the
exact wording: it tells which criterion failed (it now said "unable to play the audio content in the
Android Auto environment" - addressed in 3.27-3.30).

---

# Android Automotive OS assets (EP-4)


Criterion **EP-4** (Car app quality, "Car ready" tier):
*"Android Automotive OS only: The app listing on Google Play Store must include screenshots for the
Android Automotive OS form factor."*

## 1. Screenshots in this folder

Taken with the Android Automotive OS emulator (generic system image, no OEM skin), as the Play help
page requires ("Use the Android Automotive OS emulator's Automotive (1024p landscape) and Automotive
Portrait hardware profiles"):

| file | size | what it shows |
|---|---|---|
| `aaos/landscape_1_browse.png` | 1024 x 768 | Luga Radio in the car media app: tabs **Live Radio / Mix Shows / Top 40**, streams HQ + LQ |
| `aaos/landscape_2_now_playing.png` | 1024 x 768 | **Now Playing** with the live track, white Like / Add-to-playlist actions |
| `aaos/portrait_1_browse.png` | 800 x 1280 | same browse screen in the portrait profile |
| `aaos/portrait_2_now_playing.png` | 800 x 1280 | Now Playing in the portrait profile |

Google Play requirement (Play Console Help, "Add preview assets"):
> "If you provide Android Automotive OS screenshots, you must provide at least 2 portraits
> (800 px by 1,280 px) and 2 landscape (1,024 px by 768 px) screenshots."

### Where to upload

Play Console -> **Grow users -> Store presence -> Main store listing -> Graphics** ->
scroll to the **Android Automotive OS** section -> upload the two portraits and the two landscape
files above (PNG, < 8 MB each, already at the exact required resolutions).

## 2. Listing text vs. what is available in the car (EP-1)

Current Play description ("Основные функции") and how it maps to the car (Android Auto / AAOS):

| listed feature | in the car |
|---|---|
| Круглосуточная прямая трансляция | Live Radio -> Luga Radio — HQ / LQ |
| Эксклюзивные микс-шоу | Mix Shows (episodes from `main.txt`) |
| Топ-40 чарт | Top 40 (chart order) |
| Подкасты | the same Mix Shows episode list (`PodcastMainRepository` / `main.txt`) |
| Чат в реальном времени | not in the car (phone only) |
| Избранное и плейлисты | Like button in Now Playing; Playlists folder appears after sign-in |

Recommendation (one line added to the Play description, optional but removes any EP-1 doubt):

> В Android Auto и Android Automotive доступны: прямая трансляция, миксы и подкасты, Топ-40,
> а также ваши плейлисты после входа в аккаунт.

## 3. How the screenshots were produced (reproducible)

```powershell
# landscape AVD: automotive_1024p_landscape (1024x768, 160 dpi)
# portrait AVD:  same system image, config.ini hw.lcd.width=800, hw.lcd.height=1280,
#                hw.initialOrientation=portrait
adb -s emulator-5554 shell settings put system user_rotation 0   # landscape orientation
adb -s emulator-5554 shell am start -n com.android.car.media/.MediaDispatcherActivity
# ... "Switch apps" -> Lugaradio -> Live Radio -> Luga Radio — HQ
adb -s emulator-5554 shell "screencap -p -d <main-display-id> /sdcard/shot.png"
adb -s emulator-5554 pull /sdcard/shot.png docs/play/aaos/<name>.png
```

The AAOS emulator has two displays (`dumpsys SurfaceFlinger --display-id`); the main one is the
first id listed ("EMU_display_0").
