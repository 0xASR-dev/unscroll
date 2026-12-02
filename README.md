# Unscroll: daily screen-time insights for Android

Unscroll reads your phone's usage data (the same source Digital Wellbeing uses) and turns it
into a fitness-app-style dashboard, plus a morning notification about the previous day.

* **Score (0–100):** a daily "health" ring. Every penalty is shown in the app.
* **Screen time, distracting time vs. your goal, unlocks.**
* **Where your time went:** Social, Video, Games, Chat, Music, News, Productive, Other.
* **Hour-by-hour chart.** Late-night use (11 PM–5 AM) is shown in red.
* **Real-life impact:** share of your waking day, yearly projection, and what the time equals in pages read, km walked or practice problems.
* **Top apps:** time, number of opens, and minutes per open.
* **Do this today:** up to 3 tips, ranked by which habit costs you the most time, each with how much time it would give back.
* **14-day trend** with your goal line.
* **Morning report notification** (default 8 AM, adjustable from 5 AM to 12 PM).

Nothing leaves the phone: there is no server, no account and no internet permission.

## Get the APK

### Option A: GitHub (no Android Studio needed)
1. Create a new GitHub repo and push this folder to it.
2. Open the **Actions** tab. The **Build APK** workflow runs automatically (about 4–6 min).
3. Open the finished run and download **Unscroll-apk** from Artifacts. Unzip it to get `app-debug.apk`.
4. Copy the APK to your phone, open it, and allow "Install unknown apps" when asked.

### Option B: Android Studio
Open the folder, wait for Gradle sync, plug in your phone (with USB debugging on) and press ▶ Run.

## First run
1. Tap **Grant usage access**, find **Unscroll** in the list and turn on **Permit usage access**.
2. Allow notifications.
3. On Xiaomi, Redmi, POCO, Realme, Oppo, Vivo or OnePlus phones, enable **Autostart** and set battery use to **No restrictions** for Unscroll. Otherwise these phones may kill the morning reminder.
4. Tap **Test report** in Settings to check that the notification works.

## How the numbers work
| Metric | Source / formula |
|---|---|
| App time | `ACTIVITY_RESUMED` → `ACTIVITY_PAUSED` / screen-off events from `UsageStatsManager.queryEvents`, split by hour |
| Opens | Number of times an app came to the foreground. Moving between screens of the same app within 5 s doesn't count as a new open. |
| Unlocks | `KEYGUARD_HIDDEN` events |
| Distracting | Social + Video + Games. Categories come from the Play Store category, plus a built-in list of common apps (Instagram, YouTube, X, Facebook, Snapchat, Reddit, ShareChat, Moj, Josh, Hotstar, and others). |
| Score | 100 − (min after goal ÷ 3, max 40) − ((unlocks − 50) ÷ 3, max 20) − (late-night min ÷ 3, max 20) − ((total − 240) ÷ 6, max 20) |
| Real-life equivalents | 40 pages/hour, 5 km/hour walking, 20 problems/hour, 16-hour waking day |

**Worked example:** 3h 30m (210 min) of distracting use with a 2h (120 min) goal, 86 unlocks,
20 min late-night use and 5h (300 min) total:
* Goal penalty: (210 − 120) ÷ 3 = 30
* Pickups penalty: (86 − 50) ÷ 3 = 12
* Late-night penalty: 20 ÷ 3 = 6
* Screen-time penalty: (300 − 240) ÷ 6 = 10
* **Score: 100 − 58 = 42**

The same 210 min works out to 22% of a 16-hour day, or 1,278 hours (about 53 days) a year.
That is about 140 pages, a 17.5 km walk, or 70 practice problems.

## Known limits (honest)
* **Notification counts aren't available.** Android doesn't give regular apps the per-app notification counts that Digital Wellbeing shows.
* **History length.** Android keeps the raw usage log for only about a week. Unscroll saves a small daily summary every time it runs, so trends grow from the day you install it.
* **Small differences from Digital Wellbeing.** Totals may be off by a few minutes, because Unscroll counts time between app open and app close events and ignores the launcher and sessions under 30 s.
* **Android only.** iOS doesn't let third-party apps read Screen Time data like this.

## Project layout
```
app/src/main/java/com/unscroll/app/
  data/UsageRepository.kt   usage events → per-app time, opens, unlocks, hourly
  data/Store.kt             saved daily history + settings
  insights/InsightEngine.kt score, real-life impact, ranked tips
  work/DailyReport.kt       morning notification (WorkManager, reschedules itself daily)
  ui/                       Jetpack Compose dashboard + charts
```
