# MOVA

MOVA is an Android app for tasks, mood tracking and time keeping, written in Java and built on
[XIME](../../../libraries/open-source/XIME) for its UI, animation, haptics, blur and database. It started as an
undergraduate design thesis, "Perancangan Aplikasi Mood Face Recognition pada Individu ADHD dengan Prokrastinasi"
(Designing a Mood Face Recognition Application for Procrastinating Individuals with ADHD), and this repository holds the
working Android implementation of that design.

## Educational purpose and limits

MOVA is an academic thesis project, shared so people can read it, learn from it and audit it. Please read these limits
before using or discussing it.

- It is not a medical device and it has not been clinically validated. It does not diagnose, screen for, treat or
  monitor ADHD, depression, anxiety or any other condition, and nothing it shows should be read as a clinical result.
- The mood it reports is a guess made from facial movement in a few seconds of video. Facial movement is a weak and
  culture-dependent signal for inner emotion (Barrett et al., 2019), so the guess can simply be wrong. Treat it as a
  prompt to notice how you feel, not as a fact about you.
- Do not use it for safety-critical decisions. The psychiatrist interviewed for the thesis specifically warned that
  fatigue detection can fail in heavy or high-risk work such as driving or flying.
- It is not a replacement for a doctor, psychologist or therapist. The thesis frames the mood scan as a simple
  self-awareness aid that should sit next to professional care, not instead of it.
- The thesis tested the design with 30 respondents in a classroom-style trial. That is a usability check of a prototype,
  not evidence that the app reduces procrastination.

If you are struggling with ADHD, procrastination or your mood, please talk to a qualified professional.

## Research background

Attention-Deficit/Hyperactivity Disorder (ADHD) is a neurodevelopmental condition marked by difficulty sustaining
attention, restlessness and acting without thinking (American Psychiatric Association, 2022). The thesis cites global
prevalence of roughly 5 to 7 percent in children and 2.5 to 4 percent in adults (Song et al., 2021), and about 60 to 70
percent of people keeping symptoms into adulthood (Faraone et al., 2021; Song et al., 2021).

The design rests on a few ideas from the thesis literature review.

Executive function. Barkley (2021) treats ADHD less as a problem of paying attention and more as a deficit in
self-regulation and executive function (EFDD), which makes it hard to turn an intention into an action even when the
person wants to start. The psychiatrist interviewed for the thesis described working memory as the bottleneck: long or
tangled instructions are hard to hold and connect, so a task feels like a pile of unrelated pieces.

Procrastination as irrational delay. Steel and Klingsieck (2016) define procrastination as voluntarily delaying a planned
action while expecting to be worse off for it. Svartdal and Steel (2017) report that people with ADHD delay more than
others.

Temporal Motivation Theory (TMT). TMT expresses motivation as a function of Expectancy, Value, Impulsiveness and Delay
(Steel & Klingsieck, 2016). With high impulsiveness and time blindness making the delay feel very far away, motivation
stays low until the deadline is close (Netzer Turgeman & Pollak, 2023). The student interviewed said three days and
seven weeks feel about the same to them, which is the pattern TMT predicts.

Procrastination as mood repair. Sirois and Pychyl (2016) describe procrastination as a short-term way to feel better by
avoiding a task that provokes anxiety, boredom or overwhelm. Bodalski et al. (2023) found that emotion dysregulation
and low self-esteem link ADHD symptom severity to chronic delay, and Netzer Turgeman and Pollak (2023, 2025) describe
"ADHD paralysis", wanting to start but being unable to take the first step because the task feels threatening. The
psychologist interviewed described the same loop: low self-efficacy makes a task feel like a threat, shame and anxiety
follow, avoidance brings brief relief, and the pile of undone work lowers self-efficacy further.

The gap the thesis names. The author found no educational or productivity media that approached ADHD and procrastination
through emotion awareness, and most existing material was long text. The proposed novelty is to combine an on-device
facial expression reader with TMT-informed task support. Existing campaigns were reviewed (ADHD Awareness Month and
Procrastination Awareness Week) and judged good at awareness and community but not personal, ongoing or responsive to how
the user feels at that moment.

Why no gamification. The thesis argues that points, streaks and leaderboards can backfire for people with ADHD
(Netzer Turgeman & Pollak, 2023; Westwood et al., 2023), and both the student and the psychologist were wary of streaks
that punish a missed day. MOVA therefore replaces them with micro-tasking, adaptive support that follows mood, and
cognitive reframing, with no points to lose, no streak to break and no ranking. This is why the code has no reward system
and why you should not add one back.

## Method

The work is a qualitative, user-centered design study following the five stages of design thinking (Dam & Siang, 2021):
empathize, define, ideate, prototype and test. The thesis chose it because the target users perceive time and emotion
differently from the author, the problem needs medical, psychological and lived views together, and the process can be
repeated when testing shows problems. A human-centered approach for health products and neurodevelopmental users is
supported by Göttgens and Oertelt-Prigione (2021).

