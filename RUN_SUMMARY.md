# Overnight Build Run Summary — 2026-06-24

## What was built

### T1 — Provider-agnostic LlmClient (both backends)
**Status: PASS**

Created `LlmClient` in TypeScript (maple-reflection) and JavaScript (fingaurd-guard). Both backends now call LLM only through this abstraction. Default provider is Anthropic via `ANTHROPIC_API_KEY`; model and provider are config-only (no code changes needed to switch). `completionFn` is constructor-injected so tests never make real API calls.

Call sites:
- `maple-reflection/src/reflection.ts` — `runReflectionForUser(db, llmClient, uid)`
- `backend/cloud-run/src/claudeClient.js` — `createClaudeClient(llmClientOverride?)`

Tests: 8 maple-reflection + 8 fingaurd-guard (node:test) = 16 new tests.

---

### T2 — On-demand `/runReflection` HTTPS endpoint
**Status: PASS**

Replaced the nightly cron with an authenticated HTTPS endpoint. `POST /runReflection` verifies a Firebase Bearer ID token, reflects only the caller's uid (cross-uid triggers 403), updates `users/{uid}.lastReflectedAt`, and returns `{status, factsUpdated, factsRetired}`.

`deploy.sh` targets project `fingaurd-1b25e`, region `asia-south1`. `scheduler.sh` is now a no-op with instructions for manual endpoint use.

Tests: 10 auth/contract tests covering all rejection paths and the return contract.

**Human step required (B1):** Deploy the function — see `HUMAN_ACTION_QUEUE.md`.

---

### T2b — Founder "Run reflection" button in YouScreen
**Status: PASS**

`ReflectionState` sealed interface (`Idle / Running / Done / Failed`) in `YouViewModel`. `runReflection()` guards double-fire, fetches Firebase ID token, POSTs to the endpoint, and transitions state. `MapleBrainSection` composable in `YouScreen` is gated behind `BuildConfig.DEBUG`. `buildConfig = true` added to `app/build.gradle.kts` (required for AGP 8.3).

---

### T3 — Server-side `/exchangeOAuthToken` Cloud Function
**Status: PASS**

`oauthExchange.ts` handles the server-side token exchange so the Android client never sees OAuth credentials.

Key design decisions:
- `TokenFetcher` type is injectable for testing — avoids mocking Node's built-in `https.request` (which has complex TS types)
- `storeConnection()` writes `connections/{source}` (hash only, readable by user) and `privateTokens/{source}` (full token, blocked in Firestore rules)
- `index.ts` verifies that `callerUid === body.uid` to prevent cross-uid token injection

Firestore rules updated: `connections/{source}` readable by owner, `privateTokens/{source}` blocked client-side (server-only).

Tests: 18 oauthExchange tests (10 validate + 3 tokenFetcher + 5 storeConnection).

**Human steps required (C1/C2):** OAuth consent screen, credentials in Secret Manager, deploy `/exchangeOAuthToken` — see `HUMAN_ACTION_QUEUE.md`.

---

### T4 — fingaurd-guard consumes spendingContext
**Status: PASS**

`START_GUARD` handler now extracts `message.spendingContext ?? null`. `GuardSession` stores it and passes it to `ClaudeClient.getVerdictForGuard()`. `GeminiClient` removed from the verdict path.

Cache-aware design: `GUARD_SYSTEM_PROMPT` is static (no user data) and lives in the system prefix. Dynamic per-user context (`recentVerdicts`, `mindFacts`, `goalConflict`, `toneHint`) is appended in the user message only.

Emotional tone invariant enforced: `toneHint` is labelled "modulate tone only, not verdict" and tested — toneHint cannot flip a BLOCK verdict to ALLOW.

Tests: 4 guardSession + 4 claudeClient = 8 new tests on top of 8 pre-existing LlmClient tests (16 total).

---

### T5 — MCP + skills self-extension layer
**Status: PASS**

Skills layer (`src/skills/types.ts`, `skillEngine.ts`, `skillStore.ts`):
- `createSkill()` always pins `trustRung: "suggest"` regardless of caller input
- `improveSkill()` appends outcome to history
- `scoreSkill()`: followed=1.0, ignored=0.0, unknown=0.5, empty=0

MCP shelf (`src/mcp/shelf.ts`, `mcpRuntime.ts`):
- `CURATED_SHELF`: `gmail-mcp` and `calendar-mcp`, both `requiresHumanAuth: true`, `trustRung: "suggest"`
- `resolveCapability()` for any known capability returns `HapRequest {type: AUTHORIZATION_REQUIRED}` — never silent-attach
- `resolveCapability()` for unknown capability returns `resolved: false` — never installs arbitrary MCP

Tests: 8 skillEngine + 8 mcpShelf = 16 new tests.

---

## Test counts at end of run

| Backend | Tests | Pass | Fail |
|---|---|---|---|
| maple-reflection (Jest + ts-jest) | 116 | 116 | 0 |
| fingaurd-guard (node:test) | 16 | 16 | 0 |

---

## Human action queue (open items)

| ID | Title | Blocked on |
|---|---|---|
| B1 | Deploy `/runReflection` | ANTHROPIC_API_KEY in Secret Manager + gcloud deploy |
| C1 | Gmail OAuth consent + credentials + deploy `/exchangeOAuthToken` | GCP account, OAuth consent screen |
| C2 | Calendar scope added to C1 consent screen | Depends on C1 |
| C3 | Account Aggregator sandbox credentials | Setu/Finvu registration |
| C4 | Notion/Drive connector decision | Human confirms whether to build |

Full instructions in `HUMAN_ACTION_QUEUE.md`.

---

## What was NOT done tonight (per build order §4)

- No live deploys of maple-reflection or fingaurd-guard
- No OAuth consent screen or live redirect URI registration
- No Account Aggregator (C3) wiring
- No Notion/Drive connector (C4) decision
- No live MCP server attached; no self-authorization into any account
