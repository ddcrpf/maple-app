# MAPLE — Build Specification & Loop-Engineered Roadmap

**Audience:** Claude Code (orchestrator + sub-agents), running Claude Sonnet, medium thinking.
**Purpose:** Take Maple from a working but reactive dashboard to a proactive, self-reasoning "second responsible self." This document is the single source of truth. Read it fully before acting.
**Codebase:** `com.finguard`, repo `github.com/ddcrpf/maple-app`. Kotlin / Jetpack Compose / Material 3 (via `MapleTheme`) / Hilt / Firestore (canonical) + Room (dedup cache) / OkHttp WebSocket / FCM.

---

## 0. HOW TO USE THIS DOCUMENT

1. This spec is consumed by a **loop-engineered, sub-agent workflow**. You are not writing code top-to-bottom in one pass. You are running an iterative loop: pick the next unfinished task → implement → verify against explicit success criteria → fix → repeat until it passes → record → move on.
2. **Phase 0 is mandatory and runs first.** It builds the harness (memory files, task ledger, verification commands) that every later phase depends on. Do not skip it.
3. Phases are ordered by dependency. Within a phase, tasks marked `[parallel]` may be run by concurrent sub-agents in **isolated git worktrees**. Tasks marked `[sequential]` must complete in order.
4. **The agent that writes a task does not get to declare it done.** A separate *checker* sub-agent verifies against the task's success criteria. See §4.
5. Every task has machine-checkable success criteria. Those criteria are your loop's termination condition. If they cannot be checked automatically (some UI work), the checker validates them against an explicit checklist by reading the code and, where possible, a Compose preview render.

---

## PART A — PRODUCT NORTH STAR

### A.1 The one-sentence thesis
Maple is **an anxiety-mediation layer between a person and their money.** The user experiences dread ("BT") when confronting finances. Maple's job is to be the responsible version of them, sitting in front of that dread, so it never reaches them. It does not wait to be asked. It notices, judges, and acts.

### A.2 The shift this roadmap delivers
Maple today is a **dashboard**: screens that display data and wait for the user to act. The cognition is still the user's. The target is a **brain**: something with an evolving model of the user that forms judgments and initiates. These are architecturally opposite. The unit of the product changes from *"a screen the user reads"* to *"a decision the agent reaches and surfaces."*

Consequence for UI: **the more Maple feels like a brain, the fewer screens the user navigates.** We are dissolving the dashboard into an agent, not adding features to it.

### A.3 The identity surface — the Maple tree (locked design)
The home screen centre is a single healthy maple tree. The tree **is** the responsible self. It reflects steadiness and consistency — the qualities required to hold financial discipline.

