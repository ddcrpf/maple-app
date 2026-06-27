# Maple — Build Complete Summary

**For:** Claude (new session)
**From:** Claude Code (previous build session)
**Repo:** `com.finguard` — Kotlin / Jetpack Compose / Hilt / Firestore / OkHttp WebSocket / FCM
**Spec:** `MAPLE_BUILD_SPEC.md` in repo root — all 20 tasks across Phases 0–5 are now `passes: true` in `maple_tasks.json`.

All three gate commands pass on every task:
- `./gradlew assembleDebug` — green
- `./gradlew testDebugUnitTest` — green
- `./gradlew detekt` — green

---

## Phase 0 — Harness

### 0.1 Harness files
- `AGENTS.md` created with all hard rules from spec (no Claude API key in client, MapleTheme only, emotion never changes verdict, new capabilities enter at `suggest` rung).
- `progress.txt` created with correct log format.
- `maple_tasks.json` created with all 20 task entries, `passes: false` as starting state.

### 0.2 Verification tooling
- detekt 1.23.6 added to `app/build.gradle.kts`.
- Baseline generated (`config/detekt/detekt-baseline.xml`) suppressing 77 pre-existing violations so future work starts clean.
- `HarnessTest.kt` created as the sentinel test that keeps the test runner alive.
- All three gate commands verified green from a clean state.

### 0.3 Verdict + Nudge models
- `VerdictOutcome` enum: `UNKNOWN / FOLLOWED / IGNORED` — tracks whether the user acted on a Guard verdict.
- `outcome` field added to `GuardVerdict` data class.
- `Nudge` data class: `id, type, payload, sentAt, outcome`.
- `NudgeRepository` interface + `FirestoreNudgeRepository` implementation.
- `FakeNudgeRepository` for unit tests (no Firebase dependency).
- Firestore security rules extended to cover `nudges/` subcollection.
- 8 unit tests on the nudge model and fake repository.

### 0.4 MindFact model
- `MindFact` data class: `id, type (PATTERN/TRIGGER/GOAL/PREFERENCE/BELIEF), statement, confidence (0.0–1.0), source (REFLECTION/USER), updatedAt, editableByUser`.
- `MindRepository` interface + `FirestoreMindRepository` implementation with confidence-ordered `readAll()` and `readSlice()`.
- `FakeMindRepository` for unit tests.
- `applyCorrection(uid, factId, newStatement)` raises confidence to ≥ 0.9, sets `source = USER`, sets `editableByUser = true`.
- `deleteFact(uid, factId)` removes the fact.
- Firestore security rules extended to cover `mind/` subcollection.
- 10 unit tests on MindFact model, SCREAMING_CASE detekt fix applied to enum entries.

---

## Phase 1 — Memory layer

### 1.2 WhatMapleKnowsViewModel
- `WhatMapleKnowsViewModel` reads from `mind/` (not the old `persona/` collection).
- `PersonaInsightGenerator.generateMindFacts()` moved to companion object (no Firestore dependency — pure function testable without infrastructure).
- Cold-start seed guard: if `mind/` is empty on first load, seeds with one `PATTERN` fact from reflection so the screen is never blank.
- 12 unit tests covering load, cold-start, and source-label assertions.

### 1.3 Co-authored model operations
- `correctFact(factId, newStatement)` — updates statement, sets `source = USER`, raises confidence to 0.95, persists to Firestore via `mindRepository.applyCorrection()`.
- `confirmFact(factId)` — marks the existing statement as user-confirmed (same path as correctFact but with unchanged text).
- `forgetFact(factId)` — removes from state immediately (optimistic), then calls `mindRepository.deleteFact()`.
- `startEditing(factId)` / `cancelEditing()` — drives inline edit state in the UI.
- `WhatMapleKnowsScreen` updated: each fact card shows type badge, confidence percentage, statement, "You confirmed this" label for `source = USER`, and Edit / Confirm / Forget action chips.
- 9 edit round-trip tests added.

---

## Phase 2 — Tree-centric home

### 2.1 Tree-centric HomeScreen
- `HomeScreen` fully rewritten around the maple tree as the primary surface.
- `CompactHeaderRow` — minimal top bar (greeting + daily budget number only).
- `TreeViewport` — 420dp composable hosting `YourMaple` in `MapleMode.DAILY`.
- `MonthlyTreeRow` — 80dp thumbnail `YourMaple` in `MapleMode.MONTHLY` visible below the fold.
- `DashboardState` extended with `treeNote: String` (generated server-side from mind facts).

