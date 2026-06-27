"use strict";
/**
 * OAuth token exchange endpoint.
 *
 * Accepts a POST with { uid, authCode, source, redirectUri }.
 * Verifies the caller's Firebase ID token, exchanges the auth code for a
 * refresh token using the stored OAuth client credentials (from Secret Manager),
 * and stores the refresh token server-side in users/{uid}/connections/{source}.
 *
 * The client (Android) NEVER sees the refresh token or the client secret.
 * Human prerequisites: GMAIL_OAUTH_CLIENT_ID and GMAIL_OAUTH_CLIENT_SECRET
 * must exist in Secret Manager before this endpoint is deployed.
 */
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
exports.ValidationError = void 0;
exports.validateExchangeRequest = validateExchangeRequest;
exports.exchangeCodeForTokens = exchangeCodeForTokens;
exports.storeConnection = storeConnection;
const admin = __importStar(require("firebase-admin"));
const https = __importStar(require("https"));
const querystring = __importStar(require("querystring"));
const VALID_SOURCES = new Set(["gmail", "calendar"]);
const TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
class ValidationError extends Error {
    constructor(message) {
        super(message);
        this.name = "ValidationError";
    }
}
exports.ValidationError = ValidationError;
function validateExchangeRequest(body) {
    if (typeof body !== "object" || body === null) {
        throw new ValidationError("Request body must be a JSON object");
    }
    const obj = body;
    if (typeof obj.uid !== "string" || obj.uid.trim().length === 0) {
        throw new ValidationError("uid must be a non-empty string");
    }
    if (typeof obj.authCode !== "string" || obj.authCode.trim().length === 0) {
        throw new ValidationError("authCode must be a non-empty string");
    }
    if (!VALID_SOURCES.has(obj.source)) {
        throw new ValidationError(`source must be one of: ${[...VALID_SOURCES].join(", ")}`);
    }
    if (typeof obj.redirectUri !== "string" || obj.redirectUri.trim().length === 0) {
        throw new ValidationError("redirectUri must be a non-empty string");
    }
    return {
        uid: obj.uid,
        authCode: obj.authCode,
        source: obj.source,
        redirectUri: obj.redirectUri,
    };
}
async function httpTokenFetch(authCode, redirectUri, clientId, clientSecret) {
    return new Promise((resolve, reject) => {
        const body = querystring.stringify({
            code: authCode,
            client_id: clientId,
            client_secret: clientSecret,
            redirect_uri: redirectUri,
            grant_type: "authorization_code",
        });
        const options = {
            method: "POST",
            headers: {
                "Content-Type": "application/x-www-form-urlencoded",
                "Content-Length": Buffer.byteLength(body),
            },
        };
        const url = new URL(TOKEN_ENDPOINT);
        const req = https.request({ ...options, hostname: url.hostname, path: url.pathname }, (res) => {
            let data = "";
            res.on("data", (chunk) => { data += chunk; });
            res.on("end", () => {
                var _a;
                try {
                    const parsed = JSON.parse(data);
                    if (parsed.error) {
                        reject(new Error(`Token exchange failed: ${parsed.error} — ${parsed.error_description}`));
                        return;
                    }
                    if (!parsed.refresh_token) {
                        reject(new Error("Google did not return a refresh_token. " +
                            "This happens when the user already consented. " +
                            "Ensure prompt=consent is included in the OAuth URL."));
                        return;
                    }
                    resolve({
                        accessToken: parsed.access_token,
                        refreshToken: parsed.refresh_token,
                        expiresInSeconds: (_a = parsed.expires_in) !== null && _a !== void 0 ? _a : 3600,
                    });
                }
                catch {
                    reject(new Error("Failed to parse token response"));
                }
            });
        });
        req.on("error", reject);
        req.write(body);
        req.end();
    });
}
async function exchangeCodeForTokens(authCode, redirectUri, clientId, clientSecret, fetcher = httpTokenFetch) {
    return fetcher(authCode, redirectUri, clientId, clientSecret);
}
async function storeConnection(db, uid, source, refreshToken) {
    await db.doc(`users/${uid}/connections/${source}`).set({
        source,
        connected: true,
        connectedAt: admin.firestore.FieldValue.serverTimestamp(),
        refreshTokenHash: hashToken(refreshToken),
    }, { merge: true });
    // Store the actual refresh token in a separate secure subcollection
    // (access-controlled by Firestore rules to server-only)
    await db.doc(`users/${uid}/privateTokens/${source}`).set({
        refreshToken,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
}
function hashToken(token) {
    // Store only a prefix for debugging/auditing purposes — not the full token.
    return token.slice(0, 8) + "...";
}
//# sourceMappingURL=oauthExchange.js.map