# StrengthLog

[![CI](https://img.shields.io/github/actions/workflow/status/apoorvsingh090/strengthlog/ci.yml?branch=main)](https://github.com/apoorvsingh090/strengthlog/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)
[![tests](https://img.shields.io/badge/tests-24%20unit%20tests-brightgreen.svg)](app/src/test)

A local-only Android strength-training tracker: log workouts, build templates, and track your powerlifting level — no account, no internet access, no data leaves your device.

Clones the core of [my.strengthlevel.com](https://my.strengthlevel.com) as a native app.

## Screenshots

The UI is Material 3 Compose. To capture fresh screenshots, run the app and use
Android Studio's **Logcat → screenshot** tool or `adb exec-out screencap`, then drop
PNGs into `docs/screenshots/` and wire them up here.

| Screen | What it shows |
| --- | --- |
| Workouts | Logged sessions, grouped by date, with volume and exercise counts |
| Log workout | Adding exercises, sets, reps, weight, warm-ups, and bodyweight |
| Exercise report | Per-exercise history chart with best set, estimated 1RM, and level |
| Templates | Reusable templates you can start a session from in one tap |
| Profile / Powerlifting | Bodyweight, gender, calc screens, 1RM calculator, and Wilks/lift level |

## Features

- **Workout logging** — exercises, sets, reps, weights, warm-up sets, bodyweight, date/time pickers
- **Templates** — reusable workout templates, start a session in one tap
- **Exercise library** — 160-exercise catalog (seeded on first launch) + custom exercises
- **Reports & charts** — per-exercise history, best sets, estimated 1RM progression
- **Powerlifting level** — squat/bench/deadlift standards with percentile estimate and Wilks score
- **1RM calculator** — Epley and related estimators
- **CSV import/export** — round-trips the app's own format and imports exports from my.strengthlevel.com (weights converted lb→kg automatically)

## Architecture

Single-module (`:app`) MVVM app with manual dependency injection — no Hilt/Koin, the
whole graph is built once in `AppContainer`.

```text
LolMaxApp ──> AppContainer ──> AppViewModelFactory ──> ViewModels
                                                        │
                                                        ▼
                                 ui/ (Compose) ──> data/repository/ ──> data/local/ (Room)
                                                        │
                                                        └──> domain/ (pure Kotlin)
```

- `domain/` — **pure Kotlin, no Android imports**: `OneRepMax` (Epley, %1RM table),
  `StandardsEngine` (level + percentile from thresholds), `Wilks`, `LevelThresholds`,
  and `ExerciseSetStats`. This is what the unit tests exercise.
- `data/local/` — Room `LolMaxDatabase` (`lolmax.db`), entities, DAOs, and
  `SeedingCoroutine` which loads the bundled catalogs on first launch.
- `data/repository/` — `WorkoutRepository`, `ExerciseRepository`, `ProfileRepository`,
  `StatsRepository`, `TemplateRepository`, `StandardsRepository`.
- `data/csv/` — `Csv` importer/exporter (own format + `my.strengthlevel.com` exports).
- `di/` — `AppContainer` + `AppViewModelFactory` (manual constructor injection).
- `ui/` — Compose screens grouped by feature (`workouts`, `exercises`, `templates`,
  `profile`, `navigation`, `theme`, `util`); each ViewModel exposes `StateFlow`.
- `app/src/main/assets/` — seeded data: `exercises.json` (160 exercises) and
  `standards.json` (83 strength standards).

Data flows one way: Compose → ViewModel (`StateFlow`) → Repository → Room DAO → SQLite.
The UI never talks to the database directly.

## Strength standards dataset

`app/src/main/assets/standards.json` holds 83 strength-standard entries keyed by
exercise slug (e.g. `bench-press`, `squat`, `deadlift`, `pull-ups`):

```json
"bench-press": { "type": "ratio", "male": [0.5, 1.0, 1.25, 1.5, 2.0],
                                          "female": [0.3, 0.5, 0.75, 1.1, 1.45] }
```

- Each array is the five thresholds `[beginner, novice, intermediate, advanced, elite]`.
- `type: "ratio"` — threshold is **1RM divided by bodyweight** (e.g. a male benching
  `1.0×` bodyweight lands at Novice).
- `type: "reps"` — threshold is a **rep count** for bodyweight movements (e.g. pull-ups),
  so the "weight" compared against the band is your best set's reps.
- `StandardsEngine.levelFor` returns the highest band you meet; `percentileFor`
  piecewise-linearly interpolates between the published anchors 5 / 20 / 50 / 80 / 95 %
  and clamps garbage/non-finite input to 0.
- **Caveat**: these are approximate population standards in the style of
  [Strength Level](https://strengthlevel.com), not medical or coaching advice. They are
  used only to derive a fun "level" badge and percentile.

**Updating the data:** edit `standards.json`, then run the unit tests
(`./gradlew testDebugUnitTest`). `DomainTest` and `StrengthEdgeCaseTest` guard the math
(threshold ordering, anchor values, interpolation, clamps) so a bad edit fails CI.

## Stack

- Kotlin + Jetpack Compose (Material 3)
- Room (local SQLite, schema exported to `app/schemas/`)
- MVVM with `StateFlow`
- Gradle 8.10.2 / AGP 8.7.3 / Kotlin 2.0.21 / Compose BOM 2024.12.01

## Build

```bash
# JDK 17, Android SDK with platform android-35
./gradlew assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # 24 unit tests (standards, 1RM, Wilks, CSV, edge cases)
```

Requires `local.properties` with `sdk.dir=...` (generated by Android Studio, git-ignored).

## CSV format

```
date,title,bodyweight_kg,exercise,set_number,weight_kg,reps,is_warmup,duration_minutes,start_minute,end_minute
```

Also accepts my.strengthlevel.com exports:
`Date Lifted,Exercise,Weight (kg),Weight (lb),Reps,Bodyweight (kg),...` — date format `YYYY-MM-DD` or `DD-MM-YYYY`.

Re-importing the same file is idempotent: imports are skipped by per-workout content fingerprint, never by title.

## Privacy

- No `INTERNET` permission is declared in `app/src/main/AndroidManifest.xml` — the app
  is offline by construction and cannot phone home even if a dependency wanted to.
- `android:allowBackup="false"` — your training log is not swept into device backups.
- Everything lives in `lolmax.db` (Room) on-device.
- CSV export writes via the Storage Access Framework to a location you pick.

## Contributing

Contributions welcome — see [CONTRIBUTING.md](CONTRIBUTING.md) for setup,
branch/PR conventions, and Room schema rules. Please read the
[Code of Conduct](CODE_OF_CONDUCT.md) first, and use the issue templates for
bugs and feature ideas. Good first issues are labelled
[`good first issue`](https://github.com/apoorvsingh090/strengthlog/labels/good%20first%20issue).

## Security

Report vulnerabilities privately via
[GitHub Security Advisories](https://github.com/apoorvsingh090/strengthlog/security/advisories);
see [SECURITY.md](SECURITY.md).

## License

[MIT](LICENSE)
