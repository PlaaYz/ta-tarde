# Monitor de Sono Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Android app (Galaxy A14 5G, Android 15) that logs sleep through the Google Sleep API, collects a morning check-in, and shows which habits go with bad nights.

**Architecture:** Single-module Android app. Pure Kotlin domain logic (night assembly, insights) lives in `domain/` with no Android imports and is covered by JVM unit tests. Room stores events, nights and check-ins. A BroadcastReceiver ingests Sleep API PendingIntents; WorkManager fires the morning notification; Compose renders four screens.

**Tech Stack:** Kotlin 2.0, AGP 8.7, Compose BOM, Material 3, Room (KSP), WorkManager, play-services-location 21.3.0+, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-07-monitor-de-sono-design.md`

## Global Constraints

- minSdk 29, targetSdk 35, compileSdk 35. Package `dev.tatarde.sono`, app name "Sono".
- No foreground service, no wakelock, no direct sensor reads.
- No notification between 18:00 and the configured check-in time.
- All UI copy in Portuguese (BR).
- Classify events kept 60 days.
- Patterns screen unlocks at ≥ 7 nights; a habit comparison shows only with ≥ 3 nights on each side.
- Derived night: stretches with confidence ≥ 75 lasting ≥ 30 min, inside window 18:00 → 14:00 next day.
- Manual edits are never overwritten; API segments replace DERIVED nights.

## Review Focus

1. Phone rebooted overnight → subscription must be re-registered on `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`. (Task 4)
2. Short wake-up in the middle of the night (confidence dips < 75 for 20 min) → stays one night, not two. Gap merge ≤ 60 min. (Task 1 test `gapUnderAnHourIsSameNight`)
3. Nap at 15:00 → outside window, not a night. (Task 1 test `afternoonNapIgnored`)
4. API segment arrives a day late for a night he already edited → manual kept. (Task 1 test `manualBeatsApi`)
5. Habit answered "yes" every day → no comparison shown (no "without" side). (Task 2 test `noComparisonWithoutBothSides`)

---

### Task 1: Project scaffold + night assembly

**Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/dev/tatarde/sono/domain/Models.kt`, `domain/NightAssembler.kt`, test `app/src/test/java/dev/tatarde/sono/domain/NightAssemblerTest.kt`

**Interfaces — Produces:**
- `data class ClassifySample(val ts: Long, val confidence: Int, val motion: Int, val light: Int)`
- `enum class NightSource { API, DERIVED, MANUAL }`
- `data class NightSpan(val start: Long, val end: Long, val source: NightSource)`
- `object NightAssembler { fun derive(samples: List<ClassifySample>, zone: ZoneId): List<NightSpan>; fun merge(existing: NightSpan?, incoming: NightSpan): NightSpan; fun nightDate(span: NightSpan, zone: ZoneId): LocalDate }`
- `nightDate` = the date of the wake-up (end) — the night of 7→8 is "8".

- [ ] Tests: `continuousSleepIsOneNight`, `gapUnderAnHourIsSameNight`, `shortSleepUnder30MinIgnored`, `afternoonNapIgnored`, `twoSeparateNights`, `manualBeatsApi`, `apiBeatsDerived`, `derivedDoesNotReplaceApi`, `nightDateIsWakeDate`.
- [ ] Run `gradle :app:testDebugUnitTest` → FAIL; implement; → PASS. Commit.

### Task 2: Insights

**Files:** `domain/Insights.kt`, test `domain/InsightsTest.kt`

**Interfaces — Produces:**
- `data class NightSummary(val date: LocalDate, val start: Long, val end: Long, val rating: Int?, val habits: Map<Habit, Boolean>)`
- `enum class Habit(val label: String) { CAFFEINE("Café depois das 16h"), ALCOHOL("Álcool"), SCREEN("Tela na cama"), EXERCISE("Exercício"), NAP("Cochilo") }`
- `data class HabitEffect(val habit: Habit, val withAvg: Double, val withoutAvg: Double, val withN: Int, val withoutN: Int)`
- `data class Patterns(val nights: Int, val avgDurationMin: Int, val bedtimeSpreadMin: Int, val effects: List<HabitEffect>)`
- `object Insights { const val MIN_NIGHTS = 7; const val MIN_SIDE = 3; fun compute(nights: List<NightSummary>, zone: ZoneId): Patterns? }` — null below MIN_NIGHTS. Bedtime spread = std-dev of bedtime minutes on a circle centered on noon (so 23:30 and 00:30 are 60 min apart). Effects sorted by |withAvg − withoutAvg| desc.

