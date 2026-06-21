# Maple App — Sprint Brief for New Claude Code Session

This document is a self-contained brief for a new Claude Code session. Read it fully before touching any file.

---

## What This Sprint Covers

Two workstreams, executed in parallel via sub-agents:

1. **Firestore Security** — write and deploy `firestore.rules` so no authenticated user can read or write another user's data.
2. **Feature Completeness** — remove all fake/sample data, wire all broken UI buttons, persist all settings, add the onboarding gate, and save Guard verdicts to Firestore.

---

## App Overview

**Name:** Maple  
**Type:** Android personal finance app  
**Package:** `com.finguard`  
**Project root:** `/Users/pranjalchaubey/AndroidStudioProjects/FinGaurd/`  
**Tech stack:** Jetpack Compose + Material 3, Hilt DI, Firebase Auth + Firestore, Room (local cache), OkHttp WebSocket, Kotlin Coroutines

### Design System

All UI uses `MapleTheme` — never `MaterialTheme` directly.

- Colors: `MapleTheme.colors` — tokens are `canvas`, `surface`, `barkSoft`, `barkLine`, `onCanvas`, `onCanvasMuted`, `mapleCore`, `mapleGlow`, `sapBright`, `sapGreen`, `caution`, `textMuted`, `infoSlate`
- Typography: `MapleTheme.type` — tokens are `heroNumber`, `display`, `h1`, `h2`, `title`, `body`, `bodyEmphasis`, `label`, `caption`, `number`
- Shapes: `MapleTheme.shapes`
- Spacing: `MapleTheme.space` — tokens are `xs`, `sm`, `md`, `lg`, `xl`, `xxl`
- Components: `MapleCard { }`, `MapleButton(text, onClick)`, `MapleButton(text, onClick, ghost = true)`

**Language rule:** All new user-visible strings must be in English. Existing Hinglish strings stay as-is.  
**No emojis** in code, comments, or strings.  
**No sample/placeholder data** shown to real users — show empty states instead.

---

## Firestore Schema (source of truth)

```
users/{uid}                             ← root user doc
  ├── displayName: String
  ├── email: String
  ├── createdAt: Timestamp
  ├── salary: Double
  ├── salaryDay: Int
  ├── inHandSalary: Double
  ├── savingsTargetPct: Int             ← default 20
  ├── firmness: String                  ← "Balanced" | "Strict" | "Relaxed"
  ├── language: String                  ← "English" | "Hinglish"
  ├── voiceEnabled: Boolean
  ├── moodReadEnabled: Boolean
  ├── dailyBriefingEnabled: Boolean
  ├── onboardingComplete: Boolean
  ├── city: String
  ├── currency: String                  ← "INR"
  └── fcmToken: String

  transactions/{id}
    ├── id: String
    ├── amount: Double
    ├── merchant: String
    ├── category: String                ← "food_delivery"|"grocery"|"travel"|"shopping"|"health"|"entertainment"|"utilities"|"recharge"|"transfer"|"credit"|"other"
    ├── bank: String
    ├── type: String                    ← "debit" | "credit"
    ├── source: String                  ← "sms" | "manual"
    └── timestamp: Timestamp

  budgets/{YYYY-MM}
    ├── month: String
    ├── salary: Double
    ├── totalBudget: Double
    ├── totalSpent: Double              ← incremented atomically via FieldValue.increment
    ├── dailyBudget: Double
    ├── alreadySpentOnSalaryDay: Double
    ├── createdAt: Timestamp
    └── categories: Map<String, Object>
        └── {name}: { budget: Double, spent: Double, maxOrders: Int, ordersUsed: Int }

  guardVerdicts/{verdictId}            ← CURRENTLY NEVER WRITTEN — must be fixed
    ├── id: String
    ├── timestamp: Timestamp
    ├── verdict: String                 ← "APPROVE" | "DENY" | "DEFER"
    ├── userInput: String
    ├── userReason: String
    ├── claudeReasoning: String
    ├── deferDays: Int?
    ├── alternativeSuggestion: String
    ├── detectedEmotion: String
    └── emotionConfidence: Double

  goals/{id}
    ├── name: String
    ├── emoji: String
    ├── targetAmount: Double
    ├── currentAmount: Double
    ├── targetDate: Timestamp?
    └── monthlySavings: Double

  habits/{id}
    ├── name: String
    ├── emoji: String
    ├── dailyLimit: Int
    ├── avgCost: Double
    ├── streakDays: Int
    ├── todayCount: Int
    └── todayDate: String               ← "YYYY-MM-DD"

  persona/{id}
    ├── category: String               ← "Spending Pattern" | "Habit" | "Priority"
    ├── insight: String
    ├── howLearned: String
    └── canEdit: Boolean

  mapleQuestion/current               ← singleton document
    ├── id: String
    ├── text: String
    ├── type: String
    └── dismissed: Boolean
```

