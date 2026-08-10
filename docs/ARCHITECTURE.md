# trackGym — Architecture

Engineering conventions for the Android app. Product behaviour is defined in
[PRODUCT_SPEC_V1.md](PRODUCT_SPEC_V1.md). Deferred work lives in
[FUTURE_RELEASES.md](FUTURE_RELEASES.md). Agents must also follow the Cursor rules in
`.cursor/rules/`.

**Stack (locked):** Kotlin, Jetpack Compose, Room, DataStore, single app module, offline-only
(no `INTERNET` permission). Locales: English (default) + Spanish (system-driven).

**Toolchain notes (scaffolding):**

- Gradle daemon JVM is pinned to **21** (`gradle/gradle-daemon-jvm.properties`); use `mise.toml`
  (Java 21.0.2). Detekt 1.23 cannot run on JDK 25+.
- AGP 9 built-in Kotlin + new DSL are temporarily disabled (`android.builtInKotlin=false`,
  `android.newDsl=false`) so Room/KSP works. Revisit before AGP 10.

---

## 1. Purpose

trackGym is a private, local training log. Architecture goals:

- Keep UI, logic, and persistence in separate layers with one responsibility each.
- Make domain rules unit-testable without Compose or Room.
- Avoid god screens/files that own database access, business rules, and UI together.
- Stay simple enough for parallel agents: clear package homes, vertical feature slices.

---

## 2. Layers and dependencies

```mermaid
flowchart TB
  ui[ui_Compose]
  presentation[presentation_ViewModels]
  domain[domain_UseCases_and_Ports]
  data[data_Room_DataStore]
  ui --> presentation
  presentation --> domain
  data --> domain
```

| Layer | Responsibility | May depend on |
|---|---|---|
| **ui** | Compose screens, components, navigation host, collecting ViewModel state | `presentation` only |
| **presentation** | ViewModels, `UiState`, `UiEvent` | `domain` only |
| **domain** | Models, repository **interfaces**, use cases, pure logic (`Result`/`Outcome`) | Nothing Android / Room / Compose |
| **data** | Room entities/DAOs, DataStore, repository **implementations**, mappers | `domain` (implements ports) |

**Hard rules**

- `ui` must never import Room, DAOs, DataStore, or `data` types.
- `presentation` must never import Room entities or DAOs.
- `domain` must not import Android framework APIs (no `Context`, no Compose, no Room).
- `data` maps persistence types ↔ domain models at the boundary; domain never sees `@Entity`.

```kotlin
// BAD — Composable talking to persistence
@Composable
fun WeightScreen(dao: BodyWeightDao) { ... }

// GOOD — Composable talks to ViewModel only
@Composable
fun WeightScreen(viewModel: WeightViewModel) { ... }
```

---

## 3. Package layout (single module)

Under the app module source root (exact applicationId TBD by humans):

```
.../ui/                 # screens, shared components, theme, NavHost
.../presentation/       # ViewModels, UiState, UiEvent (group by feature)
.../domain/
      model/
      repository/       # interfaces only
      usecase/
      result/           # Outcome / Result types
.../data/
      local/            # Room DB, entities, DAOs, migrations
      datastore/
      repository/       # implementations
      mapper/
```

Prefer feature subpackages inside `ui` and `presentation` (e.g. `ui.weight`, `presentation.workout`)
without splitting Gradle modules in v1.

Soft cap: if a file grows past ~350–400 lines, split by responsibility before adding more
behaviour.

---

## 4. Use cases vs repositories

**Repositories** (interfaces in domain, impls in data) own CRUD and queries.

**Use cases** wrap non-trivial flows that encode product rules, for example:

- Start workout from template (pre-create exercises/sets, wire comparison)
- Finish workout (discard empty sets, stamp `finishedAt`, trigger PR recompute)
- Compute trend weight / dashboard momentum
- Apply PR recomputation rules

Simple “save note on exercise” can call a repository from the ViewModel without a use case.

One use case ≈ one user intention. Prefer small, named classes over a single mega-interactor.

---

## 5. Manual dependency injection

No Hilt/Koin in v1. Use a **composition root** created at app start (e.g. `AppContainer` held by
`Application`):

1. Build Room DB, DataStore, repositories, use cases once.
2. Expose factories for ViewModels that take those dependencies in constructors.
3. Screens obtain ViewModels through that factory / `ViewModelProvider.Factory`.

ViewModels and use cases must not construct the database themselves.

```kotlin
// BAD
class WorkoutViewModel : ViewModel() {
  private val db = AppDatabase.build(...) // hidden dependency
}

// GOOD
class WorkoutViewModel(
  private val finishWorkout: FinishWorkout,
) : ViewModel()
```

---

## 6. Async

- **Coroutines only** — no `Thread`, `AsyncTask`, or RxJava.
- ViewModels launch work in **`viewModelScope`** (cancelled when the VM is cleared).
- Database / file I/O runs on **`Dispatchers.IO`** (usually inside the data layer).
- Heavy pure CPU work may use **`Dispatchers.Default`**.
- UI state updates on Main (Compose/`StateFlow` collectors).
- **Never** use `GlobalScope`.

---

## 7. Errors and user feedback

- Expected failures return a domain **`Result` / `Outcome`** (e.g. cannot delete exercise with
  history, invalid import file). Do not use exceptions for normal control flow.