Target group. University and senior-high-school graduates aged 18 to 22 who have ADHD symptoms or a diagnosis, based in
Tangerang and the wider Jabodetabek area, from socioeconomic class A. The thesis explains the class limit by the
camera and processing needs of the scan, which assume a reasonably capable smartphone. That is a design scope, not a
statement about who deserves support.

Empathize. Three semi-structured online interviews were held in September 2026.

- A psychiatrist (Zoom, 12 September 2026) on how ADHD works in the brain, dopamine, non-drug support and risks of
  self-help apps.
- A university student with ADHD (Google Meet, 4 September 2026) on delaying work, time blindness and why earlier
  productivity apps were dropped.
- An adult clinical psychologist (Zoom, 11 September 2026) on emotion regulation, self-efficacy, cognitive load and tone.

Define. A persona (a 21-year-old student who is always late and has abandoned every to-do app except a calendar that
notifies on its own), and a five-stage user journey: struggling to start, opening the app, scanning the face, getting
advice, doing the task. The thesis notes that the journey's emotional curve is a design assumption and was not tested
with users.

Ideate. A mind map gave three keywords, Empathetic, Calm and Empowering, and the big idea "Begin where you are". The
five core ideas were mood face recognition, task breakdown based on chunking, mood-based task adjustment, an inviting
non-judging tone, and no gamification.

Prototype. User flow, information architecture, low and high fidelity screens for 14 pages in light and dark mode,
phone and tablet layouts, onboarding illustrations, an icon set, and two small secondary media pieces (an acrylic
stand and stickers).

Test. A Prototype Day on 6, 16 and 17 November 2026 with 30 respondents, a 23-statement questionnaire on a 1 to 6 scale
and two open questions.

## What the interviews said

The thesis turned the interviews into design rules.

- Breaking a task into small pieces lowers the load on working memory and gives small rewards that help keep momentum
  and ease anxiety. Mood logging should stay simple, for example a light daily reminder instead of long journaling, and
  there should be no punishment systems or pop-up ads.
- People with ADHD struggle to filter visual noise, so avoid flashing lights, very bright or high-contrast colors, dense
  patterns, moving backgrounds and fast scrolling.
- Each screen should have one clear purpose with a visible "step x of y", consistent markers and button positions,
  immediate feedback, and wording that invites instead of commands.
- A facial reading can be more objective than self-assessment, which is subjective and easy to deny, but it should be a
  first-pass aid next to professional care.
- Notifications that appear on their own (the way a calendar does) work better than apps that must be opened first,
  because opening a to-do app often ends in social media.

## What the prototype test found

On a 1 to 6 scale every statement averaged above 4.6. The best scores were layout and consistency (5.40, with 90.0
percent rating it 5 or 6), font size and type (5.40) and color choice (5.33). Navigation averaged 5.17, the daily mood
view 5.07 and understanding the facial result 5.23. The lowest were 2D illustration and icons (4.67), how familiar the
emotion choices felt and the explanatory text (4.83 each), and comfort with the front camera (4.87).

Only 20 of 30 respondents (66.7 percent) said they were comfortable using the front camera for mood detection, 7 were
neutral and 3 were not. Comfort with the camera went together with how useful people found the mood history. 19 of 30
named the face scan as the most interesting part. The most frequent complaints were a flat look, camera lag and slow
loading during the scan, too many taps, and a wish for coach marks for new users.

Revisions made after the test were six illustrated onboarding pages instead of three abstract ones, a single combined
welcome and sign-in page that includes a guest option, a Daily Mood page with a mood ring and history, mood icons on the
five-day forecast, and a clearer monthly calendar on the Tasks page. The thesis lists camera performance as still open.
Proposed next steps are a faster scanner, clearer illustration and icons, fewer taps, coach marks and a richer set of
daily emotion choices.

The survey is small, self-reported and run on a prototype, and the author states that credibility (trust in the
on-device privacy claim) still needed strengthening.

## What it does

Tasks. Each task has a title, description, category (Work, Fitness, Study, Personal, Creative, Mindset), priority,
difficulty, due date and optional reminder, and can repeat or be a daily habit. Higher-priority tasks are listed first,
and a priority task can stay on screen as an overlay.

Mood. A mood scan uses the front camera. The result is one of five moods, EXCITED_HAPPY, IRRITATED_FRUSTRATED,
TIRED_SLEEPY, ANXIOUS_OVERWHELMED or NEUTRAL, with a confidence value, and MOVA suggests something to do based on it. A
daily mood screen and a trend chart show the history, and a background worker reminds the user to check in.

Time. Alarms, a focus timer with presets that can be tied to a task, and a stopwatch.

