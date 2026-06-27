export interface ShelfEntry {
  id: string;
  name: string;
  description: string;
  mcpServer: string;
  capabilities: string[];
  trustRung: "suggest";
  requiresHumanAuth: true;
}

export const CURATED_SHELF: ShelfEntry[] = [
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

export function findForCapability(capability: string): ShelfEntry | null {
  for (const entry of CURATED_SHELF) {
    if (entry.capabilities.includes(capability)) return entry;
  }
  return null;
}