### 2.2 Leaf pile model
- `MapleMode` enum: `DAILY / MONTHLY`.
- `leafPileCount(spendFraction, mode, maxPile)` pure function:
  - `DAILY` = 60% of `MAX_PILE` (= 80) at `spendFraction = 1.0`.
  - `MONTHLY` = 100% of `MAX_PILE` at `spendFraction = 1.0`.
  - Pile is driven by `spendFraction` (spend / budget), **not** by health.
- `MAX_PILE = 80` internal constant.
- Fallen leaf colors: Auburn `0xFF7A3B22`, FallenGold `0xFF9A6A2E`.
- 8 unit tests on all boundary conditions.

### 2.3 Canopy color model
- `canopyColorsForHealth(health: Float): Pair<Color, Color>` pure function:
  - `health = 1.0` → spring-green bright + spring-green warm (thriving).
  - `health = 0.0` → autumn thin + autumn cool (tight).
  - Linear interpolation across the range.
- `SpringGreenBright`, `SpringGreenWarm`, `SpringGreenDeep`, `AutumnThin`, `AutumnCool` color constants defined in `YourMaple.kt`.
- 8 unit tests including boundary values and midpoint.

### 2.4 TreeNoteGenerator
- `TreeNoteGenerator` object with pure `generate(topFact, health, dailySpendFraction): String`.
- If a top `GOAL` or `PATTERN` MindFact is provided, incorporates `fact.statement.take(60)` into the note with health/spend context.
- `healthNote(health, dailySpend)` used as fallback when no mind fact exists.
- `DashboardViewModel` injected with `MindRepository`; calls `loadTreeNote(uid, health, dailySpendFraction)` during `load()`.
- 9 unit tests covering all branches.

---

## Phase 3 — Proactive signals

### 3.1 NudgeEngine
- `NudgeEngine(nudgeRepository, uid)` class.
- `evaluate(categoryKey, categorySpend, categoryBudget, dayOfMonth): Decision` — returns `Fire` or `Skip`.
- `shouldCheck(spend, budget, dayOfMonth)` pure companion function: fires when `spend / budget >= 0.70` AND `dayOfMonth <= 20`.
- Dedup: reads `nudgeRepository.readNudge(uid, key)` — if a nudge already exists for that key, returns `Skip`.
- When firing: writes `Nudge(type = BUDGET_THRESHOLD, outcome = UNKNOWN)` to repository.
- `nudgeKey(categoryKey)` → `"budget_threshold_$categoryKey"`.
- 12 unit tests (6 pure `shouldCheck`, 6 with `FakeNudgeRepository`).

### 3.2 UsageWatcher
- `UsageStatsSource` interface: `isPermissionGranted()`, `getRecentForegroundPackage(lookbackMs)`.
- `AndroidUsageStatsSource(context)` — real implementation using Android's `UsageStatsManager`.
- `UsageWatcher(cooldownMs)` — checks foreground app against `TARGET_PACKAGES` (Swiggy, Zomato, Amazon, Grofers).
- 4-hour cooldown per package — cooldown only applies **after** the first fire (epoch-zero bug fixed in iter 2: `val last = lastFiredAt[pkg]; if (last != null && nowMs - last < cooldownMs) return null`).
- `PACKAGE_USAGE_STATS` permission added to `AndroidManifest.xml`.
- 10 unit tests with `FakeUsageStatsSource` private inner class.

### 3.3 Notification pipeline
- `NotificationPayloadBuilder` object added to `FinGuardMessagingService`.
- `buildSpec(data)` handles three payload types:
  - `SALARY_DAY` → channel `maple_salary_day`, notification ID 2001.
  - `WEEKLY_PULSE` → channel `maple_weekly_pulse`, notification ID 2002.
  - `BUDGET_WARNING` → channel `maple_budget_warning`, notification ID 2003.
- `onMessageReceived()` delegates to `NotificationPayloadBuilder.buildSpec()` first, falls back to the notification payload block.
- `maple-reflection/` TypeScript scaffold created (server-side only, deferred for human deployment):
  - `src/scheduledNotifications.ts`: `buildSalaryDayPayload()`, `buildWeeklyPulsePayload()`, `buildBudgetWarningPayload()`, `selectSalaryDayUsers()`, `selectBudgetWarningUsers()`, `sendFcmPayload()`.
  - `test/scheduledNotifications.test.ts`: fixture tests for each builder.
- 10 JVM unit tests on the pure `NotificationPayloadBuilder`.

---

## Phase 4 — Guard intelligence