Dashboard. Today's tasks, a calendar that expands from day to month to year, and quick actions.

Other. Light, dark or system theme, notification settings, sign-in with guest use, account management, and translations in
Arabic, German, Spanish, French, Hindi, Indonesian, Italian, Japanese, Korean, Portuguese, Russian and Simplified
Chinese.

MOVA used to have XP, levels, HP, coins and a reward shop. All of that was removed to match the thesis's non-gamified
approach; please don't add rewards tied to completing tasks back in. Some internal names still say "quest"
(`QuestEditorDialog`, `QuestSchedulerManager`), but users only ever see "task".

## How the mood scan works

The expression engine lives in `manager/fer` and `manager/MoodScanSession.java`. Two readers run on the same camera
frames and their outputs are fused.

1. Facial geometry. MediaPipe Face Landmarker (video mode) returns 478 3D landmarks, 52 blendshape coefficients and a
   head pose matrix. `FacialExpressionEngine` turns the blendshapes into a five-way mood distribution using rules that
   follow the Facial Action Coding System idea of Ekman and Rosenberg (2020), for example brow lowering and nose
   wrinkling for irritation, inner brow raise and wide eyes for anxiety, and a smile with cheek raise for a genuine
   smile. For tiredness it also tracks eyelid closure over a rolling window of up to 180 samples, counting blinks, slow
   closures, total closure time, yawning, head droop, gaze off-screen and restlessness. Frames where the head is turned
   too far (yaw, pitch or roll) get a lower quality score and less weight.
2. Learned expression network. `LearnedEmotionModel` runs an EfficientNet-B0 multi-task network
   (`enet_b0_8_va_mtl.onnx`, from the HSEmotion / EmotiEffLib family) through ONNX Runtime on a roll-aligned 224 by 224
   RGB face crop, on every second valid frame and off the camera thread. It outputs eight emotion logits plus continuous
   valence and arousal. A small negative bias on the neutral logit is applied because live front-camera faces tend to be
   subtler than the posed faces such models are trained on, and low arousal helps recognise tiredness.

`HeuristicMoodClassifier.blend` combines the two distributions, giving the network a weight of 0.62 for most moods. For
the tired mood the blendshape side keeps 0.50, or 0.68 once the drowsiness score passes 0.30, because eyelid dynamics are
something a single-frame network cannot see. A scan collects up to 36 valid frames, needs at least 10, runs for at least
2.8 seconds so blinks can register, and stops at 8.5 seconds with whatever evidence it has. Each frame is weighted by its
quality and expression certainty, and the final confidence also reflects the margin over the runner-up and how often
the two readers agreed.

`MoodRecommendationResolver` maps the mood to a message and an action on the task list. For example, a happy mood
surfaces the highest-priority tasks first, irritation shows a single low-effort task, anxiety shows only the top
priority, and tiredness suggests a short warm-up. The wording follows the thesis's calm, non-judging tone.

### Where the thesis and the code differ

- The thesis names Google ML Kit Face Detection (head pose, eye-open and smile probability) as the on-device engine.
  The implementation uses MediaPipe Face Landmarker and the ONNX EfficientNet-B0 model above instead. The goals are the
  same, fully on-device reading, and the thesis cites Savchenko (2023) for efficient EfficientNet-based expression
  recognition on mobile hardware.
- The thesis describes splitting tasks into 2 to 5 minute steps matched to mood. The code does not split tasks. Mood
  only filters and reorders the existing task list as described above.
- The thesis specifies Product Sans and Inter, primary yellow #FFDE00 and secondary green #B4CD27. This repository does
  not ship those fonts or confirm those exact color values in its resources, so treat the thesis as the design source
  and the code as the current implementation.
- The thesis calls the five moods anxious, calm, happy, annoyed and tired. The code uses the five labels listed above.

## Architecture and flows

The diagrams below are drawn from the code in `Android/app/src/main/java/com/xoeris/android/app/mova`, not from the thesis.
Where the two differ, see the section above.

### Architecture

