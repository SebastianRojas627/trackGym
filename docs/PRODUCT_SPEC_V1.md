# trackGym — Product Definition (v1)

Status: v1 scope · Target: Android phone, offline-only

This is the authoritative product definition for the first release. The original full draft
(including deferred designs) lives in [PRODUCT_SPEC.md](PRODUCT_SPEC.md). Features planned
after v1 are listed in [FUTURE_RELEASES.md](FUTURE_RELEASES.md).

---

## 1. Overview

trackGym is a private, offline training log. It answers three questions with as little
friction as possible:

1. What did I weigh today, and is my weight moving up or down?
2. What am I lifting today, and what did I lift last time?
3. Am I getting stronger?

The design bias throughout is **speed of entry over completeness of data**. Every screen
should be usable one-handed, mid-set, with sweaty hands, without reading anything.

### Product principles

- **Local by construction.** The app declares no `INTERNET` permission. Data cannot leave
  the device except through an explicit user-initiated file export.
- **Never lose a rep.** Every input persists immediately. A crash, a call, or a battery
  death mid-workout costs nothing.
- **Recall over recall.** When a template is applied, the app shows what you did last time
  for each exercise, so you never have to remember a number.
- **Flexible like notes.** Templates speed entry up; they must never constrain the session.
  Adding, removing, or switching exercises and sets mid-workout is first-class.
- **Boring is good.** No streaks-and-badges gamification, no nagging, no social layer.

### Locked decisions

| Decision | Choice |
|---|---|
| Platform | Android native, Kotlin + Jetpack Compose + Room |
| Calorie tracking | Out of v1 (see FUTURE_RELEASES) |
| Weight goals | Out of v1; dashboard shows weight momentum instead |
| Units | kg and lbs, user-switchable; stored canonically in kg |
| Exercise library | ~120 seeded exercises, user can add / edit / hide |
| Workout logging | Live session without session/rest timers; editable afterward |
| Templates | Exercise list + set counts only; enable previous-performance comparison |
| Routines | Out of v1; templates alone express the user's split |
| Supersets / drop sets / warmups | Out of v1 |
| Backup | Manual JSON export/import via the system file picker + Android auto-backup |
| Locales | English (default) + Spanish; follow device locale; full string-key parity |

---

## 2. Glossary

| Term | Meaning |
|---|---|
| **Exercise** | A catalog entry ("Barbell Bench Press"). Reusable, never duplicated. |
| **Set** | One performance of an exercise: a weight and a rep count. In v1 every tracked set is a working set. |
| **Workout** | One training session on one date. The historical record. |
| **Template** | A reusable plan for one session ("Push Day"). Holds exercises and a set count per exercise — not weights or reps. Applying a template enables session comparison. |
| **Trend weight** | A smoothed bodyweight figure (see §5.2). Used for momentum context on the dashboard and chart, never as a goal metric in v1. |
| **PR** | Personal record for an exercise, of a specific record type. |
| **Momentum** | How today's (or latest) weigh-in compares to the previous logged entry, plus the short trend direction. |

Terms deferred to later releases (routine, warmup set, drop set, superset, weight goal) are
defined in [PRODUCT_SPEC.md](PRODUCT_SPEC.md) and tracked in [FUTURE_RELEASES.md](FUTURE_RELEASES.md).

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

### 3.2 Entities (v1)

