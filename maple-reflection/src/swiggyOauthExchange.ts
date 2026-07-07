import * as admin from "firebase-admin";
import * as https from "https";
import * as querystring from "querystring";

export interface SwiggyExchangeRequest {
  uid: string;
  authCode: string;
  redirectUri: string;
  codeVerifier: string;
  clientId: string;
}

export interface SwiggyTokenResult {
  accessToken: string;
  expiresAt: number; // unix ms
}

export class SwiggyValidationError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "SwiggyValidationError";
  }
}

export function validateSwiggyExchangeRequest(body: unknown): SwiggyExchangeRequest {
  if (typeof body !== "object" || body === null) {
    throw new SwiggyValidationError("Request body must be a JSON object");
  }
  const obj = body as Record<string, unknown>;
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
    uid: obj.uid as string,
    authCode: obj.authCode as string,
    redirectUri: obj.redirectUri as string,
    codeVerifier: obj.codeVerifier as string,
    clientId: obj.clientId as string,
  };
}

export async function exchangeSwiggyCode(req: SwiggyExchangeRequest): Promise<SwiggyTokenResult> {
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
        try {
          const parsed = JSON.parse(data) as Record<string, unknown>;
          if (parsed.error) {
            reject(new Error(`Swiggy token exchange failed: ${parsed.error} — ${parsed.error_description ?? ""}`));
            return;
          }
          if (!parsed.access_token) {
            reject(new Error("Swiggy did not return an access_token"));
            return;
          }
          const expiresIn = (parsed.expires_in as number) ?? 432000; // 5 days default
          resolve({
            accessToken: parsed.access_token as string,
            expiresAt: Date.now() + expiresIn * 1000,
          });
        } catch {
          reject(new Error("Failed to parse Swiggy token response"));
        }
      });
    });

    httpReq.on("error", reject);
    httpReq.write(body);
    httpReq.end();
  });
}

export async function storeSwiggyConnection(
  db: admin.firestore.Firestore,
  uid: string,
  result: SwiggyTokenResult,
  clientId: string
): Promise<void> {
  await db.doc(`users/${uid}/connections/swiggy`).set({
    source: "swiggy",
    connected: true,
    connectedAt: admin.firestore.FieldValue.serverTimestamp(),
  }, { merge: true });

  await db.doc(`users/${uid}/privateTokens/swiggy`).set({
    accessToken: result.accessToken,
    expiresAt: result.expiresAt,
    clientId,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
}