---

## All Issues — Priority Ordered

### Tier A — Silent data corruption (do first, these actively mislead users)

#### A1. Guard verdicts never saved to Firestore
**File:** `app/src/main/java/com/finguard/ui/guard/GuardViewModel.kt`  
**Line:** ~98–116 (the `onVerdict` callback)

`GuardViewModel` receives the verdict from the WebSocket and updates UI state only. It never writes to Firestore. `DashboardViewModel` reads `users/{uid}/guardVerdicts` to show recent asks on the Home screen — but that collection is always empty because nothing writes to it.

**Fix:** In the `onVerdict` callback, after setting `_uiState.value = GuardUiState.VerdictDisplay(...)`, also write to Firestore:

```kotlin
// inject FirebaseFirestore into GuardViewModel constructor
firebaseFirestore
    .collection("users").document(uid)
    .collection("guardVerdicts").document(verdict.verdictId)
    .set(mapOf(
        "id" to verdict.verdictId,
        "timestamp" to com.google.firebase.Timestamp.now(),
        "verdict" to verdict.verdict,
        "userInput" to userInput,
        "userReason" to userReason,
        "claudeReasoning" to verdict.reasoning,
        "deferDays" to (verdict.deferDays ?: 0),
        "alternativeSuggestion" to (verdict.alternative ?: ""),
        "detectedEmotion" to (verdict.detectedEmotion ?: ""),
        "emotionConfidence" to (verdict.emotionConfidence ?: 0.0)
    ))
```

`GuardViewModel` already has `FirebaseAuth` injected. Add `FirebaseFirestore` to its constructor alongside it.

---

#### A2. MoneyScreen shows fake Zomato/Swiggy transactions to new users
**File:** `app/src/main/java/com/finguard/ui/money/MoneyViewModel.kt`  
**Line:** ~82–85 and ~267–285

```kotlin
// REMOVE THIS:
val effective = transactions.ifEmpty { sampleTransactions() }

// REPLACE WITH:
val effective = transactions
```

Also remove the entire `sampleTransactions()` private function (lines ~267–285).

When `effective` is empty, the screen should show an empty state, not fake data. The `MoneyScreen` composable should handle the `transactions.isEmpty()` case with a message: "No transactions yet. Add one manually or scan your messages."

Also fix the hardcoded budget fallback on line ~262:
```kotlin
// REMOVE:
monthlyBudget = if (budget > 0.0) budget else 25000.0

// REPLACE WITH:
monthlyBudget = budget   // 0.0 is honest — user hasn't set a budget
```

---

#### A3. GrowScreen shows fake goals/habits to new users
**File:** `app/src/main/java/com/finguard/ui/grow/GrowViewModel.kt`  
**Lines:** ~39–48 (sampleGoals, sampleHabits definitions) and ~114, ~131–134 (fallback usage)

Remove `sampleGoals` and `sampleHabits` entirely. On Firestore failure or empty result, set state to empty lists. The GrowScreen/GoalsScreen should render an empty state CTA when lists are empty.

---

#### A4. WhatMapleKnowsScreen shows fake persona insights
**File:** `app/src/main/java/com/finguard/ui/maple/knows/WhatMapleKnowsViewModel.kt`  
**Lines:** ~28–64 (sampleInsights) and ~100, ~105 (fallback usage)

Remove `sampleInsights`. On empty result, set `state.insights = emptyList()`. The screen already has an empty state message ("Maple hasn't learned anything yet") — let it show.

---

#### A5. No onboarding gate — incomplete users reach Home
**File:** `app/src/main/java/com/finguard/ui/MainActivity.kt`  
**Line:** 92–93

Current logic:
```kotlin
val startDestination = if (FirebaseAuth.getInstance().currentUser != null)
    Route.HOME else Route.ONBOARDING
```

This sends authenticated-but-not-onboarded users straight to Home where budget = 0 and all screens are blank.

**Fix:** Read `users/{uid}/onboardingComplete` from Firestore synchronously before `setContent`, or use a `SplashViewModel` that resolves this before the nav graph starts.

