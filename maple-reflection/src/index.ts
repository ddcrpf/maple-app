import * as admin from "firebase-admin";
import * as functions from "firebase-functions";
import { LlmClient, llmConfigFromEnv } from "./llmClient";
import { runReflectionForUser } from "./reflection";
import {
  validateExchangeRequest,
  exchangeCodeForTokens,
  storeConnection,
  ValidationError,
} from "./oauthExchange";
import {
  validateSwiggyExchangeRequest,
  exchangeSwiggyCode,
  storeSwiggyConnection,
  SwiggyValidationError,
} from "./swiggyOauthExchange";

admin.initializeApp();

export const runReflection = functions.https.onRequest(async (req, res) => {
  // Require POST method
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed. Use POST." });
    return;
  }

  // Verify Firebase ID token from Authorization: Bearer <token>
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Authorization header. Use Bearer <Firebase ID token>." });
    return;
  }
  const idToken = authHeader.slice("Bearer ".length);

  let uid: string;
  try {
    const decoded = await admin.auth().verifyIdToken(idToken);
    uid = decoded.uid;
  } catch {
    res.status(403).json({ error: "Invalid or expired Firebase ID token." });
    return;
  }

  const config = llmConfigFromEnv();
  if (!config.apiKey) {
    res.status(500).json({ error: "LLM API key not configured on server." });
    return;
  }

  const db = admin.firestore();
  const llmClient = new LlmClient(config);

  try {
    const counts = await runReflectionForUser(db, llmClient, uid);

    await db.doc(`users/${uid}`).set(
      { lastReflectedAt: admin.firestore.FieldValue.serverTimestamp() },
      { merge: true }
    );

    res.status(200).json({
      status: "ok",
      factsUpdated: counts.factsUpdated,
      factsRetired: counts.factsRetired,
    });
  } catch (e) {
    console.error(`uid=${uid}: /runReflection failed:`, e);
    res.status(500).json({ error: "Reflection failed.", detail: String(e) });
  }
});

export const handleOAuthCallback = functions.https.onRequest((req, res) => {
  const code = req.query.code as string | undefined;
  const state = req.query.state as string | undefined;
  const error = req.query.error as string | undefined;

  if (error) {
    res.redirect(
      `maple://oauth/callback?error=${encodeURIComponent(error)}&state=${encodeURIComponent(state ?? "")}`
    );
    return;
  }

  if (!code) {
    res.status(400).send("Missing code parameter");
    return;
  }

  res.redirect(
    `maple://oauth/callback?code=${encodeURIComponent(code)}&state=${encodeURIComponent(state ?? "")}`
  );
});

export const exchangeOAuthToken = functions.https.onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed. Use POST." });
    return;
  }

  // Verify Firebase ID token
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Authorization header." });
    return;
  }
  const idToken = authHeader.slice("Bearer ".length);

  let callerUid: string;
  try {
    const decoded = await admin.auth().verifyIdToken(idToken);
    callerUid = decoded.uid;
  } catch {
    res.status(403).json({ error: "Invalid Firebase ID token." });
    return;
  }

  let exchangeReq;
  try {
    exchangeReq = validateExchangeRequest(req.body);
  } catch (e) {
    if (e instanceof ValidationError) {
      res.status(400).json({ error: e.message });
      return;
    }
    throw e;
  }

  // Caller uid must match the uid in the request body — prevents cross-uid token injection
  if (callerUid !== exchangeReq.uid) {
    res.status(403).json({ error: "uid in request body does not match authenticated user." });
    return;
  }

  const clientId = process.env.GMAIL_OAUTH_CLIENT_ID;
  const clientSecret = process.env.GMAIL_OAUTH_CLIENT_SECRET;

  if (!clientId || !clientSecret) {
    res.status(500).json({ error: "OAuth credentials not configured. Set GMAIL_OAUTH_CLIENT_ID and GMAIL_OAUTH_CLIENT_SECRET." });
    return;
  }

  try {
    const db = admin.firestore();
    const tokens = await exchangeCodeForTokens(
      exchangeReq.authCode,
      exchangeReq.redirectUri,
      clientId,
      clientSecret
    );
    await storeConnection(db, exchangeReq.uid, exchangeReq.source, tokens.refreshToken);
    res.status(200).json({ status: "ok", source: exchangeReq.source, connected: true });
  } catch (e) {
    console.error(`uid=${callerUid}: /exchangeOAuthToken failed:`, e);
    res.status(500).json({ error: "Token exchange failed.", detail: String(e) });
  }
});

export const exchangeSwiggyToken = functions.https.onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed. Use POST." });
    return;
  }

  // Verify Firebase ID token
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Authorization header." });
    return;
  }
  const idToken = authHeader.slice("Bearer ".length);

  let callerUid: string;
  try {
    const decoded = await admin.auth().verifyIdToken(idToken);
    callerUid = decoded.uid;
  } catch {
    res.status(403).json({ error: "Invalid Firebase ID token." });
    return;
  }

  let swiggyReq;
  try {
    swiggyReq = validateSwiggyExchangeRequest(req.body);
  } catch (e) {
    if (e instanceof SwiggyValidationError) {
      res.status(400).json({ error: e.message });
      return;
    }
    throw e;
  }

  // Caller uid must match the uid in the request body — prevents cross-uid token injection
  if (callerUid !== swiggyReq.uid) {
    res.status(403).json({ error: "uid in request body does not match authenticated user." });
    return;
  }

  // Use Secret Manager value if available; fall back to body.clientId for dev
  const clientId = process.env.SWIGGY_OAUTH_CLIENT_ID ?? swiggyReq.clientId;

  try {
    const db = admin.firestore();
    const tokens = await exchangeSwiggyCode({ ...swiggyReq, clientId });
    await storeSwiggyConnection(db, swiggyReq.uid, tokens, clientId);
    res.status(200).json({ success: true });
  } catch (e) {
    console.error(`uid=${callerUid}: /exchangeSwiggyToken failed:`, e);
    res.status(500).json({ error: "Swiggy token exchange failed.", detail: String(e) });
  }
});
