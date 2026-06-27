"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.ValidationError = void 0;
exports.validateReflectionOutput = validateReflectionOutput;
const VALID_TYPES = new Set(["PATTERN", "TRIGGER", "GOAL", "PREFERENCE", "BELIEF"]);
const VALID_SOURCES = new Set(["REFLECTION", "USER"]);
class ValidationError extends Error {
    constructor(message) {
        super(message);
        this.name = "ValidationError";
    }
}
exports.ValidationError = ValidationError;
function assertString(value, field) {
    if (typeof value !== "string" || value.trim().length === 0) {
        throw new ValidationError(`${field} must be a non-empty string`);
    }
    return value;
}
function validateFact(raw, validEvidenceIds) {
    assertString(raw.id, "fact.id");
    assertString(raw.statement, "fact.statement");
    assertString(raw.updatedAt, "fact.updatedAt");
    if (!VALID_TYPES.has(raw.type)) {
        throw new ValidationError(`fact.type must be one of ${[...VALID_TYPES].join("|")} got "${raw.type}"`);
    }
    if (!VALID_SOURCES.has(raw.source)) {
        throw new ValidationError(`fact.source must be REFLECTION or USER, got "${raw.source}"`);
    }
    if (typeof raw.confidence !== "number" || raw.confidence < 0 || raw.confidence > 1) {
        throw new ValidationError(`fact.confidence must be a number in [0,1], got ${raw.confidence}`);
    }
    const evidenceRefs = raw.evidenceRefs;
    if (!Array.isArray(evidenceRefs))
        throw new ValidationError("fact.evidenceRefs must be an array");
    for (const ref of evidenceRefs) {
        if (typeof ref !== "string")
            throw new ValidationError("evidenceRefs entries must be strings");
        if (!validEvidenceIds.has(ref)) {
            throw new ValidationError(`evidenceRef "${ref}" does not exist in the episode window`);
        }
    }
    const relatedFactIds = raw.relatedFactIds;
    if (!Array.isArray(relatedFactIds))
        throw new ValidationError("fact.relatedFactIds must be an array");
    for (const id of relatedFactIds) {
        if (typeof id !== "string")
            throw new ValidationError("relatedFactIds entries must be strings");
    }
    return {
        id: raw.id,
        type: raw.type,
        statement: raw.statement,
        confidence: raw.confidence,
        source: raw.source,
        evidenceRefs: evidenceRefs,
        relatedFactIds: relatedFactIds,
        editableByUser: raw.editableByUser !== false,
        updatedAt: raw.updatedAt,
    };
}
function validateReflectionOutput(raw, validEvidenceIds) {
    if (typeof raw !== "object" || raw === null) {
        throw new ValidationError("Output must be a JSON object");
    }
    const obj = raw;
    if (!Array.isArray(obj.operations)) {
        throw new ValidationError("Output must have an operations array");
    }
    const operations = [];
    for (let i = 0; i < obj.operations.length; i++) {
        const item = obj.operations[i];
        if (item.op === "upsert") {
            if (typeof item.fact !== "object" || item.fact === null) {
                throw new ValidationError(`operations[${i}].fact must be an object`);
            }
            const fact = validateFact(item.fact, validEvidenceIds);
            operations.push({ op: "upsert", fact });
        }
        else if (item.op === "retire") {
            assertString(item.factId, `operations[${i}].factId`);
            assertString(item.reason, `operations[${i}].reason`);
            operations.push({ op: "retire", factId: item.factId, reason: item.reason });
        }
        else {
            throw new ValidationError(`operations[${i}].op must be "upsert" or "retire", got "${item.op}"`);
        }
    }
    return { operations };
}
//# sourceMappingURL=mindFactSchema.js.map