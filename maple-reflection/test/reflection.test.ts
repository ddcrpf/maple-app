import { validateReflectionOutput, ValidationError } from "../src/mindFactSchema";

const VALID_EVIDENCE_IDS = new Set(["txn_abc", "txn_def", "vrd_001", "ctx_001"]);

const validUpsert = {
  op: "upsert",
  fact: {
    id: "fact_food_stress",
    type: "TRIGGER",
    statement: "Tends to order food when stressed after 8pm.",
    confidence: 0.72,
    source: "REFLECTION",
    evidenceRefs: ["txn_abc", "vrd_001"],
    relatedFactIds: [],
    editableByUser: true,
    updatedAt: "2026-06-23T03:00:00Z",
  },
};

const validRetire = {
  op: "retire",
  factId: "fact_old_subscription",
  reason: "No matching spend in 60 days.",
};

describe("validateReflectionOutput — valid input", () => {
  test("accepts a valid upsert operation", () => {
    const output = validateReflectionOutput({ operations: [validUpsert] }, VALID_EVIDENCE_IDS);
    expect(output.operations).toHaveLength(1);
    const op = output.operations[0];
    expect(op.op).toBe("upsert");
    if (op.op === "upsert") {
      expect(op.fact.id).toBe("fact_food_stress");
      expect(op.fact.confidence).toBe(0.72);
      expect(op.fact.type).toBe("TRIGGER");
    }
  });

  test("accepts a valid retire operation", () => {
    const output = validateReflectionOutput({ operations: [validRetire] }, VALID_EVIDENCE_IDS);
    expect(output.operations).toHaveLength(1);
    const op = output.operations[0];
    expect(op.op).toBe("retire");
    if (op.op === "retire") {
      expect(op.factId).toBe("fact_old_subscription");
    }
  });

  test("accepts empty operations array", () => {
    const output = validateReflectionOutput({ operations: [] }, VALID_EVIDENCE_IDS);
    expect(output.operations).toHaveLength(0);
  });

  test("accepts mixed upsert and retire in same batch", () => {
    const output = validateReflectionOutput(
      { operations: [validUpsert, validRetire] },
      VALID_EVIDENCE_IDS
    );
    expect(output.operations).toHaveLength(2);
  });

  test("confidence at boundary 0.0 is valid", () => {
    const op = { ...validUpsert, fact: { ...validUpsert.fact, confidence: 0.0 } };
    expect(() => validateReflectionOutput({ operations: [op] }, VALID_EVIDENCE_IDS)).not.toThrow();
  });

  test("confidence at boundary 1.0 is valid", () => {
    const op = { ...validUpsert, fact: { ...validUpsert.fact, confidence: 1.0 } };
    expect(() => validateReflectionOutput({ operations: [op] }, VALID_EVIDENCE_IDS)).not.toThrow();
  });

  test("all five MindFact types are accepted", () => {
    const types = ["PATTERN", "TRIGGER", "GOAL", "PREFERENCE", "BELIEF"];
    for (const type of types) {
      const op = { ...validUpsert, fact: { ...validUpsert.fact, type, evidenceRefs: [] } };
      expect(() => validateReflectionOutput({ operations: [op] }, VALID_EVIDENCE_IDS)).not.toThrow();
    }
  });
});

describe("validateReflectionOutput — malformed input is rejected", () => {
  test("throws when output is not an object", () => {
    expect(() => validateReflectionOutput("not an object", VALID_EVIDENCE_IDS))
      .toThrow(ValidationError);
  });

  test("throws when operations field is missing", () => {
    expect(() => validateReflectionOutput({}, VALID_EVIDENCE_IDS))
      .toThrow(ValidationError);
  });

  test("throws when op type is unknown", () => {
    expect(() => validateReflectionOutput(
      { operations: [{ op: "delete", factId: "x" }] },
      VALID_EVIDENCE_IDS
    )).toThrow(ValidationError);
  });

  test("throws when confidence is out of range (>1)", () => {
    const op = { ...validUpsert, fact: { ...validUpsert.fact, confidence: 1.5, evidenceRefs: [] } };
    expect(() => validateReflectionOutput({ operations: [op] }, VALID_EVIDENCE_IDS))
      .toThrow(ValidationError);
  });

  test("throws when confidence is out of range (<0)", () => {
    const op = { ...validUpsert, fact: { ...validUpsert.fact, confidence: -0.1, evidenceRefs: [] } };
    expect(() => validateReflectionOutput({ operations: [op] }, VALID_EVIDENCE_IDS))
      .toThrow(ValidationError);
  });

  test("throws when type is invalid", () => {
    const op = { ...validUpsert, fact: { ...validUpsert.fact, type: "MOOD", evidenceRefs: [] } };
    expect(() => validateReflectionOutput({ operations: [op] }, VALID_EVIDENCE_IDS))
      .toThrow(ValidationError);
  });

  test("throws when evidenceRef not in episode window", () => {
    const op = { ...validUpsert, fact: { ...validUpsert.fact, evidenceRefs: ["txn_GHOST"] } };
    expect(() => validateReflectionOutput({ operations: [op] }, VALID_EVIDENCE_IDS))
      .toThrow(ValidationError);
  });

  test("throws when fact id is empty string", () => {
    const op = { ...validUpsert, fact: { ...validUpsert.fact, id: "", evidenceRefs: [] } };
    expect(() => validateReflectionOutput({ operations: [op] }, VALID_EVIDENCE_IDS))
      .toThrow(ValidationError);
  });

  test("throws when retire factId is empty", () => {
    expect(() => validateReflectionOutput(
      { operations: [{ op: "retire", factId: "", reason: "old" }] },
      VALID_EVIDENCE_IDS
    )).toThrow(ValidationError);
  });

  test("throws when retire reason is empty", () => {
    expect(() => validateReflectionOutput(
      { operations: [{ op: "retire", factId: "fact_x", reason: "" }] },
      VALID_EVIDENCE_IDS
    )).toThrow(ValidationError);
  });
});
