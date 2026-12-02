# MOVA

Mova is a native Android productivity app for managing tasks, moods, alarms, and focused work sessions. It is built with Java, a custom `xime.persistence.peroom` ORM layer (Room-style annotations: `@PeEntity`, `@PeDao`, `@PeQuery`, etc.), Android `LiveData`, and a hand-rolled UI system of custom "Viewport" screens and "Blur" glass-morphism components rather than standard Fragments/XML layouts for its main screens.

> **Note:** This README describes the app's target state **after** the Gamification system (XP, levels, HP, coins, rewards/shop, rank titles, streak-driven leveling) has been removed, per `plan.md`. Task tracking, mood recognition, alarms, and timers remain as plain, non-gamified productivity tools.

---

## Overview

Mova helps a user plan and complete daily tasks ("quests" in the old terminology, see Terminology Note below), track their mood over time, and manage time with alarms, a timer, and a stopwatch. The app previously wrapped all of this in an RPG-style progression layer (leveling up, HP, coins, unlockable rewards); that layer is being removed so the app functions as a straightforward task/mood/time-management tool.

## Core Features (Retained)

- **Task Management**
  - Create, edit, complete, and delete tasks with a title, description, category (Work, Fitness, Study, Personal, Creative, Mindset), a priority tier, a difficulty tag, due date, optional reminder time, and recurrence/daily-habit flags.
  - Task list view with sorting/surfacing of higher-priority tasks first.
- **Mood Tracking**
  - Mood scan flow (`MoodScanActivity`) with a pluggable mood classifier (`MoodClassifier` interface, with a `HeuristicMoodClassifier` and a `StubMoodClassifier` implementation).
  - Facial expression recognition (`manager.fer`) built on FACS Action Units recovered from ML Kit's contour mesh: `FaceGeometry` normalizes the 133 landmarks for scale, roll and head pose; `ExpressionBaseline` learns and persists the individual user's neutral face; `ActionUnits` recovers the FACS units; `TemporalDynamics` tracks eyelid dynamics (PERCLOS, blink duration), head-pose variability and gaze aversion; `FacialExpressionEngine` maps AU combinations onto the five mood states.
  - Mood recognition manager and recommendation resolver suggest actions based on detected mood.
  - Mood trend chart/viewport to visualize mood history over time.
  - Background mood-reminder worker (`MoodReminderWorker`) for periodic check-ins.
- **Alarms**
  - Alarm list/management viewport for creating and toggling scheduled alarms.
- **Timer**
  - Standalone focus-timer screen with preset durations and a task selector, for dedicated focus sessions.
- **Stopwatch**
  - Simple stopwatch viewport for open-ended time tracking.
- **Dashboard**
  - Home/dashboard viewport summarizing today's tasks, an expandable calendar (day/month/year grid), and quick actions.
- **Settings**
  - Theme management (light/dark/system via `ThemeManager`).
  - Notification and behavior preferences.
- **Auth / Onboarding**
  - Lightweight auth/onboarding flow (`AuthActivity`) and splash screen (`SplashActivity`).
- **Localization**
  - Strings translated across Arabic, German, Spanish, French, Hindi, Indonesian, Italian, Japanese, Korean, Portuguese, Russian, and Simplified Chinese.

## Removed Features (Gamification)

The following are being removed in their entirety, see `plan.md` for the file-by-file breakdown:

- XP, levels, level-up events, and rank titles (e.g. "Novice Adventurer" → "Grandmaster Sovereign").
- HP/max-HP pool tied to task completion.
- Coins currency.
- Reward/Shop system (buying unlockable rewards with coins, custom user-defined rewards).
- Streak counters and "S/A/B/C rank" task tiers tied to XP/coin payouts.
- The in-app character sheet screen (`CharacterViewport`) showing level, HP/XP bars, rank path, and stats.
- Gamified onboarding slides ("Track Goals & Level Up", "Earn Rewards & Claim Prizes").
- Gamified copy throughout the dashboard, splash loading text, and level-up celebration dialog.

## Terminology Note

Once Gamification is removed, user-facing copy should refer to **tasks** rather than **quests**, and priority tiers should be described in plain terms (e.g. "High / Medium / Low priority") rather than "S/A/B/C Rank." Internal identifiers (table names, class names) may keep their existing names where a rename is out of scope, but no XP/coin/rank *values* or UI should remain visible to the user.

## Architecture

