<div align="center">

# Unscroll

**Calm, honest screen-time insights for Android — 100% on-device.**

[![Build APK & Release](https://github.com/0xASR-dev/unscroll/actions/workflows/build-apk.yml/badge.svg)](https://github.com/0xASR-dev/unscroll/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/0xASR-dev/unscroll?label=Download%20APK&color=15803d)](https://github.com/0xASR-dev/unscroll/releases/latest)
![Android 10+](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-2563eb)
![Offline Privacy](https://img.shields.io/badge/Privacy-100%25%20On--Device-0f172a)

[**Download Latest APK**](https://github.com/0xASR-dev/unscroll/releases/latest) · [**How Score Works**](#how-the-numbers-work) · [**Install Guide**](#download--install) · [**Architecture**](#project-layout)

<br />

<img src="docs/unscroll-hero.png" alt="Unscroll Screen-Time Dashboard Hero" width="100%" />

</div>

---

## Product Showcase

> **Launch Video:** Once uploaded via GitHub's README attachment editor, paste the `https://github.com/user-attachments/assets/...` link below so GitHub renders the inline player directly on this page.
<!-- Replace this comment with: <video src="https://github.com/user-attachments/assets/YOUR_ASSET_ID" controls muted width="100%"></video> -->

---

## Why Unscroll?

Android's built-in Digital Wellbeing gives you raw numbers, but rarely tells you **what those hours cost** or **what single habit to adjust today**. Unscroll reads Android's local `UsageStatsManager` event stream directly on your phone and turns it into a clear daily health score, hourly activity timeline, long-term JSON calendar history, and an optional morning digest notification.

- **Zero servers, zero accounts, zero internet permission** — your usage history never leaves your device.
- **No intrusive overlays or lockouts** — built for clarity and awareness rather than nagging timers.

---

## Features

| Area | What You Get |
|---|---|
| **Overview Dashboard** | **0–100 Score Ring**, total screen time, distracting time vs. daily goal, unlock count, category breakdown bar (`Where your time went`), and `24h` hourly chart with `11 PM – 5 AM` late-night hours highlighted. |
| **Insights (`Summary` / `Trends` / `Score`)** | Translates screen time into waking-day share, yearly projection, pages read, km walked, and practice problems; displays ranked **Do this today** actions, 14-day score/goal trends, and an exact point-by-point score breakdown. |
| **Apps & App Detail** | Per-app minutes and opens, filtered by **All / Distracting / Other**, sorted by **Most time / Most opens**, with dedicated per-app drill-down stats (`AppDetailScreen`). |
| **Month Calendar & Local JSON History** | Interactive month picker with goal status dots (`Within goal` / `Over goal`). Completed days are archived once as compact `yyyy-MM-dd.json` snapshots + a `SharedPreferences` index so history grows far beyond Android's ~7-day system log limit with minimal battery impact. |
| **Themes & Settings** | **System / Light / Dark** Material 3 theme switching (instant, no restart), configurable daily distracting budget (default `2h`), and **Morning Report** scheduling via `WorkManager` (default `8:00 AM`). |

---

## Download & Install

### Option A: Download Prebuilt APK (Recommended)
1. Open [**Releases**](https://github.com/0xASR-dev/unscroll/releases/latest) and download **`Unscroll-<version>.apk`**.
2. Open the APK on your Android phone (`Android 10 / API 29+`) and allow **"Install unknown apps"** if prompted.
3. Launch **Unscroll**, tap **Grant usage access**, and enable **Permit usage access**.
4. Grant notification permission to receive the daily **Morning Report** (default `8:00 AM`).

> **OEM Tip (Xiaomi / Redmi / POCO / Realme / Oppo / Vivo / OnePlus):** Enable **Autostart** and set battery optimization to **No restrictions** for Unscroll so the OS does not kill the morning report schedule.

### Option B: Build from Source
```bash
# Prerequisites: JDK 17 + Android SDK (compileSdk 35)
./gradlew assembleRelease
```
Or open the repository root in **Android Studio**, wait for Gradle sync, connect your Android device with USB debugging enabled, and click **Run**.

---

## How the Numbers Work

| Metric | Source / Calculation |
|---|---|
| **App Time** | Paired `ACTIVITY_RESUMED` → `ACTIVITY_PAUSED` / `SCREEN_NON_INTERACTIVE` / `DEVICE_SHUTDOWN` events from `UsageStatsManager.queryEvents`, querying 12h before midnight to catch cross-midnight sessions, tracking active activity classes per package, and ignoring launchers, `com.android.systemui`, and < 30 s blips. |
| **App Opens** | Foreground launches (`ACTIVITY_RESUMED`), treating < 5 s return gaps to the same package as continuations rather than separate opens. |
| **Unlocks** | `KEYGUARD_HIDDEN` events within the selected calendar day. |
| **Distracting Apps** | `Social` + `Video` + `Games` categories (from `ApplicationInfo.category` plus built-in app matching). `Chat`, `Music`, `News`, `Productive`, and `Other` count toward total time without penalizing your distraction budget. |
| **Daily Score (0–100)** | `100 − min((distracting − goal) ÷ 3, 40) − min((unlocks − 50) ÷ 3, 20) − min(lateNightMin ÷ 3, 20) − min((totalMin − 240) ÷ 6, 20)` |
| **Real-Life Scale** | `40 pages/hour`, `5 km/hour` walk, `20 practice problems/hour`, based on a `16-hour` waking day. |

---

## Known Limits

- **Notification counts unavailable:** Android does not expose per-app notification counts to regular user apps the way system Digital Wellbeing does.
- **Pre-install history:** Android retains detailed `UsageEvents` for roughly 7 days. From the day you install Unscroll onward, `HistoryStore` writes completed days once to local JSON so multi-week and multi-month calendar history persists automatically.
- **Minor variance vs. Digital Wellbeing:** Totals can differ by a couple of minutes because Unscroll filters out launchers and < 30 s micro-sessions.
- **Android only:** Built exclusively for Android `minSdk 29+`.

---

## Project Layout

```text
app/src/main/java/com/unscroll/app/
├── MainActivity.kt             Single-activity Compose host + theme persistence
├── UnscrollApp.kt              Application initialization & WorkManager setup
├── data/
│   ├── UsageRepository.kt      UsageStatsManager event parser (per-app, opens, hourly, unlocks)
│   └── Store.kt                HistoryStore (SharedPreferences index + per-day JSON) & AppSettings
├── insights/
│   └── InsightEngine.kt        0–100 score math, real-life impact cards, ranked daily tips
├── work/
│   └── DailyReport.kt          Self-rescheduling WorkManager morning notification
└── ui/
    ├── Dashboard.kt            Scaffold, 4-tab navigation, Overview screen, DateHeader
    ├── Screens.kt              Insights (Summary/Trends/Score), Apps, App Detail, Settings
    ├── CalendarSheet.kt        Interactive MonthCalendarDialog backed by HistoryStore
    ├── Charts.kt               Score ring, category bar, 24h bar chart, 14-day trends
    └── Theme.kt                Material 3 System / Light / Dark semantic tokens
```