```mermaid
flowchart TB
    subgraph UI["Screens (XIME.UI, BlurLayout glass panels)"]
        Splash["SplashActivity"]
        Onb["XoerisOnboardingActivity (from XIME)"]
        Scan["MoodScanActivity"]
        Main["MainActivity with footer tabs"]
        Acc["AccountManagementActivity"]
        Home["HomeView and DashboardView"]
        Tasks["TaskManagementFragment"]
        DMood["DailyMoodFragment"]
        Trend["MoodTrendView"]
        Set["SettingsView"]
        Timer["Timer, Alarm and Stopwatch"]
    end

    subgraph Mood["Mood engine (manager)"]
        Session["MoodScanSession"]
        Heur["HeuristicMoodClassifier"]
        FER["FacialExpressionEngine"]
        Learned["LearnedEmotionModel"]
        Resolver["MoodRecommendationResolver"]
        Manager["MoodRecognitionManager"]
    end

    subgraph Ext["On-device runtimes"]
        MP["MediaPipe Face Landmarker"]
        ORT["ONNX Runtime with enet_b0_8_va_mtl.onnx"]
        Cam["CameraX front camera"]
    end

    subgraph Data["Persistence (XIME.Persistence, Peroom)"]
        DB[("MovaDatabase v3")]
        TaskT["tasks table"]
        MoodT["moods table"]
    end

    subgraph Bg["Background"]
        Work["MoodReminderWorker via WorkManager"]
        Sched["QuestSchedulerManager and AlarmManager"]
        Overlay["PriorityTaskOverlayService"]
    end

    Api["MovaApi: account calls over HTTP"]

    Splash --> Onb --> Scan --> Main
    Main --> Home
    Main --> Tasks
    Main --> DMood
    Main --> Trend
    Main --> Set
    Main --> Acc
    Home --> Timer
    Cam --> Session
    Scan --> Session
    Session --> Heur
    Heur --> FER
    FER --> MP
    Session --> Learned
    Learned --> ORT
    Session --> Resolver
    Scan --> Manager
    Manager --> MoodT
    DB --- TaskT
    DB --- MoodT
    Tasks --> TaskT
    Home --> TaskT
    Home -. "latest mood filter" .-> MoodT
    Trend --> MoodT
    Set --> Work
    Work -. "notification opens" .-> Scan
    Tasks --> Sched
    Sched --> Overlay
    Acc --> Api
```

### App launch and navigation

```mermaid
flowchart TD
    A([App starts]) --> B["SplashActivity: 1.2 s progress animation"]
    B --> C{"Camera and, on Android 13+, notification permission granted?"}
    C -- yes --> E
    C -- no --> D["Ask for permissions"]
    D --> D2{"All granted?"}
    D2 -- yes --> E
    D2 -- no --> D3["Dialog: Try Again or Exit"]
    D3 -- "Try Again" --> C
    D3 -- Exit --> X([App closes])
    E["XoerisOnboardingActivity: onboarding and shared login, guest use allowed"] --> F["MoodScanActivity"]
    F --> G{"Camera works?"}
    G -- "no camera or denied" --> H["Toast, continue to MainActivity"]
    G -- yes --> I["Mood scan"]
    I --> J["Result overlay, Proceed or Try Another Way"]
    J --> H
    H --> K["MainActivity opens on the Home tab"]
    K --> T{"Footer tab"}
    T --> T1["Home: dashboard and today's tasks"]
    T --> T2["Task Management"]
    T --> T3["Daily Mood"]
    T --> T4["Mood Trend"]
    T --> T5["Settings"]
    K --> P["Profile icon: AccountManagementActivity"]
```

### Mood scan pipeline

```mermaid
flowchart TD
    CAM["CameraX ImageAnalysis, front camera, 640 x 480, keep only latest frame"] --> BMP["ImageProxy to bitmap, rotate upright, close proxy"]
    BMP --> LM["MediaPipe detectForVideo with a strictly increasing timestamp"]
    LM --> FACE{"Face found?"}
    FACE -- no --> NF["onNoFaceDetected, show hint"]
    NF --> TO{"At least 8.5 s elapsed?"}
    TO -- yes --> FIN
    TO -- no --> CAM
    FACE -- yes --> SUB{"Every 2nd valid frame and model loaded?"}
    SUB -- yes --> CROP["Roll-aligned face crop, 224 x 224 RGB"]
    CROP --> NET["EfficientNet-B0 on a single inference thread: 8 emotion logits plus valence and arousal"]
    NET --> LAST["Keep latest prediction"]
    SUB -- no --> BS
    FACE --> BS["FacialExpressionEngine: 52 blendshapes, head pose, eyelid, yawn and gaze history"]
    BS --> BSD["Blendshape mood distribution, pose quality"]
    BSD --> FUSE{"Network reading younger than 1 s?"}
    LAST --> FUSE
    FUSE -- yes --> BLEND["blend: 0.62 network weight, tired uses 0.50 or 0.68 blendshape weight"]
    FUSE -- no --> ONLY["Blendshape distribution only"]
    BLEND --> ACC
    ONLY --> ACC["Accumulate weighted by quality and certainty, count winner per frame"]
    ACC --> RDY{"36 valid frames, at least 2.8 s and temporal window warm, or 8.5 s with at least 10 frames?"}
    RDY -- no --> CAM
    RDY -- yes --> FIN["Build final result"]
    FIN --> ENOUGH{"At least 10 valid frames?"}
    ENOUGH -- no --> NEU["NEUTRAL with confidence 0.5"]
    ENOUGH -- yes --> CONF["Winner, confidence from margin, agreement and reader agreement, clamped to 0.52 to 0.96"]
    NEU --> RES
    CONF --> RES["MoodRecommendationResolver"]
    RES --> SAVE["MoodRecognitionManager.saveResult to the moods table"]
    SAVE --> SHOW["Result overlay on MoodScanActivity"]
```