- The home screen shows **only the tree** as the primary surface. A minimal element may sit at the top; everything else is a drill-down reached from the tree, not a competing panel.
- **Two trees exist:** a *daily* tree (today) and a *monthly* tree (the current budget month).
- **Fallen leaves represent spend.** When the user spends, leaves fall and **collect at the bottom of the tree**. More spend over the period → more leaves accumulated at the base. The leaf pile is the visual ledger; the user never has to read a number to feel their spending.
- **Health drives the canopy.** On good days the tree is a bright, lush, spring-green maple radiating warmth — the target feeling is *sitting under a large green maple in a sunlit park, warm rays, completely calm.* As health degrades, the canopy thins and cools.
- The tree **speaks**. Its current "voice" (today's note) is generated from the user's model-of-you and today's state — never hardcoded health strings.

### A.4 The trust ladder (how agency is granted)
Autonomy is **earned and granted gradually**, never assumed. Every action Maple can take sits on this ladder:

`notice → interpret → suggest → act-with-confirm → act-and-report`

Start new capabilities at **suggest**. Graduate to **act-and-report** only for low-stakes, reversible actions, and only with undo + a visible "why." High-stakes actions stay at **act-with-confirm** indefinitely. Reversibility and explainability are first-class product features, not afterthoughts — they are what make autonomy feel magical instead of frightening.

---

## PART B — TARGET ARCHITECTURE

### B.1 One mind, a few cadences (not an agent swarm)
The runtime "brain" is **one model-of-the-user** plus a small number of processes that read/write it at different cadences. Do **not** build a swarm of chatty runtime agents. The cognitive loop:

```
   ┌─────────────────────────────────────────────────────────┐
   │                                                         │
   ▼                                                         │
EPISODIC ──► REFLECTION ──► SEMANTIC ──► JUDGMENT ──► ACTION ─┘
(what       (consolidate,  (model-of-   (Guard /     (trust-ladder
 happened)   on a cadence)  you:beliefs) Voice verdict) executor)
                                              ▲
                                  (outcomes feed back to EPISODIC)
```

- **EPISODIC** — append-only log of what happened: transactions, Guard/Voice sessions, nudges sent, **and their outcomes** (did the user follow the verdict? did the nudge work?). Mostly exists in Firestore; outcomes are missing and must be added.
- **REFLECTION** — the "sleep." On a cadence (nightly and/or after N transactions), a server process reads recent episodes + the current model-of-you and rewrites the model: new patterns detected, stale beliefs retired, proactive items proposed. **This is where the brain-feel is manufactured.** It is server-side (needs the Claude API key, which must never ship in the client).
- **SEMANTIC — the model-of-you** — distilled, evolving beliefs ("eats out when work is stressful", "the Goa goal is emotionally load-bearing", "responds badly to roasting, well to gentle nudges"). This **replaces the rule-based `PersonaInsightGenerator`**. It is the *output* of reflection, never written directly by rules.
- **JUDGMENT** — the existing Guard/Voice WebSocket flow, now reasoning over the model-of-you instead of a cold spending snapshot.
- **ACTION** — the trust-ladder executor (notice/suggest/confirm/act-and-report) plus the proactivity layer.

### B.2 The graph is a *shape*, not a database (yet)
Relationships are the source of brain-feel ("Zomato spikes on stressful days, and stressful days are when the Goa goal stalls"). Represent the model-of-you as **typed, cross-referenced facts** (a graph-in-documents) and let the model traverse them during reflection and judgment. **Do not stand up Neo4j or any graph DB.** Graduate to one only if relationship-traversal queries become a measured bottleneck. Premature graph infrastructure is an over-engineering trap.

### B.3 The model-of-you is a glass box (the differentiating idea)
The model-of-you is **visible, editable, and co-authored** by the user — not an opaque blob. "What Maple Knows" is the seed; extend it so the user can see, correct, and shape what Maple believes. Corrections feed back into reflection as high-value signal. For a "second self" product, the memory being inspectable *is* the brain made tangible, and it is a trust feature competitors lack.

### B.4 Where each piece physically lives (respecting current infra)
| Piece | Home | Notes |
|---|---|---|
| Episodic store | Firestore (exists) | Add `nudges/` collection + outcome fields on verdicts. |
| Model-of-you (semantic) | Firestore `users/{uid}/mind/` (new) | Supersedes `persona/`. Typed cross-referenced docs. |
| Reflection | **New** scheduled Cloud Function (Cloud Scheduler → Function → Claude API → write `mind/`) | Separate service. Does **not** touch the existing Guard Cloud Run. API key server-side only. |
| Judgment | Existing Guard Cloud Run (unchanged) | Client injects model-of-you slice into `spendingContext`. No backend change required. |
| Action — event-triggered | Android client (WorkManager not needed; reacts to on-device events) | Budget-threshold-on-SMS, app-open detection. |
| Action — time-triggered | Server (Cloud Scheduler → Function → FCM) | Salary-day ritual, weekly pulse, pre-emptive warning. WorkManager is unreliable on Indian OEM battery-killers (MIUI/ColorOS/OneUI/Funtouch) — do not rely on it for clock-triggered nudges. |

> Note on the reflection function: this is a **new, separate backend service** in its own directory/repo (`maple-reflection/`). The bulk of Claude Code's work is in the Android repo. Scaffold the function as its own track; the human deploys it. If standing up the function is deferred, the model-of-you schema and all Android-side readers/writers can still be built and tested against seeded data.

---

## PART C — CURRENT STATE SNAPSHOT (what already exists)

Built and working (do not rebuild; integrate with): SMS parsing (`SmsTransactionRepository`, `SmsParser`, `SmsReceiver`), dual-write Room+Firestore with `FieldValue.increment` on budget, the Guard WebSocket flow (`GuardViewModel`, `GuardWebSocketClient`), Maple Voice, Home/Dashboard (`HomeScreen`, `DashboardViewModel`), the tree canvas (`YourMaple.kt`), Goals, Habits, "What Maple Knows" (`WhatMapleKnowsScreen`), rule-based `PersonaInsightGenerator`, Analytics, You/Settings, Onboarding/Payslip/Budget setup.

Key files (anchor your edits here):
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
| Design tokens | `app/src/main/java/com/finguard/ui/maple/theme/MapleColors.kt` |
| Firestore rules | `firestore.rules` |

Known gaps this roadmap closes: no proactive notifications, no Guard cross-session memory, no pre-emptive interception, no recurring-pattern detection, static home notes, Claude-adjacent light theme.

---

## PART D — BUILD METHODOLOGY: LOOP ENGINEERING + SUB-AGENTS

This is *how* you build. Do not deviate.

### D.1 Harness files (created in Phase 0, read every iteration)
- **`AGENTS.md`** (repo root) — long-term memory: project conventions, hard rules, gotchas. Every sub-agent reads this first. (Template in §G.1.)
- **`progress.txt`** (repo root) — short-term memory: each iteration appends what it tried, what passed, what failed, and any learning. Next iteration reads it to avoid repeating mistakes.
- **`maple_tasks.json`** (repo root) — the task ledger: every task from Part E with a `passes` boolean flag and its success criteria. The loop picks the highest-priority task where `passes == false`. (Schema in §G.3.)

### D.2 The loop (per task)
```
1. Read AGENTS.md, progress.txt, and the task's entry in maple_tasks.json.
2. MAKER sub-agent implements the single selected task.
3. Run the verification gate (§D.4) + the task's specific success criteria.
4. CHECKER sub-agent (separate from maker) judges output against success criteria.
5. If checker says NO → feed the specific failure back, fix, return to step 3.
6. If checker says YES → set passes=true in maple_tasks.json, append outcome to progress.txt, commit.
7. Pick next task. Repeat.
```
Prefer Claude Code's `/goal` (persistent verifiable end-state with a separate evaluator) for "drive this task to done," and `/loop` for any recurring/scheduled verification. Define the goal as a **specific, checkable condition**, e.g. `/goal: assembleDebug + testDebugUnitTest + detekt all green AND HomeScreen success-criteria checklist satisfied`.

### D.3 Maker / Checker separation (non-negotiable)
The maker over-reports success on its own work. The **checker is a distinct sub-agent** with no stake in the implementation. It re-runs the gate from scratch, reads the diff against the success criteria, and returns a structured `PASS` / `FAIL + reasons`. Only the checker can flip `passes` to true.

### D.4 The verification gate (global, every task)
A task is never "done" unless all of these are green:
```
./gradlew assembleDebug          # compiles
./gradlew testDebugUnitTest      # unit tests pass (incl. new tests for this task)
./gradlew detekt                 # static analysis clean (add ktlint/detekt in Phase 0 if absent)
```
Plus the task's own success criteria. New logic must ship with new unit tests; "compiles" is not "works."

### D.5 Parallelism & isolation
- `[parallel]` tasks run in **separate git worktrees** so concurrent sub-agents never collide on files. One worktree per task/track; tear it down on merge.
- Only parallelize tasks with **no shared file footprint**. When in doubt, sequence.
- Merge order respects phase dependencies (Part E).

### D.6 Layered exits (so the loop can't run away)
Every loop run is bounded by ALL of:
- **Verifier** — the checker confirming success criteria (the *intended* exit).
- **Max-iterations cap** — e.g. `--max-turns` set ~1.5× the expected turn count; a safety net that should never fire in normal operation, not the primary stop.
- **Budget guard** — a token/time budget per task; stop and surface if exceeded.
- **No-progress detection** — if the last N iterations don't change the gate output (same failures, same diffs), break and escalate to the human rather than thrash.
- **max_consecutive_failures** — after K consecutive failed iterations on one task, trip the circuit breaker, roll back that task's worktree, mark it `blocked` in the ledger, and move on.

### D.7 Cost discipline
Agent-loop tokens compound (history re-sent each turn). Front-load context (this spec + the relevant files) before looping so the agent doesn't spin re-discovering the codebase. Use the cheaper model for routine checks (file reads, diff inspection, running a known command); reserve the stronger reasoning for implementation and consolidation logic.

### D.8 "Screwdriver before jackhammer"
For each new phase, run the **first task as a single supervised iteration** and watch it. Only after the loop behaves correctly on that phase's first task do you let it run unattended across the rest of the phase. The first iteration's interpretation of the goal shapes everything after it.

---

## PART E — THE PHASED ROADMAP

Priorities: P0 = do first. Each task: **ID · title · [parallel/sequential] · where · what · how · success criteria.**

### PHASE 0 — Harness & Foundations  `(P0, sequential, supervised)`
**Objective:** stand up the loop infrastructure and the episodic-outcome plumbing the whole brain depends on.

- **0.1 Harness files** — *where:* repo root. *what:* generate `AGENTS.md` (from §G.1), `progress.txt` (empty with header from §G.2), `maple_tasks.json` (every task in Parts E with `passes:false`, from §G.3). *success:* all three exist, valid JSON, ledger contains every task ID in this document.
- **0.2 Verification tooling** — *where:* `app/build.gradle(.kts)`, root gradle. *what:* ensure `detekt` (or ktlint) is configured and `./gradlew detekt`, `assembleDebug`, `testDebugUnitTest` all run. *how:* add the plugin + a baseline config if missing. *success:* the three gate commands run and return a clean baseline.
- **0.3 Episodic outcomes** — *where:* Firestore schema + `guardVerdicts` writer + new `nudges` writer. *what:* add an `outcome` field to verdicts (`followed` / `ignored` / `unknown`, default `unknown`, updated when a subsequent transaction confirms or contradicts the verdict) and create `users/{uid}/nudges/{id}` (`type`, `payload`, `sentAt`, `outcome`). *how:* extend the verdict data class + repository; add a `NudgeRepository`. *success:* unit tests prove a verdict's outcome can transition and a nudge can be written/read; Firestore rules updated to cover `nudges/` and tested.
- **0.4 Model-of-you schema** — *where:* new `app/src/main/java/com/finguard/data/mind/`. *what:* define the `MindFact` data model (typed, cross-referenced — see B.2) and a `MindRepository` (read full model, read slice, apply user correction). *how:* Firestore `users/{uid}/mind/{factId}` with fields `type` (Pattern|Trigger|Goal|Preference|Belief), `statement`, `confidence:Double`, `evidenceRefs:List<String>` (ids of episodes), `relatedFactIds:List<String>`, `source` (reflection|user), `editableByUser:Boolean`, `updatedAt`. *success:* repository CRUD covered by unit tests against seeded data; slice query returns facts ordered by confidence; rules updated + tested.

### PHASE 1 — The Memory Core  `(P0)`
**Objective:** make Maple have an evolving, inspectable model of the user. Depends on Phase 0.

- **1.1 Reflection function (separate service)** `[parallel]` — *where:* new `maple-reflection/` (Cloud Functions, Node or Python). *what:* a scheduled + on-demand function: read recent episodes (transactions, sessions, nudge outcomes) + current `mind/`, call the Claude Messages API to produce an updated set of `MindFact`s (add/update/retire, each with evidenceRefs + confidence), write back to `mind/`. *how:* Cloud Scheduler trigger (nightly) + an HTTPS callable for "reflect now"; API key from server secret manager — **never** in the client. Output must be a strict JSON contract validated before write. *success:* given a seeded episode set, the function returns schema-valid MindFacts, retires a stale fact, and never writes malformed data; contract-validation unit tests pass. (Deploy is human-run; build/test offline against fixtures.)
- **1.2 Retire rule-based persona** `[sequential]` — *where:* `PersonaInsightGenerator`, `WhatMapleKnowsViewModel`. *what:* stop writing rule-based `persona/` insights; point "What Maple Knows" reads at `mind/`. Keep `PersonaInsightGenerator` only as a cold-start seed (first run, before reflection has run once). *success:* "What Maple Knows" renders facts from `mind/`; no new writes to `persona/`; cold-start path tested.
- **1.3 Glass-box editing** `[sequential]` — *where:* `WhatMapleKnowsScreen`, `MindRepository`. *what:* let the user edit/correct/confirm a fact (not just "Forget"). A correction sets `source=user`, raises `confidence`, and flags the fact as user-authored so reflection treats it as ground truth. *success:* edit round-trips to Firestore; reflection fixtures show a user-authored fact is preserved/weighted; UI tested via checklist + preview.

### PHASE 2 — Brain-like Home & the Talking Tree  `(P1)`
**Objective:** turn the dashboard inside-out around the tree. Depends on Phase 1 (tree voice reads `mind/`).

- **2.1 Tree-centric home** `[sequential]` — *where:* `HomeScreen.kt`, `DashboardViewModel`. *what:* make the tree the single primary surface; demote daily-budget/monthly-pulse/quick-actions/recent-asks to drill-downs reachable from the tree or a minimal top element. *success:* checklist — tree occupies the primary viewport; no competing data panels above the fold; all former sections still reachable; `assembleDebug` green; preview render matches checklist.
- **2.2 Leaf-accumulation model** `[parallel]` — *where:* `YourMaple.kt`. *what:* implement fallen-leaves-as-spend: each debit drops leaves that **collect at the base**; cumulative pile scales with period spend. Two instances: a **daily** tree (today's spend) and a **monthly** tree (month's spend). *how:* drive leaf count/pile from `spendByDay`/`totalSpent`; keep the existing sway/falling animation. *success:* unit-test the spend→leaf-count mapping; daily vs monthly produce distinct piles; preview shows accumulation.
- **2.3 Canopy health & calm aesthetic** `[parallel]` — *where:* `YourMaple.kt`, `MapleColors.kt`. *what:* health (0–1) drives a bright spring-green, warm, lush canopy at high health (target feeling: calm under a sunlit park maple) degrading to thin/cool at low health. *success:* health→canopy mapping unit-tested at 0/0.5/1; preview renders the three states; no `MaterialTheme` references introduced.
- **2.4 Generated tree voice** `[sequential]` — *where:* `DashboardViewModel`, `HomeScreen.kt`. *what:* replace hardcoded health-keyed notes with a contextual note derived from `mind/` + today's state (the tree's "voice"). Source the line from a `mind/` slice + today's deltas, not a static string table. *success:* no hardcoded note strings remain in the home path; given seeded mind+state the note is generated; tested.

