# trackGym — v1 development backlog

Ordered work for implementing [PRODUCT_SPEC_V1.md](PRODUCT_SPEC_V1.md). Engineering rules:
[ARCHITECTURE.md](ARCHITECTURE.md), [CONTRIBUTING.md](CONTRIBUTING.md).

Deferred product ideas belong in [FUTURE_RELEASES.md](FUTURE_RELEASES.md) — **not** in these
slices.

---

## How to use this backlog

### Slice contract

Each **slice** is one agent-sized vertical unit of work:

| Field | Meaning |
|---|---|
| **ID** | Stable id (`S01`…) for branches and commits |
| **Branch** | `feature/<id>-<short-name>` (e.g. `feature/s01-persistence-foundation`) |
| **In** | What must ship for the slice to be done |
| **Out** | Explicit non-goals (do not creep) |
| **Depends on** | Prior slices that must be on `master` first |
| **Acceptance** | Spec-tied checks an agent/human can verify |
| **Tests** | Minimum tests required (pragmatic bar) |

### Definition of Done (every slice)

1. Vertical path: domain → data → presentation → ui (as needed) + EN/ES strings for new copy  
2. Quality gate: `./gradlew spotlessCheck detekt lintDebug test`  
3. One feature branch; plain commit title + bullet body; hooks honored  
4. Spec sync if user-visible behaviour changed  
5. No v1 scope creep from FUTURE_RELEASES  

### Parallelism

- **Serial foundation:** S01 → S02 (or S01 → S03) before most UI features.  
- **After S01–S03:** bodyweight (S04–S05) and library/templates (S06–S07) can proceed in parallel.  
- **Workout core (S08–S10)** is mostly serial.  
- **Shell polish (S11–S13)** after workout + weight basics exist.

---

## Dependency overview

```mermaid
flowchart TD
  S01[S01_persistence]
  S02[S02_settings]
  S03[S03_nav_shell]
  S04[S04_bodyweight_domain]
  S05[S05_bodyweight_ui]
  S06[S06_exercise_library]
  S07[S07_templates]
  S08[S08_start_workout]
  S09[S09_active_workout]
  S10[S10_finish_prs]
  S11[S11_history]
  S12[S12_dashboard]
  S13[S13_export_import]
  S01 --> S02
  S01 --> S03
  S01 --> S04
  S01 --> S06
  S02 --> S05
  S04 --> S05
  S03 --> S05
  S06 --> S07
  S03 --> S07
  S06 --> S08
  S07 --> S08
  S08 --> S09
  S09 --> S10
  S10 --> S11
  S10 --> S12
  S05 --> S12
  S04 --> S12
  S11 --> S13
  S06 --> S13
```

---

## Slices

### S01 — Persistence foundation

**Branch:** `feature/s01-persistence-foundation`  
**Depends on:** scaffolding on `master`

**In**

- Room database shell (`AppDatabase`), schema export enabled  
- Entities + DAOs for v1 tables that have a clear shape now: at minimum empty/versioned DB ready for `BodyWeightEntry`, `Exercise`, `WorkoutTemplate` / `TemplateExercise`, `Workout` / `WorkoutExercise` / `SetEntry`, `PersonalRecord` (can land as stub tables with migrations from v1 empty, or introduce tables as later slices need them — **prefer introducing tables in the slice that first uses them**, but S01 must establish DB wiring, migrations pattern, and a migration test harness)  
- Repository interfaces in `domain`, at least one thin impl pattern example  
- Wire DB into `AppContainer`  
- Document: no `fallbackToDestructiveMigration` in release  

**Recommended approach:** S01 ships **database + migration test infrastructure + `Exercise` entity** (needed almost everywhere). Other entities land with their feature slices via additive migrations.

**Out**

- Full UI beyond what already exists  
- Seed JSON content (S06)  
- Export/import format (S13)  

**Acceptance**

- App builds; DB opens on launch via `AppContainer`  
- Schema export committed; one sample migration test passes  
- Domain does not import Room types  

**Tests:** migration harness + at least one DAO or database open test  

---

### S02 — Settings (DataStore)

**Branch:** `feature/s02-settings`  
**Depends on:** S01

**In**

- DataStore preferences for v1 settings: `weightUnit`, `distanceUnit`, `firstDayOfWeek`, `keepScreenOnDuringWorkout`, `trendWindowDays`, `barWeightKg`, `estimated1rmFormula`, `hasSeededExercises`, `seedVersion`, optional weigh-in reminder flag/time  
- Domain settings repository + use cases for read/update  
- Minimal Settings screen under More (or placeholder route) to change units and trend window  
- EN/ES strings  