- Unexpected bugs may throw; do not surface stack traces in the UI.
- UI maps failures to short snackbars/dialogs (see product spec action-feedback rules).

---

## 8. Navigation

- One root **NavHost** in the app shell owns the back stack.
- Destinations use **typed routes** (sealed type or type-safe Navigation API) with explicit
  arguments — no scattered string concatenation.
- ViewModels emit navigation **events**; Composables / the nav host execute `NavController`
  calls. ViewModels do not hold `NavController`.

---

## 9. Persistence and migrations

- Room for structured data; DataStore for settings (as in the product spec).
- Every schema change ships with a **Room `Migration`** and a **migration test**.
- Commit Room schema exports.
- **Do not** enable `fallbackToDestructiveMigration()` in release builds (silent data loss).

---

## 10. Testing

| Change | Minimum tests |
|---|---|
| New or changed domain logic / use case | Unit tests (mandatory) |
| Non-trivial ViewModel state/events | ViewModel unit tests |
| Entity/DAO/schema change | Room in-memory or migration tests |
| Critical UI flows | Compose UI tests selectively — not every screen |

**Fakes:** put repository fakes under test sources (e.g. `src/test/.../fakes`). Unit-test domain
and ViewModels against fakes of domain interfaces — do not mock Room DAOs in domain tests.

Pragmatic bar: no hard coverage %, but no feature is done without the tests above that apply.

---

## 11. Logging

- Debug builds may log freely for development.
- Release: warn/error only.
- **Never** log PII or sensitive workout/weight/notes content (weights, personal notes, export
  payloads).

---

## 12. Localization (English + Spanish)

All user-facing text is localized. **English is the default** (`res/values/`). **Spanish** lives in
`res/values-es/`. The app follows the **device locale** (no in-app language picker in v1): a phone
set to Spanish shows Spanish; otherwise English (and Android’s usual locale fallback).

### Rules

- No hardcoded user-facing strings in Composables, ViewModels, or resources used as copy
  (labels, buttons, empty states, snackbars, content descriptions, notification copy, plurals).
- Every string **key** present in one locale file must exist in the other (full EN ↔ ES parity).
  Same for `plurals` and `string-array` used in the UI.
- Prefer `stringResource` / `pluralStringResource` in Compose; pass string resources or already-
  resolved UI strings into ViewModels only when necessary (prefer resource IDs or domain codes
  mapped at the UI edge).
- Enable Android Lint **MissingTranslation** / **ExtraTranslation** as errors once the project
  exists; fix before considering a slice done.
- **User-authored content** (notes, custom exercise names, template names the user typed) is
  stored as-is and not auto-translated.
- **Seeded exercise names** and other shipped catalog copy must also have EN and ES counterparts
  (string resources or locale fields in seed data) — do not ship English-only catalog labels.

```kotlin
// BAD
Text("Finish")
Snackbar { Text("Workout saved") }

// GOOD
Text(stringResource(R.string.action_finish))
Snackbar { Text(stringResource(R.string.msg_workout_saved)) }
```

Parity checklist for agents: when adding or renaming a key in `values/strings.xml`, update
`values-es/strings.xml` in the same change (and the reverse).

---

## 13. Feature workflow (agents)

Build **vertical slices**, not horizontal layers across the whole app:

1. Domain models / ports / use case (+ unit tests)
2. Data implementation (+ DAO/migration tests if schema touched)
3. Presentation (ViewModel + state)
4. UI (Compose + navigation wiring)
5. Quality gate

**Definition of Done**

1. Behaviour matches [PRODUCT_SPEC_V1.md](PRODUCT_SPEC_V1.md) for the slice.
2. Required tests for the change type exist and pass.
3. No layer violations.
4. Quality gate passes (once Gradle is configured):

   ```bash
   ./gradlew spotlessCheck detekt lintDebug test
   ```

   (Include `connectedDebugAndroidTest` or migration test tasks when schema work requires them.)

   Local git hooks: see [CONTRIBUTING.md](CONTRIBUTING.md). `pre-commit` runs format + lint;
   `pre-push` runs unit tests. Agents use one feature branch per slice and plain commit titles.

5. EN and ES string (and plural) keys stay in parity; no new hardcoded user-facing copy.
6. If user-visible behaviour changed, update `PRODUCT_SPEC_V1.md` or its open questions in the
   same change. Pure refactors need no spec edit. New deferred ideas go to
   `FUTURE_RELEASES.md` — do not silently expand v1 scope.

---

## 14. Out of scope for agents

Owned by humans unless explicitly requested:

- Final `applicationId` / namespace for Play Store
- Signing keystores, passwords, Play App Signing
- Committing secrets (`.jks`, API keys — none expected for offline v1)

Use a placeholder applicationId until a human sets the real one.

---

## 15. Related docs

| Doc | Role |
|---|---|
| [PRODUCT_SPEC_V1.md](PRODUCT_SPEC_V1.md) | Authoritative v1 product behaviour |
| [PRODUCT_SPEC.md](PRODUCT_SPEC.md) | Original full draft (includes deferred designs) |
| [FUTURE_RELEASES.md](FUTURE_RELEASES.md) | Post-v1 backlog |
| [.cursor/rules/](../.cursor/rules/) | Agent-enforced short rules |
