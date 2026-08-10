# Contributing

Engineering conventions: [ARCHITECTURE.md](ARCHITECTURE.md). Product: [PRODUCT_SPEC_V1.md](PRODUCT_SPEC_V1.md).

## One-time git hooks setup

From the repo root:

```bash
git config core.hooksPath .githooks
```

Use **JDK 21** for Gradle (see `mise.toml` and `gradle/gradle-daemon-jvm.properties`).
Detekt 1.23 does not run on JDK 25+.

```bash
mise install   # installs Java 21.0.2 from mise.toml
git config core.hooksPath .githooks
```

Hooks (do not use `--no-verify` unless a human explicitly allows it):

| Hook | Runs |
|---|---|
| `pre-commit` | `./gradlew spotlessApply detekt lintDebug` (re-stages Spotless fixes) |
| `pre-push` | `./gradlew test` |

## Branching (agents)

- Create a **separate branch per feature** from an up-to-date `master` (or agreed base).
- Name branches plainly, e.g. `feature/bodyweight-logging`, `feature/workout-finish`.
- Do not commit unrelated features on the same branch.

## Commits (agents)

After the change is done and hooks pass:

1. Prefer one logical commit per slice checkpoint (or a small series of clear commits).
2. **Title:** plain imperative sentence, ~50–72 characters, no trailing period.
   - Good: `Add bodyweight Room entity and DAO`
   - Avoid: `data: Add bodyweight DAO`, `WIP`, `fix stuff`
3. **Body:** concise bullets explaining what changed and why:

```text
Add bodyweight Room entity and DAO

- Introduce BodyWeightEntry with uuid and unique date
- Add DAO upsert/history queries
- Cover mapping with unit tests
```

4. Never commit `local.properties`, keystores, or secrets.
5. If user-visible behaviour changed, update `PRODUCT_SPEC_V1.md` in the same change when required by architecture rules.

## Quality gate (manual)

```bash
./gradlew spotlessCheck detekt lintDebug test
```

## Feature workflow

Vertical slice: domain (+ tests) → data → presentation → ui → quality gate → commit on the feature branch.
