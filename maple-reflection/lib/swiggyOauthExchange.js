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
exports.SwiggyValidationError = void 0;
exports.validateSwiggyExchangeRequest = validateSwiggyExchangeRequest;
exports.exchangeSwiggyCode = exchangeSwiggyCode;
exports.storeSwiggyConnection = storeSwiggyConnection;
const admin = __importStar(require("firebase-admin"));
const https = __importStar(require("https"));
const querystring = __importStar(require("querystring"));
class SwiggyValidationError extends Error {
    constructor(message) {
        super(message);
        this.name = "SwiggyValidationError";
    }
}
exports.SwiggyValidationError = SwiggyValidationError;
function validateSwiggyExchangeRequest(body) {
    if (typeof body !== "object" || body === null) {
        throw new SwiggyValidationError("Request body must be a JSON object");
    }
    const obj = body;
    if (typeof obj.uid !== "string" || obj.uid.trim().length === 0)
        throw new SwiggyValidationError("uid must be a non-empty string");
    if (typeof obj.authCode !== "string" || obj.authCode.trim().length === 0)
        throw new SwiggyValidationError("authCode must be a non-empty string");
    if (typeof obj.redirectUri !== "string" || obj.redirectUri.trim().length === 0)
        throw new SwiggyValidationError("redirectUri must be a non-empty string");
    if (typeof obj.codeVerifier !== "string" || obj.codeVerifier.trim().length === 0)
        throw new SwiggyValidationError("codeVerifier must be a non-empty string");
    if (typeof obj.clientId !== "string" || obj.clientId.trim().length === 0)
        throw new SwiggyValidationError("clientId must be a non-empty string");
    return {
        uid: obj.uid,
        authCode: obj.authCode,
        redirectUri: obj.redirectUri,
        codeVerifier: obj.codeVerifier,
        clientId: obj.clientId,
    };
}
async function exchangeSwiggyCode(req) {
    return new Promise((resolve, reject) => {
        const body = querystring.stringify({
            grant_type: "authorization_code",
            code: req.authCode,
            client_id: req.clientId,
            redirect_uri: req.redirectUri,
            code_verifier: req.codeVerifier,
        });
        const options = {
            hostname: "mcp.swiggy.com",
            path: "/auth/token",
            method: "POST",
            headers: {
                "Content-Type": "application/x-www-form-urlencoded",
                "Content-Length": Buffer.byteLength(body),
            },
        };
        const httpReq = https.request(options, (res) => {
            let data = "";
            res.on("data", (chunk) => { data += chunk; });
            res.on("end", () => {
                var _a, _b;
                try {
                    const parsed = JSON.parse(data);
                    if (parsed.error) {
                        reject(new Error(`Swiggy token exchange failed: ${parsed.error} — ${(_a = parsed.error_description) !== null && _a !== void 0 ? _a : ""}`));
                        return;
                    }
                    if (!parsed.access_token) {
                        reject(new Error("Swiggy did not return an access_token"));
                        return;
                    }
                    const expiresIn = (_b = parsed.expires_in) !== null && _b !== void 0 ? _b : 432000; // 5 days default
                    resolve({
                        accessToken: parsed.access_token,
                        expiresAt: Date.now() + expiresIn * 1000,
                    });
                }
                catch {
                    reject(new Error("Failed to parse Swiggy token response"));
                }
            });
        });
        httpReq.on("error", reject);
        httpReq.write(body);
        httpReq.end();
    });
}
async function storeSwiggyConnection(db, uid, result) {
    await db.doc(`users/${uid}/connections/swiggy`).set({
        source: "swiggy",
        connected: true,
        connectedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });
    await db.doc(`users/${uid}/privateTokens/swiggy`).set({
        accessToken: result.accessToken,
        expiresAt: result.expiresAt,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
}
//# sourceMappingURL=swiggyOauthExchange.js.map