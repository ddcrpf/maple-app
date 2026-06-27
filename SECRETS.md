# Secrets registry — values live in Secret Manager, NEVER in repo/client.
| Secret name | Where to get it | Where it's set | Status |
|---|---|---|---|
| ANTHROPIC_API_KEY | console.anthropic.com | GCP Secret Manager | needed |
| GMAIL_OAUTH_CLIENT_ID | GCP console → OAuth client | Secret Manager | needed |
| GMAIL_OAUTH_CLIENT_SECRET | GCP console → OAuth client | Secret Manager | needed |
| AA_CLIENT_ID | Setu/Finvu sandbox | Secret Manager | needed |
| AA_CLIENT_SECRET | Setu/Finvu sandbox | Secret Manager | needed |
