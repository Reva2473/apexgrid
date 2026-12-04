<div align="center">

<img src="docs/images/banner.png" alt="ApexGrid — Formula 1 Telemetry, Live Timing & Android Widgets" width="100%" />

<br />
<br />

**Native Android Formula 1 telemetry, real-time live race notifications, a 77-season historic archive (1950–2026), and 8 Jetpack Glance home-screen widgets.**

<br />

[![Latest Release](https://img.shields.io/badge/Release-v2.2.0-E10600?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Reva2473/apexgrid/raw/main/releases/ApexGrid-v2.2.0.apk)
[![Android CI](https://img.shields.io/github/actions/workflow/status/Reva2473/apexgrid/android-ci.yml?style=for-the-badge&logo=githubactions&logoColor=white&label=CI)](https://github.com/Reva2473/apexgrid/actions/workflows/android-ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](#tech-stack)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](#tech-stack)
[![Min SDK](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-16C47F?style=for-the-badge&logo=android&logoColor=white)](#download--install)

<br />

[**Download APK (v2.2.0)**](#download--install) ·
[**Screenshots**](#screenshots) ·
[**Live Race Notifications**](#real-time-live-race-notifications) ·
[**Home Widgets**](#8-native-home-screen-widgets) ·
[**Architecture**](#architecture--resilient-live-timing) ·
[**Build from Source**](#build-from-source)

</div>

---

<div align="center">

| **77 Seasons** | **8 Glance Widgets** | **12s Live Polling** | **11 Team Themes** |
| :---: | :---: | :---: | :---: |
| Complete archive from **1950–2026** & 880+ driver profiles | Native **Jetpack Glance** widgets with deep-link routing | Adaptive real-time sync with **3-tier public API fallback** | Dynamic constructor accent & ambient header glow |

</div>

---

## Download & Install

<div align="center">

[![Download ApexGrid v2.2.0 APK](https://img.shields.io/badge/⬇_Download_ApexGrid_v2.2.0_APK-31.5_MB-E10600?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Reva2473/apexgrid/raw/main/releases/ApexGrid-v2.2.0.apk)

</div>

- **Direct APK**: [`releases/ApexGrid-v2.2.0.apk`](releases/ApexGrid-v2.2.0.apk) ([Raw Download](https://github.com/Reva2473/apexgrid/raw/main/releases/ApexGrid-v2.2.0.apk))
- **Requirements**: Android **8.0 (API 26)** or newer (targeting API 35). Enable *"Install unknown apps"* on your device to sideload.
- **Notifications**: Grant notification permission on Android 13+ to enable persistent live race tracking and 15-minute session reminders.

---

## Screenshots

<div align="center">
<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/images/screen-home.png" alt="Home — Race Week at a Glance" width="255" />
      <br />
      <strong>Home · Race Week at a Glance</strong>
      <br />
      <sub>5-slide hero pager, circuit countdown, live Q1/Race track map &amp; weekend bento strip</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/screen-live-timing.png" alt="Live Timing & Telemetry" width="255" />
      <br />
      <strong>Live Timing &amp; Telemetry</strong>
      <br />
      <sub>Real-time 3-sector circuit map, driver dots, interval/leader tower &amp; tyre telemetry</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/screen-standings.png" alt="2026 Driver Standings" width="255" />
      <br />
      <strong>Championship Standings</strong>
      <br />
      <sub>Team-accented WDC &amp; WCC cards, car cutouts, recent form &amp; expandable race history</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/images/screen-weekend.png" alt="Race Weekend Hub & 3-Sector Map" width="255" />
      <br />
      <strong>Race Weekend Hub</strong>
      <br />
      <sub>3-sector circuit map with corner markers, speed trap &amp; local session reminder toggles</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/screen-stints.png" alt="Race Results & Tyre Stint Strategy" width="255" />
      <br />
      <strong>Race Results &amp; Tyre Stints</strong>
      <br />
      <sub>Visual horizontal tyre stint timeline, pit durations, qualifying &amp; fastest lap stats</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/screen-compare.png" alt="Head-to-Head Driver Comparison" width="255" />
      <br />
      <strong>Head-to-Head Compare</strong>
      <br />
      <sub>Split team-color VS header with career stats &amp; win/podium/pole rate bars</sub>
    </td>
  </tr>
</table>
</div>

---

## Real-Time Live Race Notifications

Never keep reopening the app during a Grand Prix. ApexGrid automatically tracks live races in the background and surfaces race-critical timing straight in your Android notification shade:

<div align="center">
  <img src="docs/images/live-race-notifications.png" alt="Persistent Live Race Notification and Checkered Flag Finish Summary" width="100%" />
</div>

<br />

- **Race-Only Activation**: Starts automatically when a **Grand Prix** or **Sprint Race** goes live (never clutters your shade during idle days or practice).
- **Top 3 + Favourite Driver Split**: Shows **P1, P2, P3** with live split times (`LEADER`, `+2.418s`, `+5.902s`) plus a dedicated `★` row for your favourite driver's current position and split.
- **Zero Redundancy**: When your favourite driver is already in the **Top 3 (P1–P3)**, the extra `★` row is automatically omitted.
- **Checkered Flag Transition**: When the race ends, the ongoing notification clears itself and posts a single **Race Finished** summary (status, Top 3, and favourite driver if outside Top 3), while automatically refreshing standings, race results, and all 8 widgets.

---

## 8 Native Home Screen Widgets

Built with **Jetpack Glance**, every widget updates automatically via `WorkManager` (15-minute background sync + live-race refreshes) and deep-links straight into the matching screen inside ApexGrid.

<table>
  <tr>
    <td align="center" width="34%">
      <img src="docs/images/screen-widgets.png" alt="ApexGrid Jetpack Glance Widgets" width="250" />
    </td>
    <td width="66%" valign="top">

| # | Widget | Grid Size | Deep-Link Destination |
| :-: | :--- | :---: | :--- |
| **1** | **Next Grand Prix & Circuit** (`NextRaceCountdownWidget`) | `4 × 2` | Race Weekend Schedule |
| **2** | **Weekend Session Schedule** (`WeekendScheduleWidget`) | `4 × 3` | Race Weekend Schedule |
| **3** | **Driver Standings · WDC** (`DriverStandingsWidget`) | `4 × 3` | Standings → Drivers |
| **4** | **Constructor Standings · WCC** (`ConstructorStandingsWidget`) | `4 × 3` | Standings → Constructors |
| **5** | **Favourite Driver Card** (`FavoriteDriverWidget`) | `2 × 2` | Standings → Drivers |
| **6** | **Favourite Team Garage** (`FavoriteTeamWidget`) | `2 × 2` | Settings & Widgets |
| **7** | **Last Race Podium & Stints** (`LastRacePodiumWidget`) | `4 × 2` | Race Weekend → Results |
| **8** | **Live Timing Banner** (`LiveTimingBannerWidget`) | `4 × 2` | Live Timing & Telemetry |

<br />

**Dynamic Constructor Personalization** — Choose your team and ApexGrid tunes its primary accent and ambient header glow across the entire app:

![Ferrari](https://img.shields.io/badge/Ferrari-E8002D?style=flat-square)
![Mercedes](https://img.shields.io/badge/Mercedes-00D2BE?style=flat-square)
![McLaren](https://img.shields.io/badge/McLaren-FF8000?style=flat-square)
![Red Bull](https://img.shields.io/badge/Red_Bull-3671C6?style=flat-square)
![Aston Martin](https://img.shields.io/badge/Aston_Martin-229971?style=flat-square)
![Alpine](https://img.shields.io/badge/Alpine-FF87BC?style=flat-square)
![Williams](https://img.shields.io/badge/Williams-64C4FF?style=flat-square)
![Racing Bulls](https://img.shields.io/badge/Racing_Bulls-6692FF?style=flat-square)
![Haas](https://img.shields.io/badge/Haas-B6BABD?style=flat-square)
![Kick Sauber](https://img.shields.io/badge/Kick_Sauber-52E252?style=flat-square)
![Cadillac](https://img.shields.io/badge/Cadillac-C8A951?style=flat-square)

</td>
  </tr>
</table>

---

## Feature Deep-Dive

- **Home ("Race Week at a Glance")**: 5-slide hero pager (Next Grand Prix countdown with glowing double-stroke circuit outline, Welcome & Archive entry, Championship Leaders, Last Race Podium), live session track map card, and 3-column Weekend / Title / Race bento strip.
- **Live Timing & Telemetry**: Interactive `LiveTrackMapCanvas` with live team-colored car dots. Tap any driver on the track or timing tower to highlight them and inspect `SECTOR 1–3`, `LAST LAP`, `BEST LAP`, `TYRE`, plus dedicated `Track`, `Race control`, `Radio` (playable team radio waveform), `Overtakes`, and `Weather` sub-tabs.
- **Driver & Constructor Standings (1950–2026)**: Season selector spanning 77 years, team-colored accent stripes, driver portrait badges, car cutouts, wins/podiums counters, and expandable `Avg Per Race`, `Last 3 Races (Recent Form)`, `Pole Positions`, and `Season Race Wins` breakdowns.
- **Race Weekend, Results & Tyre Stints**: `MultiSectorCircuitMap` with color-coded S1 (Red), S2 (Cyan), S3 (Yellow), numbered corners, checkered start/finish line, and `SPEED TRAP` badge. Expand any race result to view horizontal tyre stint timelines, pit stop durations, qualifying pace, and fastest laps.
- **Driver Profiles & Head-to-Head Compare**: Searchable directory across 880+ drivers since 1950 and a split two-tone `VS` comparison screen with center-aligned bars for Championships, Wins, Podiums, Poles, Fastest Laps, Career Points, Starts, DNFs, and Success Rates.

---

## Architecture & Resilient Live Timing

OpenF1 restricts unauthenticated access during active live F1 sessions (`401 Unauthorized`). To guarantee uninterrupted real-time stats and prevent Session Replay from falling back to stale seed data, ApexGrid uses a **3-tier live timing pipeline** backed by atomic offline caching:

```mermaid
flowchart LR
    subgraph Remote["Live & Historical Data Sources"]
        direction TB
        T1["Tier 1: OpenF1 API<br/>(Live Timing & Telemetry)"]
        T2["Tier 2: F1 SessionInfo.json<br/>+ ESPN F1 Scoreboard & Core Stats"]
        T3["Tier 3: SeedDataProvider<br/>(Offline Replay Fallback)"]
        J["Jolpica-F1 API<br/>(1950–2026 Archive)"]
    end

    subgraph Repo["F1Repository & Local Persistence"]
        direction TB
        R["Tiered Resolver<br/>(10s Live Cache TTL)"]
        DB["F1Database / F1Dao<br/>Atomic JSON Cache (6h TTL)"]
        DS["Jetpack DataStore<br/>Prefs & Reminder Keys"]
    end

    subgraph Sync["Real-Time & Background Engines"]
        direction TB
        VM["MainViewModel<br/>12s Live · 20s Window · 60s Idle"]
        FGS["LiveRaceForegroundService<br/>15s Sync · Persistent Notif"]
        WM["WidgetRefreshWorker<br/>15m Periodic + Post-Race Warm"]
        AM["SessionReminderManager<br/>-15m Reminders & Race-Start Alarms"]
    end

    subgraph UI["Surfaces"]
        direction TB
        APP["Jetpack Compose UI<br/>(Material 3)"]
        NOTIF["Live Race & Checkered<br/>Flag Notifications"]
        GLANCE["8 Jetpack Glance<br/>Home Screen Widgets"]
    end

    T1 -->|401 / 429 Fallback| T2
    T2 -->|Offline Fallback| T3
    T1 & T2 & T3 --> R
    J --> DB
    R & DB & DS --> VM
    R & DS --> FGS
    R & DB --> WM
    AM -->|Race Start| FGS
    VM --> APP
    FGS --> NOTIF
    FGS & WM --> GLANCE
```

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Language & UI** | Kotlin, Jetpack Compose (Material 3), Custom `Canvas` Circuit & Telemetry Renderers |
| **Widgets** | Jetpack Glance (`GlanceAppWidget`, `GlanceAppWidgetManager`) |
| **Networking** | Retrofit 2, OkHttp 4, Kotlinx Serialization (`Json`) |
| **Concurrency & Background** | Kotlin Coroutines & Flow, `WorkManager`, `AlarmManager`, `ForegroundService (dataSync)` |
| **Storage** | Atomic disk-backed JSON cache (`filesDir/f1_offline_cache`), Jetpack `DataStore` |
| **Permissions** | `INTERNET`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` |

---

## Build from Source

Requires **JDK 17** and **Android SDK 35** (`compileSdk = 35`, `minSdk = 26`).

```bash
# Clone the repository
git clone https://github.com/Reva2473/apexgrid.git
cd apexgrid

# Run unit tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build installable Debug APK
./gradlew assembleDebug

# Build minified Release APK (R8 + resource shrinking)
./gradlew assembleRelease
```

> **CI Pipeline**: Every push and pull request runs `testDebugUnitTest`, `lintDebug`, and `assembleDebug assembleRelease` via [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml).

---

<details>
<summary><strong>Explore Project Structure</strong></summary>

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/reva2473/f1widget/
│   ├── MainActivity.kt
│   ├── data/
│   │   ├── local/F1Database.kt
│   │   ├── remote/JolpicaApiService.kt
│   │   ├── remote/LiveTimingFallbackApiService.kt
│   │   ├── remote/OpenF1ApiService.kt
│   │   ├── repository/F1Repository.kt
│   │   └── seed/SeedDataProvider.kt
│   ├── domain/model/F1Models.kt
│   ├── notifications/
│   │   ├── LiveRaceForegroundService.kt
│   │   ├── LiveRaceNotificationFormatter.kt
│   │   └── SessionReminderManager.kt
│   ├── ui/
│   │   ├── MainViewModel.kt
│   │   ├── components/
│   │   │   ├── CircuitCanvas.kt
│   │   │   ├── F1AssetMapper.kt
│   │   │   └── SharedComponents.kt
│   │   ├── screens/
│   │   │   ├── drivers/DriverProfilesAndCompareScreen.kt
│   │   │   ├── home/HomeScreen.kt
│   │   │   ├── live/LiveTimingScreen.kt
│   │   │   ├── settings/SettingsAndWidgetsScreen.kt
│   │   │   ├── standings/StandingsScreen.kt
│   │   │   └── weekend/RaceWeekendScreen.kt
│   │   └── theme/Theme.kt
│   ├── widget/F1GlanceWidgets.kt
│   └── worker/WidgetRefreshWorker.kt
└── res/
    ├── drawable/preview_widget_*.xml
    ├── layout/{widget_loading.xml, preview_widget_*.xml}
    ├── mipmap-anydpi/{ic_launcher.xml, ic_launcher_round.xml}
    ├── values/{colors.xml, strings.xml, themes.xml}
    └── xml/{backup_rules.xml, data_extraction_rules.xml, widget_*.xml}
```

</details>

---

<div align="center">
  <sub>Built with Kotlin, Jetpack Compose &amp; Jetpack Glance · <strong>ApexGrid v2.2.0</strong></sub>
</div>
