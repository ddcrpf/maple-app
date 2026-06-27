#!/usr/bin/env bash
# scheduler.sh — INTENTIONALLY REMOVED
#
# The nightly Cloud Scheduler cron has been replaced by an on-demand
# /runReflection HTTPS endpoint (authenticated with Firebase ID token).
#
# To trigger reflection:
#   1. Open the Maple app as the founder/dev user.
#   2. Go to You/Settings → MAPLE'S BRAIN → tap "Run reflection".
#   3. The button calls POST /runReflection with your Firebase ID token.
#
# For a manual curl trigger (after deploy.sh):
#   FIREBASE_TOKEN=$(curl -s "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=<WEB_API_KEY>" \
#     -H 'Content-Type: application/json' \
#     -d '{"email":"your@email","password":"your-pass","returnSecureToken":true}' | jq -r .idToken)
#
#   curl -X POST \
#     -H "Authorization: Bearer $FIREBASE_TOKEN" \
#     https://asia-south1-fingaurd-1b25e.cloudfunctions.net/runReflection

echo "scheduler.sh is intentionally a no-op. Use the in-app button or curl to trigger /runReflection."
exit 0
