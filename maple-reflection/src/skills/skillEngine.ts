import { Skill, CreateSkillInput, ImproveSkillInput, SkillOutcome } from "./types";

export function createSkill(input: CreateSkillInput): Skill {
  const now = new Date().toISOString();
  return {
    id: `skill_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`,
    name: input.name,
    description: input.description,
    trustRung: "suggest",
    triggers: input.triggers,
    outcomeHistory: input.evidenceOutcomes,
    createdAt: now,
    updatedAt: now,
  };
}

export function improveSkill(skill: Skill, input: ImproveSkillInput): Skill {
  return {
    ...skill,
    outcomeHistory: [...skill.outcomeHistory, input.newOutcome],
    updatedAt: new Date().toISOString(),
  };
}

export function scoreSkill(skill: Skill): number {
  const history = skill.outcomeHistory;
  if (history.length === 0) return 0;

  const total = history.reduce((sum: number, entry: SkillOutcome) => {
    if (entry.outcome === "followed") return sum + 1;
    if (entry.outcome === "ignored") return sum + 0;
    return sum + 0.5; // unknown
  }, 0);

  return total / history.length;
}
