# trackGym — Future releases

Features intentionally **not** in v1. The authoritative v1 definition is
[PRODUCT_SPEC_V1.md](PRODUCT_SPEC_V1.md). Deeper designs already drafted for several of
these items live in the original [PRODUCT_SPEC.md](PRODUCT_SPEC.md) — reuse those when
scheduling the work rather than redesigning from scratch.

Priority is rough and may change. Items marked **designed** have substantial detail in the
original draft; items marked **hook only** have a known integration point but no full UX
yet.

---

## Near-term (likely next after v1)

### 1. Session timer and rest timer — designed

- Live elapsed session time on the active-workout top bar and resume banner.
- Rest countdown after sets (or on demand), with −15s / +15s / Skip.
- Optional auto-start rest; default rest seconds in settings.
- Ongoing notification / vibration / sound; foreground-service considerations on Android 14+.

**v1 hook:** `Workout.startedAt` / `finishedAt` already support summary duration. Rest
settings and FGS permissions were deliberately omitted from v1.

### 2. Weight goals, milestones, and projections — designed

- Active cut / bulk / maintain goals with wizard, rate sanity checks, milestones.
- Goal line and accents on the weight chart/calendar; goal progress card on the dashboard.
- Trend weight as the basis for all goal math (already computed in v1 for momentum).

**v1 hook:** trend formula and chart ranges exist; schema entities `WeightGoal` /
`GoalMilestone` were left out of v1 and can be added with a migration.

### 3. Warmup sets and richer set types — designed (partial)

- Warmup sets excluded from volume and PRs.
- Optional FAILURE / AMRAP (and possibly RPE) on set rows.
- Per-set completion checkbox UX if it proves useful once timers return.

**v1 hook:** `SetEntry` is a flat working-set row today; extend with `setType`,
`isCompleted` / `completedAt`, and optional `rpe` without rewriting workout history.

### 4. Template targets beyond set count

- Optional rep ranges and rest seconds on `TemplateExercise`.
- Shown as hints when starting a workout; still must not constrain mid-session edits.

**v1 hook:** templates already store `targetSets` only; additive columns.

### 5. Routines / split sequencing — designed

- Ordered collection of templates (e.g. PPL).
- Dashboard "next workout" from the last completed template in the active routine.

**v1 hook:** users already express splits as multiple templates; `Routine` +
`WorkoutTemplate.routineId` / `dayIndex` can be introduced later without breaking
standalone templates.

---

## Mid-term

### 6. Supersets — designed

- Group two or more *different* exercises performed alternately.
- Modelled on `WorkoutExercise` / `TemplateExercise` via `supersetGroup`, not on sets.
- Visual badge and bracket in the active workout; unconstrained add/remove still applies.

### 7. Drop sets — designed

- Extra set at reduced weight immediately after a working set, same exercise.
- Modelled on `SetEntry` (`setType = DROP`, `parentSetId`), distinct from supersets.

### 8. Calorie / macro tracking — hook only

- Daily intake logging; optional derived TDEE from weight change vs intake.
- Goal math already produces `requiredRate` kg/week in the deferred goals design; convert via
  `requiredRate × 7700 ÷ 7` once goals exist.

**v1 hook:** no calorie schema in v1. Add `DailyIntake` (and profile settings: height, age,
sex, activity) later; no rewrite of weigh-ins or workouts required.

### 9. Merge-on-import

- Import that merges by `uuid` instead of replace-all.
- Conflict resolution must be explicit; replace-all remains the safe default.

**v1 hook:** every entity already has `uuid`; export format is versioned.

### 10. Plate calculator

- Breakdown of loaded weight into bar + plates during set entry.
- Uses `barWeightKg` (already reserved in settings discussion).

---

## Later / opportunistic

| Feature | Notes |
|---|---|
| Body measurements | Separate from bodyweight; new entity family |
| Progress photos | Local-only media; storage and backup policy needed |
| Health Connect sync | Opt-in export/import of weight and workouts |
| Home-screen widget | Fast weigh-in or resume workout |
| Light theme | Tokens already worth defining in v1 theme file |
| Wear OS companion | Rest timer / quick set logging once timers exist |
| Cloud sync / sharing | Conflicts with "local by construction"; only if product stance changes |
| Standalone 1RM calculator tool | Formula already used for PRs |
| Cardio-specific metrics | Beyond distance/duration already allowed by `TrackingType` |
| Additional locales / in-app language picker | v1 ships EN + ES via device locale only |
| Tablet / landscape layouts | Phone-first in v1 |

---

## Design references in the original draft

When implementing a deferred item, start from these sections in
[PRODUCT_SPEC.md](PRODUCT_SPEC.md) rather than inventing a parallel design:

| Topic | Original sections |
|---|---|
| Weight goals & calorie hook | §5.3 |
| Routines & richer templates | §5.5, data model `Routine` / `TemplateExercise` |
| Supersets, drop sets, warmups, rest timer, checkboxes | §5.6, glossary, `SetEntry` |
| Goal-aware calendar/chart | §5.2 |
| Dashboard goal / next-workout cards | §5.1 |
| Permissions for timer FGS | §7 |

v1 intentionally kept the logging surface flexible so these can land without fighting
"template as a rigid prescription" or "sets require a checkbox."
