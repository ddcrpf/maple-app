export interface Skill {
  id: string;
  name: string;
  description: string;
  trustRung: "notice" | "suggest" | "act-with-confirm" | "act-and-report";
  triggers: string[];
  outcomeHistory: SkillOutcome[];
  createdAt: string;
  updatedAt: string;
}

export interface SkillOutcome {
  verdictId: string;
  outcome: "followed" | "ignored" | "unknown";
  factsImproved: boolean;
  timestamp: string;
}

export interface CreateSkillInput {
  name: string;
  description: string;
  triggers: string[];
  evidenceOutcomes: SkillOutcome[];
}

export interface ImproveSkillInput {
  skillId: string;
  newOutcome: SkillOutcome;
}
