# trackGym — Product Definition

Status: draft v1 · Target: Android phone, offline-only

---

## 1. Overview

trackGym is a private, offline training log. It answers three questions with as little
friction as possible:

1. What did I weigh today, and am I on track for my weight goal?
2. What am I lifting today, and what did I lift last time?
3. Am I getting stronger?

The design bias throughout is **speed of entry over completeness of data**. Every screen
should be usable one-handed, mid-set, with sweaty hands, without reading anything.

### Product principles

- **Local by construction.** The app declares no `INTERNET` permission. Data cannot leave
  the device except through an explicit user-initiated file export.
- **Never lose a rep.** Every input persists immediately. A crash, a call, or a battery
  death mid-workout costs nothing.
- **Recall over recall.** The app should always show what you did last time, so you never
  have to remember a number.
- **Boring is good.** No streaks-and-badges gamification, no nagging, no social layer.

### Locked decisions

| Decision | Choice |
|---|---|
| Platform | Android native, Kotlin + Jetpack Compose + Room |
| Calorie tracking | Out of v1; schema and goal math designed to accept it later |
| Units | kg and lbs, user-switchable; stored canonically in kg |
| Exercise library | ~120 seeded exercises, user can add / edit / hide |
| Workout logging | Live session with rest timer; editable afterward |
| Backup | Manual JSON export/import via the system file picker + Android auto-backup |

---

## 2. Glossary

Fixing this vocabulary now avoids naming drift across the codebase and the UI.

| Term | Meaning |
|---|---|
| **Exercise** | A catalog entry ("Barbell Bench Press"). Reusable, never duplicated. |
| **Set** | One performance of an exercise: a weight and a rep count. |
| **Working set** | A normal, counted set. |
| **Warmup set** | A set excluded from volume totals and PR detection. |
| **Drop set** | An extra set performed immediately after a working set at reduced weight, with no rest. Belongs to *one* exercise. |
| **Superset** | Two or more *different* exercises alternated with no rest between them. |
| **Workout** | One training session on one date. The historical record. |
| **Template** | A reusable plan for one session ("Push Day"). Holds exercises and set/rep targets, not weights. |
| **Routine** | An ordered collection of templates forming a split ("PPL" = Push, Pull, Legs). |
| **Trend weight** | A smoothed bodyweight figure (see §5.2). All goal math uses this, never the raw daily value. |
| **PR** | Personal record for an exercise, of a specific record type. |

**Drop sets and supersets are different concepts and are modelled at different levels.**
The original brief grouped them together; they cannot share a representation. A drop set
is a property of a set within one exercise. A superset is a grouping across exercises.

---

## 3. Data model

### 3.1 Conventions

- Every entity has a `id: Long` autoincrement primary key (fast foreign keys) **and** a
  `uuid: String` unique indexed column. Exports and imports key on `uuid`, so re-importing
  onto a fresh install produces stable, mergeable data. Adding this later would be a
  painful migration; it costs nothing now.
- `LocalDate` is stored as `epochDay: Int`. `Instant` is stored as `epochMillis: Long`.
- **A weigh-in is a civil date, not a timestamp.** Storing it as an instant means a flight
  or a DST change silently moves an entry to the wrong day.
- All weights stored in **kilograms** as `Double`. Unit conversion happens only at the UI
  boundary. Displayed precision: 1 decimal for bodyweight, 2 for lifts (0.25 kg / 1.25 lb
  micro-plates are real).
- Deletes cascade from parent to child (`Workout` → `WorkoutExercise` → `SetEntry`).
  Deleting an `Exercise` that has history is forbidden; it can only be hidden.

### 3.2 Entities