- **Language:** Java
- **Persistence:** Custom Room-like ORM (`xime.persistence.peroom`), entities: `TaskEntity`, `UserProfileEntity` (trimmed post-removal), `MoodEntity`. `RewardEntity` and its DAO are removed.
- **UI:** Custom Viewport classes (`FrameLayout` subclasses) composed programmatically, plus custom `BlurLayout`/glass-morphism widgets, not standard XML layouts for primary screens.
- **Background work:** `WorkManager`-style `MoodReminderWorker`.
- **State/Managers:** Singleton manager classes per concern (`ThemeManager`, `MoodRecognitionManager`, `QuestSchedulerManager`, recommend renaming to a neutral name such as `TaskSchedulerManager`).

## How MOVA Uses XIME

MOVA's app module declares six XIME dependencies (`XIME.UI`, `XIME.Animation`, `XIME.Haptic`, `XIME.Graphics`, `XIME.Core`, `XIME.Persistence`). Nearly every screen is a composition of XIME components rather than stock Android widgets:

```mermaid
flowchart TB
    subgraph MOVA["MOVA app module"]
        Scenes["Scenes\nSplash, Main, Auth, MoodScan"]
        Viewports["Viewports\nDashboard, Home, Timer, Alarm"]
        Dialogs["Dialogs\nQuestEditor, pickers"]
        Data["Database\nTaskEntity, MoodEntity, DAOs"]
    end
    subgraph XIMEUI["XIME.UI"]
        Layouts["BlurLayout, HeaderMenu,\nFooterMenu, PagerLayout"]
        Views["ChartView, PictureView,\nTextView, ProgressBar"]
        Common["CheckBox, Dropdown,\nSwitch, Dialogs"]
        Utils["Window, BlurManager"]
    end
    subgraph XIMEFeel["Motion + feel"]
        Anim["XIME.Animation\nMotionCurve, LayoutMorpher"]
        Hap["XIME.Haptic\nHapticEngine, HapticRuntime"]
        Gra["XIME.Graphics\nblur shaders behind BlurLayout"]
    end
    subgraph XIMEData["XIME.Persistence"]
        Peroom["Peroom ORM\nPeEntity, PeDao, PeQuery"]
        PDB["PeroomDatabase\nMovaDatabase extends it"]
    end
    Scenes --> Layouts
    Scenes --> Anim
    Scenes --> Hap
    Viewports --> Layouts
    Viewports --> Views
    Viewports --> Anim
    Viewports --> Hap
    Dialogs --> Common
    Data --> Peroom
    Data --> PDB
    Layouts --> Gra
```

- **Scenes** extend `xime.ui.activity.Activity` and assemble XIME layouts: `HeaderMenu`/`FooterMenu` (`MainActivity`), onboarding `PagerLayout` with `MotionCurve` (`AuthActivity`), `LinearProgressBar` (`MoodScanActivity`), `BlurManager` (`SettingsFragment`).
- **Viewports** render on `BlurLayout` glass surfaces, chart mood history with `ChartView` (`DashboardViewport`, `MoodTrendViewport`), confirm actions through `HapticEngine`, and morph layouts via `LayoutMorpher`.
- **Dialogs** (`QuestEditorDialog`, date/time pickers) are built from `xime.ui.dialog` primitives plus `CheckBox`, `Dropdown`, and `Window` helpers.
- **Data** is Peroom throughout: `@PeEntity`/`@PeId` entities, `@PeDao`/`@PeQuery`/`@PeInsert`/`@PeUpdate`/`@PeDelete` DAOs, and `MovaDatabase extends PeroomDatabase` (v3, with migrations).

## Project Structure

```
android/app/src/main/java/com/xoeris/android/app/mova/
├── adapter/        # RecyclerView adapters (TaskAdapter; RewardAdapter removed)
├── database/       # Entities + DAOs (RewardEntity/RewardDao removed)
├── dialog/         # QuestEditorDialog (task editor)
├── manager/        # Singleton business-logic managers (GamificationManager removed)
├── scene/          # Activities/Fragments (Auth, Splash, Main, MoodScan, Settings)
├── viewport/       # Custom screen views (CharacterViewport, ShopViewport removed)
├── widget/         # Reusable custom views
└── worker/         # Background workers
```

## Requirements

- Android Studio (current stable)
- Gradle (wrapper included, `./gradlew`)
- Min/target SDK as defined in `android/app/build.gradle`

## Getting Started

```bash
cd android
./gradlew assembleDebug
```

Install the generated APK from `app/build/outputs/apk/debug/` onto a device or emulator.

## Contributing / Working on This Codebase

- New task-tier or priority work should avoid reintroducing numeric rewards (XP/coins) tied to completion, use plain priority/urgency instead.
- If you need engagement mechanics in the future, keep them decoupled behind a feature flag rather than woven directly into `TaskEntity`/`UserProfileEntity` and the dashboard/task-completion path, so they can be toggled independently.
- See `plan.md` for the exact removal checklist if you're auditing whether any gamification remnants remain.