The cleanest approach for this codebase: create a `SplashViewModel` (Hilt) that checks both auth state AND onboarding completion, then exposes a `startDestination: StateFlow<String?>` (null while loading). `MainActivity` shows a blank canvas screen while loading, then navigates once the flow emits.

```kotlin
// SplashViewModel.kt
@HiltViewModel
class SplashViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore
) : ViewModel() {
    val startDestination: StateFlow<String?> = flow {
        val user = firebaseAuth.currentUser
        if (user == null) { emit(Route.ONBOARDING); return@flow }
        val doc = firebaseFirestore.collection("users").document(user.uid).get().await()
        val complete = doc.getBoolean("onboardingComplete") ?: false
        emit(if (complete) Route.HOME else Route.ONBOARDING)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
}
```

In `MainActivity`, collect `splashViewModel.startDestination` and only render `NavHost` when it is non-null.

---

### Tier B — Settings silently discarded (user changes nothing persists)

#### B1. YouViewModel has no write methods
**File:** `app/src/main/java/com/finguard/ui/you/YouViewModel.kt`

The ViewModel reads all settings from Firestore on load but has zero methods to write back. Add these methods — each does an optimistic state update then a Firestore `update()`:

```kotlin
fun setVoiceEnabled(enabled: Boolean) {
    _state.value = _state.value.copy(voiceEnabled = enabled)
    updateField("voiceEnabled", enabled)
}

fun setMoodReadEnabled(enabled: Boolean) {
    _state.value = _state.value.copy(moodReadEnabled = enabled)
    updateField("moodReadEnabled", enabled)
}

fun setDailyBriefingEnabled(enabled: Boolean) {
    _state.value = _state.value.copy(dailyBriefingEnabled = enabled)
    updateField("dailyBriefingEnabled", enabled)
}

fun setFirmness(firmness: String) {
    _state.value = _state.value.copy(firmness = firmness)
    updateField("firmness", firmness)
}

fun setLanguage(language: String) {
    _state.value = _state.value.copy(language = language)
    updateField("language", language)
}

fun deleteAccount(onComplete: () -> Unit) {
    // 1. Delete all Firestore subcollections (transactions, budgets, goals, habits, persona, guardVerdicts, mapleQuestion)
    // 2. Delete users/{uid} document
    // 3. FirebaseAuth.currentUser?.delete()
    // 4. Call onComplete() on success → MainActivity navigates to Onboarding
}

private fun updateField(field: String, value: Any) {
    val uid = firebaseAuth.currentUser?.uid ?: return
    viewModelScope.launch {
        try {
            firebaseFirestore.collection("users").document(uid).update(field, value).await()
        } catch (e: Exception) { /* revert optimistic update if needed */ }
    }
}
```

---

#### B2. YouScreen toggles and buttons have no callbacks
**File:** `app/src/main/java/com/finguard/ui/you/YouScreen.kt`

Current state: all `SettingsToggleRow` calls have no `onToggle` parameter; buttons like "Re-read my payslip", "Export my data", "Delete account" have `onClick = {}`.

**Fixes:**
- Wire `SettingsToggleRow("Voice on", state.voiceEnabled)` → `onToggle = { viewModel.setVoiceEnabled(it) }`
- Wire `SettingsToggleRow("Read my mood from voice", state.moodReadEnabled)` → `onToggle = { viewModel.setMoodReadEnabled(it) }`
- Wire `SettingsToggleRow("Daily briefing", state.dailyBriefingEnabled)` → `onToggle = { viewModel.setDailyBriefingEnabled(it) }`
- Wire firmness/language selector chips → `viewModel.setFirmness(it)` / `viewModel.setLanguage(it)`
- Wire "Re-read my payslip" → `navController.navigate(Route.PAYSLIP_UPLOAD)` (add `navController` param to YouScreen)
- Wire "Export my data" → show a Snackbar: "Data export coming soon"
- Wire "Delete account & data" → show a confirmation dialog, then call `viewModel.deleteAccount { navController.navigate(Route.ONBOARDING) { popUpTo(0) } }`

`SettingsToggleRow` needs an `onToggle: ((Boolean) -> Unit)? = null` parameter added. When non-null, make the row clickable and use a `Switch` composable instead of the static dot indicator.

---

#### B3. Hardcoded default salary of ₹65,000 everywhere
Three places to fix:

**`OnboardingViewModel.kt`** — remove `salary: String = "65000"` default, start with empty string.

**`BudgetSetupViewModel.kt`** — remove hardcoded defaults:
```kotlin
// Remove these:
inHandSalary = "65000"
rent = "20000"
savings = "10000"
foodDeliveryBudget = "2000"
// Replace with empty strings — user must fill them in
```

