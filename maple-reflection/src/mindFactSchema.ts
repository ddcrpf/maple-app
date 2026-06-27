export type MindFactType = "PATTERN" | "TRIGGER" | "GOAL" | "PREFERENCE" | "BELIEF";
export type MindFactSource = "REFLECTION" | "USER";

const VALID_TYPES = new Set<MindFactType>(["PATTERN", "TRIGGER", "GOAL", "PREFERENCE", "BELIEF"]);
const VALID_SOURCES = new Set<MindFactSource>(["REFLECTION", "USER"]);

export interface MindFact {
  id: string;
  type: MindFactType;
  statement: string;
  confidence: number;
  source: MindFactSource;
  evidenceRefs: string[];
  relatedFactIds: string[];
  editableByUser: boolean;
  updatedAt: string;
}

export interface UpsertOperation {
  op: "upsert";
  fact: MindFact;
}

export interface RetireOperation {
  op: "retire";
  factId: string;
  reason: string;
}

export type ReflectionOperation = UpsertOperation | RetireOperation;

export interface ReflectionOutput {
  operations: ReflectionOperation[];
}

export class ValidationError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "ValidationError";
  }
}

function assertString(value: unknown, field: string): string {
  if (typeof value !== "string" || value.trim().length === 0) {
    throw new ValidationError(`${field} must be a non-empty string`);
  }
  return value as string;
}

function validateFact(raw: Record<string, unknown>, validEvidenceIds: Set<string>): MindFact {
  assertString(raw.id, "fact.id");
  assertString(raw.statement, "fact.statement");
  assertString(raw.updatedAt, "fact.updatedAt");

  if (!VALID_TYPES.has(raw.type as MindFactType)) {
    throw new ValidationError(`fact.type must be one of ${[...VALID_TYPES].join("|")} got "${raw.type}"`);
  }
  if (!VALID_SOURCES.has(raw.source as MindFactSource)) {
    throw new ValidationError(`fact.source must be REFLECTION or USER, got "${raw.source}"`);
  }
  if (typeof raw.confidence !== "number" || raw.confidence < 0 || raw.confidence > 1) {
    throw new ValidationError(`fact.confidence must be a number in [0,1], got ${raw.confidence}`);
  }

  const evidenceRefs = raw.evidenceRefs;
  if (!Array.isArray(evidenceRefs)) throw new ValidationError("fact.evidenceRefs must be an array");
  for (const ref of evidenceRefs) {
    if (typeof ref !== "string") throw new ValidationError("evidenceRefs entries must be strings");
    if (!validEvidenceIds.has(ref)) {
      throw new ValidationError(`evidenceRef "${ref}" does not exist in the episode window`);
    }
  }

  const relatedFactIds = raw.relatedFactIds;
  if (!Array.isArray(relatedFactIds)) throw new ValidationError("fact.relatedFactIds must be an array");
  for (const id of relatedFactIds) {
    if (typeof id !== "string") throw new ValidationError("relatedFactIds entries must be strings");
  }

  return {
    id: raw.id as string,
    type: raw.type as MindFactType,
    statement: raw.statement as string,
    confidence: raw.confidence as number,
    source: raw.source as MindFactSource,
    evidenceRefs: evidenceRefs as string[],
    relatedFactIds: relatedFactIds as string[],
    editableByUser: raw.editableByUser !== false,
    updatedAt: raw.updatedAt as string,
  };
}

export function validateReflectionOutput(
  raw: unknown,
  validEvidenceIds: Set<string>
): ReflectionOutput {
  if (typeof raw !== "object" || raw === null) {
    throw new ValidationError("Output must be a JSON object");
  }
  const obj = raw as Record<string, unknown>;
  if (!Array.isArray(obj.operations)) {
    throw new ValidationError("Output must have an operations array");
  }

  const operations: ReflectionOperation[] = [];
  for (let i = 0; i < obj.operations.length; i++) {
    const item = obj.operations[i] as Record<string, unknown>;
    if (item.op === "upsert") {
      if (typeof item.fact !== "object" || item.fact === null) {
        throw new ValidationError(`operations[${i}].fact must be an object`);
      }
      const fact = validateFact(item.fact as Record<string, unknown>, validEvidenceIds);
      operations.push({ op: "upsert", fact });
    } else if (item.op === "retire") {
      assertString(item.factId, `operations[${i}].factId`);
      assertString(item.reason, `operations[${i}].reason`);
      operations.push({ op: "retire", factId: item.factId as string, reason: item.reason as string });
    } else {
      throw new ValidationError(`operations[${i}].op must be "upsert" or "retire", got "${item.op}"`);
    }
  }

  return { operations };
}