**Out**

- Rest-timer settings  
- Full reminder notification scheduling (can stub flag only; implement notification in a follow-up if needed)  
- Plate calculator UI  

**Acceptance**

- Units persist across process death  
- Trend window readable by domain (for S04/S05)  

**Tests:** settings repository fake + unit tests for defaults/update  

---

### S03 — App navigation shell

**Branch:** `feature/s03-nav-shell`  
**Depends on:** scaffolding (S01 optional but preferred)

**In**

- Four bottom destinations: Home, Weight, Train, More  
- Typed routes expanded; single NavHost owns back stack  
- Persistent **in-progress workout banner** slot (hidden until S08 populates state)  
- Empty/placeholder screens with localized titles  

**Out**

- Dashboard card content (S12)  
- Real Weight/Train feature UIs  

**Acceptance**

- User can switch all four tabs; back behaviour sane  
- Banner API/composable exists but shows nothing without an active workout  

**Tests:** optional navigation smoke; not mandatory if structure is thin  

---

### S04 — Bodyweight domain + data

**Branch:** `feature/s04-bodyweight-domain`  
**Depends on:** S01, S02 (for `trendWindowDays`)

**In**

- `BodyWeightEntry` entity/DAO/repo  
- Use cases: upsert/delete by date; load month; load range for chart  
- Pure functions: trend weight, momentum (delta vs previous entry + trend direction)  
- Fat-finger rule (>10 kg vs previous) as domain `Outcome` / confirmation signal  

**Out**

- Calendar/chart Compose UI (S05)  
- Weight goals  

**Acceptance**

- Spec formulas for trend and momentum covered by unit tests  
- One entry per day enforced  

**Tests:** mandatory domain unit tests for trend, momentum, fat-finger, upsert uniqueness  

---

### S05 — Bodyweight UI (calendar + chart)

**Branch:** `feature/s05-bodyweight-ui`  
**Depends on:** S03, S04, S02

**In**

- Weight tab: month calendar, log sheet, chart toggle + range selector  
- Unit display from settings; snackbars on save/delete  
- Wire ViewModel → use cases  

**Out**

- Goal accents/lines  
- Dashboard card (S12 consumes S04)  

**Acceptance**

- Tap day → edit → save in three actions; future days disabled  
- Chart shows raw dots + trend; gaps not interpolated as invented points  

**Tests:** ViewModel tests for load/save/error; domain already tested in S04  

---

### S06 — Exercise library

**Branch:** `feature/s06-exercise-library`  
**Depends on:** S01, S03 (for More navigation)

**In**

- `Exercise` entity + seed JSON asset (~120) with stable UUIDs; `seedVersion` gate  
- EN/ES for **UI chrome**; seeded names with EN/ES counterparts (resources or locale fields)  
- Library list: search, muscle/equipment filters, last performed (null until workouts exist)  
- Create/edit/hide custom; seeded edit rules per spec  
- Exercise detail **shell**: header + notes; records/chart/history sections can show empty until S10/S11  

**Out**

- Full PR charts populated (needs S10)  
- Merging exercises  

**Acceptance**

- Cold start seeds once; reinstall/update seed is idempotent  
- Cannot delete exercise with history (enforce once history exists; until then hide works)  

**Tests:** seed idempotency; repository hide/edit rules; mapping tests  

---

### S07 — Templates

**Branch:** `feature/s07-templates`  
**Depends on:** S06, S03

**In**

- `WorkoutTemplate` + `TemplateExercise` (`targetSets` only)  
- Train hub: templates list, editor (name, reorder exercises, set counts), overwrite save  
- Exercise picker reuse from library  
- EN/ES + action feedback on create/save/delete  

**Out**

- Routines  
- Template rep/rest ranges  
- Applying template to a live workout (S08)  

**Acceptance**

- Create/edit/delete template; only exercise + set count stored  

**Tests:** template CRUD use cases; cascade delete of template exercises  

---

### S08 — Start workout (empty + from template)

**Branch:** `feature/s08-start-workout`  
**Depends on:** S06, S07

**In**

- `Workout` / `WorkoutExercise` / `SetEntry` schema  
- Use cases: start empty; start from template (snapshot name, `templateId`, pre-create sets)  
- Only one `IN_PROGRESS` at a time  
- Navigate into active workout; banner becomes visible  
- Previous-performance lookup port (may return empty until history exists)  

**Out**

- Full set editing UX polish (S09)  
- Finish/PR logic (S10)  
- Timers  

