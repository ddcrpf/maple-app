# Maple — Complete Technical & Product Briefing

## What Maple Is

Maple is an AI-native personal finance Android app built for the Indian market. The core concept: **Maple is the responsible side of your brain** — a financial second brain that intercepts impulsive decisions, tracks your money automatically from bank SMS messages, and helps you build financial discipline through an AI that knows your patterns.

The central visual metaphor is a **Maple tree** — it's the face of the AI, lives on the home screen, and its health (0–1 float) reflects your financial health. The healthier your finances, the more lush and animated the tree.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3 (custom design system: `MapleTheme`, never `MaterialTheme` directly)
- **DI:** Hilt
- **Auth:** Firebase Authentication (Google Sign-In)
- **Database:** Dual-store
  - **Firestore** — canonical data store, source of truth for UI
  - **Room (SQLite)** — local dedup cache only, never read by UI directly
- **Realtime AI:** OkHttp WebSocket connecting to `wss://fingaurd-guard-uxn7lw6xza-uc.a.run.app/guard`
- **Push Notifications:** Firebase Cloud Messaging (FCM)
- **Navigation:** Jetpack Navigation Compose
- **State:** Kotlin Coroutines + StateFlow in all ViewModels
- **Package:** `com.finguard`
- **Repo:** `github.com/ddcrpf/maple-app` (private)

---

## Design System (MapleTheme)

All UI uses `MapleTheme`, never `MaterialTheme`. Key tokens:

**Colors:** `canvas`, `surface`, `barkSoft`, `barkLine`, `barkDeep`, `onCanvas`, `onCanvasMuted`, `mapleCore` (garnet red `#9E2B25`), `mapleGlow`, `sapBright`, `sapGreen`, `caution`, `textMuted`, `infoSlate`, `line`

**Typography:** `heroNumber`, `display`, `h1`, `h2`, `title`, `body`, `bodyEmphasis`, `label`, `caption`, `number`

**Spacing:** `xxs`, `xs`, `sm`, `md`, `lg`, `xl`, `xxl`

**Shapes:** `sm`, `md`

**Components:** `MapleCard { }`, `MapleButton(text, onClick)`, `MapleButton(text, onClick, ghost = true)`

Light mode is warm parchment/honey tones. Dark mode is deep bark browns. User noted the light mode reads too similar to Claude/Anthropic's aesthetic — theme overhaul is in the backlog.

---

## Firestore Schema

```
users/{uid}
  ├── displayName: String
  ├── email: String
  ├── inHandSalary: Double
  ├── salaryDay: Int
  ├── savingsTargetPct: Int
  ├── onboardingComplete: Boolean
  ├── firmness: String          // "Balanced" | "Strict" | "Relaxed"
  ├── language: String          // "English" | "Hinglish"
  ├── voiceEnabled: Boolean
  ├── moodReadEnabled: Boolean
  ├── dailyBriefingEnabled: Boolean
  ├── fcmToken: String
  │
  ├── transactions/{txnId}
  │     ├── id: String
  │     ├── amount: Double
  │     ├── merchant: String
  │     ├── category: String
  │     ├── timestamp: Timestamp
  │     ├── type: String        // "debit" | "credit"
  │     └── bank: String
  │
  ├── budgets/{YYYY-MM}
  │     ├── month: String
  │     ├── salary: Double
  │     ├── totalBudget: Double
  │     ├── totalSpent: Double  // incremented via FieldValue.increment on each SMS debit
  │     ├── dailyBudget: Double
  │     ├── alreadySpentOnSalaryDay: Double
  │     ├── createdAt: Timestamp
  │     └── categories: Map<String, {spent: Double, budget: Double}>
  │
  ├── guardVerdicts/{verdictId}
  │     ├── id: String
  │     ├── timestamp: Timestamp
  │     ├── verdict: String     // "APPROVE" | "DENY" | "DEFER"
  │     ├── userInput: String
  │     ├── userReason: String
  │     ├── claudeReasoning: String
  │     ├── deferDays: Int
  │     ├── alternativeSuggestion: String
  │     ├── detectedEmotion: String
  │     └── emotionConfidence: Double
  │
  ├── goals/{goalId}
  │     ├── name: String
  │     ├── emoji: String
  │     ├── targetAmount: Double
  │     ├── savedAmount: Double
  │     ├── targetDate: Timestamp?
  │     └── createdAt: Timestamp
  │
  ├── habits/{habitId}
  │     ├── name: String
  │     ├── emoji: String
  │     ├── dailyLimit: Int
  │     ├── averageCost: Double
  │     ├── todayCount: Int
  │     ├── streak: Int
  │     └── lastLoggedDate: String
  │
  ├── persona/{insightId}       // e.g. "insight_top_category", "insight_food_delivery"
  │     ├── category: String    // "Spending Pattern" | "Habit" | "Priority"
  │     ├── insight: String
  │     ├── howLearned: String
  │     └── canEdit: Boolean
  │
  └── mapleQuestion/{id}
        ├── question: String
        └── createdAt: Timestamp
```

