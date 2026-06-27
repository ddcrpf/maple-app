# MAPLE — Connectors & Living-Brain Spec

**Audience:** Claude Code (orchestrator + sub-agents), Claude Sonnet, medium thinking.
**Builds on:** `MAPLE_BUILD_SPEC.md` (the cognitive loop, the harness, the maker/checker loop). This document adds (a) a binding **Operating Contract** that changes *how* you work, and (b) the **connector layer** that gives Maple data from the tools the user lives in.
**Read order:** Part 0 (the contract) first and in full. It overrides any habit of scaffolding-and-moving-on.

---

## PART 0 — OPERATING CONTRACT (binding, copy into `AGENTS.md`)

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

---

## PART 1 — CONNECTOR ARCHITECTURE (read before building any connector)

### 1.1 A connector is just another episodic source
A connector does **not** get its own brain, its own LLM, or its own decision logic. It is a thin **server-side adapter** that:
1. authenticates to an external service (with human-provisioned credentials),
2. pulls relevant data,
3. **normalizes it into Maple's existing episodic schema** in Firestore,
4. and stops. Reflection (the single consolidating LLM) folds it into the model-of-you; judgment (Guard) reads it via `spendingContext`.

Ten connectors still feed **one** reflection process and **one** judgment process. This is what keeps "one mind, few cadences" intact as data sources grow.

### 1.2 Where connectors run
Connectors run **server-side** (alongside reflection), never in the Android client — they hold secrets. The client's only connector role is the **OAuth consent handoff**: a "Connect X" button that sends the user through consent and returns an auth code to the server, which exchanges it for tokens it stores. Use **MCP** as the standard interface for connectors where a maintained MCP server exists (e.g. Google Workspace); fall back to a direct REST adapter where it doesn't.

### 1.3 The normalized episodic shapes (write targets)
- **Financial events** → `users/{uid}/transactions/{id}` with an added `source` field: `"sms" | "aa" | "gmail"`. Same shape as today (`amount, merchant, category, timestamp, type, bank, source`). De-dup across sources by `(amount, merchant, timestamp±window)`.
- **Context events** (non-financial, e.g. calendar) → new `users/{uid}/context/{id}`: `{ id, kind, title, startsAt, endsAt?, source, raw? }`. Reflection reads these to explain spend ("trip next week justifies the booking").
- Reflection consumes both collections; judgment includes a slice of recent context in `spendingContext`.

### 1.4 The connector test (decide BEFORE building one)
Add a connector only if it **changes a decision Maple makes.** Account Aggregator changes decisions. Gmail receipts change decisions. Calendar changes decisions. A music or fitness connector usually does not. Every connector is a permission prompt, a privacy surface, and a withdrawal from a limited trust budget — for an always-aware money app, resist the zoo. If a proposed connector fails this test, mark it `blocked-human` with a one-line note asking the user to confirm before building.

---

## PART 2 — CONNECTOR & BRAIN TASKS

Priorities reflect "make it a real brain with daily-life data." Each task lists **agent-steps** (you do) and **human-prerequisites** (HAP handoff).

### TASK B1 — Deploy Reflection (turn the brain on)  `(P0, the switch)`
Until this runs, the model-of-you never evolves and Maple stays reactive. The function code already exists (`maple-reflection/`, scaffolded). This task makes it *live and correct*.

- **Agent-steps:**
  - Finalize `maple-reflection`: the strict JSON output contract for `MindFact[]` (see §3), reading a bounded episode window (last 30 days of `transactions` + `guardVerdicts` with outcomes + `context`), producing add/update/retire operations with `confidence` and `evidenceRefs`.
  - Add the missing `evidenceRefs` and `relatedFactIds` fields to the `MindFact` write (the built client model omits them — add them now; they enable explainability + relational reasoning).
  - Write contract-validation tests against fixtures: malformed model output is rejected, never written.
  - Write the `deploy.sh` (gcloud commands) and `scheduler.sh` the human will run.
  - Validate offline against fixtures; confirm it would write schema-valid `mind/` docs.
- **Human-prerequisites (HAP):**
  1. Anthropic API key from `console.anthropic.com` → set in GCP Secret Manager as `ANTHROPIC_API_KEY`.
  2. Enable Cloud Functions, Cloud Scheduler, Secret Manager APIs on the existing Firebase/GCP project.
  3. Run `deploy.sh` (after `gcloud auth login`) and `scheduler.sh` to create the nightly trigger.