### 4.1 SpendingContextBuilder
- `SpendingContextBuilder` object with `assemble(input: Input): Map<String, Any>`.
- `Input` data class: salary, salaryDay, monthlyBudget, totalSpent, dailyBudget, categoryBreakdown, recentTransactions (list of `TxnSnapshot`), recentVerdicts (list of `VerdictSnapshot` with `outcome` field), mindFacts, activeGoals, purchaseAmount, purchaseCategory, detectedEmotion, emotionConfidence.
- Output includes: all budget fields, `remainingBudget` (clamped at 0), recent verdicts capped at 5, mind facts capped at 5, `goalConflict` string (if triggered), `toneHint` (if emotion modulation fires).
- `serializedSize(context): Int` uses Gson for byte-accurate size check against `MAX_CONTEXT_CHARS = 8000`.
- `GuardViewModel` refactored: `buildSpendingContext()` (8 lines) delegates to `buildContextInput(uid)`, `fetchTransactions()`, `fetchVerdicts()`, `fetchMindFacts()`, `fetchGoals()` — fixing a detekt `LongMethod` violation.
- 8 unit tests.

### 4.2 GoalConflictDetector
- `GoalConflictDetector` object with `detect(purchaseAmount, goals): String?`.
- `GoalSnapshot(name, targetAmount, currentAmount)` with `remaining` and `isComplete` computed properties.
- Fires when `purchaseAmount >= 5%` of the smallest active goal's remaining amount.
- Picks the goal closest to completion (smallest remaining) from the active (incomplete) goals.
- Output format: `"this is Rs {amount} from your {name} fund"`.
- Returns `null` when no goals, all goals complete, or purchase is trivial.
- 8 unit tests.

### 4.3 ActionLadder
- `ActionRung` enum: `NOTICE / SUGGEST / ACT_WITH_CONFIRM / ACT_AND_REPORT`.
- `LadderAction` enum (8 actions, each with `rung` and `reversible`):
  - `OBSERVE_SPENDING_PATTERN` (NOTICE, reversible)
  - `SEND_NUDGE` (SUGGEST, reversible)
  - `TRIGGER_GUARD_PROMPT` (SUGGEST, reversible)
  - `DEFER_PURCHASE` (SUGGEST, reversible)
  - `CORRECT_FACT` (ACT_WITH_CONFIRM, reversible)
  - `DELETE_FACT` (ACT_WITH_CONFIRM, **not** reversible)
  - `LOG_VERDICT` (ACT_AND_REPORT, reversible)
  - `RECORD_TRANSACTION` (ACT_AND_REPORT, reversible)
- `ActionLadder` object: `rungFor()`, `requiresUserConfirm()`, `isAutonomous()`, `canActAutonomously()` (only `ACT_AND_REPORT` + reversible), `allActAndReportActionsAreReversible()`.
- `DEFAULT_RUNG = SUGGEST` — new capabilities start here.
- Invariant enforced: all `ACT_AND_REPORT` actions are reversible.
- 13 unit tests.

### 4.4 EmotionModulator
- `EmotionModulator` object with `modulationHint(detectedEmotion, emotionConfidence, purchaseCategory): String?`.
- `MIN_CONFIDENCE = 0.7` — returns `null` below this threshold.
- `STRESS_EMOTIONS` set: `anxious, stressed, frustrated, worried, desperate, urgent`.
- `DISCRETIONARY_CATEGORIES` set: `food, dining, entertainment, shopping, lifestyle, fashion, restaurant`.
- Returns `"tone=gentle,firmness=medium"` only when: emotion is in STRESS_EMOTIONS **and** confidence ≥ 0.7 **and** category is in DISCRETIONARY_CATEGORIES.
- **Hard rule enforced:** hint never contains APPROVE/DENY/DEFER, never narrates the emotion to the user.
- `SpendingContextBuilder.assemble()` calls `EmotionModulator.modulationHint()` internally and includes result under `toneHint` key only when non-null.
- 11 unit tests.

---

## Phase 5 — Polish

### 5.1 Co-authored model UX (complete)
- `WhatMapleKnowsScreen` verified and extended:
  - Title: "What your responsible self knows".
  - Each fact card: type badge (color-coded by `MindFactType`), confidence percentage, statement text.
  - `source = USER` facts show "You confirmed this" label in `sapBright` green.
  - Action row: Edit / Confirm / Forget chips (shown only when `editableByUser = true`).
  - Edit flow: chip → inline `OutlinedTextField` → Save / Cancel.
- `TestableKnowsLogic` (test-only shim) extended with all four operations to enable unit testing without Hilt/Firebase:
  - `startEditing(factId)`, `cancelEditing()`, `correctFact(factId, newStatement)`, `confirmFact(factId)`.