### PHASE 3 — Initiative (Proactivity)  `(P1)`
**Objective:** Maple reaches out first, with judgment. Depends on Phase 1 (knows what's worth surfacing).

- **3.1 Event-triggered budget nudge** `[parallel]` — *where:* SMS write path (`SmsTransactionRepository`), a new `NudgeEngine`. *what:* when an SMS debit pushes a category/day over threshold (e.g. ≥70% before day 20), fire a **local** notification + log a nudge. Reliable because it reacts to an event the device already woke for. *success:* unit-test the threshold logic + dedup (no repeat nudge for the same crossing); nudge logged with outcome=`unknown`.
- **3.2 App-open pre-emptive Guard** `[parallel]` — *where:* new `UsageWatcher` (UsageStatsManager), `GuardViewModel`. *what:* detect when the user opens a spend app (Swiggy/Zomato/Amazon/Instamart) and surface a *suggest*-level pre-emptive Guard prompt. *how:* requires `PACKAGE_USAGE_STATS` permission + user opt-in flow. *success:* watcher emits an event on target-package foreground (tested with a fake usage source); suggestion respects a cooldown; opt-in gating tested.
- **3.3 Time-triggered notifications (server)** `[sequential]` — *where:* `maple-reflection/` (or a sibling function) + FCM, client receiver. *what:* Cloud Scheduler → Function → FCM high-priority push for: salary-day ritual, Sunday weekly pulse, pre-emptive budget warning. Uses the stored `fcmToken`. *success:* function selects the right users for a given trigger date from fixtures and emits a valid FCM payload; client renders each notification type; contract tested. (Deploy human-run.)

### PHASE 4 — Guard Memory, Trust Ladder & Goal-Linked Verdicts  `(P1)`
**Objective:** make the Guard remember, act on a ladder, and respect goals. Depends on Phases 1 & 0.3.

- **4.1 Cross-session memory in context** `[sequential]` — *where:* `GuardViewModel`, the `spendingContext` assembler. *what:* inject the last N `guardVerdicts` (with **outcomes**) + a `mind/` slice into the `START_GUARD` `spendingContext`. **No backend change** — the client already assembles this JSON. *success:* serialized context includes prior verdicts+outcomes and mind slice within a token budget; tested.
- **4.2 Goal-linked verdicts** `[parallel]` — *where:* `GuardViewModel`, `GoalsRepository`. *what:* when a verdict is forming, check active goals and surface any conflict ("this is ₹X from your Goa fund"). *success:* given a purchase + an active goal, the conflict surfaces in context; tested.
- **4.3 Trust-ladder executor** `[sequential]` — *where:* new `ActionLadder` component. *what:* implement `notice → suggest → act-with-confirm → act-and-report`; new capabilities start at **suggest**; only low-stakes reversible actions may reach act-and-report, always with undo + visible reasoning (`claudeReasoning`). *success:* a stakes/earned-autonomy matrix maps each action to a rung; reversible actions expose undo; unit-tested.
- **4.4 Emotion modulation (tone, not verdict)** `[parallel]` — *where:* verdict-rendering path. *what:* `detectedEmotion`/`emotionConfidence` modulate **tone and friction**, never the financial APPROVE/DENY. High stress on a discretionary category *softens language* and may *raise firmness*; gate on confidence; do **not** narrate the emotion back to the user. *success:* unit tests prove the financial verdict is invariant to emotion; tone/firmness changes only above the confidence gate; no user-facing "you sound anxious" string exists.

### PHASE 5 — Glass-box Polish & Theme  `(P2)`
**Objective:** finish the differentiation and de-Claude the look. Depends on Phase 1.

- **5.1 Co-authored model UX** `[parallel]` — *where:* `WhatMapleKnowsScreen`. *what:* full view/correct/confirm/forget surface over `mind/`, framed as "what your responsible self understands about you," with corrections flowing to reflection. *success:* all four operations round-trip; checklist + preview.
- **5.2 Theme overhaul** `[parallel]` — *where:* `MapleColors.kt`. *what:* cooler light-mode palette distinct from the Claude/Anthropic warm-parchment aesthetic, preserving the calm tree feeling. Still routed through `MapleTheme`. *success:* no `MaterialTheme` usage; light/dark both build and pass a contrast checklist; preview shows the new palette.

---

## PART F — DEFINITION OF DONE (global)

A task is done only when: the verification gate (§D.4) is green; the task's success criteria are satisfied **and verified by the checker sub-agent** (not the maker); new logic has new unit tests; `maple_tasks.json` shows `passes:true`; `progress.txt` has the outcome appended; the change is committed. A phase is done when every task in it is `passes:true` and the app builds and runs from a clean checkout.

---

## PART G — TEMPLATES

### G.1 `AGENTS.md` (generate in Phase 0)
```markdown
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

## Verification gate (run for every task)
- ./gradlew assembleDebug
- ./gradlew testDebugUnitTest
- ./gradlew detekt

## Gotchas
- Analytics totals must exclude salary credits (debits only).
- Budget totalSpent is incremented via FieldValue.increment on SMS debit — don't double-count.
- Backend Guard WebSocket is a separate Cloud Run service we do NOT modify; pass context via spendingContext.
```

### G.2 `progress.txt` header
```
# Maple build progress log. Newest at bottom.
# Format per entry:
# [<ISO timestamp>] TASK <id> | ITER <n> | <PASS|FAIL|BLOCKED> | <one-line learning / what changed / why it failed>
```

### G.3 `maple_tasks.json` schema
```json
{
  "tasks": [
    {
      "id": "0.3",
      "phase": 0,
      "title": "Episodic outcomes",
      "priority": "P0",
      "parallel": false,
      "depends_on": ["0.1"],
      "files": ["..."],
      "success_criteria": [
        "verdict.outcome transitions are unit-tested",
        "nudges/{id} write+read unit-tested",
        "firestore.rules cover nudges/ and pass rules tests"
      ],
      "passes": false,
      "status": "todo",
      "iterations": 0
    }
  ]
}
```

### G.4 Per-task loop runbook (what a sub-agent does)
```
GIVEN task T (passes==false, deps satisfied):
  worktree = isolated checkout (if T.parallel)
  loop (bounded by §D.6):
    MAKER: implement T per spec in T.files
    run gate (§D.4) + T.success_criteria
    CHECKER (separate agent): re-run gate, read diff vs success_criteria → PASS | FAIL+reasons
    if FAIL: append reasons to progress.txt; fix; continue
    if PASS: set passes=true, status=done; append to progress.txt; commit; break
    on max_consecutive_failures: status=blocked; rollback worktree; escalate; break
```

---

## PART H — SUGGESTED EXECUTION ORDER FOR SUB-AGENTS

1. **Supervised:** Phase 0 (single agent, watched) — builds the harness.
2. **Sequential:** Phase 1.1 (reflection, own worktree) can start in parallel with 1.2/1.3 only after 0.4; otherwise 1.2 → 1.3 sequential.
3. **Parallel fan-out (separate worktrees):** Phase 2 tasks 2.2 + 2.3 in parallel; 2.1 then 2.4 sequential after them.
4. **Parallel fan-out:** Phase 3 tasks 3.1 + 3.2 parallel; 3.3 after.
5. **Phase 4:** 4.1 → 4.3 sequential; 4.2 + 4.4 parallel alongside.
6. **Phase 5:** 5.1 + 5.2 parallel, last.

Always: maker ≠ checker, layered exits on, first task of each phase supervised before unattended fan-out.
