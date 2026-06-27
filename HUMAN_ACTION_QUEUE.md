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

## [B1] Deploy Reflection (turn the brain on) — DONE
**Deployed:** 2026-06-24
**URL:** https://asia-south1-fingaurd-1b25e.cloudfunctions.net/runReflection
**Status:** closed

## [T3] Deploy `/exchangeOAuthToken` Cloud Function — DONE
**Deployed:** 2026-06-24
**URL:** https://asia-south1-fingaurd-1b25e.cloudfunctions.net/exchangeOAuthToken
**Status:** closed

## [C1] Gmail receipt connector — BLOCKED, awaiting OAuth setup
**Why blocked:** Gmail API OAuth credentials require your GCP account.
**Do this:**
1. In GCP Console → APIs & Services → Enable: Gmail API.
2. APIs & Services → OAuth consent screen → External → App name "Maple" → add scope `gmail.readonly` → add yourself as a test user.
3. APIs & Services → Credentials → Create credentials → OAuth 2.0 Client ID → Application type: Web → Authorized redirect URI: `maple://oauth/callback` → Download client JSON.
4. Run: `gcloud secrets create GMAIL_OAUTH_CLIENT_ID --replication-policy=automatic && echo -n "YOUR_CLIENT_ID" | gcloud secrets versions add GMAIL_OAUTH_CLIENT_ID --data-file=-`
5. Same for GMAIL_OAUTH_CLIENT_SECRET.
6. Replace `GMAIL_OAUTH_CLIENT_ID_PLACEHOLDER` in `YouScreen.kt` with your actual CLIENT_ID (or better: load it from a Cloud Function endpoint the app calls on first launch).
7. Deploy `/exchangeOAuthToken` per the T3 block above.
**Then:** reply "CONTINUE C1"
**Status:** open

## [C2] Google Calendar connector — BLOCKED, awaiting OAuth setup (extends C1)
**Why blocked:** Calendar API + scope requires your GCP account (shares OAuth client with C1).
**Do this:**
1. In GCP Console → Enable: Google Calendar API.
2. OAuth consent screen → add scope `calendar.readonly` (same consent screen as C1).
3. No new credentials needed — reuses GMAIL_OAUTH_CLIENT_ID/SECRET.
4. The `POST /exchangeOAuthToken` Cloud Function from C1 handles this with `state=calendar`.
**Then:** reply "CONTINUE C2"
**Status:** open (depends on C1 OAuth setup)

## [C3] Account Aggregator connector — BLOCKED, awaiting sandbox credentials
**Why blocked:** Setu/Finvu sandbox account requires human registration; credentials must be provisioned in Secret Manager.
**Do this:**
1. Choose your aggregator: Setu (setu.co/sandbox) or Finvu (finvu.in/developer). Create a developer account and register a sandbox app.
2. Obtain your sandbox `client_id` and `client_secret` from the provider dashboard.
3. Run: `gcloud secrets create AA_CLIENT_ID --replication-policy=automatic && echo -n "YOUR_CLIENT_ID" | gcloud secrets versions add AA_CLIENT_ID --data-file=-`
4. Same for AA_CLIENT_SECRET.
5. Deploy a Cloud Function that wraps the AA SDK (Setu FIU SDK or Finvu SDK) and implements the `AaClient.getTransactions()` interface in `maple-reflection/src/aaConnector.ts`. The function receives `{uid, fromDate, toDate}` and returns the normalized result after verifying user consent.
6. Wire the consent flow (AA redirects differ per provider) — refer to provider docs for the consent URL + redirect handling.
**Then:** reply "CONTINUE C3"
**Status:** open

## [C4] Notion/Drive connector — BLOCKED, awaiting human confirmation
**Why blocked:** Per §1.4 connector test — must confirm the connector changes a decision Maple makes before building. Notion/Drive adds goals/plans context but the impact on Guard verdicts is not obvious.
**Do this:**
1. Decide: would Maple's Guard verdict or reflection facts change if it read your Notion goals or Drive docs? If yes, specify what it would read and what decision would differ.
2. Reply with your answer so the connector can be scoped correctly (or skipped).
**Then:** reply "CONTINUE C4" with your decision
**Status:** open