```
BodyWeightEntry
  id, uuid
  date: Int (epochDay)         UNIQUE — one entry per day
  weightKg: Double
  note: String?
  updatedAt: Long

WeightGoal
  id, uuid
  type: CUT | BULK | MAINTAIN
  startDate: Int, targetDate: Int
  startWeightKg: Double        snapshot taken at creation
  targetWeightKg: Double       for MAINTAIN: the centre of the band
  maintainBandKg: Double?      for MAINTAIN: half-width, default 1.0
  status: ACTIVE | COMPLETED | ABANDONED
  note: String?
  -- invariant: at most one ACTIVE goal at a time (enforced in the repository)

GoalMilestone
  id, uuid, goalId -> WeightGoal (CASCADE)
  targetDate: Int
  targetWeightKg: Double
  label: String?
  -- "achieved" is derived from actual entries, never stored

Exercise
  id, uuid
  name: String                 UNIQUE (case-insensitive)
  primaryMuscle: MuscleGroup
  secondaryMuscles: List<MuscleGroup>
  equipment: Equipment
  trackingType: TrackingType
  isCustom: Boolean
  isHidden: Boolean            hides from pickers without destroying history
  note: String?

Routine                        -- optional grouping; see §5.5
  id, uuid
  name: String                 "PPL", "Upper/Lower"
  splitKind: PPL | UPPER_LOWER | FULL_BODY | ARNOLD | BRO_SPLIT | CUSTOM
  orderIndex: Int
  isArchived: Boolean

WorkoutTemplate
  id, uuid
  routineId: Long?             null = standalone template
  dayIndex: Int?               position within the routine
  name: String                 "Push Day A"
  note: String?
  orderIndex: Int
  isArchived: Boolean

TemplateExercise
  id, uuid, templateId -> WorkoutTemplate (CASCADE)
  exerciseId -> Exercise (RESTRICT)
  orderIndex: Int
  targetSetsMin: Int, targetSetsMax: Int     "3–4 sets"
  targetRepsMin: Int, targetRepsMax: Int     "8–12 reps"
  restSeconds: Int?
  supersetGroup: Int?
  note: String?

Workout
  id, uuid
  date: Int (epochDay)
  startedAt: Long, finishedAt: Long?
  status: IN_PROGRESS | COMPLETED
  templateId: Long?  (SET NULL)   provenance only
  name: String                    SNAPSHOT of the template name
  note: String?
  bodyweightKgSnapshot: Double?   for accurate bodyweight-exercise load

WorkoutExercise
  id, uuid, workoutId -> Workout (CASCADE)
  exerciseId -> Exercise (RESTRICT)
  orderIndex: Int
  supersetGroup: Int?             same value = performed together
  restSeconds: Int?               null = use settings defaultRestSeconds
  note: String?

SetEntry
  id, uuid, workoutExerciseId -> WorkoutExercise (CASCADE)
  orderIndex: Int
  setType: WORKING | WARMUP | DROP | FAILURE | AMRAP
  parentSetId: Long?              set for DROP: the working set it hangs off
  weightKg: Double?
  reps: Int?
  timeSeconds: Int?
  distanceMeters: Double?
  rpe: Double?
  isCompleted: Boolean
  completedAt: Long?

PersonalRecord                   -- derived cache, always rebuildable
  id, exerciseId -> Exercise (CASCADE)
  recordType: HEAVIEST_WEIGHT | BEST_EST_1RM | BEST_SET_VOLUME | BEST_SESSION_VOLUME | REP_MAX
  repCount: Int?                 only for REP_MAX (1..12)
  value: Double
  achievedOn: Int (epochDay)
  setEntryId: Long?, workoutId: Long?
  UNIQUE(exerciseId, recordType, repCount)
```

**Enums**

- `MuscleGroup`: CHEST, UPPER_BACK, LATS, LOWER_BACK, FRONT_DELTS, SIDE_DELTS, REAR_DELTS,
  BICEPS, TRICEPS, FOREARMS, QUADS, HAMSTRINGS, GLUTES, CALVES, ABS, OBLIQUES, TRAPS,
  NECK, FULL_BODY, CARDIO
- `Equipment`: BARBELL, DUMBBELL, MACHINE, CABLE, SMITH, BODYWEIGHT, KETTLEBELL, BAND,
  PLATE, OTHER
- `TrackingType`: WEIGHT_AND_REPS, BODYWEIGHT_REPS, WEIGHTED_BODYWEIGHT (pull-ups +25 kg),
  ASSISTED_BODYWEIGHT (assisted dip −20 kg), REPS_ONLY, DURATION (plank),
  DISTANCE_AND_DURATION (cardio)

`TrackingType` is not in the original brief but is load-bearing: a plank, a pull-up and a
treadmill run cannot all be represented as weight × reps, and retrofitting this later means
rewriting every input surface.

### 3.3 The immutability rule

