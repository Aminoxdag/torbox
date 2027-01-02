# Torbox Manager

A premium, native Android application for managing a [TorBox](https://torbox.app) account.
Not a website, not a WebView — Kotlin + Jetpack Compose + Material 3.

**Package:** `com.torbox.manager` · **Min Android:** 8.0 (API 26) · **Target:** Android 15 (API 35)

## Download

Grab the latest APK from [Releases](../../releases) (`TorboxManager-1.8.2.apk`),
install it, and paste your TorBox API key from torbox.app → Settings.
The key is validated against the official API and stored encrypted with
Android Keystore on the device only. It is never logged or sent anywhere
except `api.torbox.app`.

## Features

- **Dashboard** — account & plan, premium expiry, library size, Airlock usage,
  active/completed counts, total downloaded/uploaded, ratio, recent activity.
- **Library** — movies / TV shows (classified locally), favorites and custom
  categories stored locally in Room (TorBox has no watchlist/poster API, so
  cover art is generated), grid/list, search, filtering and sorting.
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
  categories and cover art are local (Room) and clearly separated from
  account data.
- Download links expire after a few hours (TorBox metering), so the app
  requests a fresh link every time instead of storing CDN URLs.

## Architecture

```
app/src/main/java/com/torbox/manager/
├── MainActivity.kt          # Navigation Compose + floating bottom bar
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
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions (`.github/workflows/build.yml`) builds the APK on every push
to `main`, uploads it as an artifact, and publishes it to GitHub Releases
with a versioned tag. Manual builds: Actions → *Build Torbox Manager APK* →
*Run workflow*.