**Acceptance**

- Starting from template creates N blank sets per `targetSets`  
- Second start blocked or resumes existing in-progress  

**Tests:** start-empty / start-template use cases; single in-progress invariant  

---

### S09 — Active workout logging

**Branch:** `feature/s09-active-workout`  
**Depends on:** S08

**In**

- Active workout screen: weight/reps fields, add/remove set, add/remove/reorder exercise  
- **Switch exercise** unconstrained; refresh PREVIOUS for new exercise  
- PREVIOUS column when session has `templateId` (last any-workout performance)  
- Persist every mutation (debounced text)  
- Keep screen on per settings  
- No checkboxes, no timers, no warmup/drop/superset UI  

**Out**

- Finish flow (S10)  
- Editing completed history (S11)  

**Acceptance**

- Feels flexible like a notes list; switch exercise updates comparison  
- Process death restores in-progress state  

**Tests:** ViewModel/use case tests for switch exercise + previous lookup; persistence smoke  

---

### S10 — Finish workout + personal records

**Branch:** `feature/s10-finish-and-prs`  
**Depends on:** S09

**In**

- Finish: discard empty rows; stamp `finishedAt`; `COMPLETED`  
- Summary screen: started/finished, derived duration, volume, sets, exercises, new PRs  
- Discard workout with confirm + snackbar undo if practical  
- `PersonalRecord` cache + recompute on finish; Epley 1RM; rebuild entry point in settings (can be minimal)  

**Out**

- Session/rest timers  
- Per-set completion flags  

**Acceptance**

- Empty rows gone after finish; PRs match filled sets only  
- Summary matches spec fields  

**Tests:** finish discard-empty; PR recompute unit tests; rebuild from sets  

---

### S11 — Workout history + edit past

**Branch:** `feature/s11-workout-history`  
**Depends on:** S10

**In**

- History list → workout detail  
- Edit past workout (including date); PR recompute on change/delete  
- Exercise detail history/records fill in for performed lifts  

**Out**

- Export (S13)  

**Acceptance**

- Editing/deleting a PR session retracts/rebuilds records  

**Tests:** edit/delete triggers PR rebuild  

---

### S12 — Dashboard

**Branch:** `feature/s12-dashboard`  
**Depends on:** S04, S05 (momentum data), S08–S10 (resume/start/PRs/week stats)

**In**

- Home cards in spec order, each hidden when empty: resume, weight+momentum, start workout, this week, recent PRs  
- Read-only except primary actions  

**Out**

- Goal progress card  
- Next-in-routine card  

**Acceptance**

- Cards match §5.1; no live session timer on resume  

**Tests:** dashboard assembler/use case unit tests with fakes  

---

### S13 — Backup export / import

**Branch:** `feature/s13-export-import`  
**Depends on:** S11 (and any entities that must round-trip)

**In**

- Versioned JSON export via `ACTION_CREATE_DOCUMENT`  
- Import replace-all with preview + confirmation  
- Rebuild PRs after import; uuid-based references  
- EN/ES + strong destructive confirmations  

**Out**

- Merge-by-uuid  
- Cloud sync  

**Acceptance**

- Export → wipe → import restores weigh-ins, exercises, templates, workouts  
- Newer `formatVersion` rejected clearly  

**Tests:** serialize/deserialize round-trip unit tests; reject unknown version  

---

## Cross-cutting tasks (not separate product features)

Track as checklist items inside relevant slices (or tiny follow-up PRs):

| Item | Where |
|---|---|
| EN/ES key parity | Every UI slice |
| Action feedback (snackbars / navigation) | S05, S07–S11 |
| No `INTERNET` permission | Continuous |
| TalkBack on active workout | S09 |
| Keep-screen-on | S09 + S02 |
| Schema migration + test per entity add | S01 and each schema-touching slice |

---

## Explicitly not scheduled (v1)

Do not create slices for: calories, weight goals, routines, supersets/dropsets, warmups, session/rest timers, per-set checkboxes, template rep/rest targets, merge-import, Health Connect, widgets, light theme, extra locales, in-app language picker.

See [FUTURE_RELEASES.md](FUTURE_RELEASES.md).

---

## Suggested first execution wave

1. Land **S01** then **S02** + **S03** (S02/S03 can be parallel after S01).  
2. Then parallel: **S04→S05** and **S06→S07**.  
3. Then serial workout path **S08→S09→S10→S11**.  
4. Then **S12** and **S13**.

When this backlog is agreed, start slicing with **S01** on `feature/s01-persistence-foundation`.
