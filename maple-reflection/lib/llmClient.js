"use strict";
var __importDefault = (this && this.__importDefault) || function (mod) {
    return (mod && mod.__esModule) ? mod : { "default": mod };
};
Object.defineProperty(exports, "__esModule", { value: true });
exports.LlmClient = void 0;
exports.llmConfigFromEnv = llmConfigFromEnv;
const sdk_1 = __importDefault(require("@anthropic-ai/sdk"));
function llmConfigFromEnv() {
    var _a, _b, _c;
    return {
        provider: (_a = process.env.LLM_PROVIDER) !== null && _a !== void 0 ? _a : "anthropic",
        model: (_b = process.env.LLM_MODEL) !== null && _b !== void 0 ? _b : "claude-sonnet-4-6",
        baseURL: process.env.LLM_BASE_URL,
        apiKey: (_c = process.env.ANTHROPIC_API_KEY) !== null && _c !== void 0 ? _c : "",
    };
}
async function anthropicCompletion(messages, model, maxTokens, apiKey, baseURL) {
    const client = new sdk_1.default({ apiKey, ...(baseURL ? { baseURL } : {}) });
    const resp = await client.messages.create({
        model,
        max_tokens: maxTokens,
        messages: messages.map((m) => ({ role: m.role, content: m.content })),
    });
    const text = resp.content
        .filter((b) => b.type === "text")
        .map((b) => b.text)
        .join("");
    return { text };
}
class LlmClient {
    constructor(config, completionFn) {
        this.config = config;
        this.completionFn = completionFn !== null && completionFn !== void 0 ? completionFn : anthropicCompletion;
    }
    async complete(messages, maxTokens) {
        if (this.config.provider !== "anthropic") {
            throw new Error(`Unsupported LLM provider: "${this.config.provider}". Supported: "anthropic".`);
        }
        return this.completionFn(messages, this.config.model, maxTokens, this.config.apiKey, this.config.baseURL);
    }
}
exports.LlmClient = LlmClient;
//# sourceMappingURL=llmClient.js.map