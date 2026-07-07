#!/usr/bin/env bash
# deploy.sh — deploy the Maple reflection Cloud Function
# Run after: gcloud auth login && gcloud config set project fingaurd-1b25e
# Requires: Cloud Functions API, Secret Manager API, Cloud Build API enabled

set -euo pipefail

PROJECT_ID="fingaurd-1b25e"
REGION="asia-south1"
FUNCTION_NAME="runReflection"

echo "==> Building TypeScript..."
npm run build

echo "==> Deploying Cloud Function '${FUNCTION_NAME}' to project '${PROJECT_ID}'..."

gcloud functions deploy "${FUNCTION_NAME}" \
  --gen2 \
  --runtime=nodejs22 \
  --trigger-http \
  --allow-unauthenticated \
  --entry-point=runReflection \
  --region="${REGION}" \
  --project="${PROJECT_ID}" \
  --set-secrets="ANTHROPIC_API_KEY=ANTHROPIC_API_KEY:latest" \
  --source=. \
  --memory=512Mi \
  --timeout=300s

echo ""
echo "==> Deployed. Function URL (use in YouViewModel.kt reflection endpoint):"
echo "    https://${REGION}-${PROJECT_ID}.cloudfunctions.net/${FUNCTION_NAME}"

echo ""
echo "==> Deploying Cloud Function 'exchangeOAuthToken' to project '${PROJECT_ID}'..."

gcloud functions deploy "exchangeOAuthToken" \
  --gen2 \
  --runtime=nodejs22 \
  --trigger-http \
  --allow-unauthenticated \
  --entry-point=exchangeOAuthToken \
  --region="${REGION}" \
  --project="${PROJECT_ID}" \
  --set-secrets="GMAIL_OAUTH_CLIENT_ID=GMAIL_OAUTH_CLIENT_ID:latest,GMAIL_OAUTH_CLIENT_SECRET=GMAIL_OAUTH_CLIENT_SECRET:latest" \
  --source=. \
  --memory=256Mi \
  --timeout=60s

echo ""
echo "==> Deploying Cloud Function 'exchangeSwiggyToken' to project '${PROJECT_ID}'..."

gcloud functions deploy "exchangeSwiggyToken" \
  --gen2 \
  --runtime=nodejs22 \
  --trigger-http \
  --allow-unauthenticated \
  --entry-point=exchangeSwiggyToken \
  --region="${REGION}" \
  --project="${PROJECT_ID}" \
  --set-secrets="SWIGGY_OAUTH_CLIENT_ID=SWIGGY_OAUTH_CLIENT_ID:latest" \
  --source=. \
  --memory=256Mi \
  --timeout=60s

echo ""
echo "==> All functions deployed."
echo "    runReflection:       https://${REGION}-${PROJECT_ID}.cloudfunctions.net/runReflection"
echo "    exchangeOAuthToken:  https://${REGION}-${PROJECT_ID}.cloudfunctions.net/exchangeOAuthToken"
echo "    exchangeSwiggyToken: https://${REGION}-${PROJECT_ID}.cloudfunctions.net/exchangeSwiggyToken"