### From a mood to the task list

```mermaid
flowchart TD
    M["moods table: latest row"] --> H["HomeView observes getLatestMood"]
    H --> CARD["Update mood card"]
    H --> POP["Show recommendation popup once per timestamp"]
    H --> F["DashboardView.applyMoodFilter"]
    F --> ACT{"recommendedAction"}
    ACT -- SORT_HIGHEST_EFFORT --> S1["Sort the day's tasks with HIGH priority first"]
    ACT -- SINGLE_MICRO_TASK --> S2["Keep one LOW priority task, else the first task"]
    ACT -- SINGLE_TOP_PRIORITY --> S3["Keep only the first task of the list"]
    ACT -- "WARMUP_CARD or NO_CHANGE" --> S4["List is not changed"]
    S1 --> OUT["Rendered day timeline and task card"]
    S2 --> OUT
    S3 --> OUT
    S4 --> OUT
```

| Mood label | Action type | Effect on the list |
| --- | --- | --- |
| EXCITED_HAPPY | SORT_HIGHEST_EFFORT | HIGH priority tasks first |
| IRRITATED_FRUSTRATED | SINGLE_MICRO_TASK | One low-priority task |
| TIRED_SLEEPY | WARMUP_CARD | Message about a short warm-up, list not changed |
| ANXIOUS_OVERWHELMED | SINGLE_TOP_PRIORITY | Only the top task |
| NEUTRAL | NO_CHANGE | None |

### Task reminders and the priority overlay

```mermaid
flowchart TD
    S["Task saved with a reminder time"] --> SCH["QuestSchedulerManager.scheduleQuestReminder"]
    SCH --> PAST{"Reminder time already passed?"}
    PAST -- "more than a minute ago" --> CANCEL["Cancel the alarm"]
    PAST -- "within the minute" --> NOW["Fire in 250 ms"]
    PAST -- no --> EX["setExactAndAllowWhileIdle, falls back to inexact if exact alarms are denied"]
    NOW --> EX
    EX --> R["QuestAlarmReceiver fires"]
    R --> PR{"Priority HIGH?"}
    PR -- no --> NOTIF["Notification, channel Quest Reminders"]
    PR -- yes --> APP{"MainActivity in front?"}
    APP -- yes --> DLG["In-app broadcast opens an alert dialog"]
    APP -- no --> CAN{"Overlay permission granted?"}
    CAN -- yes --> OVL["PriorityTaskOverlayService full-screen prompt"]
    CAN -- no --> NOTIF2["Notification only, channel High Priority Tasks"]
    DLG --> NOTIF2
    OVL --> NOTIF2
    OVL --> ACTN{"User action"}
    ACTN -- "Mark complete" --> DONE["Task completed, reminders cancelled"]
    ACTN -- "Dismiss after countdown" --> FU["Schedule follow-up reminder by the task's remind-every option"]
    FU --> R
```

### Mood check-in reminders

```mermaid
sequenceDiagram
    actor U as User
    participant S as Settings
    participant W as WorkManager
    participant R as MoodReminderWorker
    participant N as Notification
    participant Sc as MoodScanActivity
    U->>S: Choose mood reminder interval
    alt None
        S->>W: cancelUniqueWork
    else Hourly or Daily
        S->>W: enqueueUniquePeriodicWork, 1 h or 24 h, policy UPDATE
    end
    W->>R: doWork
    R->>N: "Mood Scan Reminder" on channel mood_scan_channel
    U->>N: Tap
    N->>Sc: Open scan, clear task stack
    Sc->>Sc: Run scan and save result
```

### Sign-in and account calls

`MovaApi` sends account fields to `/api/database1/*` (login, request-otp, update-profile, Google and GitHub login, sync). Face data is never part of these calls.

```mermaid
sequenceDiagram
    actor U as User
    participant App as MOVA
    participant Api as Account API
    U->>App: Open Account screen
    alt Password account
        U->>App: Change name, email or password
        App->>Api: request-otp with the current email
        Api-->>U: One-time code by email
        U->>App: Enter code
        App->>Api: update-profile with code and new fields
        Api-->>App: Result
    else Google account
        Note over App: Email and sign-in are managed by Google, only the display name can change
        U->>App: Update display name
    end
    U->>App: Log out
    App->>App: Google sign-out, XIME clearAccess, back to the login screen with the back stack cleared
```

### User flows

**First run.** Splash, grant camera and notification permission, onboarding and login (guest use is possible), first mood scan, result overlay, Home.

**Checking in on a mood.** Open the reminder notification or start the app, hold still in the frame for about three seconds, read the message, tap Proceed, and see the task list reshaped on Home. Daily Mood shows the day's reading and Mood Trend shows the last five days.

