import { LlmClient, LlmCompletionFn, LlmMessage } from "../src/llmClient";

function makeStub(text: string): LlmCompletionFn {
  return async () => ({ text });
}

function captureStub(): {
  fn: LlmCompletionFn;
  calls: Array<{ messages: LlmMessage[]; model: string; maxTokens: number; apiKey: string; baseURL?: string }>;
} {
  const calls: Array<{ messages: LlmMessage[]; model: string; maxTokens: number; apiKey: string; baseURL?: string }> = [];
  const fn: LlmCompletionFn = async (messages, model, maxTokens, apiKey, baseURL) => {
    calls.push({ messages, model, maxTokens, apiKey, baseURL });
    return { text: "stub-response" };
  };
  return { fn, calls };
}

describe("LlmClient", () => {
  test("returns text from completionFn", async () => {
    const client = new LlmClient(
      { provider: "anthropic", model: "test-model", apiKey: "test-key" },
      makeStub("hello world")
    );
    const result = await client.complete([{ role: "user", content: "ping" }], 100);
    expect(result.text).toBe("hello world");
  });

  test("passes configured model to completionFn", async () => {
    const { fn, calls } = captureStub();
    const client = new LlmClient(
      { provider: "anthropic", model: "claude-haiku-4-5", apiKey: "key" },
      fn
    );
    await client.complete([{ role: "user", content: "hi" }], 100);
    expect(calls[0].model).toBe("claude-haiku-4-5");
  });

  test("a config change switches model without code change", async () => {
    const { fn, calls } = captureStub();
    const clientA = new LlmClient({ provider: "anthropic", model: "model-a", apiKey: "k" }, fn);
    const clientB = new LlmClient({ provider: "anthropic", model: "model-b", apiKey: "k" }, fn);
    await clientA.complete([{ role: "user", content: "x" }], 50);
    await clientB.complete([{ role: "user", content: "x" }], 50);
    expect(calls[0].model).toBe("model-a");
    expect(calls[1].model).toBe("model-b");
  });

  test("passes apiKey to completionFn", async () => {
    const { fn, calls } = captureStub();
    const client = new LlmClient({ provider: "anthropic", model: "m", apiKey: "secret-key" }, fn);
    await client.complete([{ role: "user", content: "x" }], 50);
    expect(calls[0].apiKey).toBe("secret-key");
  });

  test("passes baseURL to completionFn when set", async () => {
    const { fn, calls } = captureStub();
    const client = new LlmClient(
      { provider: "anthropic", model: "m", apiKey: "k", baseURL: "https://custom.api.example" },
      fn
    );
    await client.complete([{ role: "user", content: "x" }], 50);
    expect(calls[0].baseURL).toBe("https://custom.api.example");
  });

  test("passes maxTokens to completionFn", async () => {
    const { fn, calls } = captureStub();
    const client = new LlmClient({ provider: "anthropic", model: "m", apiKey: "k" }, fn);
    await client.complete([{ role: "user", content: "x" }], 2048);
    expect(calls[0].maxTokens).toBe(2048);
  });

  test("throws for unsupported provider", async () => {
    const client = new LlmClient({ provider: "openai", model: "gpt-4o", apiKey: "key" });
    await expect(client.complete([{ role: "user", content: "hi" }], 100)).rejects.toThrow(
      'Unsupported LLM provider: "openai"'
    );
  });

  test("forwards multi-turn messages to completionFn", async () => {
    const { fn, calls } = captureStub();
    const client = new LlmClient({ provider: "anthropic", model: "m", apiKey: "k" }, fn);
    const messages = [
      { role: "user" as const, content: "hello" },
      { role: "assistant" as const, content: "hi there" },
      { role: "user" as const, content: "how are you?" },
    ];
    await client.complete(messages, 100);
    expect(calls[0].messages).toHaveLength(3);
    expect(calls[0].messages[1].role).toBe("assistant");
  });
});