- **Success:** with the human prereqs done, one scheduled run rewrites `mind/` from real episodes; "What Maple Knows" shows evolving facts within a day; contract tests green. Until prereqs done → `blocked-human`.

### TASK B2 — Wire the on-device action triggers (close the "built but inert" gap)  `(P0)`
The `NudgeEngine`, `UsageWatcher`, and `ActionLadder` exist with tests but may not be *invoked*. No external creds needed.

- **Agent-steps:**
  - Confirm/insert the call: `SmsTransactionRepository` invokes `NudgeEngine.evaluate(...)` on every debit; prove the call site.
  - Give `UsageWatcher` a real owner (a periodic `WorkManager` worker or lifecycle observer) that polls it and routes a hit into the Guard `suggest` path via `ActionLadder`.
  - Ensure `ActionLadder.canActAutonomously()` actually gates the nudge/suggest paths.
  - Add tests that assert the call sites fire (not just that the pure functions return correctly).
- **Human-prerequisites:** none, except the on-device `PACKAGE_USAGE_STATS` permission is a user-granted settings toggle — add the in-app prompt that sends the user to grant it.
- **Success:** a simulated over-threshold debit produces a real nudge; opening a target app produces a real suggest prompt; checker confirms the call sites.

### TASK C1 — Gmail receipt connector (legal Swiggy/Amazon order detail)  `(P1)`
There is **no** Swiggy/Amazon consumer API. Their **receipt emails** are the legal path to item-level order data.

- **Agent-steps:**
  - Server adapter: read receipt emails (Swiggy, Zomato, Amazon, Instamart, etc.), parse into normalized `transactions` with `source:"gmail"` and item detail in `raw`; de-dup against SMS entries.
  - In-app "Connect Gmail" button → OAuth consent → return auth code to a server endpoint that exchanges it for a refresh token stored server-side (never in client).
  - Tests against fixture receipt emails (provide 3–4 realistic fixtures) covering parse + de-dup.
- **Human-prerequisites (HAP):**
  1. In the GCP project: enable the Gmail API.
  2. Configure the OAuth consent screen; add scope `gmail.readonly`. (Restricted scope → Google may require app verification for production; in **testing** mode you can add yourself as a test user without verification — start there.)
  3. Create an OAuth Client (Web) → obtain `GMAIL_OAUTH_CLIENT_ID` + `GMAIL_OAUTH_CLIENT_SECRET` → set in Secret Manager.
- **Success:** after consent, a real Swiggy receipt in the inbox appears as a normalized transaction with items; no duplicate of the matching SMS; until prereqs done → `blocked-human`.

### TASK C2 — Google Calendar connector (context that changes verdicts)  `(P1)`
Not a money source — a *context* source. "Trip next week" tells the Guard why a spend may be justified or that a goal deadline is real.

- **Agent-steps:**
  - Server adapter: pull upcoming events → write to `users/{uid}/context/{id}` (`kind:"calendar"`).
  - Reuse the same OAuth client/flow as Gmail; add the "Connect Calendar" button.
  - Include a recent-context slice in the Guard `spendingContext` assembler.
  - Tests against fixture events.
- **Human-prerequisites (HAP):**
  1. Enable the Google Calendar API on the GCP project.
  2. Add scope `calendar.readonly` to the consent screen. (OAuth client is reused from C1 — no new secret.)
- **Success:** an upcoming event shows up in `context/` and is present in the next Guard session's context; until prereqs done → `blocked-human`.

### TASK C3 — Account Aggregator (the real financial foundation)  `(P1, heaviest lift)`
The compliant, near-real-time path to bank/UPI data — richer and more reliable than SMS. **Honest flag:** production AA access requires onboarding into the RBI AA ecosystem (often as/through a registered FIU); this may have business/legal prerequisites beyond a sign-up. Sandbox first.

- **Agent-steps:**
  - Integrate the chosen aggregator's **sandbox** (Setu or Finvu): consent flow + data-fetch adapter normalizing AA financial data into `transactions` with `source:"aa"`; de-dup vs SMS/Gmail.
  - Tests against the aggregator's sandbox fixtures.
- **Human-prerequisites (HAP):**
  1. Choose Setu **or** Finvu; create a developer/sandbox account.
  2. Obtain sandbox client credentials → set as `AA_CLIENT_ID` / `AA_CLIENT_SECRET` in Secret Manager.
  3. (Production, later) complete the aggregator's AA/FIU onboarding — confirm current requirements on their docs; this is a separate, larger step.
- **Success:** in sandbox, a consented account's transactions flow into `transactions` normalized + de-duped; until prereqs done → `blocked-human`.

