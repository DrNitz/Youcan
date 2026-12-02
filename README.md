# Youcan — Offline-First Focus & Study Companion

Youcan is a calm, distraction-free study and focus Android app designed to help you build lasting study habits without accounts, tracking, or cloud sync. Everything stays on your device.

---

## Highlights

- **Hero Focus Timer**: Customizable Pomodoro intervals (Focus, Short Break, Long Break, Cycle count), quick subject chips, and session notes. Includes **Minimalist Hero Mode** (essential UI: automatically hides quotes, subject tags, and notes during active focus until tapped) and an optional **Focus Screensaver** that leaves only the clock, ambient background, and rotating quotes on screen while a session runs — tap once to bring the controls back for a few seconds.
- **Background Foreground Service**: Sticky ongoing notification with live pause/resume/stop actions, audio cues, and vibration alerts that persist even if the app UI is dismissed.
- **Floating Island Dock & Camera Notch Mode**: Optional floating overlay (`SYSTEM_ALERT_WINDOW`) supporting both freeform draggable bubble and hardware camera cutout / punch-hole Dynamic Island mode (`LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`).
- **Streaks & Consistency Heatmap**: 30-day GitHub-style study heatmap with daily top studied subject tracking, personal best records, streak freeze protections, manual session logging, and shareable streak cards.
- **Exam & Deadline Countdowns**: Milestone trackers counting down in days, hours, and minutes with configurable notification offsets (1 day, 12 hours, 2 hours, 1 hour, 15 minutes before).
- **Daily Study Plan Checklist**: Quick plan for today's tasks with a one-tap copy to tomorrow.
- **Phone Usage Awareness**: On-device screen time analytics via `UsageStatsManager` with real `UsageEvents` session-overlap intersection logic (zero fake/placeholder multipliers).
- **Interactive Glance Widgets**: Home screen widgets for timers, streaks, daily goals, countdowns, and study analytics. Includes zero-drift monotonic countdown synchronization (`SystemClock.elapsedRealtime()`), 1-tap launcher widget pinning from all primary screens (Timer, Tasks, Countdowns, Streaks, Analytics), and interactive controls (+5m extensions, phase skipping, countdown milestone cycling, task check-offs, and +30m quick study logging).
- **Material 3 Expressive (M3E) UI & Core Splash Screen**: Full Material 3 Expressive `surfaceContainer` hierarchy (`lowest`, `low`, `surfaceContainer`, `high`, `highest`), official `androidx.core:core-splashscreen` API for seamless cold launches, tactile `HapticHelper` feedback, Lucide-style iconography, and spring physics.
- **Offline Data Backup & Restore**: Built-in 100% on-device JSON export and import engine. Easily back up and restore your study history, tasks, reminders, countdowns, and mantras across devices without external servers.
- **Modern MVVM Architecture**: Pure separation of concerns with dedicated Screen ViewModels (`TimerViewModel`, `HomeViewModel`, `StreaksViewModel`, `CountdownsViewModel`, `TasksViewModel`, `UsageViewModel`, `AnalyticsViewModel`, `SettingsViewModel`), `@Immutable` domain models for Strong Skipping optimization, and decoupled navigation scaffolding.
- **Adaptive Layouts**: A slim expandable side bar that collapses to icons on compact screens and expands over the content (auto-expanded on tablets, foldables, and landscape), with edge-to-edge insets and multi-pane timer layouts.
- **Voice Assistant Integration**: Android dynamic shortcuts and `youcan://...` deep links.

---

## Technical Stack

- **Language**: Kotlin 2.3.20 (JDK 17)
- **UI Toolkit**: Jetpack Compose & Material 3 Adaptive Navigation Suite
- **Storage**: Room SQLite database with KSP code generation & DataStore Preferences
- **Widgets**: Jetpack Glance (`androidx.glance:glance-appwidget`)
- **Graphics & Motion**: Handcrafted Compose Canvas engines & Konfetti milestone celebrations
- **SDK Targets**: compileSdk 36, targetSdk 36, minSdk 26 (Android 8.0 Oreo+)

---

## Getting Started

### Prerequisites
- Android SDK (API 36)
- Android physical device or tablet (minSdk 26+) connected with USB debugging enabled.

### Build the APK
```bash
./gradlew assembleDebug
```
The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

### Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### Install on Device
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Launch
```bash
adb shell am start -n com.drnitz.youcan.debug/com.drnitz.youcan.MainActivity
```

---

## Deep Link Shortcuts
You can test voice shortcuts and intents directly using `adb`:
- **Start focus session**: `adb shell am start -a android.intent.action.VIEW -d "youcan://timer/start?minutes=25&subject=Math"`
- **Pause timer**: `adb shell am start -a android.intent.action.VIEW -d "youcan://timer/pause"`
- **Resume timer**: `adb shell am start -a android.intent.action.VIEW -d "youcan://timer/resume"`
- **Open analytics**: `adb shell am start -a android.intent.action.VIEW -d "youcan://stats"`
- **Add reminder**: `adb shell am start -a android.intent.action.VIEW -d "youcan://reminder/add"`
- **Add countdown**: `adb shell am start -a android.intent.action.VIEW -d "youcan://countdown/add"`

---

## Privacy
Youcan includes no ad or behavioral tracking SDKs. Focus sessions, tasks, reminders, and app usage statistics are stored locally on your device. Internet access is used only for optional on-device downloads (such as offline Whisper voice models, ONNX mascot models, and live video wallpaper presets) and upcoming admin features.