```
BodyWeightEntry
  id, uuid
  date: Int (epochDay)         UNIQUE — one entry per day
  weightKg: Double
  note: String?
  updatedAt: Long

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

WorkoutTemplate
  id, uuid
  name: String                 "Push Day 1"
  note: String?
  orderIndex: Int
  isArchived: Boolean

TemplateExercise
  id, uuid, templateId -> WorkoutTemplate (CASCADE)
  exerciseId -> Exercise (RESTRICT)
  orderIndex: Int
  targetSets: Int              number of set rows to pre-create; weight/reps come from history

Workout
  id, uuid
  date: Int (epochDay)
  startedAt: Long, finishedAt: Long?
  status: IN_PROGRESS | COMPLETED
  templateId: Long?  (SET NULL)   provenance; non-null means comparison is enabled for this session
  name: String                    SNAPSHOT of the template name (or user-entered / "Workout")
  note: String?
  bodyweightKgSnapshot: Double?   for accurate bodyweight-exercise load

WorkoutExercise
  id, uuid, workoutId -> Workout (CASCADE)
  exerciseId -> Exercise (RESTRICT)
  orderIndex: Int
  note: String?

SetEntry
  id, uuid, workoutExerciseId -> WorkoutExercise (CASCADE)
  orderIndex: Int
  weightKg: Double?
  reps: Int?
  timeSeconds: Int?            for DURATION / DISTANCE_AND_DURATION tracking types
  distanceMeters: Double?      for DISTANCE_AND_DURATION
  -- A set counts as performed when its required fields for the exercise tracking type
  -- are filled. There is no isCompleted checkbox in v1.

PersonalRecord                   -- derived cache, always rebuildable
  id, exerciseId -> Exercise (CASCADE)
  recordType: HEAVIEST_WEIGHT | BEST_EST_1RM | BEST_SET_VOLUME | BEST_SESSION_VOLUME | REP_MAX
  repCount: Int?                 only for REP_MAX (1..12)
  value: Double
  achievedOn: Int (epochDay)
  setEntryId: Long?, workoutId: Long?
  UNIQUE(exerciseId, recordType, repCount)
```

**Not in the v1 schema:** `WeightGoal`, `GoalMilestone`, `Routine`, template `routineId` /
`dayIndex`, template target reps/rest/superset fields, set types (warmup/drop/failure/amrap),
`parentSetId`, `isCompleted` / `completedAt`, `supersetGroup`, `restSeconds` on workout
exercises.

**Enums**

- `MuscleGroup`: CHEST, UPPER_BACK, LATS, LOWER_BACK, FRONT_DELTS, SIDE_DELTS, REAR_DELTS,
  BICEPS, TRICEPS, FOREARMS, QUADS, HAMSTRINGS, GLUTES, CALVES, ABS, OBLIQUES, TRAPS,
  NECK, FULL_BODY, CARDIO
- `Equipment`: BARBELL, DUMBBELL, MACHINE, CABLE, SMITH, BODYWEIGHT, KETTLEBELL, BAND,
  PLATE, OTHER
- `TrackingType`: WEIGHT_AND_REPS, BODYWEIGHT_REPS, WEIGHTED_BODYWEIGHT (pull-ups +25 kg),
  ASSISTED_BODYWEIGHT (assisted dip −20 kg), REPS_ONLY, DURATION (plank),
  DISTANCE_AND_DURATION (cardio)

`TrackingType` is load-bearing: a plank, a pull-up and a treadmill run cannot all be
represented as weight × reps, and retrofitting this later means rewriting every input surface.

### 3.3 The immutability rule

**A completed workout is a historical fact and must never change because a template
changed.** Editing "Push Day 1" to swap an exercise must not rewrite last month's sessions.
This is why `Workout.name` is a snapshot and `templateId` is provenance only, nullable, and
`ON DELETE SET NULL`. The same applies to renaming an exercise — that is a genuine rename of
the same movement, so `WorkoutExercise` holds a live `exerciseId`, and renames *should*
propagate.

### 3.4 Settings (DataStore, not Room)

`weightUnit`, `distanceUnit`, `firstDayOfWeek`, `keepScreenOnDuringWorkout` (default true),
`trendWindowDays` (default 7), `barWeightKg` (default 20), `dailyWeighInReminder`
(off; time), `estimated1rmFormula` (Epley), `hasSeededExercises`, `seedVersion`.

Rest-timer settings (`defaultRestSeconds`, `autoStartRestTimer`) are deferred with the rest
timer feature.

---

## 4. Navigation map

Four bottom-nav destinations. Everything else is pushed or presented as a bottom sheet.