**A completed workout is a historical fact and must never change because a template
changed.** Editing "Push Day" to swap an exercise must not rewrite last month's sessions.
This is why `Workout.name` is a snapshot and `templateId` is provenance only, nullable, and
`ON DELETE SET NULL`. The same applies to renaming an exercise — that is a genuine rename of
the same movement, so `WorkoutExercise` holds a live `exerciseId`, and renames *should*
propagate.

### 3.4 Settings (DataStore, not Room)

`weightUnit`, `distanceUnit`, `firstDayOfWeek`, `defaultRestSeconds` (default 120),
`autoStartRestTimer` (default true), `keepScreenOnDuringWorkout` (default true),
`trendWindowDays` (default 7), `barWeightKg` (default 20), `dailyWeighInReminder`
(off; time), `estimated1rmFormula` (Epley), `hasSeededExercises`, `seedVersion`.

---

## 4. Navigation map

Four bottom-nav destinations. Everything else is pushed or presented as a bottom sheet.

```
┌ Home ──────────── Dashboard
├ Weight ────────── Calendar ⇄ Chart
│                    ├ Log weight (sheet)
│                    ├ Goal overview
│                    │   └ Create / edit goal (wizard)  └ Milestones (sheet)
│                    └ Goal history
├ Train ─────────── Train hub
│                    ├ Active workout          ← also reachable from a persistent banner
│                    │   ├ Exercise picker (sheet)
│                    │   └ Set options (sheet)
│                    ├ Workout summary
│                    ├ History list → Workout detail
│                    └ Routines & templates → Template editor
└ More ──────────── Exercise library → Exercise detail → Exercise editor
                     ├ Settings
                     └ Data & backup
```

A workout with `status = IN_PROGRESS` shows a persistent banner above the bottom bar on
every tab: *"Push Day · 24:31 · Resume"*. There is no way to get lost inside a workout.

---

## 5. Feature specifications

### 5.1 Home / Dashboard

The brief listed two dashboard cards. Two cards is not a dashboard — it is a widget. The
dashboard should answer "what should I do right now?"

Cards, in order, each hidden when it has nothing to say:

1. **Resume workout** — only when one is in progress. Largest element on screen.
2. **Today's weight** — either the logged value with a sparkline, or a one-tap
   *"Log today's weight"* prompt with the last value pre-filled.
3. **Goal progress** — goal type, trend weight, target, days remaining, a progress bar,
   and a one-line status: *"On track — 0.42 kg/wk, projected 78.1 kg by Nov 3."*
4. **Next workout** — the next template in the active routine, with a *Start* button.
   Falls back to *"Start empty workout"*.
5. **This week** — sessions completed, total volume, total sets, versus last week.
6. **Recent PRs** — up to three from the last 30 days.

Everything on this screen is read-only except its primary action button. Nothing here
requires a network, a computation over the full history, or more than one query each.

### 5.2 Bodyweight tracking

**Calendar view** (default). A month grid, swipeable horizontally, dark cells. Each day
shows the day number and, if logged, the weight to one decimal. Days without an entry are
dimmed. Today has a ring. Days that fall inside the active goal's range carry a subtle
accent.

Tapping a day opens the **log sheet**: a large numeric field pre-filled with the most
recent known weight, `−0.1 / +0.1` steppers flanking it, an optional note, and
*Save* / *Delete*. Future dates are not tappable. The keyboard opens focused with the value
selected, so a full entry is: tap day → type → Save. Three actions.

**Chart view** (toggle in the top bar). A line chart with:

- raw daily points as small dots,
- the **trend line** as the emphasised series,
- the goal line, drawn straight from `(startDate, startWeightKg)` to
  `(targetDate, targetWeightKg)`, plus milestone markers,
- range selector: 1M / 3M / 6M / 1Y / All.

**Trend weight.** Raw daily bodyweight swings ±1–2 kg on water, sodium and gut content. A
goal evaluated against a raw daily reading is noise, and it will tell a cutting user they
gained 900 g overnight. So:

```
trend(today) = mean of all entries in the last `trendWindowDays` (default 7)
               requires >= 3 entries in the window, else fall back to the latest entry
```

A trailing mean is chosen over an EMA because it is explainable in one sentence in the UI
("7-day average"), and the difference is immaterial at this scale.