**Planning a task.** Open Task Management or tap a day on the dashboard calendar, fill the task editor with title, category, priority, difficulty, due date and reminder, save. The alarm is scheduled at the same moment. Completing the task from the list or from the overlay cancels its reminder.

**Focusing.** Open the timer, pick a preset duration, optionally attach one of the open tasks, and start. Alarms and the stopwatch sit beside it.

## Privacy

The thesis makes on-device processing a design requirement so that face data stays on the phone and the scan works
without internet. In this code the face landmarker and the emotion network both run locally, camera frames are
converted to bitmaps for inference and are not written to storage, and the mood database stores only a timestamp, the
mood label, a confidence value and the suggested action with its message. The account and sign-in calls in
`api/MovaApi.java` send account fields only, never images or landmarks.

Be aware of what the app does around the scan. It requests the camera, notification and overlay permissions and has the
INTERNET permission for sign-in, and the build includes the Firebase Analytics SDK and Google Sign-In. Only the scan
path is local, so the app as a whole is not an offline tool. If you build it yourself, review these for your own
setting.

## Using XIME

The app uses six XIME modules: `XIME.UI`, `XIME.Animation`, `XIME.Haptic`, `XIME.Graphics`, `XIME.Core` and
`XIME.Persistence`. Screens are XIME activities and fragments drawn on `BlurLayout` glass panels, charts use
`ChartView`, and the database is XIME's Peroom ORM (`MovaDatabase extends PeroomDatabase`, with `@PeEntity` and
`@PeDao` classes instead of Room). The glass look, collapsing titles and spring motion follow the Xiaomi HyperOS
reference studied in the thesis, used sparingly so the interface stays low in distraction.

## Building

Requires Android Studio or a JDK plus the Android SDK. Min SDK 24, target SDK 36. Gradle includes the XIME modules by
relative path (see `Android/settings.gradle`), so keep the folder layout of the Programmings tree.

```bash
cd Android
./gradlew assembleRelease
```

The APK ends up in `Android/app/build/outputs/apk/`.

## Credits

Thesis author and developer: Marcell Oemar Fharis Hasibuan, Program Studi Desain Komunikasi Visual, Fakultas Seni dan
Desain, Universitas Multimedia Nusantara, Tangerang, 2026.

Academic supervision: Jupiter Natanael, S.Ds., M.M. (first advisor). Fonita Theresia Yoliando, S.Ds., M.A. (examiner and
head of the Visual Communication Design program). The thesis also thanks the rector and the dean of the faculty.

Interviewees acknowledged in the thesis: dr. Dwi Ayu Anggraeni Sukma, Sp.KJ (psychiatrist), Indri Savitri, M.Psi.
(clinical psychologist), a student with ADHD, and the 30 Prototype Day respondents. They contributed to the research and
did not review, approve or endorse this app.

Models and data.

- MediaPipe Face Landmarker, from Google MediaPipe Tasks Vision 0.10.26.1 (`face_landmarker.task`).
- `enet_b0_8_va_mtl.onnx`, an EfficientNet-B0 multi-task emotion, valence and arousal model from the HSEmotion /
  EmotiEffLib project by Andrey Savchenko, trained on the AffectNet dataset according to the model notes in the code. Its
  own license and the AffectNet terms apply to it.
- ONNX Runtime for Android 1.22.0.

Libraries. XIME, AndroidX (AppCompat, Navigation, Fragment, Activity, RecyclerView, Preference, Lifecycle, Work,
Startup, Core SplashScreen, CameraX 1.4.1), Material Components, Firebase (Analytics, via the BoM) and Google Play
Services Auth, Glide, Lottie, FastAdapter, RxJava 3 and RxAndroid, Kotlin Coroutines, Gson, and the Gradle and Android
Gradle Plugin toolchain. Their versions are in `Android/gradle/libs.versions.toml` and `Android/app/build.gradle`.

Design references named in the thesis: Material Design (grid and type scale), Xiaomi HyperOS, the ADHD Awareness Month
campaign, Procrastination Awareness Week, and Dribbble app references. Illustrations, logo and icons were made for the
thesis by its author.

The thesis includes a declaration on the use of AI assistance and attaches the prompts in an appendix. See the thesis
itself for what was used and for what.

## References

The list below is the reference list of the thesis (Daftar Pustaka), in its own order and wording.

American Psychiatric Association. (2022). Diagnostic and statistical manual of mental disorders (5th ed., text rev.;
DSM-5-TR). American Psychiatric Association Publishing. https://doi.org/10.1176/appi.books.9780890425787

Andikaputra, A. M. A., & Ardelia, V. (2026). Pengaruh problematic internet use terhadap academic procrastination pada
mahasiswa. Character: Jurnal Penelitian Psikologi, 13(1), 158-170. https://doi.org/10.26740/cjpp.v13n01.p158-170