**`MainActivity.kt` line ~159** — remove `defaultValue = "65000"` from the navArgument for `BUDGET_SETUP`. If no salary is passed, `BudgetSetupScreen` should show a blank field, not ₹65,000.

---

### Tier C — Broken/dead UI elements

#### C1. GrowScreen "Add first goal" button does nothing
**File:** `app/src/main/java/com/finguard/ui/grow/GrowScreen.kt` (line ~107)  
**Fix:** Change `onClick = {}` to `onClick = { navController.navigate(Route.GOALS) }`. Add `navController` param to `GrowScreen` if not already there. Also update `MainActivity.kt` to pass `navController` to `GrowScreen`.

#### C2. WhatMapleKnowsScreen "Edit" chip is non-functional and misleading
**File:** `app/src/main/java/com/finguard/ui/maple/knows/WhatMapleKnowsScreen.kt` (line ~128)  
**Fix:** Remove the `InsightChip(label = "Edit", onClick = {})` line entirely. Only "Forget" works — showing "Edit" with a no-op is worse than not showing it.

#### C3. MapleVoiceScreen verdicts not saved
**File:** `app/src/main/java/com/finguard/ui/maple/voice/MapleVoiceViewModel.kt`  
The new `MapleVoiceViewModel` (built in last session) handles the voice session but never saves the verdict to Firestore. In the `onVerdict` listener, write to `users/{uid}/guardVerdicts/{verdictId}` same as the fix for `GuardViewModel` in A1.

---

## Workstream 1 — Firestore Security Rules

**No `firestore.rules` file exists in the project.** The Firestore database is running with default rules.

Write a `firestore.rules` file at:
```
/Users/pranjalchaubey/AndroidStudioProjects/FinGaurd/firestore.rules
```

Rules must:
- Deny all reads/writes by default
- Allow authenticated users to read/write only their own `users/{userId}` document where `request.auth.uid == userId`
- Allow authenticated users to read/write all subcollections under `users/{userId}` with the same UID check
- Validate required fields on transaction writes (amount must be a number > 0, type must be "debit" or "credit")
- Validate required fields on budget writes (totalBudget must be a number)
- Block reads/writes to any other path

Example structure:
```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
      match /{subcollection}/{docId} {
        allow read, write: if request.auth != null && request.auth.uid == userId;
      }
    }
    match /{document=**} {
      allow read, write: if false;
    }
  }
}
```

Add field validation for transactions and budgets. After writing the file, instruct the user: "Go to Firebase Console → Firestore → Rules tab → paste this content → Publish."

---

## Execution Plan for This Session

Run three agents in parallel with zero file overlap:

### Agent SECURITY (independent, no Android files)
- Creates `firestore.rules` at project root
- Full ownership scoping + field validation
- Output: the file + paste instructions for Firebase Console

### Agent DATA (ViewModels only, no Screen files)
Files owned:
- `app/src/main/java/com/finguard/ui/guard/GuardViewModel.kt` — fix A1 (add FirebaseFirestore injection + verdict write)
- `app/src/main/java/com/finguard/ui/money/MoneyViewModel.kt` — fix A2 (remove sample data, fix budget fallback)
- `app/src/main/java/com/finguard/ui/grow/GrowViewModel.kt` — fix A3 (remove sample data)
- `app/src/main/java/com/finguard/ui/maple/knows/WhatMapleKnowsViewModel.kt` — fix A4 (remove sample insights)
- `app/src/main/java/com/finguard/ui/you/YouViewModel.kt` — fix B1 (add all update methods + deleteAccount)
- `app/src/main/java/com/finguard/ui/onboarding/OnboardingViewModel.kt` — fix B3 (remove ₹65,000 default)
- `app/src/main/java/com/finguard/ui/onboarding/BudgetSetupViewModel.kt` — fix B3 (remove hardcoded defaults)
- `app/src/main/java/com/finguard/ui/maple/voice/MapleVoiceViewModel.kt` — fix C3 (add verdict persistence)

New file to create:
- `app/src/main/java/com/finguard/ui/SplashViewModel.kt` — fix A5 (onboarding gate logic)

