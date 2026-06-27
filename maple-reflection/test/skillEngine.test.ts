import { createSkill, improveSkill, scoreSkill } from "../src/skills/skillEngine";
import { CreateSkillInput, ImproveSkillInput, SkillOutcome } from "../src/skills/types";

const baseInput: CreateSkillInput = {
  name: "Limit food delivery",
  description: "Nudge user when food delivery spend is high",
  triggers: ["food_delivery", "overspend_risk"],
  evidenceOutcomes: [],
};

const followedOutcome: SkillOutcome = {
  verdictId: "v_001",
  outcome: "followed",
  factsImproved: true,
  timestamp: "2026-06-24T00:00:00Z",
};

const ignoredOutcome: SkillOutcome = {
  verdictId: "v_002",
  outcome: "ignored",
  factsImproved: false,
  timestamp: "2026-06-24T01:00:00Z",
};

const unknownOutcome: SkillOutcome = {
  verdictId: "v_003",
  outcome: "unknown",
  factsImproved: false,
  timestamp: "2026-06-24T02:00:00Z",
};

describe("skillEngine", () => {
  test("createSkill always enters at suggest rung", () => {
    const skill = createSkill(baseInput);
    expect(skill.trustRung).toBe("suggest");
  });

  test("createSkill with high-trust input still enters at suggest", () => {
    // Even if caller constructs input expecting act-and-report, createSkill must pin to suggest
    const highTrustInput: CreateSkillInput & { trustRung?: string } = {
      ...baseInput,
      trustRung: "act-and-report",
    };
    const skill = createSkill(highTrustInput as CreateSkillInput);
    expect(skill.trustRung).toBe("suggest");
  });

  test("improveSkill appends outcome to history", () => {
    const skill = createSkill({ ...baseInput, evidenceOutcomes: [followedOutcome] });
    expect(skill.outcomeHistory).toHaveLength(1);

    const input: ImproveSkillInput = { skillId: skill.id, newOutcome: ignoredOutcome };
    const improved = improveSkill(skill, input);
    expect(improved.outcomeHistory).toHaveLength(2);
  });

  test("scoreSkill with all followed returns 1.0", () => {
    const skill = createSkill({
      ...baseInput,
      evidenceOutcomes: [followedOutcome, { ...followedOutcome, verdictId: "v_x" }],
    });
    expect(scoreSkill(skill)).toBe(1.0);
  });

  test("scoreSkill with all ignored returns 0.0", () => {
    const skill = createSkill({
      ...baseInput,
      evidenceOutcomes: [ignoredOutcome, { ...ignoredOutcome, verdictId: "v_y" }],
    });
    expect(scoreSkill(skill)).toBe(0.0);
  });

  test("scoreSkill with mixed outcomes returns correct ratio (unknown=0.5)", () => {
    // followed=1, ignored=0, unknown=0.5 => total=1.5 / 3 = 0.5
    const skill = createSkill({
      ...baseInput,
      evidenceOutcomes: [followedOutcome, ignoredOutcome, unknownOutcome],
    });
    expect(scoreSkill(skill)).toBeCloseTo(0.5, 5);
  });

  test("scoreSkill with no outcomes returns 0", () => {
    const skill = createSkill({ ...baseInput, evidenceOutcomes: [] });
    expect(scoreSkill(skill)).toBe(0);
  });

  test("improveSkill preserves existing history entries", () => {
    const skill = createSkill({ ...baseInput, evidenceOutcomes: [followedOutcome, ignoredOutcome] });
    const input: ImproveSkillInput = { skillId: skill.id, newOutcome: unknownOutcome };
    const improved = improveSkill(skill, input);

    expect(improved.outcomeHistory[0]).toEqual(followedOutcome);
    expect(improved.outcomeHistory[1]).toEqual(ignoredOutcome);
    expect(improved.outcomeHistory[2]).toEqual(unknownOutcome);
  });
});
