# Maple — Agent Working Rules

## Hard rules (never violate)
- UI uses `MapleTheme` ONLY. Never `MaterialTheme` directly.
- Firestore is the canonical store and the only thing the UI reads. Room is a dedup cache, never read by UI.
- All ViewModel state is exposed via StateFlow. DI is Hilt.
- The Claude API key NEVER appears in the Android client. Reflection/LLM calls are server-side only.
- Emotion may modulate tone/firmness, never the financial verdict.
- New capabilities enter at the `suggest` rung of the trust ladder. Reversible + explainable.

## Conventions
- Package root `com.finguard`. Follow existing module layout under `ui/` and `data/`.
- New data layers go under `data/<domain>/` with a Repository + data classes.
- Every behavioural change ships with a unit test.
- Test files live under `app/src/test/java/com/finguard/`.
- No `MaterialTheme` imports anywhere — search for them before committing.

## Verification gate (run for every task)
```
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew detekt
```

## Gotchas
- Analytics totals must exclude salary credits (debits only).
- Budget totalSpent is incremented via FieldValue.increment on SMS debit — don't double-count.
- Backend Guard WebSocket is a separate Cloud Run service we do NOT modify; pass context via spendingContext.
- detekt baseline lives at `config/detekt/baseline.xml` — regenerate it after each new task to keep it fresh.
- Room entities: add to `@Database` entities list in `FinGuardDatabase.kt` or migrations will break the build.
- Firestore security rules must be updated in `firestore.rules` whenever a new collection is introduced.

## Key file map
| Purpose | File |
|---|---|
| Entry point | `app/src/main/java/com/finguard/ui/MainActivity.kt` |
| Onboarding gate | `app/src/main/java/com/finguard/ui/SplashViewModel.kt` |
| Home screen | `app/src/main/java/com/finguard/ui/home/HomeScreen.kt` |
| Dashboard data | `app/src/main/java/com/finguard/ui/dashboard/DashboardViewModel.kt` |
| The Maple tree | `app/src/main/java/com/finguard/ui/maple/tree/YourMaple.kt` |
| Guard AI session | `app/src/main/java/com/finguard/ui/guard/GuardViewModel.kt` |
| WebSocket client | `app/src/main/java/com/finguard/ui/voice/GuardWebSocketClient.kt` |
| SMS parsing | `app/src/main/java/com/finguard/data/sms/SmsTransactionRepository.kt` |
| Persona writing | `app/src/main/java/com/finguard/data/persona/PersonaInsightGenerator.kt` |
| Guard verdict model | `app/src/main/java/com/finguard/domain/model/GuardVerdict.kt` |
| Design tokens | `app/src/main/java/com/finguard/ui/maple/theme/MapleColors.kt` |
| Firestore rules | `firestore.rules` |
| Task ledger | `maple_tasks.json` |
| Build progress | `progress.txt` |

## Task ledger protocol
- Read `maple_tasks.json` at the start of every iteration to know which task to work on.
- Only pick a task where `passes == false` AND all `depends_on` task ids have `passes == true`.
- After a CHECKER (not maker) confirms PASS: set `passes: true`, `status: "done"`, increment `iterations`.
- Append one line to `progress.txt` for every iteration (PASS or FAIL).

## Maker / Checker separation
The agent that writes the code is the MAKER. A SEPARATE agent reads the diff, re-runs the gate, checks success criteria, and returns PASS or FAIL + reasons. The maker never self-declares done.

---

## OPERATING CONTRACT (from MAPLE_CONNECTORS_AND_BRAIN_SPEC.md Part 0 — binding)

> The user's #1 problem with prior sessions: work got *scaffolded and marked done*, and tasks that needed a human (an account, an API key, a deploy) were silently stubbed instead of handed off. These rules exist to end that. Follow them literally.

### 0.1 Definition of Done — no scaffolding counts as done
A task is **done** only when ALL hold:
1. The real code path is **invoked from a real trigger** — not a class that merely exists with passing unit tests. If you build `XEngine`, something must *call* `XEngine` in the live flow, and you must point to that call site.
2. The verification gate is green (`assembleDebug`, `testDebugUnitTest`, `detekt`).
3. A **separate checker sub-agent** confirms the success criteria (the maker never declares its own task done).
4. **No** `TODO`, `FIXME`, placeholder return, `mock-only` path, hardcoded fake credential, or unreferenced class is counted as complete.
5. If the task depends on a human prerequisite (§0.2) that is not yet satisfied, the task is **not** done — it is `blocked-human`. Never fake the human's part to reach "done."

### 0.2 The Human Action Protocol (HAP) — stop and hand off, don't stub
Some steps you **cannot** perform: creating accounts, generating/holding API keys or OAuth credentials, provisioning paid cloud resources, deploying to the user's cloud, granting OAuth consent, Play Console actions, DNS, or anything requiring the user's identity or money. When you reach such a step:

1. **Do everything you can up to the boundary** — write the adapter, the config reader, the endpoint, the in-app button, the tests against fixtures — so the only thing left is the human bit.
2. **Stop.** Do not stub past the boundary. Do not invent a key. Do not mark the task done.
3. Set the task `status: blocked-human` in `maple_tasks.json` and append an entry to `HUMAN_ACTION_QUEUE.md` (template §G.1).
4. Emit a **`### HUMAN ACTION REQUIRED`** block in your response with: numbered copy-pasteable steps, exactly what to create and where, the **exact secret name / env var / file path** where the result goes, and the line: `Reply "CONTINUE <task-id>" once done.`
5. Move on to other unblocked tasks. When the user replies `CONTINUE <task-id>`, resume from the boundary and verify end-to-end.

**Forbidden:** committing secrets to the repo or client; shipping a real integration as mock-only and calling it done; proceeding past a human boundary by stubbing; guessing a credential value.

### 0.3 Secrets handling (hard rule)
- The Anthropic API key and all OAuth client secrets / refresh tokens live **server-side only** (Secret Manager or function env). They **never** appear in the Android client, the repo, or `maple_tasks.json`.
- Every required secret is listed in `SECRETS.md` (template §G.2) with: name, where the human obtains it, where it is set. You maintain this file; you never fill in the values.

### 0.4 Coherence with this document
- At the **start of every iteration**, re-read this Operating Contract (it lives in `AGENTS.md`) + `progress.txt` + the task's ledger entry.
- If the spec is **ambiguous**, ask exactly one question via `HUMAN_ACTION_QUEUE.md` and mark the task `blocked-human` — do **not** guess and proceed.
- Every status report names the `task-id`, the result (`PASS` / `FAIL` / `BLOCKED-HUMAN`), the **call site** that proves it's wired, and a one-line learning.

### 0.5 Loop & isolation (unchanged from MAPLE_BUILD_SPEC)
Maker implements → gate runs → separate checker verifies → pass flips `passes:true`. `[parallel]` tasks run in isolated git worktrees. Layered exits always on (verifier, max-iteration cap, budget, no-progress, `max_consecutive_failures` circuit breaker). Hitting a human boundary is a **clean stop** (`blocked-human`), which does NOT count against the failure circuit breaker.
