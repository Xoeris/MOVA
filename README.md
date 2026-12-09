# MOVA

MOVA is an Android app for tasks, mood tracking and time keeping. It is written in Java and built on
[XIME](../../../libraries/open-source/XIME) for its UI, animation, haptics, blur and database.

## What it does

**Tasks.** Each task has a title, description, category (Work, Fitness, Study, Personal, Creative, Mindset), priority,
difficulty, due date, optional reminder and can repeat or be marked as a daily habit. Higher-priority tasks are listed
first, and a priority task can stay on screen as an overlay.

**Mood.** A mood scan uses the front camera and MediaPipe Face Landmarker. MOVA's expression engine (`manager/fer`)
reads the 52 facial blendshapes and the 3D head pose, and follows blinking, eyelid closure, yawning and gaze over the
scan. The result is one of five moods, and MOVA suggests something to do based on it. A daily mood screen and a trend chart show the history, and
a background worker reminds the user to check in.

**Time.** Alarms, a focus timer with presets that can be tied to a task, and a stopwatch.

**Dashboard.** Today's tasks, a calendar that expands from day to month to year, and quick actions.

**Other.** Light, dark or system theme, notification settings, sign-in and account management, and translations in
Arabic, German, Spanish, French, Hindi, Indonesian, Italian, Japanese, Korean, Portuguese, Russian and Simplified
Chinese.

MOVA used to have XP, levels, HP, coins and a reward shop. All of that was removed; please don't add rewards tied to
completing tasks back in. Some internal names still say "quest" (`QuestEditorDialog`, `QuestSchedulerManager`), but
users only ever see "task".

## Using XIME

The app uses six XIME modules: `XIME.UI`, `XIME.Animation`, `XIME.Haptic`, `XIME.Graphics`, `XIME.Core` and
`XIME.Persistence`. Screens are XIME activities and fragments drawn on `BlurLayout` glass panels, charts use
`ChartView`, and the database is XIME's Peroom ORM (`MovaDatabase extends PeroomDatabase`, with `@PeEntity` and
`@PeDao` classes instead of Room).

## Building

Requires Android Studio or a JDK plus the Android SDK. Min SDK 24, target SDK 36. Gradle includes the XIME modules by relative
path (see `android/settings.gradle`), so keep the folder layout of the Programmings tree.

```bash
cd android
./gradlew assembleRelease
```

The APK ends up in `android/app/build/outputs/apk/`.

## License

MOVA is source-visible proprietary software under the [MOVA license](LICENSE.md). You can read, build and run it for your own use. Redistribution, forking and reuse of the code are not allowed without permission. Third-party components keep their own licenses.

Copyright (c) 2026 Xoeris