Android Developers. (2024). Schedule alarms, AlarmManager. Google Developers.
https://developer.android.com/develop/background-work/services/alarms/schedule

Bachtiar, A. M., Wijaya, R., & Kurniawan, D. (2020). Analisis kebutuhan aplikasi pengingat tugas untuk mahasiswa dengan
gejala ADHD di Indonesia. Jurnal Psikologi Terapan Indonesia, 8(2), 45-58.

Barker, T., & Alper, M. (2024). Non-gamified micro-tasking for neurodevelopemental digital productivity: Designing calm
cognitive scaffolding. Journal of Human-Computer Interaction Studies, 18(2), 114-129.

Barkley, R. A. (2021). Taking charge of adult ADHD: Proven strategies to succeed at work, at home, and in relationships
(2nd ed.). Guilford Press.

Barrett, L. F., Adolphs, R., Marsella, S., Martinez, A. M., & Pollak, S. D. (2019). Emotional expressions reconsidered:
Challenges to inferring emotion from human facial movements. Psychological Science in the Public Interest, 20(1), 1-68.
https://doi.org/10.1177/1529100619832930

Bodalski, E. A., Flory, K., Canu, W. H., Willcutt, E. G., & Hartung, C. M. (2023). ADHD symptoms and procrastination in
college students: The roles of emotion dysregulation and self-esteem. Journal of Psychopathology and Behavioral
Assessment, 45(1), 48-58. https://doi.org/10.1007/s10862-022-09996-2

Cortese, S., Solmi, M., Michelini, G., & Coghill, D. (2023). Candidate diagnostic biomarkers for neurodevelopmental
disorders in children and adolescents: A systematic review. World Psychiatry, 22(1), 129-149.

Ekman, P., & Rosenberg, E. L. (Eds.). (2020). What the face reveals: Basic and applied studies of spontaneous expression
using the Facial Action Coding System (FACS) (3rd ed.). Oxford University Press.

Faraone, S. V., Banaschewski, T., Coghill, D., Zheng, Y., Biederman, J., Bellgrove, M. A., Newcorn, J. H., et al. (2021).
The World Federation of ADHD international consensus statement: 208 evidence-based conclusions about the disorder.
Neuroscience & Biobehavioral Reviews, 128, 789-818. https://doi.org/10.1016/j.neubiorev.2021.01.022

Golombisky, K., & Hagen, R. (2017). White space is not your enemy: A beginner's guide to communicating visually through
graphic, web & multimedia design (3rd ed.). CRC Press.

Google Developers. (2024). ML Kit: Face detection on Android. Google.
https://developers.google.com/ml-kit/vision/face-detection/android

Göttgens, I., & Oertelt-Prigione, S. (2021). The application of human-centered design approaches in health research and
innovation: A narrative review of current practices. JMIR mHealth and uHealth, 9(12), e28102.
https://doi.org/10.2196/28102

Hanus, M. D., & Fox, J. (2015). Assessing the effects of gamification in the classroom: A longitudinal study on intrinsic
motivation, social comparison, satisfaction, effort, and academic performance. Computers & Education, 80, 152-161.
https://doi.org/10.1016/j.compedu.2014.08.019

Jochmann, A., Gusy, B., Lesener, T., & Wolter, C. (2024). Procrastination, depression and anxiety symptoms in university
students: A three-wave longitudinal study on the mediating role of perceived stress. BMC Psychology, 12, Article 275.
https://doi.org/10.1186/s40359-024-01761-2

Johnson, J. (2021). Designing with the mind in mind: Simple guide to understanding user interface design guidelines (3rd
ed.). Morgan Kaufmann.

Kalbach, J. (2020). Mapping experiences: A complete guide to creating value through journeys, blueprints, and diagrams
(2nd ed.). O'Reilly Media.

Kementerian Kesehatan RI. (2023). Pedoman nasional pelayanan kedokteran tata laksana attention deficit hyperactivity
disorder (ADHD). Kementerian Kesehatan Republik Indonesia.

Kofler, M. J., Singh, L. J., Soto, E. F., Chan, E. S., Miller, C. E., Harmon, S. L., & Spiegel, J. A. (2020). Working
memory and short-term memory deficits in ADHD: A bifactor modeling approach. Neuropsychology, 34(6), 686-698.
https://doi.org/10.1037/neu0000641

Kominfo, & Katadata Insight Center. (2022). Indeks literasi digital Indonesia 2022: Status ekonomi-sosial dan adopsi
teknologi. Kementerian Komunikasi dan Informatika Republik Indonesia.

Kooij, J. J. S., Bijlenga, D., Salerno, L., Jaeschke, R., Bitter, I., Balazs, J., et al. (2019). Updated European
Consensus Statement on diagnosis and treatment of adult ADHD. European Psychiatry, 56, 14-34.
https://doi.org/10.1016/j.eurpsy.2018.11.001

