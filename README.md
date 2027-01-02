# TorBox Preview

A premium, native Android application for managing a [TorBox](https://torbox.app) account.
Not a website, not a WebView — Kotlin + Jetpack Compose + Material 3.

**Package:** `com.torbox.manager.preview` · **Min Android:** 8.0 (API 26) · **Target:** Android 15 (API 35)

## Download

Download `TorboxPreview-2.0.2.apk` from the artifact of the latest successful
GitHub Actions run on the `preview` branch. This preview installs alongside the
original app; its workflow uploads an APK artifact and does not create a Release.
Then paste your TorBox API key from torbox.app → Settings.
The key is validated against the official API and stored encrypted with
Android Keystore on the device only. It is never logged or sent anywhere
except `api.torbox.app`.

## Features

- **Dashboard** — account & plan, premium expiry, library size, Airlock usage,
  active/completed counts, total downloaded/uploaded, ratio, recent activity.
- **Library** — movies / TV shows (classified locally), favorites and custom
  categories stored locally in Room, grid/list, search, filtering and sorting.
  TorBox currently supplies no poster images; when item data has no real image,
  the app shows a neutral media-type icon instead of fabricated artwork.
- **Downloads** — torrents, web downloads and Usenet in one place with live
  progress, speed and ETA; add magnet links, `.torrent` files, web/hoster
  links, NZB links and `.nzb` files; queued downloads with start/delete.
- **Item details** — file list, stream the main file (TorBox HLS stream),
  copy expiring download links, download, ZIP link, rename, tags, Airlock
  toggle, reannounce/resume torrents, delete with confirmation.
- **Search** — full-account search via `/downloads/search`.
- **Settings** — API key management/disconnect, theme (emerald dark / AMOLED /
  light), auto-refresh interval, notification feed + test notification,
  local cache management.

## Honest API limits

Based on the official OpenAPI spec at <https://api.torbox.app/openapi.json>:

- TorBox has **no pause operation**. Torrents support `delete`, `resume` and
  `reannounce`; web downloads and Usenet support `delete` only.
- TorBox has **no poster/metadata or watchlist endpoint**, so favorites,
  and categories remain local (Room) and clearly separated from account data.
  Existing item data contains no poster image, so the app does not invent cover
  art and uses a neutral media-type icon when no real image is available.
- Download links expire after a few hours (TorBox metering), so the app
  requests a fresh link every time instead of storing CDN URLs.

## Architecture

```
app/src/main/java/com/torbox/manager/
├── MainActivity.kt          # Navigation Compose + full-width bottom bar
├── TorboxApp.kt             # Application
├── di/AppContainer.kt       # Manual dependency injection
├── data/
│   ├── TorboxRepository.kt  # Result handling, friendly errors
│   ├── api/                 # Retrofit service + models (official endpoints)
│   └── local/               # DataStore + Keystore encryption, Room database
├── ui/
│   ├── AppViewModel.kt      # StateFlow UI state, auto-refresh
│   ├── Components.kt        # Premium design system components
│   ├── theme/               # Emerald dark theme
│   └── screens/             # Home, Library, Downloads, Search, Settings, Detail, Auth
└── util/Format.kt
```

Stack: Kotlin, Jetpack Compose, Material 3 + Material Icons, Coroutines,
Retrofit/OkHttp, Room, DataStore, Navigation Compose, Gradle Kotlin DSL.

## Build

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions (`.github/workflows/build.yml`) runs the unit-test task and
builds the APK on pushes to `preview`, uploading it as an artifact only.
No GitHub Release is created. Manual builds: Actions → *Build TorBox Preview APK* →
*Run workflow*.