### Agent UI (Screens + MainActivity only, no ViewModel files)
Files owned:
- `app/src/main/java/com/finguard/ui/MainActivity.kt` — fix A5 (wire SplashViewModel for onboarding gate), fix B3 (remove ₹65,000 default from navArgument)
- `app/src/main/java/com/finguard/ui/you/YouScreen.kt` — fix B2 (wire all toggles + buttons to ViewModel methods)
- `app/src/main/java/com/finguard/ui/grow/GrowScreen.kt` — fix C1 (wire "Add first goal" button)
- `app/src/main/java/com/finguard/ui/maple/knows/WhatMapleKnowsScreen.kt` — fix C2 (remove "Edit" chip)
- `app/src/main/java/com/finguard/ui/money/MoneyScreen.kt` — add empty state for no transactions

**Method contracts that Agent UI must call (Agent DATA will create these):**
- `YouViewModel.setVoiceEnabled(Boolean)`
- `YouViewModel.setMoodReadEnabled(Boolean)`
- `YouViewModel.setDailyBriefingEnabled(Boolean)`
- `YouViewModel.setFirmness(String)`
- `YouViewModel.setLanguage(String)`
- `YouViewModel.deleteAccount(onComplete: () -> Unit)`
- `SplashViewModel.startDestination: StateFlow<String?>` (null while loading, then emits a route string)

---

## Key File Locations (for reference)

```
app/src/main/java/com/finguard/
├── ui/
│   ├── MainActivity.kt
│   ├── SplashViewModel.kt              ← CREATE THIS
│   ├── navigation/Route.kt
│   ├── home/HomeScreen.kt
│   ├── dashboard/DashboardViewModel.kt
│   ├── money/
│   │   ├── MoneyScreen.kt
│   │   ├── MoneyViewModel.kt
│   │   ├── AddTransactionScreen.kt
│   │   └── AddTransactionViewModel.kt
│   ├── grow/GrowScreen.kt + GrowViewModel.kt
│   ├── goals/GoalsScreen.kt + GoalsViewModel.kt
│   ├── habits/HabitsScreen.kt + HabitsViewModel.kt
│   ├── you/YouScreen.kt + YouViewModel.kt
│   ├── guard/GuardScreen.kt + GuardViewModel.kt + GuardState.kt
│   ├── onboarding/
│   │   ├── OnboardingScreen.kt + OnboardingViewModel.kt
│   │   ├── PayslipUploadScreen.kt
│   │   └── BudgetSetupScreen.kt + BudgetSetupViewModel.kt
│   ├── maple/
│   │   ├── voice/MapleVoiceScreen.kt + MapleVoiceViewModel.kt
│   │   ├── knows/WhatMapleKnowsScreen.kt + WhatMapleKnowsViewModel.kt
│   │   ├── tree/YourMaple.kt
│   │   ├── theme/MapleTheme.kt + MapleColors.kt + MapleType.kt + MapleShape.kt
│   │   └── components/MapleCard.kt + MapleButton.kt + LeafMark.kt
│   └── voice/
│       ├── GuardWebSocketClient.kt
│       ├── VoiceRecorder.kt
│       └── AudioPlayer.kt
├── data/
│   └── sms/
│       ├── SmsParser.kt
│       ├── SmsTransactionRepository.kt
│       └── SmsReceiver.kt
└── di/AppModule.kt
```

---

## Constraints (non-negotiable)

1. **No sample/fallback data.** If Firestore returns empty, show an empty state with a CTA. Never show hardcoded transactions, goals, habits, or insights.
2. **Firestore is the source of truth.** Room is a local dedup/cache layer only. All reads that drive UI come from Firestore.
3. **All new strings in English.** Existing Hinglish strings stay — do not touch them.
4. **MapleTheme always** — never `MaterialTheme.*` for colors or typography.
5. **No emojis** in any file.
6. **Read every file before editing it.**
7. **Build must pass.** Run `./gradlew assembleDebug` after all changes and fix any compile errors before reporting done.

---

## What a Successful Session Looks Like

- `firestore.rules` file exists at project root with proper ownership-scoped rules
- Home screen "Recent asks" section shows real Guard verdicts after a voice query
- Money screen shows an empty state message when there are no transactions (not fake Zomato orders)
- Grow screen shows an empty state when user has no goals/habits (not fake "Headphones" goal)
- What Maple Knows shows "Maple is still learning" when persona subcollection is empty
- New users who authenticate but don't complete onboarding are routed back to OnboardingScreen
- All YouScreen toggles (voice, mood, briefing) visibly update and persist across app restarts
- "Add first goal" button on GrowScreen navigates to GoalsScreen
- No "Edit" button on persona insights (it was a no-op)
- Salary fields in onboarding start blank, not pre-filled with ₹65,000
- `./gradlew assembleDebug` succeeds with no errors