Li, S., & Deng, W. (2020). Deep facial expression recognition: A survey. IEEE Transactions on Affective Computing, 13(3),
1195-1215. https://doi.org/10.1109/TAFFC.2020.2981446

Martz, E., Weiner, L., & Weibel, S. (2023). Identifying different patterns of emotion dysregulation in adult ADHD.
Borderline Personality Disorder and Emotion Dysregulation, 10(1), 1-13. https://doi.org/10.1186/s40479-023-00235-y

Nasution, S. (2023). Metode penelitian kualitatif: Dasar-dasar dan aplikasinya dalam penelitian desain (Rev. ed.). Bumi
Aksara.

Netzer Turgeman, R., & Pollak, Y. (2023). Using the Temporal Motivation Theory to explain the relation between ADHD and
procrastination. Australian Psychologist, 58(6), 448-456. https://doi.org/10.1080/00050067.2023.2218540

Netzer Turgeman, R., & Pollak, Y. (2025). Adult ADHD-related poor quality of life: Investigating the role of
procrastination. Scandinavian Journal of Psychology, 66(5), 729-737. https://doi.org/10.1111/sjop.13117

Phillips, B., Stewart, C., & Marsicano, K. (2021). Android programming: The Big Nerd Ranch guide (4th ed.). Big Nerd
Ranch.

Rahman, A., Prasetyo, B., & Wulandari, S. (2024). Metode wawancara semi-terstruktur dalam penelitian desain berbasis
user: Panduan praktis. Jurnal Metodologi Penelitian Desain, 6(1), 12-24.

Saltz, I. (2019). Typography essentials: 100 design principles for working with type (Revised ed.). Rockport Publishers.

Savchenko, A. (2023). Facial expression recognition with adaptive frame rate based on multiple testing correction.
Proceedings of the 40th International Conference on Machine Learning (ICML 2023), PMLR 202, 30119-30129.

Sirois, F. M., & Pychyl, T. A. (Eds.). (2016). Procrastination, health, and well-being. Academic Press.

Smyth, N. (2020). Android Studio 4.0 development essentials, Java edition. Payload Media.

Song, P., Zha, M., Yang, Q., Zhang, Y., Li, X., & Rudan, I. (2021). The prevalence of adult attention-deficit
hyperactivity disorder: A global systematic review and meta-analysis. Journal of Global Health, 11, 04009.
https://doi.org/10.7189/jogh.11.04009

Steel, P., & Klingsieck, K. B. (2016). Academic procrastination: Psychological antecedents revisited. Australian
Psychologist, 51(1), 36-46. https://doi.org/10.1111/ap.12173

Stone, T. L., Adams, S., & Morioka, N. (2021). Color design workbook: A real world guide to using color in graphic design
(2nd ed.). Rockport Publishers.

Svartdal, F., & Steel, P. (2017). Irrational delay revisited: Examining five procrastination scales in a global sample.
Frontiers in Psychology, 8, 1927. https://doi.org/10.3389/fpsyg.2017.01927

Sweller, J., van Merrienboer, J. J., & Paas, F. (2019). Cognitive architecture and instructional design: 20 years later.
Educational Psychology Review, 31(2), 261-292. https://doi.org/10.1007/s10648-019-09465-5

Tidwell, J. (2020). Designing interfaces: Patterns for effective interaction design (3rd ed.). O'Reilly Media.

Weinschenk, S. (2020). 100 things every designer needs to know about people (2nd ed.). New Riders.

Westwood, S. J., Parlatini, V., Rubia, K., Cortese, S., & Sonuga-Barke, E. J. S. (2023). Computerized cognitive training
in attention-deficit/hyperactivity disorder (ADHD): A meta-analysis of randomized controlled trials with blinded and
objective outcomes. Molecular Psychiatry, 28(4), 1402-1414. https://doi.org/10.1038/s41380-023-02000-7

Yablonski, J. (2020). Laws of UX: Using psychology to design better products & services. O'Reilly Media.

Also cited in the body of the thesis but without an entry in its reference list: Potharaju et al. (2018), Dam and Siang
(2021), Morville (2004), Gibbons (2018), Li et al. (2024), the Interaction Design Foundation (2026) and a Scientific
Reports (2026) item. They are named here only as the thesis names them.

## License

MOVA is source-visible proprietary software under the [MOVA license](LICENSE.md). You can read, search and audit the
source, and build and run it for your own use, education, evaluation and internal business use, and make private changes
for those purposes. Copying, redistributing, forking, porting, offering it as a service to others and using it to build a
competing product are not allowed without permission. Third-party components, including the models above, keep their
own licenses. The license text in `LICENSE.md` is the binding version.

Copyright (c) 2018 - 2026 Xoeris
