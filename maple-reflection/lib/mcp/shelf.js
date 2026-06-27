"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.CURATED_SHELF = void 0;
exports.findForCapability = findForCapability;
exports.CURATED_SHELF = [
    {
        id: "gmail-mcp",
        name: "Gmail MCP",
        description: "Read Gmail receipts to extract transaction data",
        mcpServer: "@modelcontextprotocol/server-gmail",
        capabilities: ["read_email", "search_email"],
        trustRung: "suggest",
        requiresHumanAuth: true,
    },
    {
        id: "calendar-mcp",
        name: "Google Calendar MCP",
        description: "Read upcoming events to provide spending context",
        mcpServer: "@modelcontextprotocol/server-google-calendar",
        capabilities: ["list_events", "get_event"],
        trustRung: "suggest",
        requiresHumanAuth: true,
    },
];
function findForCapability(capability) {
    for (const entry of exports.CURATED_SHELF) {
        if (entry.capabilities.includes(capability))
            return entry;
    }
    return null;
}
//# sourceMappingURL=shelf.js.map