---

## Screen Map & Navigation

```
Route.ONBOARDING        → OnboardingScreen (name, salary, sign-in)
Route.PAYSLIP_UPLOAD    → PayslipUploadScreen (OCR salary extraction)
Route.BUDGET_SETUP      → BudgetSetupScreen (salary → budget calc)

Route.HOME              → HomeScreen (bottom nav tab 1)
Route.MONEY             → MoneyScreen (bottom nav tab 2)
Route.GROW              → GrowScreen (bottom nav tab 3)
Route.YOU               → YouScreen (bottom nav tab 4)

Route.MAPLE_VOICE       → MapleVoiceScreen (center FAB in nav bar)
Route.GUARD             → GuardScreen (voice purchase guard)
Route.GOALS             → GoalsScreen
Route.HABITS            → HabitsScreen
Route.WHAT_MAPLE_KNOWS  → WhatMapleKnowsScreen
Route.ADD_TRANSACTION   → AddTransactionScreen
```

---

## Core Features — What's Built

### 1. SMS Transaction Parsing (`SmsTransactionRepository`, `SmsParser`)
- Listens to incoming bank SMS via `SmsReceiver` (BroadcastReceiver)
- `SmsParser` parses merchant, amount, category, bank from SMS text using regex
- Dual-write: Room for dedup check, Firestore for canonical storage
- Increments `totalSpent` on the current month's budget doc via `FieldValue.increment`
- After scan: calls `PersonaInsightGenerator` to write rule-based insights

### 2. The Guard — AI Purchase Interception (`GuardViewModel`, `GuardWebSocketClient`)
- User triggers Guard before a purchase
- Speaks the purchase description and reason
- OkHttp WebSocket connects to the backend: `wss://fingaurd-guard-uxn7lw6xza-uc.a.run.app/guard`
- `START_GUARD` message now includes full spending context:
  ```json
  {
    "type": "START_GUARD",
    "userInput": "...",
    "userReason": "...",
    "spendingContext": {
      "salary": 75000,
      "salaryDay": 25,
      "monthlyBudget": 60000,
      "totalSpent": 24500,
      "remainingBudget": 35500,
      "dailyBudget": 2000,
      "categoryBreakdown": {"food_delivery": 3200, "grocery": 4100},
      "recentTransactions": [{"merchant": "Zomato", "amount": 349, "category": "food_delivery", "daysAgo": 0}]
    }
  }
  ```
- Backend AI sends back: transcript, voice analytics (emotion, pitch, energy), verdict (APPROVE/DENY/DEFER), reasoning, alternative suggestion
- Verdict saved to `users/{uid}/guardVerdicts/`
- WebSocket message types: `START_GUARD` → `TRANSCRIPT_PARTIAL` → `TRANSCRIPT_FINAL` → `VOICE_ANALYTICS` → `THINKING` → `VERDICT` → `AUDIO_CHUNK` → `AUDIO_COMPLETE`

### 3. Maple Voice (`MapleVoiceViewModel`, `MapleVoiceScreen`)
- Free-form AI conversation (not purchase-specific)
- Same WebSocket backend as Guard
- Also sends spending context
- Verdicts written to Firestore

### 4. Home Screen (`HomeScreen`, `DashboardViewModel`)
Layout (top to bottom):
- Greeting row (time-of-day in Hinglish)
- **Daily budget section** — today's spent vs remaining, organic progress bar
- **Monthly pulse section** — `₹totalSpent of ₹salary this month`, days since salary day, thin progress bar
- **Maple tree** — full-width, 300dp height, `YourMaple` composable, clickable → Route.GROW, radial glow behind it
- Maple note section (hardcoded health-based text — marked for replacement)
- Optional: Budget replan card
- Optional: Maple question card
- Quick action chips
- Recent asks (last Guard verdicts)

`DashboardState` exposes: `totalSpent`, `salary`, `salaryDay`, `dailyBudget`, `monthlyRemaining`, `totalBudget`, `spendByDay`, `recentVerdicts`, `mapleQuestion`, `budgetReplan`

### 5. The Maple Tree (`YourMaple.kt`)
- Canvas-drawn animated tree
- `health: Float` (0–1) drives branch density, leaf count, color
- Animated sway using `infiniteTransition`
- Falling leaves animation
- Milestone mode: confetti seed burst
- Used on HomeScreen (300dp, full-width) and GrowScreen

### 6. Goals (`GoalsScreen`, `GoalsViewModel`)
- Create goals: name, emoji, target amount, optional target date
- Add money to goals
- Progress bar per goal, color-coded
- Projected completion date at current savings rate
- Monthly savings needed vs current rate
- Delete goal

### 7. Habits (`HabitsScreen`, `HabitsViewModel`)
- Create habits with daily limit and average cost
- Log one: increments today count, recalculates streak
- Budget remaining/over per habit
- Streak tracking with money saved calculation
- Preset habits: Food Delivery, Cigarettes, Coffee
- Delete habit