```
┌ Home ──────────── Dashboard
├ Weight ────────── Calendar ⇄ Chart
│                    └ Log weight (sheet)
├ Train ─────────── Train hub
│                    ├ Active workout          ← also reachable from a persistent banner
│                    │   ├ Exercise picker (sheet)
│                    │   └ Switch exercise (sheet)
│                    ├ Workout summary
│                    ├ History list → Workout detail
│                    └ Templates → Template editor
└ More ──────────── Exercise library → Exercise detail → Exercise editor
                     ├ Settings
                     └ Data & backup
```

A workout with `status = IN_PROGRESS` shows a persistent banner above the bottom bar on
every tab: *"Push Day 1 · Resume"* (no live elapsed timer). There is no way to get lost
inside a workout.

---

## 5. Feature specifications

### 5.1 Home / Dashboard

The dashboard answers "what should I do right now?"

Cards, in order, each hidden when it has nothing to say:

1. **Resume workout** — only when one is in progress. Largest element on screen. No live
   session timer in the banner or card.
2. **Today's weight + momentum** — logged value (or a one-tap *"Log today's weight"* prompt
   with the last value pre-filled), plus:
   - delta vs the previous logged weigh-in (up / down / same, with the kg/lb difference),
   - short trend context using trend weight (e.g. 7-day average direction).
3. **Start workout** — *Start empty workout*, plus quick access to start from a template.
   No "next in routine" sequencing.
4. **This week** — sessions completed, total volume, total sets, versus last week.
5. **Recent PRs** — up to three from the last 30 days.

Everything on this screen is read-only except its primary action button. Nothing here
requires a network, a computation over the full history, or more than one query each.

### 5.2 Bodyweight tracking

**Calendar view** (default). A month grid, swipeable horizontally, dark cells. Each day
shows the day number and, if logged, the weight to one decimal. Days without an entry are
dimmed. Today has a ring. The calendar is a daily log only — no goal-range accents.

Tapping a day opens the **log sheet**: a large numeric field pre-filled with the most
recent known weight, `−0.1 / +0.1` steppers flanking it, an optional note, and
*Save* / *Delete*. Future dates are not tappable. The keyboard opens focused with the value
selected, so a full entry is: tap day → type → Save. Three actions. Saving or deleting
shows clear UI feedback (snackbar and/or sheet dismiss).

**Chart view** (toggle in the top bar). A line chart with:

- raw daily points as small dots,
- the **trend line** as the emphasised series,
- range selector: 1M / 3M / 6M / 1Y / All.

No goal line or milestone markers in v1.

**Trend weight.**

```
trend(today) = mean of all entries in the last `trendWindowDays` (default 7)
               requires >= 3 entries in the window, else fall back to the latest entry
```

A trailing mean is chosen over an EMA because it is explainable in one sentence in the UI
("7-day average"), and the difference is immaterial at this scale.

**Momentum (dashboard).** Compare the latest weigh-in to the immediately previous logged
entry (gaps allowed — "previous record" means previous entry, not necessarily yesterday).
Show sign and magnitude. Pair with trend direction so one noisy day does not dominate the
message.

Edge cases: gaps are never interpolated — a missing day is missing, and the chart draws a
continuous line across it without inventing points. Entering a weight more than 10 kg from
the previous entry prompts a confirmation (fat-finger guard).

### 5.3 Weight goals

**Out of v1.** See [FUTURE_RELEASES.md](FUTURE_RELEASES.md). The Weight tab and dashboard
do not offer goal creation, progress bars, or projections.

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

### 5.5 Templates

There is **no Routine entity in v1**. Creating templates is how the user expresses their
own split; an ordered "PPL" container adds no value for the first release.

**Template editor**: name, then a reorderable list of exercises. Each row: exercise name and
**number of sets** only. Saving overwrites the template in place. Adding exercises uses the
same picker as the active workout — one component, one behaviour to learn.

Templates do **not** store weights, reps, rest times, or set ranges. Weight and reps are
always dynamic values taken from history at workout time (§5.6).

**Role of templates — comparison.** Applying a template to a workout is what enables
session comparison:

- Exercises and empty set rows are pre-created from the template.
- For each exercise, the **PREVIOUS** column shows weight × reps from the most recent
  completed performance of that exercise in **any** workout (not limited to this template).
  That way usual replacement machines/exercises still carry history.
- If the user applies no template, they may still log freely, but previous-performance
  comparison is not the framing of that session (no template provenance).

**Overwrite and flexibility.** Templates are starting points, not contracts. In the workout
tracker the user can add/remove sets, add/remove exercises, reorder, and **Switch exercise**
without being blocked. Switching an exercise updates the PREVIOUS column to that exercise's
last performance anywhere.

### 5.6 Workout logging

This is the core screen and the one that decides whether the app is pleasant.

**Starting.** From the Train hub or the dashboard: *Start empty workout*, or start from a
template. Starting immediately writes a `Workout` row with `status = IN_PROGRESS` and shows
clear feedback (navigate into the active workout; snackbar optional). Only one in-progress
workout may exist at a time.

Starting from a template:

1. Snapshots the template name onto `Workout.name` and stores `templateId` for provenance.
2. Creates `WorkoutExercise` rows in template order.
3. Pre-creates `targetSets` set rows per exercise.
4. Prefills the PREVIOUS column from the most recent completed performance of each exercise
   (any workout). Current weight/reps fields start empty (or optionally pre-filled from
   previous — see open questions); tapping PREVIOUS copies values into the row.

If an exercise has never been performed, PREVIOUS is blank.

**Screen layout (v1).**

```
┌──────────────────────────────────────────────┐
│ Push Day 1                           FINISH  │  top bar — no live timer
├──────────────────────────────────────────────┤
│ Barbell Bench Press                 Switch ⋮ │
│  SET   PREVIOUS      KG      REPS             │
│   1    80 × 8       82.5       8             │
│   2    80 × 8       82.5       7             │
│   3    80 × 7        —         —             │
│  + Add set                                   │
├──────────────────────────────────────────────┤
│ Incline DB Press                    Switch ⋮ │
│ ...                                          │
├──────────────────────────────────────────────┤
│           + Add exercise                     │
└──────────────────────────────────────────────┘
```

**Interactions.**

- **PREVIOUS** (when a template was applied, or whenever previous data is shown for an
  exercise in a templated session — including after a switch): tapping copies those values
  into the row. Highest-leverage speed feature.
- Weight and rep fields use a numeric keyboard; changing them must be easy one-handed.
  `next` moves to the following field. There is **no finish checkbox** per set — filling the
  required fields is enough.
- Swipe a row left (or equivalent) to delete a set. **+ Add set** appends a blank row.
- **Switch** (first-class control on each exercise): opens the exercise picker, replaces
  `exerciseId`, keeps the set rows (values may clear or stay — prefer keeping numeric
  values the user already typed; refresh PREVIOUS for the new exercise). Unconstrained:
  occupied machines and day-of improvisation are expected.
- Exercise `⋮`: add note, reorder, remove.
- **+ Add exercise**: same picker; appends with a sensible default set count (e.g. 3 blank
  rows).

No warmup / drop / failure / AMRAP set-type UI. No rest timer bar. No session elapsed timer
in the top bar.

**Durability.** Every mutation — a typed digit, an added set — writes through to Room
immediately, debounced ~300 ms for text fields. There is no "save" button and no in-memory
draft. Force-killing the app and reopening it returns to the exact same state.

**Finishing.** *Finish*:

1. Discards empty set rows (missing required fields for the tracking type) automatically.
2. Sets `status = COMPLETED`, stamps `finishedAt`.
3. Recomputes PRs for exercises touched.
4. Navigates to the **summary screen** with clear feedback: startedAt, finishedAt, derived
   duration, total volume, sets, exercises, and new PRs called out individually.

Discarding a workout requires confirmation, deletes the row entirely, and shows feedback
(snackbar with undo where practical).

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

Only sets with required fields filled count toward records and volume totals.

