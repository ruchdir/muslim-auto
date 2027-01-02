# AGENTS.md — Muslim Auto (`com.ruchdir.muslimauto`)

Instructions and architectural invariants for AI coding agents working in this repository.

## 1. Project Overview

**Muslim Auto** is a sideloadable Android Auto and phone app in Kotlin on Jetpack Car App Library (`androidx.car.app:app` and `app-projected` `1.7.0`). It holds only prayer times, Qur'an, Du'a, the 99 Names of Allah, Tafsir, nearby mosques and halal food, voice control and YouTube. Do not add other features without being asked.

The car display is drawn by the app and has two modes (`DashMode`):

1. **Home**: prayer times, daily Ayah, shortcut tiles, Qur'an player bar, and the pages that open over it.
2. **Browser**: an embedded `WebView` for YouTube with HTML5 fullscreen, the side menu (`CarSideRailView`), the car keyboard and `SurfaceCallback` to `MotionEvent` touch forwarding.

Only YouTube and the Google sign-in and map pages it needs load in the web view (`DashBridgeController.isAllowedUrl`).

### Toolchain
- **Package**: `com.ruchdir.muslimauto`
- **Min SDK** `29`, **target and compile SDK** `37`, **JVM** `17`; versions in `gradle/libs.versions.toml`
- **UI**: Compose Material 3 on the phone (`MainActivity`); Android Views and `WebView` inside a `Presentation` on the car.

## 2. Repository Structure

```text
app/src/main/java/com/ruchdir/muslimauto/
├── state/      DashBridgeController (single source of truth), AppStrings (TH/EN), settings, backup
├── car/        CarAppService, CarSurfaceManager (virtual display, presentation, car screens),
│               side menu, pages (CarPageKit/CarPageStack), keyboard, voice, driving safety,
│               automation, night dimmer, media service for the split-screen card
├── home/       Weather and prayer, Qur'an, karaoke timing, Du'a, Adhan, Tafsir, Qibla, nearby places
├── playback/   Keep-alive service, floating video, phone WebView holder
├── browser/    WebAdBlockManager
├── update/     AppUpdateChecker (GitHub Releases)
└── ui/         Phone Compose UI
app/src/main/assets/   Qur'an text, Adhan and Du'a recordings, Tafsir
```

## 3. Architectural Invariants (Do Not Break)

### A. One `VirtualDisplay` and `Presentation` on the Android Auto `Surface`
- `CarSurfaceManager` binds one `VirtualDisplay` (`PRESENTATION or OWN_CONTENT_ONLY`) to `surfaceContainer.surface` and hosts `DashCarPresentation`. Screens switch with `View.VISIBLE` / `View.GONE`.
- Never mix `Surface.lockCanvas()`, direct `EGLSurface` and `VirtualDisplay` producers on that surface.

### B. Car App Rules
- Keep in the manifest: `androidx.car.app.ACCESS_SURFACE`, `androidx.car.app.NAVIGATION_TEMPLATES`, the `com.google.android.gms.car.application` meta-data, and the exported `DashBridgeCarAppService` with category `NAVIGATION`.
- `DashBridgeMainScreen` clears the surface callback and releases the surface manager on destroy.
- `ActionStrip` buttons are icon based, at most 4.
- Respect `onVisibleAreaChanged` padding so host controls never cover the menu or the content.
- Every page opened on the car leaves the side menu showing and has no close button of its own: the menu's Back closes the top page. Describe a new page once, in `CarSurfaceManager.buildPages()`, and build it from `CarPageKit.kt`.

### C. Touch
- Synthesized events set `InputDevice.SOURCE_TOUCHSCREEN` and dispatch through `presentation.dispatchTouchEvent(...)`: click is down and up; scroll is an incremental down, move, up session; scale is a two-pointer pinch.

### D. State
- `DashBridgeController` is the single source of truth. Keep `DashCarPresentation` pure Android Views and Compose in `ui/`.

### E. Voice
- The wake word alone is answered aloud first; the microphone opens only after the answer ends or fails. Dismissing while it answers must not open it.
- Listening does not depend on the app language: Thai with English allowed, and feedback follows the spoken language.
- The wake loop does not listen while audio is playing.

### F. Tafsir (`home/TafsirRepository`, `assets/tafsir_th/`)
- The asset is generated from an external Thai Tafsir source directory with `tools/build_tafsir_asset.py`; do not edit the JSON by hand. It holds Juz 30 without footnotes.
- The translation is unreviewed: the pages say so in one source line (`TafsirUiState.source`). The owner does not want it repeated or spoken.
- Order: each Ayah recited then its meaning, through the Surah; the commentary after.
- `DuaRepository.stopSpeaking()` also stops the Tafsir reader, so anything that starts other audio must keep calling it.
- Recorded commentary comes from `tts/audio/NNN.mp3` in a user-configured GitHub repository (`home/TafsirAudioStore`), with a read-only token typed on the phone, kept encrypted by the Android Keystore. Never build a token into the app, log it, or add it to the settings backup.