### TASK C4 — Notion / Drive (goals & plans context)  `(P2, optional — apply the connector test)`
Same adapter pattern → `context/`. Lower urgency. **Do not build until** the user confirms it passes the §1.4 decision test; raise it as a `blocked-human` question first.

---

## PART 3 — REFLECTION JSON CONTRACT (what the brain must emit)

The reflection function must return **only** this JSON (no prose), validated before any write:
```json
{
  "operations": [
    {
      "op": "upsert",
      "fact": {
        "id": "fact_food_stress",
        "type": "TRIGGER",
        "statement": "Tends to order takeout when work is stressful, usually after 8pm.",
        "confidence": 0.72,
        "source": "REFLECTION",
        "evidenceRefs": ["txn_8f2a", "vrd_1c90"],
        "relatedFactIds": ["fact_goal_goa"],
        "editableByUser": true,
        "updatedAt": "2026-06-23T03:00:00Z"
      }
    },
    { "op": "retire", "factId": "fact_stale_subscription", "reason": "No matching spend in 60 days." }
  ]
}
```
Rules: `confidence ∈ [0,1]`; `type ∈ {PATTERN,TRIGGER,GOAL,PREFERENCE,BELIEF}`; every `evidenceRefs` id must exist in the episode window; user-authored facts (`source:"USER"`) are never overwritten, only referenced. Malformed output → reject the whole batch, log, do not write.

---

## PART 4 — DOCUMENT COHERENCE TASK  `(P0, do first)`
- Append Part 0 (Operating Contract) to `AGENTS.md` verbatim.
- Create `HUMAN_ACTION_QUEUE.md` (§G.1) and `SECRETS.md` (§G.2).
- Add every B/C task to `maple_tasks.json` with `status` supporting `todo | in-progress | blocked-human | done` and a `human_prereqs` array.
- Confirm the gate runs. Then proceed to B1.

---

## PART G — TEMPLATES

### G.1 `HUMAN_ACTION_QUEUE.md`
```markdown
# Human Action Queue
# Claude Code appends here whenever a task needs something only the human can do.
# Format:

## [task-id] <short title> — BLOCKED, awaiting human
**Why blocked:** <one line>
**Do this:**
1. <copy-pasteable step>
2. <where to put the result: exact secret name / file>
**Then:** reply "CONTINUE <task-id>"
**Status:** open
```

### G.2 `SECRETS.md`
```markdown
# Secrets registry — values live in Secret Manager, NEVER in repo/client.
| Secret name | Where to get it | Where it's set | Status |
|---|---|---|---|
| ANTHROPIC_API_KEY | console.anthropic.com | GCP Secret Manager | needed |
| GMAIL_OAUTH_CLIENT_ID | GCP console → OAuth client | Secret Manager | needed |
| GMAIL_OAUTH_CLIENT_SECRET | GCP console → OAuth client | Secret Manager | needed |
| AA_CLIENT_ID | Setu/Finvu sandbox | Secret Manager | needed |
| AA_CLIENT_SECRET | Setu/Finvu sandbox | Secret Manager | needed |
```

### G.3 `maple_tasks.json` entry (extended)
```json
{
  "id": "C1",
  "title": "Gmail receipt connector",
  "priority": "P1",
  "parallel": true,
  "depends_on": ["B1"],
  "human_prereqs": ["Gmail API enabled", "OAuth consent + client created", "GMAIL_OAUTH_* in Secret Manager"],
  "success_criteria": ["real receipt → normalized transaction with items", "no duplicate of matching SMS", "checker confirms call site"],
  "status": "todo",
  "passes": false,
  "iterations": 0
}
```

---

## PART H — EXECUTION ORDER
1. **Part 4** (coherence: contract → `AGENTS.md`, queues, ledger).
2. **B1** (deploy reflection — the switch) and **B2** (wire inert triggers) — B2 fully agent-doable now; B1 will hit `blocked-human` for the deploy/secret, which is correct.
3. **C1** (Gmail) and **C2** (Calendar) in parallel worktrees — both will `blocked-human` on OAuth setup; build everything up to that boundary first.
4. **C3** (Account Aggregator) — sandbox; `blocked-human` on credentials.
5. **C4** (Notion/Drive) — only after the §1.4 confirmation question is answered.

Always: maker ≠ checker; a task touching a human boundary stops cleanly as `blocked-human` and posts to the queue; nothing is "done" while a `TODO`, a mock-only path, or an unsatisfied human prereq remains.
