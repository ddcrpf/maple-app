"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.createSkill = createSkill;
exports.improveSkill = improveSkill;
exports.scoreSkill = scoreSkill;
function createSkill(input) {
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
function improveSkill(skill, input) {
    return {
        ...skill,
        outcomeHistory: [...skill.outcomeHistory, input.newOutcome],
        updatedAt: new Date().toISOString(),
    };
}
function scoreSkill(skill) {
    const history = skill.outcomeHistory;
    if (history.length === 0)
        return 0;
    const total = history.reduce((sum, entry) => {
        if (entry.outcome === "followed")
            return sum + 1;
        if (entry.outcome === "ignored")
            return sum + 0;
        return sum + 0.5; // unknown
    }, 0);
    return total / history.length;
}
//# sourceMappingURL=skillEngine.js.map