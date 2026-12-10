<p align="center">
  <a href="README.md">简体中文</a> | English
</p>

<p align="center">
  <img src="docs/icon.webp" width="120" alt="TXSpot icon">
</p>

<h1 align="center">TXSpot</h1>

<p align="center">
  A free, open-source fake-location app for Android — tap a place on the map and your phone reports that place to every app.<br>
  No root, no account, no ads, and it never uploads your location.
</p>

<p align="center">
  <a href="https://github.com/liyuzhou79-star/TXSpot/releases/tag/v1.1.43"><img src="https://img.shields.io/badge/version-1.1.43-7B61FF" alt="Version 1.1.43"></a>
  <a href="https://github.com/liyuzhou79-star/TXSpot/releases"><img src="https://img.shields.io/github/downloads/liyuzhou79-star/TXSpot/total" alt="Downloads"></a>
  <a href="https://github.com/liyuzhou79-star/TXSpot/actions/workflows/build.yaml"><img src="https://img.shields.io/github/actions/workflow/status/liyuzhou79-star/TXSpot/build.yaml?branch=main&label=build" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-10%2B-3DDC84" alt="Android 10+">
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF" alt="Kotlin 2.2">
  <img src="https://img.shields.io/badge/license-GPL--3.0-blue" alt="GPL-3.0">
  <a href="https://github.com/liyuzhou79-star/TXSpot/commits/main"><img src="https://img.shields.io/github/last-commit/liyuzhou79-star/TXSpot" alt="Last commit"></a>
</p>

<p align="center">
  <a href="https://github.com/liyuzhou79-star/TXSpot/releases/latest"><b>Download the latest version</b></a> ·
  <a href="#quick-start">Quick start</a> ·
  <a href="#features">Features</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#changelog">Changelog</a> ·
  <a href="#contributing">Contributing</a>
</p>

---

<p align="center">
  <img src="docs/screenshots/map.jpg" width="300" alt="TXSpot map">
</p>

## What is this

TXSpot is a fully open-source (GPL-3.0) fake-location app. It uses Android's built-in mock location channel: pick a point on the map, tap Start, and your phone reports that point through the system location channel to every app — maps, check-ins, weather, workout trackers all read the place you chose.

What sets it apart from similar tools is that it feels real, without pretending to be something it isn't:

- **Dynamic route**: Route and Multi-mark in one page. Tap a few stops to walk a route, or drop up to a hundred marks and walk them one by one; speed, dwell time, jitter and corner arcs are all adjustable, so the track it feeds doesn't look like a machine-drawn straight line.
- **Everything sticks around**: favorites, history, route templates, timers and offline maps — the things you use often are one tap away, no need to mark them again every time.
- **It says what it can't do**: anything it shouldn't hide is written below under "What it can't do". Apps that check the mock flag can tell the location is mocked, and no app without root can get around that — we don't pretend otherwise.

The interface is Kotlin + Jetpack Compose + Material 3, the map is OpenStreetMap (no API key needed), and you can switch to the Esri satellite layer. The whole app supports 18 languages.

## Quick start

Three steps the first time:

1. Turn on Developer options: Settings → System → Developer options → Select mock location app → TXSpot.
2. Open TXSpot, long-press the map to pick a point, or tap "Enter coordinates" and type the latitude and longitude.
3. Tap "Start" and the phone starts reporting that point. Tap "Stop" to end it, or set a timer to stop automatically.

To make the location "walk", tap "Dynamic route" on the home card: Route mode walks a few stops in order, Multi-mark mode walks a whole set of marks one by one.

## Download