Edge cases: gaps are never interpolated — a missing day is missing, and the chart draws a
continuous line across it without inventing points. Entering a weight more than 10 kg from
the previous entry prompts a confirmation (fat-finger guard).

### 5.3 Weight goals

At most one **active** goal. Completed and abandoned goals stay in history.

**Creation wizard**, one decision per step:

1. **Type** — Cut / Bulk / Maintain, as three large cards with plain-language subtitles.
2. **Start** — defaults to today. Start weight defaults to today's trend weight, editable.
3. **Target** — target weight (for Maintain: a centre and a ± band, default 1.0 kg).
4. **Deadline** — a target date, *or* a weekly rate from which the date is computed. Both
   are shown live and each updates the other.
5. **Milestones** — optional. Offers auto-generated evenly spaced monthly checkpoints,
   which the user can accept, edit, or skip.
6. **Review** — summary, plus a rate sanity check.

**Rate sanity check.** The wizard evaluates the implied weekly rate as a percentage of
bodyweight and warns (never blocks) outside these bands:

| Type | Sustainable | Warn above |
|---|---|---|
| Cut | 0.5–1.0 % BW / week | 1.0 % |
| Bulk | 0.25–0.5 % BW / week | 0.5 % |

A goal of "lose 15 kg in 6 weeks" should say so out loud rather than silently render a
progress bar the user will fail against.

**Derived metrics** (all computed from trend weight, pure functions, unit-tested):

- `progress = (trend − startWeight) / (target − startWeight)`, clamped to 0..1
- `requiredRate = (target − trend) / weeksRemaining`
- `actualRate` = slope of a least-squares fit over the last 28 days of entries
- `projectedDate` = when `actualRate` reaches `target`; null if the sign is wrong
- `status` ∈ AHEAD / ON_TRACK / BEHIND / STALLED / WRONG_DIRECTION, from `actualRate`
  versus the rate the goal originally required

**Maintain goals** are a different shape and need their own definition: there is no
progress toward a target. Progress is *adherence* — the percentage of logged days in the
goal window whose trend weight sat inside the band. Status is IN_BAND / DRIFTING_UP /
DRIFTING_DOWN.

**Completion.** A goal is auto-marked COMPLETED when trend weight reaches the target on or
before the target date; the user is told, and offered a follow-on goal (a cut usually
becomes a maintain). Passing the target date without reaching it does **not** auto-fail —
it prompts: extend the deadline, adjust the target, complete it as-is, or abandon.

**Calorie hook (deferred).** The math above already produces `requiredRate` in kg/week.
Converting that to a calorie target is `requiredRate × 7700 kcal/kg ÷ 7` added to an
estimated TDEE, and TDEE itself can be back-derived from logged intake versus actual weight
change. Nothing in the v1 schema blocks this; it needs one new entity
(`DailyIntake(date, kcal, protein?, carbs?, fat?)`) and one settings block (height, age,
sex, activity factor). No migration of existing tables.

### 5.4 Exercise library

Seeded on first launch from a bundled JSON asset with stable UUIDs, so future app versions
can add exercises idempotently (`seedVersion` in settings gates re-runs; user edits to a
seeded exercise are never overwritten).

Roughly 120 entries covering: barbell and dumbbell compounds, machine and cable variants,
bodyweight movements, common isolation work per muscle group, and a handful of cardio
modalities.

```json
{
  "uuid": "b1f0...-...", "name": "Barbell Bench Press",
  "primaryMuscle": "CHEST", "secondaryMuscles": ["TRICEPS", "FRONT_DELTS"],
  "equipment": "BARBELL", "trackingType": "WEIGHT_AND_REPS"
}
```

**Library screen**: search field pinned to the top, filter chips for muscle group and
equipment, list grouped by primary muscle. Each row shows name, equipment, and last
performed date. FAB creates a custom exercise.

**Exercise detail** — the payoff screen for anyone who cares about progress:

- Header: name, muscles, equipment, personal notes ("elbows tucked, 3s eccentric").
- **Records**: heaviest weight, best estimated 1RM, best set volume, and a rep-max table
  (best weight at 1, 3, 5, 8, 10, 12 reps), each with a date, tappable to the session.
- **Chart**: estimated 1RM over time, switchable to heaviest weight or session volume.
- **History**: every past performance, newest first — date, sets, and the top set.

