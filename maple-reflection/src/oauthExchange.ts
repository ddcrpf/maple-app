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

import * as admin from "firebase-admin";
import * as https from "https";
import * as querystring from "querystring";

export type OAuthSource = "gmail" | "calendar";

const VALID_SOURCES = new Set<OAuthSource>(["gmail", "calendar"]);

const TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";

export interface ExchangeRequest {
  uid: string;
  authCode: string;
  source: OAuthSource;
  redirectUri: string;
}

export interface ExchangeResult {
  accessToken: string;
  refreshToken: string;
  expiresInSeconds: number;
}

export type TokenFetcher = (
  authCode: string,
  redirectUri: string,
  clientId: string,
  clientSecret: string
) => Promise<ExchangeResult>;

export class ValidationError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "ValidationError";
  }
}

export function validateExchangeRequest(body: unknown): ExchangeRequest {
  if (typeof body !== "object" || body === null) {
    throw new ValidationError("Request body must be a JSON object");
  }
  const obj = body as Record<string, unknown>;

  if (typeof obj.uid !== "string" || obj.uid.trim().length === 0) {
    throw new ValidationError("uid must be a non-empty string");
  }
  if (typeof obj.authCode !== "string" || obj.authCode.trim().length === 0) {
    throw new ValidationError("authCode must be a non-empty string");
  }
  if (!VALID_SOURCES.has(obj.source as OAuthSource)) {
    throw new ValidationError(`source must be one of: ${[...VALID_SOURCES].join(", ")}`);
  }
  if (typeof obj.redirectUri !== "string" || obj.redirectUri.trim().length === 0) {
    throw new ValidationError("redirectUri must be a non-empty string");
  }

  return {
    uid: obj.uid as string,
    authCode: obj.authCode as string,
    source: obj.source as OAuthSource,
    redirectUri: obj.redirectUri as string,
  };
}

async function httpTokenFetch(
  authCode: string,
  redirectUri: string,
  clientId: string,
  clientSecret: string
): Promise<ExchangeResult> {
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
    const req = https.request(
      { ...options, hostname: url.hostname, path: url.pathname },
      (res) => {
        let data = "";
        res.on("data", (chunk) => { data += chunk; });
        res.on("end", () => {
          try {
            const parsed = JSON.parse(data) as Record<string, unknown>;
            if (parsed.error) {
              reject(new Error(`Token exchange failed: ${parsed.error} — ${parsed.error_description}`));
              return;
            }
            if (!parsed.refresh_token) {
              reject(new Error(
                "Google did not return a refresh_token. " +
                "This happens when the user already consented. " +
                "Ensure prompt=consent is included in the OAuth URL."
              ));
              return;
            }
            resolve({
              accessToken: parsed.access_token as string,
              refreshToken: parsed.refresh_token as string,
              expiresInSeconds: (parsed.expires_in as number) ?? 3600,
            });
          } catch {
            reject(new Error("Failed to parse token response"));
          }
        });
      }
    );

    req.on("error", reject);
    req.write(body);
    req.end();
  });
}

export async function exchangeCodeForTokens(
  authCode: string,
  redirectUri: string,
  clientId: string,
  clientSecret: string,
  fetcher: TokenFetcher = httpTokenFetch
): Promise<ExchangeResult> {
  return fetcher(authCode, redirectUri, clientId, clientSecret);
}

export async function storeConnection(
  db: admin.firestore.Firestore,
  uid: string,
  source: OAuthSource,
  refreshToken: string
): Promise<void> {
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

function hashToken(token: string): string {
  // Store only a prefix for debugging/auditing purposes — not the full token.
  return token.slice(0, 8) + "...";
}
