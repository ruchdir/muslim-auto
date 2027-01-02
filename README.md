<img src="docs/assets/icon.svg" alt="Muslim Auto app icon: a steering wheel on a crescent, with a star" width="96">

# Muslim Auto

An **Android Auto** and phone app in Kotlin (Jetpack Compose Material 3 on the phone, Jetpack Car App Library on the car). It holds prayer times, the Qur'an, Du'a, nearby mosques and halal food, and YouTube.

- **Web page & install guide (Thai):** <https://ruchdir.github.io/muslim-auto/>
- **Downloads:** [Releases page](https://github.com/ruchdir/muslim-auto/releases)

---

## Features

On the phone the bottom bar has **Home** (time and dates, prayer times, weather and PM2.5, days to Ramadan, daily Ayah), **Qur'an** (all 114 Surahs), **Du'a** (Du'as by group, with search), **Qibla**, **Nearby** (mosques and halal food) and **Car screen** (YouTube for the car, whether Android Auto can see the app, and how to set it up). Each tab has its own top bar with the microphone; the 99 Names of Allah, language and settings are in the menu on Home.

### Prayer
- Next prayer with countdown: on a 24-hour dial in the car, and on the day's arc on the phone.
- Optional offline Adhan and on-screen alert, and a Qibla compass relative to the front of the car.
- GPS or network location, weather and PM2.5, and an optional night dimmer. In Thailand the PM2.5 figure is the nearest station's hourly reading from the Pollution Control Department ([Air4Thai](http://air4thai.pcd.go.th)); elsewhere it is Open-Meteo's model estimate.

### Qur'an
- 114 Surahs with a choice of reciters, offline download, and steering wheel play, pause and skip.
- Karaoke: the word being recited is shown in gold, with Thai or English meaning and repeat of one Ayah.
- Reading page with Arabic, word-by-word meanings, translation and Tafsir Ibn Kathir (Juz 30, with audio). Tabs for Surah, Page, Juz, Hizb and Ruku.
- Search as "2:255", "ฟาติฮะ อายะที่ 1" or "อายะกุรซี", typed or spoken.
- Daily Ayah, random Ayah and favourite Ayahs (Ayat al-Kursi to begin with), played one after another.
- Recently played Surahs, to carry on where you left off.

### Du'a
- Six travel and daily Du'as in Arabic with translation, read with bundled recordings or the phone's voice. The riding Du'a can play when Android Auto connects. The car shows these.
- On the phone, 127 more in 27 groups from [UmmahAPI](https://ummahapi.com), with Arabic, transliteration, Thai and English, the source and any doubt about it, searched by keyword.

### 99 Names of Allah
- On the phone, from UmmahAPI: Arabic, transliteration, and Thai and English meanings.
- The Thai here and in the longer Du'a collection is translated by AI and not reviewed.

### Nearby
- Mosques and halal food from OpenStreetMap, as pins on a map or a list, with navigation in Google Maps. The map may not list every place.

### YouTube
- Fullscreen video, a sign-in on the phone shared with the car, car keyboard with voice typing, steering wheel next and previous, ad block.
- Keeps playing when the app is closed, with an optional floating video window on the phone.
- The picture is covered while the car is moving, if that setting is on.

### Voice
- Press the microphone, or turn on the wake word in **Settings → Voice** (off by default): "สวัสดีฮาน", "ไฮฮาน" or "ดีฮาน" (names are editable). Commands in Thai or English.
- The wake word does not listen while audio is playing.

### Car and settings
- One side menu on every car page; move it to the driver's or passenger's side.
- Media card beside Google Maps in split screen.
- Thai or English, dark or light, settings backup and update check.

Page, Juz, Hizb and Ruku starts come from [quran-meta](https://www.npmjs.com/package/quran-meta) (MIT).

---

## Build and test

Open the repository in Android Studio (JDK 17), or run:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

`testDebugUnitTest` includes layout checks that write screen previews to `app/build/reports/car-layout-preview/`.

### Signed release APK
Create `keystore.properties` in the project root (ignored by git, never commit it):

```properties
storeFile=muslimauto-release.jks
storePassword=<your-store-password>
keyAlias=<your-key-alias>
keyPassword=<your-key-password>
```

`.\gradlew.bat assembleRelease` writes `app/build/outputs/apk/release/app-release.apk`.

### Publishing a release
1. Add the repository secrets `MUSLIMAUTO_KEYSTORE_BASE64`, `MUSLIMAUTO_KEYSTORE_PASSWORD`, `MUSLIMAUTO_KEY_ALIAS` and `MUSLIMAUTO_KEY_PASSWORD` (once). Without them the workflow signs with a temporary key, and that APK cannot be updated later.
2. Raise `versionCode` and `versionName` in `app/build.gradle.kts` (not needed for the first release), and update the "What's New" notes and default tag in `.github/workflows/release-apk.yml`.
3. Push to `main`.
4. On GitHub, open **Actions → Build & Publish Release APK → Run workflow** on `main`, and enter `vX.Y.Z` to match `versionName`. The run creates the tag, builds the signed APK and publishes the release.

### Install so Android Auto shows the app
Android Auto hides sideloaded car apps unless Android records `com.android.vending` as the installer. Enabling **Unknown sources** alone is not enough. Install the APK with [KingInstaller](https://github.com/fcaronte/KingInstaller/releases) rather than by tapping it; see the [Thai step-by-step guide](https://ruchdir.github.io/muslim-auto/#install) or [AGENTS.md](AGENTS.md#4-build-install-and-test).

### Android Auto Desktop Head Unit
Start the head unit server in Android Auto's developer settings, then run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-aa-dhu.ps1
```

### Web page
`docs/index.html` introduces the app in Thai with screenshots and the step-by-step install guide, published on GitHub Pages (`main` / `docs`) at <https://ruchdir.github.io/muslim-auto/>.

---

## Permissions

| Permission | Purpose |
| --- | --- |
| `androidx.car.app.ACCESS_SURFACE` and `NAVIGATION_TEMPLATES` | Draw the car screen |
| Location | Prayer times, Qibla, weather, nearby places, speed |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Qur'an audio, weather, maps, YouTube, Du'as and the 99 Names |
| `RECORD_AUDIO`, `FOREGROUND_SERVICE_MICROPHONE` | Voice commands and the optional wake word |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` | Keep audio playing after the app is closed |
| `SYSTEM_ALERT_WINDOW` (optional) | Floating video window |
| `POST_NOTIFICATIONS` | Playback and wake word notifications |

---

## Before sharing the app

- The Thai Tafsir translation is machine-made and has not been reviewed. Review it before giving the app to others.
- A YouTube page on the car screen would not pass Google Play's review; the app is for sideloading.

---

## License

The code and artwork are under the [MIT License](LICENSE). Fonts, data and recordings have their own terms, and some have rights that are not yet established: see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
