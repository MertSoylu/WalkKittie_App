# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

WalkKittie (package `com.mert.paticat`): a virtual-pet Android app where real-world steps feed and cheer up a cat.

## Build & Test Commands

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"   # Git Bash; Gradle needs this JDK
./gradlew assembleDebug                      # APK → app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest                  # unit tests (JVM)
./gradlew testDebugUnitTest --tests "com.mert.paticat.WalkEngineTest"   # single class
./gradlew connectedAndroidTest               # instrumented tests (needs device/emulator)
```

Emulator DB inspection: `adb shell run-as com.mert.paticat sqlite3 databases/paticat_database`. The emulator has no step sensor.

## Architecture

Clean Architecture + MVVM. Flow: Room/DataStore → Repository (`data/repository`, interfaces in `domain/repository`) → `@HiltViewModel` exposing `StateFlow<UiState>` → Compose screen (`collectAsStateWithLifecycle()`, never `collectAsState()`).

- `domain/model/` holds pure game rules that are unit-tested: cat state/decay (`Cat.kt`), economy (`EconomyConfig`), cosmetics catalog, fish catalog, `TrailPuzzle`, walk sessions.
- Entity ↔ domain mapping only in `data/local/Mappers.kt`.
- Hilt: interface→impl in `di/RepositoryModule.kt`, DB/DAO/DataStore in `di/DatabaseModule.kt`.

### Step counting & walks (root package)
- `StepCounterService` (foreground) reads `TYPE_STEP_COUNTER`; readings go through `StepLedger`, which persists a per-day baseline (`StepBaselineCalculator`, `StepStateStore` with `commit()`) so totals survive reboots/process death and gold is never paid twice.
- `StepCounterManager` = control plane (on/off switch, permissions, service start, watchdog schedule, live UI counter).
- `WalkSessionManager` runs an active walk; `StepLedger` hands it new step ranges so walk steps are not also paid as passive steps. `WalkEngine.kt` holds pure tempo/cadence/reward rules.
- Workers: `CatStatusWorker` (hunger/mood decay + throttled reminder), `StepWatchdogWorker` (restarts the service if lost). `BootReceiver` restarts after reboot. `widget/` is a Glance widget updated via `WidgetUpdater`.

### UI
- Navigation: `ui/navigation/Screen.kt` routes `onboarding`, `main`, `settings`, `walk`, `activities`, `activities/{fishing,trail,firefly,purr}`. `main` is a pager with three tabs (Today / Cat / History) in `ui/screens/main`.
- `ui/designsystem/` is the "sticker storybook" design system (`StickerSurface`, `KittieButton`, `PaperBackground`, `LivingCat`…); theme colors via `Kittie.colors` (light + dark). Reuse these instead of raw Material components.
- Cat art: `catDrawable(state, hunger)` in `CatArt.kt` picks `R.drawable.cat_*` (tired variants when hunger < 45); `LivingCat(poseRes = …)` forces a pose. Hats/collars are drawn in code in `Outfits.kt`, positioned by per-drawable `anchorFor(res)` — **re-measure anchors whenever cat art changes**. Scenes are code-drawn in `SceneBackdrop`.
- For generating/integrating images (Google Flow, cutout script, icon), use the project skill `.claude/skills/kittie-assets`.

## Key Conventions

### Room
- Schema version **19**, `exportSchema = false`. Every schema change needs a named migration in the `PatiCatDatabase` companion: `val MIGRATION_X_Y = object : Migration(X, Y) { … }`, registered in `DatabaseModule`.
- `CatEntity` is single-row (always `id = 1`).
- `EconomyEventEntity` must stay **index-free**: `MIGRATION_16_17` drops the legacy indices; adding `@Index` back makes Room's validation crash on upgrade.

### Strings
- UI strings in `res/values/` (Turkish, default) and `res/values-en/`; add both. Newer feature strings live in `strings_ui_b.xml`.

### Ads & Privacy
- No ads, analytics or network SDKs (AdMob/UMP removed in 2.0; the app has no INTERNET permission). Adding any SDK that collects data means updating the in-app policy (`privacy_t*`/`privacy_b*` strings), `docs/privacy-policy.html` and the Play Data safety form.

### Dependency Versions
- All library versions in `gradle/libs.versions.toml`; update only there. Exception: WorkManager + hilt-work are declared inline in `app/build.gradle.kts` — keep them there.

### Git
- After every commit, always push to `origin main` (`git push origin HEAD:main`, fast-forward), and move local `main` too.
  Work happens on `release/*` branches. If origin/main has diverged, never force-push: ask first.

## Response Efficiency

- Default: concise (max 250 words). No explanations unless requested.
- Prefer diffs / modified functions only. No decorative formatting.
- Bug fixes: focus on the error only, minimal steps.