Grab the APK from the latest release on the [Releases](https://github.com/liyuzhou79-star/TXSpot/releases) page.

**Current version: [1.1.43](https://github.com/liyuzhou79-star/TXSpot/releases/tag/v1.1.43)** (about 4.9 MB, package `com.txspot.android`, Android 10 minimum). Every version is signed with the same fixed test key, so it installs right over the previous one.

The app can check for updates itself (manual check in Settings) and will let you know when a new version is out.

## Features

### Mock a single point

- Long-press the map to pick a point, or enter coordinates or search a place name
- Keeps feeding the point once started: switching to the background, locking the screen, or swiping the app away won't stop it, and it can resume automatically after a reboot (can be turned off in Settings)
- The home card always shows the current coordinates and how long it has been feeding

### Dynamic route

- **Route mode**: tap up to 10 stops on the map and walk them in order; walking, cycling and driving speeds, plus a custom speed
- **Multi-mark mode**: drop up to 100 marks and walk them one by one, with disguise: smooth movement or direct jumps, speed jitter, dwell time at each mark, rounded corners, and stop / loop / walk back at the end
- Both modes share one page with a switch at the top, drafts are saved automatically, and switching modes never loses a draft
- Long-pressing the map to add a stop or a mark while walking gives a short buzz to confirm (haptics can be turned off in Settings)

### Favorites, history and templates

- Favorite a point and jump back to it with one tap; ten common cities are one tap away
- History keeps every point you have mocked
- A whole set of marks plus its disguise settings can be saved as a template and switched by name

### Timers

- Start or stop mocking on a timer, once a day or just once
- Stop automatically after a set number of minutes of mocking

### Offline maps

- Maps work without a network: download tiles by region, for OpenStreetMap and the Esri satellite layer
- The tile cache can be counted and cleared; backups can carry the tiles along

### Floating ball and protection

- A floating ball shows the status, pauses and stops mocking without going back into the app
- App lock: opening the app needs a PIN or fingerprint; the protection page audits permissions, showing which ones were blocked and which locations were really mocked
- Screenshot reminder: warns you when a new screenshot or screen recording file appears

### Backup and restore

- Favorites, history, templates, timers and settings export in one tap, and import back in one tap on a new phone
- Conflicts on import are asked one by one, never silently overwritten

### Languages

The whole app supports 18 languages: Simplified Chinese, Traditional Chinese, English, Japanese, Korean, French, German, Spanish, Portuguese, Russian, Arabic, Hindi, Italian, Dutch, Polish, Turkish, Vietnamese, Indonesian. Switch in Settings → Language; it takes effect immediately.

## What it can't do

Stating the limits honestly, because these are system limits, not bugs:

- Android tags mock locations with a "mock" flag. Apps that check it — WeChat, Amap, banks, games — can tell the location is mocked. No app without root can hide that.
- Mock location is one point for the whole phone. You can't give one app one point and another app a different one; that needs root.
- It only changes GPS, not IP. When the GPS city and the IP exit city don't match, that mismatch itself gives it away.

## Screenshots

<p align="center">
  <img src="docs/screenshots/dynamic-route.jpg" width="300" alt="Dynamic route page">
  <img src="docs/screenshots/favorites.jpg" width="300" alt="Favorites page">
</p>

<p align="center">Dynamic route page (left) and Favorites page (right)</p>

## Changelog

The full version history is on the [Releases page](https://github.com/liyuzhou79-star/TXSpot/releases), with details for each version on its release page; the in-app changelog is also available in Settings.

## Build from source

```bash
git clone https://github.com/liyuzhou79-star/TXSpot.git
cd TXSpot
./gradlew :app:assembleRelease
```

Requires JDK 17 and Android SDK 35. Every push to main runs the unit tests and builds automatically on GitHub Actions.

## Contributing

Issues and PRs are welcome. Please read the LICENSE (GPL-3.0) in the repo first: changes must stay open source under the same terms.

## Contributors

- [liyuzhou79-star](https://github.com/liyuzhou79-star)
- museai

## Acknowledgements

- [OpenStreetMap](https://www.openstreetmap.org) — map data
- [osmdroid](https://github.com/osmdroid/osmdroid) — Android map library
- [Nominatim](https://nominatim.org) — place search
- [Esri World Imagery](https://www.esri.com) — satellite layer
- Everyone who tried it and reported problems

## License

GPL-3.0. This project is for learning and personal use only; please follow the laws where you live.