Custom exercises are fully editable. Seeded ones are editable too, except that `uuid` and
`trackingType` are locked once history exists (changing tracking type would invalidate
recorded sets). An exercise with history cannot be deleted, only hidden.

### 5.5 Templates and routines

The brief made "gym split" a field on a template. That works, but it makes the split a
label rather than a structure, and it forecloses the dashboard's "next workout" card. So:

- A **Routine** is a named, ordered list of templates: `PPL = [Push, Pull, Legs]`.
- A **Template** may belong to a routine, or stand alone.
- "What's next" = the template following the one used in the most recent completed workout
  that belonged to this routine, wrapping around. Rest days need no modelling — the
  sequence simply advances when you train.

If this proves like overhead in practice, the fallback is one nullable `splitKind` column
on `WorkoutTemplate` and no `Routine` table. The cost of including it is one table with
five columns; the cost of adding it later is a data migration.

**Template editor**: name, optional routine assignment, then a reorderable list of
exercises. Each row: exercise name, set range (3–4), rep range (8–12), rest seconds, and a
superset badge. Multi-select two rows → *Superset* to group them. Adding exercises uses the
same picker as the active workout — one component, one behaviour to learn.

Templates carry **targets, not weights**. Weight is always taken from what you actually did
last time (§5.6), because the correct weight for today is a function of history, not of a
plan written months ago.

### 5.6 Workout logging

This is the core screen and the one that decides whether the app is pleasant.

**Starting.** From the Train hub or the dashboard: *Start empty workout*, or tap a
template. Starting immediately writes a `Workout` row with `status = IN_PROGRESS`. Only one
in-progress workout may exist at a time.

Starting from a template creates the exercises and pre-creates the target number of set
rows, pre-filled with **the weights and reps from the most recent completed performance of
that exercise** — not from the template. If the exercise has never been performed, rows are
blank with the rep target shown as a hint.

**Screen layout.**

```
┌──────────────────────────────────────────────┐
│ Push Day A            00:24:31       FINISH  │  top bar
├──────────────────────────────────────────────┤
│ Barbell Bench Press                      ⋮   │
│  SET   PREVIOUS      KG      REPS       ✓    │
│   W    —            60.0      10        ☑    │  warmup, greyed
│   1    80 × 8       82.5       8        ☑    │
│   2    80 × 8       82.5       7        ☐    │
│   3    80 × 7       82.5       —        ☐    │
│  + Add set                                   │
├──────────────────────────────────────────────┤
│ A  Incline DB Press                      ⋮   │  superset badge
│ ...                                          │
├──────────────────────────────────────────────┤
│           + Add exercise                     │
└──────────────────────────────────────────────┘
│  Rest  01:12   −15s  +15s   Skip             │  appears when resting
```

**Interactions.**

- The `PREVIOUS` column shows the matching set from the last session. Tapping it copies
  those values into the row. This is the single highest-leverage speed feature in the app.
- Ticking `✓` marks the set complete and, if `autoStartRestTimer`, starts the rest countdown.
- Weight and rep fields use a numeric keyboard; `next` moves to the following field.
- Swipe a row left to delete. Long-press a row for its type: Warmup / Working / Failure /
  AMRAP, or *Add drop set*, which inserts a `DROP` child row directly beneath, pre-filled at
  a configurable percentage (default 80%) of the parent's weight.
- Exercise `⋮`: add note, replace exercise (keeps sets), reorder, remove, set rest time,
  *Make superset with…*.
- Supersets get a coloured letter badge and are visually bracketed. They do not reorder the
  list; they annotate it.

**Rest timer.** Counts down in the bottom bar and in an ongoing notification, so it is
visible with the screen off. Vibrates and plays a short sound on completion. Survives
backgrounding via a foreground service tied to the active workout. *(Android platform note:
Android 14+ requires a declared foreground-service type. `health` requires
`ACTIVITY_RECOGNITION`, which is inappropriate here, so `specialUse` with a stated
justification is the likely choice. Resolve during implementation; if it proves awkward,
v1 can ship an in-process timer that only fires while the app is alive.)*

**Durability.** Every mutation — a typed digit, a ticked box — writes through to Room
immediately, debounced ~300 ms for text fields. There is no "save" button and no in-memory
draft. Force-killing the app and reopening it returns to the exact same state.