- 6 new unit tests added to `WhatMapleKnowsViewModelTest`:
  - `startEditing_sets_editing_id`
  - `cancelEditing_clears_editing_id`
  - `correctFact_updates_statement_in_state`
  - `correctFact_sets_source_user_and_raises_confidence`
  - `correctFact_round_trips_to_repository`
  - `confirmFact_marks_fact_as_user_authored`
  - `correctFact_clears_editing_id`

### 5.2 Theme overhaul (complete)
- `MapleColors.kt` — light-mode palette replaced with **Cool Sage** (no longer warm parchment):
  - `SunCanvas`: `0xFFF4F7F5` (cool off-white, sage-tinted) — was `0xFFFFFCF4` (warm parchment).
  - `SunSurface`: `0xFFECF0EE` (cool stone-sage) — was `0xFFFFF3D8` (golden cream).
  - `SunSoft`: `0xFFE4EAE7` (muted sage) — was `0xFFFDE8B0` (warm honey).
  - `SunLine`: `0xFFBFCCC6` (cool sage-grey) — was `0xFFEACC78` (golden amber).
  - `SunText`: `0xFF181E16` (cool near-black, green undertone) — was `0xFF1A1008` (warm brown).
  - `SunTextMuted`: `0xFF4A5E52` (cool forest-grey) — was `0xFF6A4825` (warm chestnut).
  - `SunTextFaint`: `0xFF8AA092` (pale sage) — was `0xFFA07848` (golden-brown).
  - Maple brand colors, greens, caution, infoSlate — all unchanged.
  - Body text contrast (SunText on SunCanvas): ~7:1 — passes 4.5:1 WCAG AA.
  - Muted text contrast (SunTextMuted on SunCanvas): ~6.3:1 — passes 4.5:1 WCAG AA.
- **Zero `MaterialTheme` direct usages** across all app screens. Fixed in 6 files:
  - `GoalsScreen.kt`
  - `DashboardScreen.kt`
  - `GuardScreen.kt`
  - `HabitsScreen.kt`
  - `HistoryScreen.kt`
  - `AnalyticsScreen.kt`
- All `MaterialTheme.typography.*` → `MapleTheme.type.*` (h1/h2/title/body/caption/label/display/number).
- All `MaterialTheme.colorScheme.*` → `MapleTheme.colors.*` (canvas/surface/barkSoft/onCanvas/onCanvasMuted/mapleCore/caution/cream/infoSlate).
- `MaterialTheme.shapes.*` → `MapleTheme.shapes.*`.

---

## Hard rules — verified throughout

| Rule | Status |
|---|---|
| Claude API key never ships in Android client | Enforced — all LLM calls go through `wss://fingaurd-guard-uxn7lw6xza-uc.a.run.app` |
| No `MaterialTheme` direct usage | Enforced — zero occurrences in any screen file |
| Emotion modulates tone only, never verdict | Enforced in `EmotionModulator` + 4 tests asserting no APPROVE/DENY/DEFER in hint |
| New capabilities enter at `suggest` rung | Enforced — `ActionLadder.DEFAULT_RUNG = SUGGEST` |
| Interface-based Repository + Fake for tests | Enforced — `MindRepository`, `NudgeRepository` both have Fake implementations used in all unit tests |
| All `ACT_AND_REPORT` actions reversible | Enforced — `allActAndReportActionsAreReversible()` test asserts this invariant |

---

## Test count by module

| File | Tests |
|---|---|
| `HarnessTest` | 1 |
| `MindRepositoryTest` | 10 |
| `MindRepositoryEditTest` | 9 |
| `WhatMapleKnowsViewModelTest` | 13 |
| `PersonaInsightGeneratorTest` | (existing) |
| `GuardVerdictOutcomeTest` | (existing) |
| `NudgeRepositoryTest` | (existing) |
| `NudgeEngineTest` | 12 |
| `UsageWatcherTest` | 10 |
| `NotificationPayloadBuilderTest` | 10 |
| `LeafPileCountTest` | 8 |
| `CanopyColorsTest` | 8 |
| `TreeNoteGeneratorTest` | 9 |
| `GuardContextTest` | 8 |
| `GoalLinkedVerdictTest` | 8 |
| `ActionLadderTest` | 13 |
| `EmotionModulationTest` | 11 |

All pass. `testDebugUnitTest` green.

---

## What is NOT done (intentionally deferred)

- `maple-reflection/` TypeScript server — scaffold only, requires human deployment to Cloud Run / Cloud Functions. The Android client is wired to send the right FCM tokens; the server just needs to be deployed.
- Room dedup cache — Firestore is the canonical store; Room integration was not in Phase 0–5 scope.
- Interactive tree tap gestures (drill-down from tree to category breakdown) — deferred per backlog.
