"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
Object.defineProperty(exports, "__esModule", { value: true });
exports.exchangeSwiggyToken = exports.exchangeOAuthToken = exports.handleOAuthCallback = exports.runReflection = void 0;
const admin = __importStar(require("firebase-admin"));
const functions = __importStar(require("firebase-functions"));
const llmClient_1 = require("./llmClient");
const reflection_1 = require("./reflection");
const oauthExchange_1 = require("./oauthExchange");
const swiggyOauthExchange_1 = require("./swiggyOauthExchange");
admin.initializeApp();
exports.runReflection = functions.https.onRequest(async (req, res) => {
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
    let uid;
    try {
        const decoded = await admin.auth().verifyIdToken(idToken);
        uid = decoded.uid;
    }
    catch {
        res.status(403).json({ error: "Invalid or expired Firebase ID token." });
        return;
    }
    const config = (0, llmClient_1.llmConfigFromEnv)();
    if (!config.apiKey) {
        res.status(500).json({ error: "LLM API key not configured on server." });
        return;
    }
    const db = admin.firestore();
    const llmClient = new llmClient_1.LlmClient(config);
    try {
        const counts = await (0, reflection_1.runReflectionForUser)(db, llmClient, uid);
        await db.doc(`users/${uid}`).set({ lastReflectedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
        res.status(200).json({
            status: "ok",
            factsUpdated: counts.factsUpdated,
            factsRetired: counts.factsRetired,
        });
    }
    catch (e) {
        console.error(`uid=${uid}: /runReflection failed:`, e);
        res.status(500).json({ error: "Reflection failed.", detail: String(e) });
    }
});
exports.handleOAuthCallback = functions.https.onRequest((req, res) => {
    const code = req.query.code;
    const state = req.query.state;
    const error = req.query.error;
    if (error) {
        res.redirect(`maple://oauth/callback?error=${encodeURIComponent(error)}&state=${encodeURIComponent(state !== null && state !== void 0 ? state : "")}`);
        return;
    }
    if (!code) {
        res.status(400).send("Missing code parameter");
        return;
    }
    res.redirect(`maple://oauth/callback?code=${encodeURIComponent(code)}&state=${encodeURIComponent(state !== null && state !== void 0 ? state : "")}`);
});
exports.exchangeOAuthToken = functions.https.onRequest(async (req, res) => {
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
    let callerUid;
    try {
        const decoded = await admin.auth().verifyIdToken(idToken);
        callerUid = decoded.uid;
    }
    catch {
        res.status(403).json({ error: "Invalid Firebase ID token." });
        return;
    }
    let exchangeReq;
    try {
        exchangeReq = (0, oauthExchange_1.validateExchangeRequest)(req.body);
    }
    catch (e) {
        if (e instanceof oauthExchange_1.ValidationError) {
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
        const tokens = await (0, oauthExchange_1.exchangeCodeForTokens)(exchangeReq.authCode, exchangeReq.redirectUri, clientId, clientSecret);
        await (0, oauthExchange_1.storeConnection)(db, exchangeReq.uid, exchangeReq.source, tokens.refreshToken);
        res.status(200).json({ status: "ok", source: exchangeReq.source, connected: true });
    }
    catch (e) {
        console.error(`uid=${callerUid}: /exchangeOAuthToken failed:`, e);
        res.status(500).json({ error: "Token exchange failed.", detail: String(e) });
    }
});
exports.exchangeSwiggyToken = functions.https.onRequest(async (req, res) => {
    var _a;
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
    let callerUid;
    try {
        const decoded = await admin.auth().verifyIdToken(idToken);
        callerUid = decoded.uid;
    }
    catch {
        res.status(403).json({ error: "Invalid Firebase ID token." });
        return;
    }
    let swiggyReq;
    try {
        swiggyReq = (0, swiggyOauthExchange_1.validateSwiggyExchangeRequest)(req.body);
    }
    catch (e) {
        if (e instanceof swiggyOauthExchange_1.SwiggyValidationError) {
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
    const clientId = (_a = process.env.SWIGGY_OAUTH_CLIENT_ID) !== null && _a !== void 0 ? _a : swiggyReq.clientId;
    try {
        const db = admin.firestore();
        const tokens = await (0, swiggyOauthExchange_1.exchangeSwiggyCode)({ ...swiggyReq, clientId });
        await (0, swiggyOauthExchange_1.storeSwiggyConnection)(db, swiggyReq.uid, tokens);
        res.status(200).json({ success: true });
    }
    catch (e) {
        console.error(`uid=${callerUid}: /exchangeSwiggyToken failed:`, e);
        res.status(500).json({ error: "Swiggy token exchange failed.", detail: String(e) });
    }
});
//# sourceMappingURL=index.js.map