- [ ] Tests: `nullBelowSevenNights`, `averageDuration`, `bedtimeSpreadAcrossMidnight`, `habitEffectComputed`, `noComparisonWithoutBothSides`, `unratedNightsExcludedFromEffects`.
- [ ] FAIL → implement → PASS. Commit.

### Task 3: Storage

**Files:** `data/Entities.kt`, `data/Daos.kt`, `data/SonoDb.kt`, `data/Repository.kt`, `data/Prefs.kt`

**Interfaces — Produces:**
- Entities `ClassifyEventEntity(ts PK, confidence, motion, light)`, `NightEntity(date: String PK yyyy-MM-dd, start, end, source: String, edited: Boolean)`, `CheckinEntity(date PK, rating, caffeine, alcohol, screen, exercise, nap, note)`.
- `class Repository(ctx)`: `suspend fun addClassify(list)`, `suspend fun addSegment(start, end)`, `suspend fun rebuildDerived()` (derive over last 36 h of samples, merge per night), `suspend fun editNight(date, start, end)`, `suspend fun saveCheckin(CheckinEntity)`, `fun nights(): Flow<List<NightSummary>>`, `fun samplesBetween(a, b): Flow<List<ClassifySample>>`, `suspend fun pruneOld()`, `suspend fun wipe()`.
- `Prefs`: `checkinHour/minute` (default 9:00), `onboarded`.
- [ ] `gradle :app:assembleDebug` compiles. Commit.

### Task 4: Sleep API wiring

**Files:** `sleep/SleepSubscriber.kt`, `sleep/SleepReceiver.kt`, `sleep/BootReceiver.kt`, manifest.

- `SleepSubscriber.subscribe(ctx)` — `requestSleepSegmentUpdates(pi, SleepSegmentRequest(SEGMENT_AND_CLASSIFY_EVENTS))`, PendingIntent `FLAG_MUTABLE` (Play Services fills extras). No-op without `ACTIVITY_RECOGNITION`.
- `SleepReceiver` — `goAsync()`, parse with `SleepSegmentEvent.hasEvents/extractEvents`, `SleepClassifyEvent.hasEvents/extractEvents`, write via Repository, call `rebuildDerived()`, then `finish()`.
- `BootReceiver` — `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED` → subscribe.
- [ ] Compiles. Commit.

### Task 5: Morning check-in notification

**Files:** `checkin/CheckinWorker.kt`, `checkin/Scheduler.kt`

- `Scheduler.schedule(ctx)` — unique one-time work at next check-in time (`ExistingWorkPolicy.REPLACE`); worker re-schedules itself for the next day. Called from app start, boot and settings change.
- Worker posts notification "Como foi tua noite?" (channel "checkin") only if no check-in for today; tap opens app on Hoje.
- Also runs `pruneOld()`.
- [ ] Compiles. Commit.

### Task 6: UI

**Files:** `MainActivity.kt`, `ui/theme/Theme.kt`, `ui/OnboardingScreen.kt`, `ui/TodayScreen.kt`, `ui/HistoryScreen.kt`, `ui/PatternsScreen.kt`, `ui/SettingsScreen.kt`, `ui/NightChart.kt`, `ui/Format.kt`

- Dark theme by default (it's used at night/morning).
- Onboarding: 3 steps — activity permission, notification permission, Samsung "Nunca suspender" (intent `com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY` with `activity_type=2` → fallback `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`).
- Hoje: last night card, Canvas chart of confidence over the night, edit dialog (time pickers), check-in card (5 rating buttons + 5 toggle chips + note).
- Histórico: LazyColumn of nights with duration bar and rating.
- Padrões: locked state "faltam N noites"; otherwise sentences from `Patterns`.
- Ajustes: check-in time, reopen permissions, wipe data (confirm), medical notice text.
- [ ] Compiles; re-subscribe + schedule in `MainActivity.onCreate`. Commit.

### Task 7: Signed APK

- Generate release keystore outside repo (scratch + copy to user-visible dir), sign `assembleRelease` with R8 off (small app, avoid Play Services keep-rule surprises), deliver `sono.apk`.
- [ ] `apksigner verify` passes. Commit build config (no keystore). Push.