### 8. What Maple Knows (`WhatMapleKnowsScreen`, `WhatMapleKnowsViewModel`)
- Displays persona insights from `users/{uid}/persona/`
- Category-coded color chips (Spending Pattern, Habit, Priority)
- "Forget" button per insight (deletes from Firestore)
- Empty state when no insights

### 9. Persona Insight Generation (`PersonaInsightGenerator`)
- Triggered after every SMS scan that finds ≥1 new transaction
- Rule-based analysis of debit transactions:
  - Top spending category
  - Evening spending pattern (>55% of transactions after 6pm)
  - Food delivery frequency (≥4 orders)
  - Merchant loyalty (any merchant 3+ times)
  - Weekend vs weekday spend spike (≥40% higher average)
- Writes to `users/{uid}/persona/{insightId}` using `SetOptions.merge()` (idempotent)

### 10. Analytics (`AnalyticsScreen`, `AnalyticsViewModel`)
- Month navigation (previous/next)
- Total spent (debits only — bug fixed: previously included salary credits inflating figure to ~3x)
- Category breakdown with amounts
- Top 5 merchants
- Daily spend map for charting
- Budget vs spent comparison

### 11. You / Settings (`YouScreen`, `YouViewModel`)
- Profile display (name, email)
- Money setup (salary day, in-hand salary, savings target)
- Maple behaviour: firmness chip selector (Balanced/Strict/Relaxed), language chip selector (English/Hinglish), voice toggle, mood-read toggle, daily briefing toggle
- Re-read payslip → navigates to PayslipUploadScreen
- Export data (stub — "coming soon" snackbar)
- Delete account + data (AlertDialog → Firestore delete → Auth delete)
- Dark/light theme toggle
- All settings persist to Firestore immediately (optimistic update)

### 12. Onboarding (`OnboardingScreen`, `PayslipUploadScreen`, `BudgetSetupScreen`)
- Name entry + Google Sign-In
- Payslip OCR (extracts salary)
- Budget setup: salary → savings % → monthly budget → daily budget calculation
- `onboardingComplete: true` written to Firestore on completion
- `SplashViewModel` reads this field on cold start and routes accordingly

---

## What Maple Does NOT Do Yet (The Gap)

**Maple is currently 100% reactive.** Every action requires the user to initiate. A true second brain is proactive. The gaps:

1. **No proactive push notifications** — Maple never reaches out. No salary day alert, no budget warning, no weekly pulse.
2. **No Guard cross-session memory** — Each Guard session is isolated. The AI doesn't know what decisions you made last week.
3. **No pre-emptive interception** — Maple doesn't intercept you before you open Zomato or Amazon. The Guard is opt-in, not ambient.
4. **No recurring pattern detection** — Subscriptions, recurring merchants, predictable bad patterns are not surfaced proactively.
5. **Theme is Claude-adjacent** — Light mode warm golden palette reads as Anthropic aesthetic. Backlogged.
6. **Home screen static notes** — Health-keyed hardcoded strings (e.g. "Rent cover ho jayega") need replacing with an interactive tree communication model.

---

## Backlog (In Priority Order)

1. **Proactive push notifications:** salary day ritual, pre-emptive budget warning (at 70%+, before day 20), Sunday weekly pulse
2. **Guard cross-session memory:** pass last 3 guardVerdicts into spendingContext on every Guard start
3. **Pre-emptive Guard trigger:** detect when user opens Zomato/Amazon via UsageStatsManager, suggest Guard before purchase
4. **Goal-linked Guard verdicts:** when verdict is forming, check active goals and surface conflict
5. **Interactive tree communication model:** falling leaves carry questions/nudges, branch pop-ups — replaces static home copy
6. **Theme overhaul:** cooler light mode palette, distinct from Claude aesthetic

---

## Key Files

| Purpose | File |
|---------|------|
| Entry point | `app/src/main/java/com/finguard/ui/MainActivity.kt` |
| Onboarding gate | `app/src/main/java/com/finguard/ui/SplashViewModel.kt` |
| Home screen | `app/src/main/java/com/finguard/ui/home/HomeScreen.kt` |
| Dashboard data | `app/src/main/java/com/finguard/ui/dashboard/DashboardViewModel.kt` |
| The Maple tree | `app/src/main/java/com/finguard/ui/maple/tree/YourMaple.kt` |
| Guard AI session | `app/src/main/java/com/finguard/ui/guard/GuardViewModel.kt` |
| WebSocket client | `app/src/main/java/com/finguard/ui/voice/GuardWebSocketClient.kt` |
| SMS parsing | `app/src/main/java/com/finguard/data/sms/SmsTransactionRepository.kt` |
| Persona writing | `app/src/main/java/com/finguard/data/persona/PersonaInsightGenerator.kt` |
| Design tokens | `app/src/main/java/com/finguard/ui/maple/theme/MapleColors.kt` |
| Firestore rules | `firestore.rules` (project root) |
