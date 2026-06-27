import {
  validateExchangeRequest,
  exchangeCodeForTokens,
  storeConnection,
  ValidationError,
  ExchangeRequest,
  TokenFetcher,
} from "../src/oauthExchange";

// ────────────────────────────────────────────────────────────────────────────
// validateExchangeRequest tests
// ────────────────────────────────────────────────────────────────────────────

describe("validateExchangeRequest", () => {
  const valid: ExchangeRequest = {
    uid: "uid-123",
    authCode: "4/code-abc",
    source: "gmail",
    redirectUri: "maple://oauth/callback",
  };

  test("accepts a valid gmail exchange request", () => {
    const result = validateExchangeRequest(valid);
    expect(result.uid).toBe("uid-123");
    expect(result.source).toBe("gmail");
  });

  test("accepts source=calendar", () => {
    const result = validateExchangeRequest({ ...valid, source: "calendar" });
    expect(result.source).toBe("calendar");
  });

  test("throws for non-object body", () => {
    expect(() => validateExchangeRequest("string")).toThrow(ValidationError);
  });

  test("throws for missing uid", () => {
    const { uid: _uid, ...rest } = valid;
    expect(() => validateExchangeRequest(rest)).toThrow(ValidationError);
  });

  test("throws for empty uid", () => {
    expect(() => validateExchangeRequest({ ...valid, uid: "  " })).toThrow(ValidationError);
  });

  test("throws for missing authCode", () => {
    const { authCode: _code, ...rest } = valid;
    expect(() => validateExchangeRequest(rest)).toThrow(ValidationError);
  });

  test("throws for empty authCode", () => {
    expect(() => validateExchangeRequest({ ...valid, authCode: "" })).toThrow(ValidationError);
  });

  test("throws for invalid source", () => {
    expect(() => validateExchangeRequest({ ...valid, source: "twitter" as never })).toThrow(ValidationError);
  });

  test("throws for missing redirectUri", () => {
    const { redirectUri: _uri, ...rest } = valid;
    expect(() => validateExchangeRequest(rest)).toThrow(ValidationError);
  });

  test("throws for empty redirectUri", () => {
    expect(() => validateExchangeRequest({ ...valid, redirectUri: "" })).toThrow(ValidationError);
  });
});

// ────────────────────────────────────────────────────────────────────────────
// exchangeCodeForTokens — tested via injected TokenFetcher
// ────────────────────────────────────────────────────────────────────────────

describe("exchangeCodeForTokens — with injected fetcher", () => {
  const successFetcher: TokenFetcher = async (_code, _redirect, _id, _secret) => ({
    accessToken: "access-tok",
    refreshToken: "refresh-tok",
    expiresInSeconds: 3599,
  });

  const captureFetcher = (): {
    fetcher: TokenFetcher;
    calls: Array<{ authCode: string; redirectUri: string; clientId: string; clientSecret: string }>;
  } => {
    const calls: Array<{ authCode: string; redirectUri: string; clientId: string; clientSecret: string }> = [];
    const fetcher: TokenFetcher = async (authCode, redirectUri, clientId, clientSecret) => {
      calls.push({ authCode, redirectUri, clientId, clientSecret });
      return { accessToken: "a", refreshToken: "r", expiresInSeconds: 3600 };
    };
    return { fetcher, calls };
  };

  test("returns tokens from the fetcher", async () => {
    const result = await exchangeCodeForTokens("code", "maple://cb", "id", "secret", successFetcher);
    expect(result.accessToken).toBe("access-tok");
    expect(result.refreshToken).toBe("refresh-tok");
    expect(result.expiresInSeconds).toBe(3599);
  });

  test("passes authCode, redirectUri, clientId, clientSecret to the fetcher", async () => {
    const { fetcher, calls } = captureFetcher();
    await exchangeCodeForTokens("mycode", "maple://oauth/callback", "my-client-id", "my-secret", fetcher);
    expect(calls[0].authCode).toBe("mycode");
    expect(calls[0].redirectUri).toBe("maple://oauth/callback");
    expect(calls[0].clientId).toBe("my-client-id");
    expect(calls[0].clientSecret).toBe("my-secret");
  });

  test("propagates errors from the fetcher", async () => {
    const errorFetcher: TokenFetcher = async () => {
      throw new Error("Token exchange failed: invalid_grant — code already used");
    };
    await expect(
      exchangeCodeForTokens("bad-code", "maple://cb", "id", "secret", errorFetcher)
    ).rejects.toThrow("invalid_grant");
  });
});

// ────────────────────────────────────────────────────────────────────────────
// storeConnection — verified against a Firestore stub
// ────────────────────────────────────────────────────────────────────────────

describe("storeConnection", () => {
  interface WrittenDoc {
    source?: string;
    connected?: boolean;
    refreshToken?: string;
    refreshTokenHash?: string;
  }

  function makeDb(): { written: Record<string, WrittenDoc>; db: unknown } {
    const written: Record<string, WrittenDoc> = {};
    const db = {
      doc: (path: string) => ({
        set: async (data: WrittenDoc) => { written[path] = { ...written[path], ...data }; },
      }),
    };
    return { written, db };
  }

  test("stores connected=true in connections/{source}", async () => {
    const { written, db } = makeDb();
    await storeConnection(db as never, "uid-1", "gmail", "refresh-token-xyz");
    expect(written["users/uid-1/connections/gmail"]?.connected).toBe(true);
    expect(written["users/uid-1/connections/gmail"]?.source).toBe("gmail");
  });

  test("stores refreshToken in privateTokens/{source} not in connections", async () => {
    const { written, db } = makeDb();
    await storeConnection(db as never, "uid-1", "gmail", "refresh-token-xyz");
    expect(written["users/uid-1/privateTokens/gmail"]?.refreshToken).toBe("refresh-token-xyz");
    expect((written["users/uid-1/connections/gmail"] as WrittenDoc | undefined)?.refreshToken).toBeUndefined();
  });

  test("connection doc stores a hash not the full token", async () => {
    const { written, db } = makeDb();
    await storeConnection(db as never, "uid-2", "calendar", "super-secret-refresh");
    const hash = written["users/uid-2/connections/calendar"]?.refreshTokenHash;
    expect(hash).toBeDefined();
    expect(hash).not.toBe("super-secret-refresh");
    expect(hash).toContain("...");
  });

  test("works for calendar source", async () => {
    const { written, db } = makeDb();
    await storeConnection(db as never, "uid-3", "calendar", "cal-refresh");
    expect(written["users/uid-3/connections/calendar"]?.connected).toBe(true);
  });

  test("public connection doc does not expose the full refresh token", async () => {
    const { written, db } = makeDb();
    await storeConnection(db as never, "uid-4", "gmail", "very-long-secret-refresh-token");
    const publicDoc = written["users/uid-4/connections/gmail"];
    expect(JSON.stringify(publicDoc)).not.toContain("very-long-secret-refresh-token");
  });
});