### G. Phone UI and Updates
- PM2.5 is the nearest Air4Thai station's hourly figure (`home/Air4Thai`), else Open-Meteo's model; the phone's Home marks an estimate and stays short, and `ui/AirWeatherPage` (opened from Home's place line) says which station and when, and lists everything the replies carry, keeping measurements apart from estimates. Air4Thai sends an incomplete certificate chain: `res/xml/network_security_config.xml` trusts Let's Encrypt's YR intermediates for that host only (they expire September 2028). Never turn certificate checking off or allow cleartext for it.
- Full-screen phone pages use `ActivityOverlay`, not a `Dialog`. Effects that act on a page's contents belong inside the page.
- Unauthenticated GitHub Releases update checks handle `404` by opening the releases page. Do not put a GitHub token in the app.
- The phone checks for a newer release when the app is opened (`ui/UpdatePrompt`, at most every 6 hours) and only speaks up when there is one: a window, and after it is put off, an icon beside the microphone on Home only, until the file is downloaded. A failed check is silent. Nothing is downloaded without a press.
- The phone's bottom bar is Home, Qur'an, Du'a, Qibla, Nearby, Car screen (`PhoneTab`); with names shown and large text it takes two rows. Each tab has its own top bar (`PhoneTopBar`) whose only shared button is the microphone; the 99 Names, language, settings and the car guide are in Home's drawer. YouTube has no phone tab: it is at the top of the Car screen tab. Only selecting Home changes what the car shows; the car changing screens must not move the phone, except that opening a YouTube address with no car connected goes to the Car screen tab. Home order: the day's arc with the time and both dates, the five prayer times and countdown, temperature/PM2.5/humidity, the place, days to Ramadan (`home/RamadanCountdown`, Umm al-Qura, and the screen says the sighting can differ), Surah Al-Kahf on Fridays, daily Ayah. Home has no prayer dial and no Du'a, Qibla or nearby places: those are tabs. The car screens are not affected by this.
- Home has one look (`ui/HomeSections`): no cards; each part is a hairline, a `HomeSection` heading and plain content on the page margin; things that open are `HomeRow`, reading aloud is `ListenButton`, a choice is marked by a rule under it. Build anything new on Home from these.
- Top bars hold one line of title, so that it sits at the same height on every tab. One setting (`CarAppearance.showMenuLabels`, off by default) shows names under the icons of both the phone's bottom bar and the car's side menu; a hidden name is still the button's spoken name.
- Release builds are shrunk and optimised by R8, which the tests do not run. After adding code that is reached by reflection or by name, try a release build on a phone and in the car.
- "Show on the car screen" (`update/CarListing`, `ui/CarListingCard`, on the Car screen tab) asks the system installer to install the app's own APK again, naming Google Play, so Android Auto lists it. Only ever this app's APK, only on a button press, confirmed in the system's window. Not yet verified on a phone; keep the KingInstaller instructions until it is.

### H. UmmahAPI: the 99 Names and the longer Du'a collection (phone only)
- Fetched while the app runs (`home/UmmahApi`), kept on the phone and refreshed monthly. The service states no licence: never commit its data or build it into the APK.
- The Thai (`home/AsmaulHusnaThai`, `assets/dua_library_th.json`) was translated from the Arabic by AI and is unreviewed; the pages say so. Each entry is tied to its Arabic, so changed or reordered data shows English alone, never the wrong Thai.
- Both languages are shown: the one chosen first, the other smaller under it.
- The car, voice and automation use only `DuaRepository.items`, the six with recordings.

## 4. Build, Install and Test

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

### Installing for Android Auto (Android 14–17)
Android Auto hides template and navigation apps unless Android records Google Play (`com.android.vending`) as the installer. Tapping a downloaded APK records the phone's package installer, and any later update installed that way overwrites the record.

- **KingInstaller** (`https://github.com/fcaronte/KingInstaller/releases`): select the APK, leave Shizuku and Root off (Classic mode), tap **Install as king**. Classic mode is verified on Samsung `SM-S938B`, Android 17. If it fails on another phone, try its Shizuku mode.
- Then: Android Auto developer settings → **Unknown sources**; app battery setting **Unrestricted**; check **Customise Launcher**.
- With ADB: `adb install -r -i com.android.vending app-debug.apk`.

## 5. Conventions for Agents

1. Before any work, run `git fetch --prune --tags origin` and build on the newest `origin/main`, with any newer commits on the working branch. The history on GitHub may have been rewritten: never merge or push old commits back. Re-apply only your own unpushed changes on top, and tell the owner what changed.
2. Read `DashBridgeController.kt` and `CarSurfaceManager.kt` before changing state or surface lifecycle.
3. No `TODO` stubs or partial implementations.
4. After editing car UI, run `testDebugUnitTest` (`CarLayoutVerifierTest` covers `860×680`, `704×560`, `1280×720` and `1920×720`) and look at the PNGs in `app/build/reports/car-layout-preview/`.
5. After code changes run `assembleDebug`, `testDebugUnitTest` and `lintDebug` and report the results.
6. Compose screenshot tests: one `@Test` per class that calls `setContent`.
7. Accessibility (WCAG 2.1 AA): car controls at least 56dp, text at least 16sp with 4.5:1 contrast (`CarAccessibilityRules`). Phone colours come from `MuslimAutoColors` (`PaletteContrastTest`); wrap content that stays dark in `MuslimAutoDark` or `DarkActivityOverlay`; give every control a name, role and state; let text boxes grow so 200% text is not cut.
8. Releases: follow "Publishing a release" in [README.md](README.md). Push to `main` only when the owner asks.