Recomputation triggers: workout completed, past workout edited or deleted, exercise merged,
manual rebuild.

### 5.8 Settings, data and backup

**Settings**: units (kg/lbs), first day of week, keep screen on during workout, trend window,
plate/bar weight, 1RM formula, daily weigh-in reminder (optional local notification at a
chosen time), rebuild records, about.

**Export.** Writes a single versioned JSON document via `ACTION_CREATE_DOCUMENT`, so no
storage permission is needed and the user picks the destination (Drive, Files, anywhere).
Default filename `trackgym-backup-YYYY-MM-DD.json`.

```json
{
  "formatVersion": 1,
  "exportedAt": "2026-08-05T15:04:05Z",
  "app": { "versionCode": 1, "versionName": "1.0" },
  "settings": { },
  "exercises": [ ], "templates": [ ],
  "bodyWeightEntries": [ ], "workouts": [ ]
}
```

All cross-references inside the export use `uuid`, never local row ids. Dates are ISO-8601
strings for human readability. `PersonalRecord` is **not** exported — it is derived, and is
rebuilt on import.

**Import.** v1 supports *Replace all* only: parse and validate fully into memory, show a
preview ("412 weigh-ins, 186 workouts, 24 custom exercises — this will erase your current
data"), require confirmation, then wipe and insert inside a single transaction. Merge-by-
uuid is a later feature.

Unknown fields are ignored and a `formatVersion` newer than the app's is rejected with a
clear message.

**Android auto-backup** is enabled with backup rules that include the Room database and the
DataStore file, excluding nothing sensitive. This is the silent safety net; the JSON export
is the one the user controls.

### 5.9 UI feedback for actions

The UI must show clear feedback when the user completes meaningful actions, both as
confirmation that work was saved and as orientation when screens change. At minimum:

| Action | Feedback |
|---|---|
| Start workout (empty or from template) | Navigate to active workout; brief confirmation if useful |
| Finish workout | Navigate to summary; call out new PRs |
| Discard / delete workout | Confirmation first; snackbar (undo when practical) |
| Create / save / overwrite template | Snackbar or editor dismiss with confirmation |
| Switch exercise mid-workout | PREVIOUS column refreshes; brief confirmation optional |
| Save / delete weigh-in | Sheet dismiss + snackbar |
| Destructive settings actions (wipe, import) | Typed or explicit confirmation |

Motion stays functional: sheet transitions, navigation, PR reveal on summary. No decorative
animation. Empty states always carry the action that resolves them.

---

## 6. UI and design

**Dark only in v1.** Material 3 with a custom dark scheme; light-theme tokens are defined
in the theme file but never selected, so adding a light mode later is a settings toggle
rather than a refactor.

- Surface `#101114`, elevated surface `#181A1F`, card `#1E2127`. True black is avoided —
  it makes elevation unreadable on OLED.
- One accent colour used sparingly for primary actions and the trend line. Semantic colours
  for PR (amber), weight up/down momentum, warning (red).
- Numbers are the content. Weights, reps and dates use a tabular-figure font style so
  columns align and digits don't jitter as values change.
- Minimum touch target 48 dp; primary actions in the bottom third for thumb reach.
- Motion is functional only: sheet transitions, navigation feedback, PR reveal.
- Empty states are instructive and always carry the action that resolves them.
- Every destructive action is either confirmed or undoable via snackbar. Deleting a
  workout or a weigh-in offers undo; wiping all data requires typed confirmation.
- **Localization.** All UI chrome is English (default) and Spanish (`values-es`), selected
  from the device locale. Every string key must exist in both locales. User-authored text is
  not auto-translated. See [ARCHITECTURE.md](ARCHITECTURE.md) §12.

---

## 7. Non-functional requirements

- **Permissions:** `POST_NOTIFICATIONS` (API 33+) only if the daily weigh-in reminder is
  enabled in settings; `VIBRATE` only if used for that reminder. **No rest-timer foreground
  service in v1.** **No `INTERNET` permission**, which makes the offline guarantee
  structural rather than a promise.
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
  contrast ≥ 4.5:1, TalkBack traversal verified on the active-workout screen. Content
  descriptions are localized (EN/ES) like other UI strings.
- **Localization:** default English + Spanish via system locale; MissingTranslation /
  ExtraTranslation treated as failures once Lint is configured.
- **Configuration changes** and process death never lose input.

---

## 8. Scope boundaries

**In v1:** bodyweight logging and calendar, trend chart and dashboard momentum, exercise
library, live workout logging (flexible add/remove/switch of exercises and sets, no timers,
no per-set checkbox), templates (exercise + set count; enable previous-performance
comparison), personal records, dashboard, settings, JSON export/import, action feedback,
English + Spanish UI (device locale; every shipped string key has both locales).

**Deliberately out of v1:** calorie and macro logging, weight goals and milestones,
routines, supersets, drop sets, warmup set tracking, session timer, rest timer, per-set
finish checkbox, template rep/rest targets, food database, body measurements, progress
photos, cardio-specific metrics beyond distance/duration, plate calculator, standalone 1RM
calculator tool, Health Connect sync, home-screen widgets, Wear OS, cloud sync, sharing,
light theme, tablet and landscape layouts, locales beyond English/Spanish, in-app language
picker, merge-on-import.

See [FUTURE_RELEASES.md](FUTURE_RELEASES.md) for the deferred backlog.

---

## 9. Changes from the original draft

| # | Change | Why |
|---|---|---|
| 1 | Weight goals deferred; dashboard shows momentum instead | Goals are post-v1; users still need up/down signal |
| 2 | Routines removed; templates only | Creating templates already expresses the split |
| 3 | Templates store exercise + set count only | Weights/reps are session-dynamic; targets beyond set count unused |
| 4 | Comparison gated on applying a template; previous = last any-workout performance | Templates frame the session; replacements keep history |
| 5 | Switch exercise is first-class and unconstrained | Occupied machines / day-of changes must feel like a notes app |
| 6 | No session or rest timers in UI; keep startedAt/finishedAt for summary | Timers deferred; duration still useful after the fact |
| 7 | No per-set checkbox; empty rows discarded on Finish | Fewer taps mid-set |
| 8 | No warmup / drop / superset modelling in v1 | Keep logging surface simple; leave schema room later |
| 9 | Explicit UI feedback for key actions | Confirm progress and orient after navigation |
| 10 | Previous-performance autofill via PREVIOUS column | Largest single speed win when a template is applied |
| 11 | Workouts snapshot template data | Editing a template must not rewrite history |
| 12 | PRs as a rebuildable cache | Instant reads + repair path |
| 13 | `uuid` on every entity from day one | Stable export/import across installs |
| 14 | Workout state persists per keystroke | A crash mid-session must cost nothing |
| 15 | No `INTERNET` permission at all | Offline is structural |
| 16 | English + Spanish with EN↔ES string parity; device locale | App must be usable in both languages from v1 |

---

## 10. Open questions

These do not block starting implementation and can be settled as the relevant work begins.

1. **App identity** — the namespace is `com.example.trackgym`, which cannot be published.
   Needs a real one (e.g. `dev.<you>.trackgym`) before shipping. Also: final app name and
   icon.
2. **Bar/plate awareness** — should weight entry offer a plate breakdown ("60 kg = bar +
   2×20")? Deferred past v1, but it influences whether `barWeightKg` earns its settings row
   now or later.
3. **Prefill vs PREVIOUS-only** — when starting from a template, should current weight/reps
   fields start blank (user taps PREVIOUS to copy) or be pre-filled from last performance
   with PREVIOUS still shown for comparison?
4. **Rep-max table breadth** — 1–12 is proposed. Wider is cheap to compute but noisier to
   display.
5. **Weigh-in reminder** — in v1 or shortly after? It is the only notification in the v1
   permission set.
6. **Empty workout after discarding all rows** — if Finish leaves no sets, treat as discard
   with confirmation, or allow a zero-volume completed workout?