**Finishing.** *Finish* validates: sets with no reps or no weight are flagged, and the user
chooses to discard the empty rows or keep them. Then `status = COMPLETED`, `finishedAt` is
stamped, PRs are recomputed for the exercises touched, and the **summary screen** appears:
duration, total volume, sets, exercises, and new PRs called out individually. Discarding a
workout requires a confirmation and deletes the row entirely.

**Editing history.** Any past workout is fully editable, including its date. Any edit
triggers a PR recomputation for the affected exercises, because deleting the session that
held a record must retract that record.

### 5.7 Personal records

`PersonalRecord` is a **cache**, never the source of truth. It exists so the dashboard and
exercise screens are instant and so "new PR!" can be detected at finish-time without
scanning history. It must be fully rebuildable from `SetEntry` at any time, and *Rebuild
records* is an explicit action in Settings as a repair valve.

Record types: heaviest weight, best estimated 1RM, best single-set volume (w × reps), best
session volume, and rep-max records for 1–12 reps.

Estimated 1RM uses **Epley**: `w × (1 + reps / 30)`, capped at 12 reps because the formula
degrades badly beyond that. The formula is a setting so Brzycki can be added later.

Warmup sets and incomplete sets are excluded from every record and from volume totals.

Recomputation triggers: workout completed, past workout edited or deleted, exercise merged,
manual rebuild.

### 5.8 Settings, data and backup

**Settings**: units (kg/lbs), first day of week, default rest time, auto-start rest timer,
keep screen on, trend window, plate/bar weight, 1RM formula, daily weigh-in reminder
(optional local notification at a chosen time), rebuild records, about.

**Export.** Writes a single versioned JSON document via `ACTION_CREATE_DOCUMENT`, so no
storage permission is needed and the user picks the destination (Drive, Files, anywhere).
Default filename `trackgym-backup-YYYY-MM-DD.json`.

```json
{
  "formatVersion": 1,
  "exportedAt": "2026-08-05T15:04:05Z",
  "app": { "versionCode": 1, "versionName": "1.0" },
  "settings": { },
  "exercises": [ ], "routines": [ ], "templates": [ ],
  "bodyWeightEntries": [ ], "goals": [ ], "workouts": [ ]
}
```

All cross-references inside the export use `uuid`, never local row ids. Dates are ISO-8601
strings for human readability. `PersonalRecord` is **not** exported — it is derived, and is
rebuilt on import.

