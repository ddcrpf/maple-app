import { ShelfEntry, findForCapability } from "./shelf";

export interface HapRequest {
  type: "AUTHORIZATION_REQUIRED";
  shelfEntry: ShelfEntry;
  reason: string;
  taskId: string;
}

export interface RuntimeResult {
  resolved: boolean;
  shelfEntry?: ShelfEntry;
  hapRequest?: HapRequest;
}

export function resolveCapability(capability: string, taskId: string): RuntimeResult {
  const entry = findForCapability(capability);

  if (entry === null) {
    return { resolved: false };
  }

  const hapRequest: HapRequest = {
    type: "AUTHORIZATION_REQUIRED",
    shelfEntry: entry,
    reason: `Capability "${capability}" requires human authorization before use.`,
    taskId,
  };

  return {
    resolved: true,
    shelfEntry: entry,
    hapRequest,
  };
}
