# Android Planner App – Summary Report

## Overview
Converted the Persian Jalali planner web app into a native Android application packaged as a GitHub repository with CI workflow that produces an installable APK.

## Architecture
- **Hybrid approach**: WebView hosts the existing app.html (42KB), native Kotlin bridges storage/notifications/widgets
- **Storage**: SharedPreferences backing `NativeBridge.loadEvents/saveEvents/loadSettings/saveSettings`
- **Notifications**: AlarmManager with exact alarms scheduled via `scheduleNotifs()`, rescheduled on boot, POST_NOTIFICATIONS permission requested
- **Widgets**: 3 AppWidgetProviders (Clock, Calendar, Week) reading from shared storage, updated on data save
- **Target device**: Poco X5 Pro (Android 12+/MIUI 14, minSdk 31, targetSdk/compileSdk 34)

## Project Structure
```
planner-android/
├── .github/workflows/build.yml       # CI: builds APK on push/manual dispatch
├── gradle.properties                 # Build config
├── settings.gradle.kts
├── build.gradle.kts                  # AGP 8.2.2, Kotlin 1.9.22
├── app/
│   ├── build.gradle.kts              # ViewBinding, Gson, WorkManager, ConstraintLayout
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml       # Permissions, MainActivity, 3 widget providers, receivers
│       ├── assets/app.html           # Embedded web app (42KB)
│       ├── java/com/planner/
│       │   ├── data/
│       │   │   ├── Event.kt          # Data classes (Event, Slot, Job, NotificationSettings)
│       │   │   └── Store.kt          # SharedPreferences wrapper + seed data (jobs, slots)
│       │   ├── ui/
│       │   │   └── MainActivity.kt   # WebView + JavascriptInterface bridge
│       │   ├── util/
│       │   │   ├── Jalali.kt         # Persian calendar (android.icu)
│       │   │   └── Notifier.kt       # AlarmManager scheduling + receivers
│       │   └── widget/
│       │       └── Widgets.kt        # ClockWidget, CalendarWidget, WeekWidget providers
│       └── res/
│           ├── drawable/             # glass.xml, today_bg.xml, icons
│           ├── layout/               # widget_clock.xml, widget_calendar.xml, widget_week.xml
│           ├── mipmap-anydpi-v26/    # Adaptive icon
│           ├── values/               # strings.xml, themes.xml
│           └── xml/                  # Widget info files (3)
```

## Implementation Details

### MainActivity (2.7KB)
- Black status/nav bars, WebView with JS enabled
- `Bridge` inner class exposes 6 methods to JS:
  - `loadEvents/saveEvents` → SharedPreferences events key
  - `loadSettings/saveSettings` → SharedPreferences settings key
  - `scheduleNotifs(json)` → saves list, arms AlarmManager exact alarms
  - `requestNotificationPermission` → POST_NOTIFICATIONS + SCHEDULE_EXACT_ALARM intents
- `saveEvents` triggers widget refresh for Calendar and Week widgets

### Storage (Store.kt, 1.7KB)
- SharedPreferences "planner" file with keys: events, settings, notifs (JSON strings)
- `eventList()` deserializes events array for widgets
- Hardcoded seed data: 3 jobs (teacher/observ/escape) + 8 weekly slots

### Notifications (Notifier.kt, 2.6KB)
- Channel "planner" with HIGH importance
- `schedule(json)` parses array of `{at, title, body}`, sets exact alarms with PendingIntent to AlarmReceiver
- Cancels up to 80 old alarms to handle list shrinkage
- AlarmReceiver shows notification on fire
- BootReceiver reschedules from stored notifs on BOOT_COMPLETED

### Jalali Utilities (Jalali.kt, 1.5KB)
- Uses `android.icu.Calendar` with Persian calendar locale
- `today()`, `fromMs()`, `weekIdx()` (0=Saturday), `monthLen()`, `plusDays()`
- Month/weekday name arrays in Persian

### Widgets (Widgets.kt, 3.7KB)
**ClockWidgetProvider**:
- Shows `TextClock` (HH:mm) + date line "weekday D monthName Y"
- 4×2 cells, glass background, tap opens app

**CalendarWidgetProvider**:
- 6×7 grid (42 TextViews d0–d41), title row with month+year
- Marks event days with bullet (•), highlights today with blue bg, Fridays red text
- Checks annual (any year) and once (matching year) events
- 4×4 cells, refreshes when data saved

**WeekWidgetProvider**:
- 7 rows (w0–w6), each showing "weekday D month" + slot summary from hardcoded Store.slots
- Today highlighted blue, Fridays red
- 4×4 cells

### Resources
- **Drawables**: glass panel (#cc050816 + white stroke + 22dp corner), today_bg (blue rounded rect), notification bell icon, adaptive icon (calendar graphic on night-sky bg)
- **Layouts**: widget XML with RTL support for calendar
- **Themes**: Theme.Planner extends NoActionBar with black window background
- **Widget infos**: 30min update period, resizable, home_screen category

### CI Workflow (.github/workflows/build.yml)
- Triggers on push to main or manual dispatch
- Ubuntu runner with Java 17 (Temurin), Gradle 8.4
- Runs `gradle assembleDebug --no-daemon`
- Uploads `app-debug.apk` as artifact "planner-apk"

## Code Metrics
- **Kotlin**: 324 lines across 7 files
- **XML resources**: ~15KB (layouts, drawables, strings, widget infos)
- **Total files**: 30 (excluding gradle wrapper which CI generates)

## Permissions Required
- `POST_NOTIFICATIONS` (Android 13+)
- `SCHEDULE_EXACT_ALARM` (Android 12+)
- `RECEIVE_BOOT_COMPLETED` (reschedule alarms after reboot)
- `INTERNET` (WebView, though app works offline)

## Usage Instructions
1. Push repository to GitHub
2. Navigate to Actions → "Build APK" → Run workflow (or push to main)
3. Download artifact `planner-apk` containing `app-debug.apk`
4. Install APK on device (enable "Install from unknown sources")
5. Launch app, grant notification + alarm permissions when prompted
6. Add home screen widgets: long-press → Widgets → Planner (Clock/Calendar/Week)

## Technical Notes
- **No Gradle wrapper included**: CI generates it; local builds need `gradle wrapper` first
- **Seed data**: App initializes with 6 sample events (birthdays, annual, once) if storage empty
- **Widget updates**: Automatic every 30min + manual refresh when app saves events
- **Notification scheduling**: JS calls `scheduleNotifs` with pre-computed list; native code arms alarms at specified Unix timestamps
- **Jalali calendar**: Relies on Android ICU library (available API 24+), not custom algorithm
- **Theme**: Night sky aesthetic carried from web app (black bg, glass panels with glow borders)

## Differences from Web Version
- **Storage**: SharedPreferences instead of localStorage
- **Notifications**: Native AlarmManager instead of browser Notification API
- **Widgets**: New feature, not present in web version
- **Build**: Gradle + CI instead of standalone HTML file
- **No external dependencies**: Gson for JSON, standard Android libs only

## Ready to Build
Repository is initialized with git, all files committed to `main` branch. Push to GitHub and CI will produce APK automatically.

---
**Files**: 30 | **Code**: 324 lines Kotlin | **Assets**: app.html (42KB) | **APK size**: ~2–3MB estimated
