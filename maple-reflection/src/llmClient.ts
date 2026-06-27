import Anthropic from "@anthropic-ai/sdk";

export interface LlmConfig {
  provider: string;
  model: string;
  baseURL?: string;
  apiKey: string;
}

export interface LlmMessage {
  role: "user" | "assistant";
  content: string;
}

export interface LlmResponse {
  text: string;
}

export type LlmCompletionFn = (
  messages: LlmMessage[],
  model: string,
  maxTokens: number,
  apiKey: string,
  baseURL?: string
) => Promise<LlmResponse>;

export function llmConfigFromEnv(): LlmConfig {
  return {
    provider: process.env.LLM_PROVIDER ?? "anthropic",
    model: process.env.LLM_MODEL ?? "claude-sonnet-4-6",
    baseURL: process.env.LLM_BASE_URL,
    apiKey: process.env.ANTHROPIC_API_KEY ?? "",
  };
}

async function anthropicCompletion(
  messages: LlmMessage[],
  model: string,
  maxTokens: number,
  apiKey: string,
  baseURL?: string
): Promise<LlmResponse> {
  const client = new Anthropic({ apiKey, ...(baseURL ? { baseURL } : {}) });
  const resp = await client.messages.create({
    model,
    max_tokens: maxTokens,
    messages: messages.map((m) => ({ role: m.role, content: m.content })),
  });
  const text = resp.content
    .filter((b) => b.type === "text")
    .map((b) => (b as { type: "text"; text: string }).text)
    .join("");
  return { text };
}

export class LlmClient {
  private readonly config: LlmConfig;
  private readonly completionFn: LlmCompletionFn;

  constructor(config: LlmConfig, completionFn?: LlmCompletionFn) {
    this.config = config;
    this.completionFn = completionFn ?? anthropicCompletion;
  }

  async complete(messages: LlmMessage[], maxTokens: number): Promise<LlmResponse> {
    if (this.config.provider !== "anthropic") {
      throw new Error(
        `Unsupported LLM provider: "${this.config.provider}". Supported: "anthropic".`
      );
    }
    return this.completionFn(
      messages,
      this.config.model,
      maxTokens,
      this.config.apiKey,
      this.config.baseURL
    );
  }
}