**Import.** v1 supports *Replace all* only: parse and validate fully into memory, show a
preview ("412 weigh-ins, 186 workouts, 24 custom exercises — this will erase your current
data"), require confirmation, then wipe and insert inside a single transaction. Merge-by-
uuid is a v2 feature; getting conflict resolution wrong loses data, and replace-all covers
the actual use case (new phone, restore).

Unknown fields are ignored and a `formatVersion` newer than the app's is rejected with a
clear message.

**Android auto-backup** is enabled with backup rules that include the Room database and the
DataStore file, excluding nothing sensitive. This is the silent safety net; the JSON export
is the one the user controls.

---

## 6. UI and design

**Dark only in v1.** Material 3 with a custom dark scheme; light-theme tokens are defined
in the theme file but never selected, so adding a light mode later is a settings toggle
rather than a refactor.

- Surface `#101114`, elevated surface `#181A1F`, card `#1E2127`. True black is avoided —
  it makes elevation unreadable on OLED.
- One accent colour used sparingly for primary actions and the trend line. Semantic colours
  for PR (amber), on-track (green), behind (orange), warning (red).
- Numbers are the content. Weights, reps and dates use a tabular-figure font style so
  columns align and digits don't jitter as values change.
- Minimum touch target 48 dp; primary actions in the bottom third for thumb reach.
- Motion is functional only: sheet transitions, timer countdown, PR reveal. No decorative
  animation.
- Empty states are instructive and always carry the action that resolves them.
- Every destructive action is either confirmed or undoable via snackbar. Deleting a
  workout, a goal, or a weigh-in offers undo; wiping all data requires typed confirmation.

---

## 7. Non-functional requirements

- **Permissions:** `POST_NOTIFICATIONS` (API 33+), `VIBRATE`, and foreground-service
  permissions for the rest timer. **No `INTERNET` permission**, which makes the offline
  guarantee structural rather than a promise.
- **Performance:** cold start to interactive < 1.5 s on mid-range hardware. Every list is
  lazy. Home issues no query that scans the full set history — weekly aggregates are
  computed with date-bounded SQL.
- **Scale target:** 5 years of daily weigh-ins (~1,800 rows) and 4 sessions/week
  (~1,000 workouts, ~30,000 sets). This is small; SQLite handles it comfortably with indexes
  on `Workout.date`, `WorkoutExercise.workoutId`, `SetEntry.workoutExerciseId`, and
  `(exerciseId, date)` for the per-exercise history query.
- **Migrations:** Room schema export is on and committed. Every schema change ships with a
  migration and a migration test. For an app whose only copy of the data is on the device,
  a failed migration is total data loss — this is the highest-severity risk in the project.
- **Accessibility:** content descriptions on all icon buttons, dynamic type respected,
  contrast ≥ 4.5:1, TalkBack traversal verified on the active-workout screen.
- **Configuration changes** and process death never lose input.

---

## 8. Scope boundaries

**In v1:** bodyweight logging and calendar, trend and charts, weight goals with milestones
and projections, exercise library, live workout logging with supersets/drop sets/rest timer,
templates and routines, personal records, dashboard, settings, JSON export/import.

**Deliberately out of v1:** calorie and macro logging, food database, body measurements,
progress photos, cardio-specific metrics beyond distance/duration, plate calculator,
1RM calculator tool, Health Connect sync, home-screen widgets, Wear OS, cloud sync,
sharing, light theme, tablet and landscape layouts, localisation beyond English.

**Likely v2, in rough priority order:** calorie tracking with a derived TDEE, body
measurements, plate calculator, merge-on-import, progress photos, Health Connect export,
a home-screen widget for weight entry, light theme.

---

## 9. Changes from the original brief

| # | Change | Why |
|---|---|---|
| 1 | Drop sets modelled on sets; supersets modelled on exercises | They are structurally different; one representation cannot serve both |
| 2 | Added `TrackingType` per exercise | Planks, pull-ups and cardio don't fit weight × reps, and retrofitting it touches every input surface |
| 3 | `Routine` extracted from the template's "split" field | Turns the split into structure, which enables "next workout" on the dashboard |
| 4 | Previous-performance autofill in the active workout | The largest single speed win available; templates hold targets, history holds weights |
| 5 | Workouts snapshot template data | Editing a template must not rewrite last month's history |
| 6 | Goal math uses 7-day trend weight, not the daily value | Daily bodyweight noise is ±1–2 kg and would make every goal read as failing |
| 7 | Maintain goals defined as a band with an adherence metric | "Progress toward a target" is undefined when the target is where you already are |
| 8 | Rate sanity warnings on goal creation | Prevents silently unachievable goals |
| 9 | Rest timer added | Not in the brief, but "fast and easy" during a session is impossible without it |
| 10 | Warmup set type added | Otherwise warmups pollute volume totals and PR detection |
| 11 | PRs as a rebuildable cache with an explicit rebuild action | Instant reads, and a repair path when history is edited |
| 12 | `uuid` on every entity from day one | Makes export/import stable across installs; free now, a migration later |
| 13 | Workout state persists per keystroke | A crash mid-session must cost nothing |
| 14 | Dashboard expanded from 2 cards to 6 | Two read-only values don't justify a screen; the dashboard should answer "what now?" |
| 15 | No `INTERNET` permission at all | Makes "everything stays local" verifiable rather than asserted |

## 10. Open questions

These do not block starting Phase 0 and can be settled as the relevant phase begins.

1. **App identity** — the namespace is `com.example.trackgym`, which cannot be published.
   Needs a real one (e.g. `dev.<you>.trackgym`) before Phase 0 completes. Also: final app
   name and icon.
2. **Bar/plate awareness** — should weight entry offer a plate breakdown ("60 kg = bar +
   2×20")? Deferred to v2, but it influences whether `barWeightKg` earns its settings row.
3. **RPE** — the field is in the schema. Should it be visible in v1, or hidden behind a
   setting for users who don't use it?
4. **Rep-max table breadth** — 1–12 is proposed. Wider is cheap to compute but noisier to
   display.
5. **Weigh-in reminder** — in v1 or v1.1? It is the only notification not tied to an active
   workout.
