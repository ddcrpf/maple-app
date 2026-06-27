import { findForCapability, CURATED_SHELF } from "../src/mcp/shelf";
import { resolveCapability } from "../src/mcp/mcpRuntime";

describe("mcpShelf", () => {
  test("findForCapability('read_email') returns gmail-mcp shelf entry", () => {
    const entry = findForCapability("read_email");
    expect(entry).not.toBeNull();
    expect(entry!.id).toBe("gmail-mcp");
  });

  test("findForCapability('list_events') returns calendar-mcp entry", () => {
    const entry = findForCapability("list_events");
    expect(entry).not.toBeNull();
    expect(entry!.id).toBe("calendar-mcp");
  });

  test("findForCapability('unknown_capability') returns null", () => {
    const entry = findForCapability("unknown_capability");
    expect(entry).toBeNull();
  });

  test("resolveCapability for known capability always returns hapRequest (never silently attaches)", () => {
    const result = resolveCapability("read_email", "task_001");
    expect(result.hapRequest).toBeDefined();
    expect(result.hapRequest!.type).toBe("AUTHORIZATION_REQUIRED");
  });

  test("resolveCapability for unknown capability returns resolved=false (never installs arbitrary)", () => {
    const result = resolveCapability("unknown_capability", "task_002");
    expect(result.resolved).toBe(false);
    expect(result.hapRequest).toBeUndefined();
    expect(result.shelfEntry).toBeUndefined();
  });

  test("hapRequest always has type AUTHORIZATION_REQUIRED", () => {
    const result = resolveCapability("search_email", "task_003");
    expect(result.hapRequest).toBeDefined();
    expect(result.hapRequest!.type).toBe("AUTHORIZATION_REQUIRED");
  });

  test("all shelf entries have requiresHumanAuth=true and trustRung=suggest", () => {
    for (const entry of CURATED_SHELF) {
      expect(entry.requiresHumanAuth).toBe(true);
      expect(entry.trustRung).toBe("suggest");
    }
  });

  test("a fixture 'unknown task' resolves to search+request-auth, never silent-attach", () => {
    // An unknown task id with a known capability must still go through HAP
    const result = resolveCapability("list_events", "unknown_task_fixture");
    expect(result.hapRequest).toBeDefined();
    expect(result.hapRequest!.type).toBe("AUTHORIZATION_REQUIRED");
    expect(result.hapRequest!.taskId).toBe("unknown_task_fixture");
    // No capability was silently attached: shelfEntry is present only to route to HAP
    expect(result.resolved).toBe(true);
    // But hapRequest is what drives the flow — not silent attachment
    expect(result.hapRequest!.shelfEntry.id).toBe("calendar-mcp");
  });
});
